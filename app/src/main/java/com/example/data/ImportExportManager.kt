package com.example.data

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.domain.DensityCalculator
import com.example.domain.FdtCalculations
import com.example.model.AttachmentKind
import com.example.model.AuditLogEntry
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.FieldDensityTest
import com.example.model.FieldDensityTestSummary
import com.example.model.MaterialTestingRequest
import com.example.model.ReportType
import com.example.model.SitePhotoAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class TabularSheetData(
    val fileName: String,
    val fileType: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class ColumnMapping(
    val serialCol: Int = -1,
    val dateCol: Int = -1,
    val wirCol: Int = -1,
    val senderRefCol: Int = -1,
    val packageCol: Int = -1,
    val roadCol: Int = -1,
    val locationCol: Int = -1,
    val sideCol: Int = -1,
    val reqTestsCol: Int = -1,
    val doneTestsCol: Int = -1,
    val layerRefCol: Int = -1,
    val layerNoCol: Int = -1,
    val spotChainageCol: Int = -1,
    val thicknessCol: Int = -1,
    val mddCol: Int = -1,
    val omcCol: Int = -1,
    val compactionCol: Int = -1,
    val resultCol: Int = -1,
    val remarksCol: Int = -1,
    val testMethodCol: Int = -1,
    val soilTypeCol: Int = -1,
    val wetDensityCol: Int = -1,
    val moistureCol: Int = -1,
    val dryDensityCol: Int = -1,
    val labReportCol: Int = -1,
    val labNameCol: Int = -1,
    val qualityReportRefCol: Int = -1,
    val materialSerialCol: Int = -1,
    val softCopyCol: Int = -1,
    val originalStatusCol: Int = -1,
    val consultantApprovalCol: Int = -1
)

data class ImportPreviewItem(
    val previewId: String,
    val record: FdtRecord,
    val isDuplicateRef: Boolean,
    val missingFields: List<String>,
    val includeInImport: Boolean
)

data class ImportParseSummary(
    val items: List<ImportPreviewItem>,
    val skippedBlankRows: Int,
    val totalRawRows: Int
)

data class SavedPdfResult(
    val cacheFile: File,
    val savedPathLabel: String,
    val savedUri: Uri?
)

object ImportExportManager {

    val TRIAL_TRENCH_SUMMARY_COLUMNS = listOf(
        "S. No.",
        "Test No",
        "Testing Date",
        "ITR No:",
        "Request No:",
        "Location /Road No:",
        "Total Chainage/ Trial Trench No",
        "Zone",
        "Sheet No:",
        "Test spot Chainage",
        "Offset",
        "Layer",
        "MDD",
        "OMC",
        "Dry Density",
        "Compaction",
        "SPEC. REQ.",
        "PASSED / FAILED",
        "Remarks"
    )

    val STANDARD_COLUMNS = TRIAL_TRENCH_SUMMARY_COLUMNS

    val DOC_CONTROL_REGISTER_22_COLUMNS = listOf(
        "Serial Number",
        "Project Name",
        "Test Request Number",
        "Inspection Request (IR) Number",
        "FDT Report Number",
        "Laboratory Name",
        "Road / Structure / Location",
        "Chainage",
        "Layer Description",
        "Test Point Number",
        "Offset / Distance",
        "Test Date",
        "Test Method",
        "Required Compaction Percentage",
        "Maximum Dry Density (MDD)",
        "Optimum Moisture Content (OMC)",
        "Field Moisture Content",
        "Field Dry Density",
        "Achieved Compaction Percentage",
        "Test Result (PASS / FAIL)",
        "Consultant Approval Status",
        "Remarks"
    )

    val DOC_VISIBILITY_EXPORT_COLUMNS = listOf(
        "FDT Report No.",
        "Lab Report No.",
        "Laboratory Name",
        "Soft Copy Status",
        "Soft Copy Received Date",
        "Original Hard Copy Status",
        "Original Received Date",
        "Received By",
        "Document Verification Status",
        "Overall Document Status",
        "Pending Days"
    )

    val DOC_CONTROL_REGISTER_FULL_COLUMNS = DOC_CONTROL_REGISTER_22_COLUMNS + listOf(
        "Laboratory Report Number",
        "Soft Copy Status",
        "Soft Copy Received Date",
        "Original Hard Copy Status",
        "Original Received Date",
        "Received By",
        "Document Verification Status",
        "Overall Document Status",
        "Pending Days",
        "Material Serial No.",
        "Quality Test Report Ref"
    )

    fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "import_file"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "import_file"
    }

    suspend fun parseTabularFile(context: Context, uri: Uri): Result<TabularSheetData> =
        withContext(Dispatchers.IO) {
            try {
                val fileName = resolveFileName(context, uri)
                val isXlsx = fileName.endsWith(".xlsx", ignoreCase = true)
                val rows = if (isXlsx) parseXlsxRows(context, uri) else parseCsvRows(context, uri)
                val nonEmpty = rows.filter { row -> row.any { it.isNotBlank() } }
                if (nonEmpty.isEmpty()) {
                    return@withContext Result.failure(IllegalArgumentException("No readable rows found in $fileName."))
                }
                val headerIndex = detectHeaderRowIndex(nonEmpty)
                val headers = nonEmpty[headerIndex].mapIndexed { idx, h ->
                    h.trim().ifBlank { "Column ${idx + 1}" }
                }
                val dataRows = nonEmpty.drop(headerIndex + 1)
                Result.success(
                    TabularSheetData(
                        fileName = fileName,
                        fileType = if (isXlsx) "XLSX" else "CSV",
                        headers = headers,
                        rows = dataRows
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun inferColumnMapping(headers: List<String>): ColumnMapping {
        fun find(vararg needles: String): Int =
            headers.indexOfFirst { h ->
                val norm = h.lowercase().replace("[^a-z0-9]".toRegex(), "")
                needles.any { norm.contains(it) }
            }

        return ColumnMapping(
            serialCol = find("slno", "serial", "sno"),
            dateCol = find("testingdate", "testdate", "date"),
            wirCol = find("wirno", "wir", "itrno", "itr", "inspectionrequest"),
            senderRefCol = find("sender", "fdtref", "requestno", "testrequestnumber", "fdtreportnumber", "refno"),
            packageCol = find("package", "pkg", "zone"),
            roadCol = find("roadstructure", "locationroadno", "road", "structure"),
            locationCol = find("totalchainage", "trialtrench", "chainagerange", "location", "chainage"),
            sideCol = find("side", "offset"),
            reqTestsCol = find("reqno", "requiredtests", "requiredcompaction"),
            doneTestsCol = find("totalno", "done"),
            layerRefCol = find("layerref", "layertype", "layerdescription", "layer"),
            layerNoCol = find("layerno", "layerrefno", "sheetno", "sheet"),
            spotChainageCol = find("spotch", "spotchainage", "testspotchainage"),
            thicknessCol = find("thickness", "thk"),
            mddCol = find("mdd", "maximumdrydensity"),
            omcCol = find("omc", "optimummoisture"),
            compactionCol = find("compaction", "achievedcompaction", "comp"),
            resultCol = find("failpass", "passfail", "passedfailed", "testresult", "result"),
            remarksCol = find("remark", "comment"),
            testMethodCol = find("testmethod", "standard", "method"),
            soilTypeCol = find("soiltype", "material", "soil"),
            wetDensityCol = find("wetdensity", "wetunitweight"),
            moistureCol = find("fieldmoisture", "moisturecontent", "fmc", "moisture"),
            dryDensityCol = find("fielddrydensity", "drydensity", "fdd"),
            labReportCol = find("laboratoryreport", "labreport", "labrpt"),
            labNameCol = find("laboratoryname", "labname", "laboratory"),
            qualityReportRefCol = find("qualitytestreport", "qualityreport", "qtreport", "materialreport", "mtrref"),
            materialSerialCol = find("materialserial", "matserial"),
            softCopyCol = find("softcopy"),
            originalStatusCol = find("originalhardcopy", "originalstatus"),
            consultantApprovalCol = find("consultantapproval", "consultantstatus")
        )
    }

    fun buildImportPreview(
        sheet: TabularSheetData,
        mapping: ColumnMapping,
        project: FdtProject,
        existingRecords: List<FdtRecord>
    ): ImportParseSummary {
        var skippedBlanks = 0
        val grouped = linkedMapOf<String, MutableList<List<String>>>()
        var lastParentKey = ""

        sheet.rows.forEachIndexed { idx, row ->
            fun cell(col: Int): String = if (col in row.indices) row[col].trim() else ""

            val date = cell(mapping.dateCol)
            val wir = cell(mapping.wirCol)
            val senderRef = cell(mapping.senderRefCol)
            val spotCh = cell(mapping.spotChainageCol)
            val compStr = cell(mapping.compactionCol)
            val mddStr = cell(mapping.mddCol)

            // Critical: Skip blank template rows (like trailing pages 90-96 of reference PDF)
            val hasMeaningfulData = date.isNotBlank() || wir.isNotBlank() ||
                senderRef.isNotBlank() || spotCh.isNotBlank() || compStr.isNotBlank() || mddStr.isNotBlank()

            if (!hasMeaningfulData) {
                skippedBlanks++
                return@forEachIndexed
            }

            val groupKey = if (senderRef.isNotBlank()) {
                lastParentKey = senderRef
                senderRef
            } else if (lastParentKey.isNotBlank() && date.isBlank() && wir.isBlank() && (spotCh.isNotBlank() || compStr.isNotBlank())) {
                lastParentKey
            } else {
                val gen = "IMP-ROW-${idx + 1}"
                lastParentKey = gen
                gen
            }
            grouped.getOrPut(groupKey) { mutableListOf() }.add(row)
        }

        val existingRefs = existingRecords.filter { !it.archived }.map { it.senderRefNumber.lowercase() }.toSet()
        val items = mutableListOf<ImportPreviewItem>()
        var serialCounter = (existingRecords.maxOfOrNull { it.serialNumber } ?: 0L) + 1L

        grouped.entries.forEachIndexed { groupIdx, (key, groupRows) ->
            val first = groupRows.first()
            fun cell(r: List<String>, col: Int): String = if (col in r.indices) r[col].trim() else ""

            val rawSerial = cell(first, mapping.serialCol).toLongOrNull() ?: (serialCounter + groupIdx)
            val date = cell(first, mapping.dateCol)
            val wir = cell(first, mapping.wirCol).ifBlank { null }
            val senderRef = cell(first, mapping.senderRefCol).ifBlank { key }
            val pkg = cell(first, mapping.packageCol).ifBlank { null }
            val road = cell(first, mapping.roadCol).ifBlank { null }
            val loc = cell(first, mapping.locationCol).ifBlank { null }
            val side = cell(first, mapping.sideCol).ifBlank { null }
            val reqTests = cell(first, mapping.reqTestsCol).toLongOrNull() ?: groupRows.size.toLong().coerceAtLeast(1L)
            val layerRef = cell(first, mapping.layerRefCol).ifBlank { null }
            val layerNo = cell(first, mapping.layerNoCol).ifBlank { null }
            val thk = cell(first, mapping.thicknessCol).replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
            val mdd = cell(first, mapping.mddCol).replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
            val omc = cell(first, mapping.omcCol).replace("[^0-9.%-]".toRegex(), "").replace("%", "").toDoubleOrNull()
            val rawTestMethod = cell(first, mapping.testMethodCol).ifBlank { null }
            val rawSoilType = cell(first, mapping.soilTypeCol).ifBlank { layerRef }
            val rawLabReport = cell(first, mapping.labReportCol).ifBlank { null }
            val rawLabName = cell(first, mapping.labNameCol).ifBlank { null }
            val rawQualityReportRef = cell(first, mapping.qualityReportRefCol).ifBlank { null }
            val rawMatSerial = cell(first, mapping.materialSerialCol).ifBlank { null }
            val rawSoftCopy = cell(first, mapping.softCopyCol)
            val rawOrigCopy = cell(first, mapping.originalStatusCol)
            val rawConsStatus = cell(first, mapping.consultantApprovalCol)
            val softCopyRecv = rawSoftCopy.contains("receiv", true) || rawSoftCopy.equals("yes", true) || rawSoftCopy.equals("true", true)
            val origHardEnum = when {
                rawOrigCopy.contains("received", true) || rawOrigCopy.equals("yes", true) -> com.example.model.OriginalHardCopyStatus.YES
                rawOrigCopy.equals("no", true) || rawOrigCopy.contains("not", true) -> com.example.model.OriginalHardCopyStatus.NO
                else -> com.example.model.OriginalHardCopyStatus.PENDING
            }
            val consEnum = when {
                rawConsStatus.contains("approv", true) -> com.example.model.ConsultantApprovalStatus.APPROVED
                rawConsStatus.contains("reject", true) -> com.example.model.ConsultantApprovalStatus.REJECTED
                rawConsStatus.contains("revise", true) -> com.example.model.ConsultantApprovalStatus.REVISE_RESUBMIT
                else -> com.example.model.ConsultantApprovalStatus.PENDING
            }
            val remarks = groupRows.mapNotNull { cell(it, mapping.remarksCol).takeIf { s -> s.isNotBlank() } }
                .distinct().joinToString(" | ").ifBlank { null }

            val threshold = FdtCalculations.resolveAcceptanceThreshold(project, layerRef)
            val spots = groupRows.mapIndexedNotNull { sIdx, r ->
                val sCh = cell(r, mapping.spotChainageCol)
                val dryRaw = FdtCalculations.validPositiveDoubleOrNull(
                    cell(r, mapping.dryDensityCol).replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
                )
                val wetRaw = FdtCalculations.validPositiveDoubleOrNull(
                    cell(r, mapping.wetDensityCol).replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
                )
                val moistRaw = cell(r, mapping.moistureCol).replace("%", "").replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
                val effDry = dryRaw ?: FdtCalculations.calculateDryDensity(wetRaw, moistRaw)
                val compParsed = FdtCalculations.validPositiveDoubleOrNull(
                    cell(r, mapping.compactionCol).replace("%", "").replace("[^0-9.]".toRegex(), "").toDoubleOrNull()
                )
                val comp = compParsed ?: FdtCalculations.calculateCompactionPct(effDry, mdd)
                val rawResText = cell(r, mapping.resultCol).uppercase()
                val rawRes = when {
                    rawResText.contains("PASS") -> FdtResult.PASS
                    rawResText.contains("FAIL") -> FdtResult.FAIL
                    rawResText.contains("CANCEL") -> FdtResult.CANCELLED
                    else -> FdtResult.PENDING
                }
                if (sCh.isBlank() && comp == null && effDry == null && rawRes == FdtResult.PENDING) {
                    null
                } else {
                    val (finalRes, manual) = if (comp != null && threshold != null) {
                        FdtCalculations.evaluateSpotResult(comp, threshold, rawRes)
                    } else {
                        rawRes to (threshold == null && (rawRes == FdtResult.PASS || rawRes == FdtResult.FAIL))
                    }
                    FdtTestSpot(
                        spotId = "imp_${groupIdx}_$sIdx",
                        spotChainage = sCh.ifBlank { loc ?: "-" },
                        spotPosition = side?.take(6) ?: "L",
                        mddOverride = mdd,
                        omcOverride = omc,
                        wetDensity = wetRaw,
                        moistureContentPct = moistRaw,
                        fieldDryDensity = effDry,
                        compactionPct = comp,
                        result = finalRes.name,
                        manualAssessed = manual,
                        remarks = cell(r, mapping.remarksCol),
                        testNo = sIdx + 1
                    )
                }
            }

            val isCancelled = remarks?.contains("CANCEL", ignoreCase = true) == true ||
                cell(first, mapping.resultCol).contains("CANCEL", ignoreCase = true)
            val category = when {
                remarks?.contains("RETEST", ignoreCase = true) == true -> FdtTestCategory.RETEST
                remarks?.contains("DEEP", ignoreCase = true) == true -> FdtTestCategory.DEEP_TEST
                else -> FdtTestCategory.REGULAR
            }
            val status = if (isCancelled) FdtStatus.CANCELLED else FdtStatus.SAVED
            val overall = FdtCalculations.evaluateOverallResult(spots, reqTests.toInt(), status, threshold != null)

            val missing = mutableListOf<String>()
            if (date.isBlank()) missing.add("Testing Date")
            if (senderRef.startsWith("IMP-ROW-")) missing.add("Sender's Ref")
            if (spots.isEmpty()) missing.add("Test Spots")

            val isDup = existingRefs.contains(senderRef.lowercase())
            val record = FdtRecord(
                projectId = project.id,
                serialNumber = rawSerial,
                materialSerialLabel = rawMatSerial,
                qualityTestReportRef = rawQualityReportRef,
                testingDate = date.ifBlank { "1970-01-01" },
                wirNumber = wir,
                senderRefNumber = senderRef,
                packageName = pkg,
                roadStructure = road,
                locationDisplay = loc,
                side = side,
                requiredTests = reqTests,
                totalTestsDone = spots.size.toLong(),
                layerRefNo = layerNo,
                layerReference = layerRef,
                soilType = rawSoilType,
                layerThicknessMm = thk,
                mdd = mdd,
                omc = omc,
                acceptanceThreshold = threshold,
                hasConfiguredCriteria = threshold != null,
                overallResult = overall.name,
                testCategory = category.name,
                status = status.name,
                testMethod = rawTestMethod,
                laboratoryName = rawLabName,
                labReportNumber = rawLabReport,
                softCopyReceived = softCopyRecv,
                originalHardCopyStatus = origHardEnum.name,
                consultantApprovalStatus = consEnum.name,
                remarks = remarks,
                spots = spots
            )

            items.add(
                ImportPreviewItem(
                    previewId = "prev_$groupIdx",
                    record = record,
                    isDuplicateRef = isDup,
                    missingFields = missing,
                    includeInImport = !isDup && missing.size < 2
                )
            )
        }

        return ImportParseSummary(
            items = items,
            skippedBlankRows = skippedBlanks,
            totalRawRows = sheet.rows.size
        )
    }

    internal data class SummaryRegisterRow(
        val serialNo: Int,
        val testNo: Int,
        val testingDateDot: String,
        val itrNo: String,
        val requestNo: String,
        val locationRoadNo: String,
        val totalChainageTrenchNo: String,
        val zone: String,
        val sheetNo: String,
        val testSpotChainage: String,
        val offset: String,
        val layer: String,
        val mdd: String,
        val omc: String,
        val dryDensity: String,
        val compactionIntStr: String,
        val isCompactionRed: Boolean,
        val specReq: String,
        val passedFailed: String,
        val remarks: String
    ) {
        fun toCellList(): List<String> = listOf(
            serialNo.toString(),
            testNo.toString(),
            testingDateDot,
            itrNo,
            requestNo,
            locationRoadNo,
            totalChainageTrenchNo,
            zone,
            sheetNo,
            testSpotChainage,
            offset,
            layer,
            mdd,
            omc,
            dryDensity,
            compactionIntStr,
            specReq,
            passedFailed,
            remarks
        )
    }

    internal fun buildSummaryRegisterRows(records: List<FdtRecord>): List<SummaryRegisterRow> {
        val rows = mutableListOf<SummaryRegisterRow>()
        var runningSerial = 1
        records.forEach { r ->
            val spots = r.spots.ifEmpty { listOf(FdtTestSpot(spotChainage = "-", result = r.overallResult)) }
            val specReqStr = r.acceptanceThreshold?.let { "${kotlin.math.round(it).toInt()}%" } ?: "95%"
            val testingDateDot = FdtCalculations.formatRegisterDateDot(r.testingDate)
            val itrNo = r.wirNumber?.takeIf { it.isNotBlank() } ?: "-"
            val reqNo = r.senderRefNumber.ifBlank { "-" }
            val roadLoc = r.roadStructure?.takeIf { it.isNotBlank() }
                ?: r.resolvedLocation().takeIf { it != "-" }
                ?: "-"
            val defaultZone = r.packageName?.takeIf { it.isNotBlank() } ?: "-"
            val defaultSheet = r.layerRefNo?.takeIf { it.isNotBlank() } ?: "-"
            val defaultLayer = r.layerReference?.takeIf { it.isNotBlank() } ?: "-"

            spots.forEachIndexed { idx, spot ->
                val effDry = spot.fieldDryDensity
                    ?: FdtCalculations.calculateDryDensity(spot.wetDensity, spot.moistureContentPct)
                val effMdd = spot.mddOverride ?: r.mdd
                val effOmc = spot.omcOverride ?: r.omc
                val effComp = spot.compactionPct
                    ?: FdtCalculations.calculateCompactionPct(effDry, effMdd)
                val compRounded = effComp?.let { kotlin.math.round(it).toInt() } ?: 0
                val isZeroOrPending = effComp == null || effComp <= 0.0 ||
                    spot.resultEnum == FdtResult.PENDING || spot.resultEnum == FdtResult.CANCELLED
                val isFail = spot.resultEnum == FdtResult.FAIL
                val dryStr = if (effDry != null && effDry > 0.0 && !isZeroOrPending) {
                    String.format(Locale.US, "%.2f", effDry)
                } else ""
                val passedFailedStr = when {
                    isFail -> "FAIL"
                    spot.resultEnum == FdtResult.PASS && compRounded > 0 -> "Passed"
                    else -> ""
                }
                val spotRemarks = spot.remarks.ifBlank { r.remarks.orEmpty() }

                rows.add(
                    SummaryRegisterRow(
                        serialNo = runningSerial++,
                        testNo = spot.testNo ?: (idx + 1),
                        testingDateDot = testingDateDot,
                        itrNo = itrNo,
                        requestNo = reqNo,
                        locationRoadNo = roadLoc,
                        totalChainageTrenchNo = FdtCalculations.formatFullChainageOrTrench(
                            chainageFrom = r.chainageFrom,
                            chainageTo = r.chainageTo,
                            fallbackLocation = r.resolvedLocation(),
                            trenchNo = spot.trenchNo
                        ),
                        zone = spot.zone.ifBlank { defaultZone },
                        sheetNo = spot.sheetNo.ifBlank { defaultSheet },
                        testSpotChainage = spot.spotChainage.ifBlank { "Between" },
                        offset = spot.spotPosition.ifBlank { r.side ?: "CL" },
                        layer = defaultLayer,
                        mdd = effMdd?.let { String.format(Locale.US, "%.2f", it) } ?: "-",
                        omc = effOmc?.let { String.format(Locale.US, "%.1f", it) } ?: "-",
                        dryDensity = dryStr,
                        compactionIntStr = compRounded.toString(),
                        isCompactionRed = isFail || compRounded == 0,
                        specReq = specReqStr,
                        passedFailed = passedFailedStr,
                        remarks = spotRemarks
                    )
                )
            }
        }
        return rows
    }

    data class DocControlRegisterRow(
        val recordId: String,
        val serialNumber: Int,
        val projectName: String,
        val testRequestNumber: String,
        val inspectionRequestNumber: String,
        val fdtReportNumber: String,
        val laboratoryName: String,
        val roadStructureLocation: String,
        val chainage: String,
        val layerDescription: String,
        val testPointNumber: String,
        val offsetDistance: String,
        val testDate: String,
        val testMethod: String,
        val requiredCompactionPct: String,
        val mdd: String,
        val omc: String,
        val fieldMoistureContent: String,
        val fieldDryDensity: String,
        val achievedCompactionPct: String,
        val testResult: String,
        val consultantApprovalStatus: String,
        val remarks: String,
        val docControlStatusLabel: String,
        val labReportNumber: String = "-",
        val softCopyStatus: String = "Pending",
        val softCopyReceivedDate: String = "-",
        val originalHardCopyStatus: String = "Not Received",
        val originalReceivedDate: String = "-",
        val receivedBy: String = "-",
        val documentVerificationStatus: String = "Not Uploaded",
        val overallDocumentStatus: String = "INCOMPLETE",
        val pendingDays: Int = 0,
        val materialSerialLabel: String = "-",
        val qualityTestReportRef: String = "-"
    ) {
        fun toCellList(): List<String> = listOf(
            serialNumber.toString(),
            projectName,
            testRequestNumber,
            inspectionRequestNumber,
            fdtReportNumber,
            laboratoryName,
            roadStructureLocation,
            chainage,
            layerDescription,
            testPointNumber,
            offsetDistance,
            testDate,
            testMethod,
            requiredCompactionPct,
            mdd,
            omc,
            fieldMoistureContent,
            fieldDryDensity,
            achievedCompactionPct,
            testResult,
            consultantApprovalStatus,
            remarks
        )

        fun toFullCellList(): List<String> = toCellList() + listOf(
            labReportNumber,
            softCopyStatus,
            softCopyReceivedDate,
            originalHardCopyStatus,
            originalReceivedDate,
            receivedBy,
            documentVerificationStatus,
            overallDocumentStatus,
            if (pendingDays > 0) "${pendingDays}d" else "0d",
            materialSerialLabel,
            qualityTestReportRef
        )
    }

    fun buildDocControlRegisterRows(
        project: FdtProject?,
        records: List<FdtRecord>
    ): List<DocControlRegisterRow> {
        val rows = mutableListOf<DocControlRegisterRow>()
        var runningSerial = 1
        val projTitle = project?.projectName?.takeIf { it.isNotBlank() } ?: "Active Project"
        records.filter { !it.archived }.forEach { r ->
            val spots = r.spots.ifEmpty {
                listOf(
                    FdtTestSpot(
                        spotChainage = r.resolvedLocation(),
                        spotPosition = r.side ?: "CL",
                        fieldDryDensity = r.labFieldDensity,
                        compactionPct = r.labCompactionPct,
                        result = r.overallResult,
                        testNo = 1
                    )
                )
            }
            val threshold = DensityCalculator.resolveProjectThreshold(project, r)
            val reqStr = threshold?.let { "${String.format(Locale.US, "%.1f", it)}%" } ?: "Manual"
            val reqNum = r.senderRefNumber.ifBlank { "-" }
            val irNum = r.wirNumber?.takeIf { it.isNotBlank() } ?: "-"
            val fdtRep = r.resolvedFdtReportNumber().ifBlank { "-" }
            val labName = r.laboratoryName?.takeIf { it.isNotBlank() } ?: "-"
            val labRptNo = r.labReportNumber?.takeIf { it.isNotBlank() } ?: "-"
            val roadLoc = listOfNotNull(
                r.roadStructure?.takeIf { it.isNotBlank() },
                r.packageName?.takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { r.resolvedLocation() }
            val fullChainage = FdtCalculations.formatFullChainageOrTrench(
                chainageFrom = r.chainageFrom,
                chainageTo = r.chainageTo,
                fallbackLocation = r.resolvedLocation(),
                trenchNo = r.spots.firstOrNull()?.trenchNo
            )
            val layerDesc = listOfNotNull(
                r.layerReference?.takeIf { it.isNotBlank() },
                r.soilType?.takeIf { it.isNotBlank() && !it.equals(r.layerReference, true) },
                r.layerRefNo?.takeIf { it.isNotBlank() }?.let { "Ref $it" }
            ).joinToString(" / ").ifBlank { "-" }
            val method = r.resolvedTestMethodLabel()
            val consultantStatus = r.consultantApprovalStatusEnum.label
            val docControlLabel = r.resolvedDocControlStatus().label
            val softStatus = r.resolvedSoftCopyVisibility().label
            val softDate = r.softCopyReceivedDate?.takeIf { it.isNotBlank() } ?: "-"
            val origStatus = r.resolvedOriginalVisibility().label
            val origDate = r.originalReceivedDate?.takeIf { it.isNotBlank() } ?: "-"
            val recvBy = r.originalReceivedBy?.takeIf { it.isNotBlank() } ?: "-"
            val verifStatus = r.originalVerificationStatusEnum.label
            val overallDoc = r.resolvedOverallDocumentStatus().shortLabel
            val pendDays = FdtCalculations.computePendingDays(r)

            spots.forEachIndexed { idx, spot ->
                val eval = DensityCalculator.evaluateSpot(spot, r.mdd, threshold)
                val effOmc = spot.omcOverride ?: r.omc
                val spotPoint = spot.testNo?.toString() ?: "${idx + 1}"
                val spotCh = spot.spotChainage.takeIf { it.isNotBlank() } ?: fullChainage
                val offsetStr = spot.spotPosition.ifBlank { r.side ?: "-" }
                val combinedRemarks = listOfNotNull(
                    spot.remarks.takeIf { it.isNotBlank() },
                    r.remarks?.takeIf { it.isNotBlank() && it != spot.remarks },
                    r.docControllerRemarks?.takeIf { it.isNotBlank() }?.let { "Doc: $it" }
                ).joinToString(" | ").ifBlank { "-" }

                rows.add(
                    DocControlRegisterRow(
                        recordId = r.id,
                        serialNumber = runningSerial++,
                        projectName = projTitle,
                        testRequestNumber = reqNum,
                        inspectionRequestNumber = irNum,
                        fdtReportNumber = fdtRep,
                        laboratoryName = labName,
                        roadStructureLocation = roadLoc,
                        chainage = spotCh,
                        layerDescription = layerDesc,
                        testPointNumber = spotPoint,
                        offsetDistance = offsetStr,
                        testDate = r.testingDate.ifBlank { "-" },
                        testMethod = method,
                        requiredCompactionPct = reqStr,
                        mdd = eval.maximumDryDensity?.let { String.format(Locale.US, "%.3f", it) } ?: "-",
                        omc = effOmc?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-",
                        fieldMoistureContent = spot.moistureContentPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-",
                        fieldDryDensity = eval.fieldDryDensity?.let { String.format(Locale.US, "%.3f", it) } ?: "-",
                        achievedCompactionPct = eval.compactionPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-",
                        testResult = eval.status.name,
                        consultantApprovalStatus = consultantStatus,
                        remarks = combinedRemarks,
                        docControlStatusLabel = docControlLabel,
                        labReportNumber = labRptNo,
                        softCopyStatus = softStatus,
                        softCopyReceivedDate = softDate,
                        originalHardCopyStatus = origStatus,
                        originalReceivedDate = origDate,
                        receivedBy = recvBy,
                        documentVerificationStatus = verifStatus,
                        overallDocumentStatus = overallDoc,
                        pendingDays = pendDays,
                        materialSerialLabel = r.materialSerialLabel?.takeIf { it.isNotBlank() } ?: "-",
                        qualityTestReportRef = r.qualityTestReportRef?.takeIf { it.isNotBlank() } ?: "-"
                    )
                )
            }
        }
        return rows
    }

    suspend fun exportToPdf(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>,
        reportType: ReportType,
        filterNote: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_${reportType.name}_$timestamp.pdf")

            val pageW = 842
            val pageH = 595
            val margin = 20f
            val contentW = pageW - margin * 2f

            // Exact 19-column widths matching R1181/3B & 3B1 Summary of FDT Test Location PDF (sum = 1.0f)
            val colRatios = floatArrayOf(
                0.030f, // 0: S. No.
                0.026f, // 1: Test No
                0.056f, // 2: Testing Date
                0.048f, // 3: ITR No:
                0.074f, // 4: Request No:
                0.118f, // 5: Location /Road No:
                0.070f, // 6: Total Chainage/ Trial Trench No
                0.056f, // 7: Zone
                0.048f, // 8: Sheet No:
                0.056f, // 9: Test spot Chainage
                0.036f, // 10: Offset
                0.044f, // 11: Layer
                0.036f, // 12: MDD
                0.034f, // 13: OMC
                0.044f, // 14: Dry Density (under Test Results)
                0.050f, // 15: Compaction (under Test Results)
                0.038f, // 16: SPEC. REQ.
                0.048f, // 17: PASSED / FAILED
                0.088f  // 18: Remarks
            )
            val colWidths = colRatios.map { it * contentW }

            val flatRows = buildSummaryRegisterRows(records)
            val rowHeight = 20f
            val logoBoxTop = margin
            val logoBoxH = 38f
            val title1Y = logoBoxTop + logoBoxH + 14f
            val title2Y = title1Y + 13f
            val tableTop = title2Y + 8f
            val superHeaderH = 14f
            val subHeaderH = 22f
            val totalHeaderH = superHeaderH + subHeaderH
            val tableBottom = pageH - 28f
            val rowsPerPage = ((tableBottom - tableTop - totalHeaderH) / rowHeight).toInt().coerceAtLeast(1)
            val chunks = flatRows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

            val blackStroke = Paint().apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
                isAntiAlias = true
            }
            val headerFill = Paint().apply { color = Color.rgb(248, 249, 250) }
            val redFill = Paint().apply { color = Color.rgb(255, 0, 0) }
            val rtaRedPaint = Paint().apply { color = Color.rgb(218, 33, 40); isAntiAlias = true }
            val parsonsTealPaint = Paint().apply { color = Color.rgb(0, 118, 128); isAntiAlias = true }
            val cceccBluePaint = Paint().apply { color = Color.rgb(0, 82, 165); isAntiAlias = true }

            val bannerBoldPaint = Paint().apply {
                color = Color.BLACK
                textSize = 9.2f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                flags = Paint.UNDERLINE_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG
            }
            val logoMainBold = Paint().apply {
                color = Color.BLACK
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
            val logoSubPaint = Paint().apply {
                color = Color.BLACK
                textSize = 6.3f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
            val hdrTextPaint = Paint().apply {
                color = Color.BLACK
                textSize = 6.2f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val cellCenterPaint = Paint().apply {
                color = Color.BLACK
                textSize = 5.9f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val cellLeftPaint = Paint().apply {
                color = Color.BLACK
                textSize = 5.8f
                textAlign = Paint.Align.LEFT
                isAntiAlias = true
            }
            val cellBoldCenterPaint = Paint().apply {
                color = Color.BLACK
                textSize = 6.0f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val footerCenterPaint = Paint().apply {
                color = Color.BLACK
                textSize = 7.2f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val footerRightPaint = Paint().apply {
                color = Color.BLACK
                textSize = 7.2f
                textAlign = Paint.Align.RIGHT
                isAntiAlias = true
            }
            val todayStr = SimpleDateFormat("dd-MMM-yyyy", Locale.US).format(Date())

            fun drawWrappedCenteredText(
                canvas: Canvas,
                lines: List<String>,
                centerX: Float,
                topY: Float,
                boxH: Float,
                paint: Paint
            ) {
                val lineH = paint.textSize + 1.6f
                val totalH = lines.size * lineH
                var y = topY + (boxH - totalH) / 2f + paint.textSize - 1f
                lines.forEach { line ->
                    canvas.drawText(line, centerX, y, paint)
                    y += lineH
                }
            }

            fun wrapTextLines(text: String, maxWidthPx: Float, paint: Paint, maxLines: Int = 2): List<String> {
                val clean = text.trim()
                if (clean.isEmpty()) return listOf("")
                val words = clean.split(Regex("\\s+"))
                val result = mutableListOf<String>()
                var current = StringBuilder()
                words.forEach { w ->
                    val candidate = if (current.isEmpty()) w else "$current $w"
                    if (paint.measureText(candidate) <= maxWidthPx) {
                        current = StringBuilder(candidate)
                    } else {
                        if (current.isNotEmpty()) {
                            result.add(current.toString())
                            current = StringBuilder(w)
                        } else {
                            var cut = w
                            while (cut.length > 2 && paint.measureText("$cut…") > maxWidthPx) {
                                cut = cut.dropLast(1)
                            }
                            result.add(if (cut.length < w.length) "$cut…" else cut)
                            current = StringBuilder()
                        }
                    }
                }
                if (current.isNotEmpty()) result.add(current.toString())
                return if (result.size <= maxLines) result else {
                    val kept = result.take(maxLines).toMutableList()
                    var last = kept.last()
                    while (last.length > 2 && paint.measureText("$last…") > maxWidthPx) {
                        last = last.dropLast(1)
                    }
                    kept[maxLines - 1] = "$last…"
                    kept
                }
            }

            fun drawThreeEntityTopHeader(
                canvas: Canvas,
                empLogo: Bitmap?,
                conLogo: Bitmap?,
                ctrLogo: Bitmap?,
                subLogo: Bitmap?
            ) {
                val showSub = !project.subContractor.isNullOrBlank() || subLogo != null
                val slotCount = if (showSub) 4 else 3
                canvas.drawRect(margin, logoBoxTop, pageW - margin, logoBoxTop + logoBoxH, blackStroke)
                val colW = contentW / slotCount.toFloat()
                for (i in 1 until slotCount) {
                    canvas.drawLine(margin + colW * i, logoBoxTop, margin + colW * i, logoBoxTop + logoBoxH, blackStroke)
                }

                val roleLabelPaint = Paint(logoSubPaint).apply { textSize = if (showSub) 5.0f else 5.4f; color = Color.rgb(80, 92, 110) }
                val partyNamePaint = Paint(logoMainBold).apply { textSize = if (showSub) 7.4f else 8.4f; color = Color.rgb(15, 39, 71) }

                fun drawSlot(colIdx: Int, roleTitle: String, orgName: String?, bmp: Bitmap?) {
                    val sx = margin + colIdx * colW
                    val pad = 5f
                    val logoSizeH = logoBoxH - 8f
                    var textStartX = sx + pad
                    if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                        val maxLogoW = if (showSub) 42f else 54f
                        val scale = minOf(maxLogoW / bmp.width.toFloat(), logoSizeH / bmp.height.toFloat())
                        val drawW = (bmp.width * scale).coerceAtLeast(8f)
                        val drawH = (bmp.height * scale).coerceAtLeast(8f)
                        val ly = logoBoxTop + (logoBoxH - drawH) / 2f
                        canvas.drawBitmap(
                            bmp,
                            Rect(0, 0, bmp.width, bmp.height),
                            RectF(sx + pad, ly, sx + pad + drawW, ly + drawH),
                            null
                        )
                        textStartX = sx + pad + drawW + 6f
                    }
                    canvas.drawText(roleTitle, textStartX, logoBoxTop + 14f, roleLabelPaint)
                    val availW = (sx + colW - pad) - textStartX
                    val wrapped = wrapTextLines(orgName?.takeIf { it.isNotBlank() } ?: "-", availW.coerceAtLeast(36f), partyNamePaint, maxLines = 2)
                    var ny = logoBoxTop + 25f
                    wrapped.forEach { ln ->
                        canvas.drawText(ln, textStartX, ny, partyNamePaint)
                        ny += 9.0f
                    }
                }

                drawSlot(0, "EMPLOYER / CLIENT", project.employer, empLogo)
                drawSlot(1, "CONSULTANT", project.consultant, conLogo)
                drawSlot(2, "MAIN CONTRACTOR", project.contractor, ctrLogo)
                if (showSub) {
                    drawSlot(3, "SUB-CONTRACTOR", project.subContractor, subLogo)
                }
            }

            val empLogoBmp = decodeDataUriBitmap(project.resolvedEmployerLogo())
            val conLogoBmp = decodeDataUriBitmap(project.resolvedConsultantLogo())
            val ctrLogoBmp = decodeDataUriBitmap(project.resolvedContractorLogo())
            val subLogoBmp = decodeDataUriBitmap(project.resolvedSubContractorLogo())
            val consultantFormatNote = listOfNotNull(
                project.consultantRequestTemplateFileName?.takeIf { it.isNotBlank() }?.let { "Ref Form: $it" },
                project.consultantRequestTemplateNotes?.takeIf { it.isNotBlank() }
            ).joinToString(" • ").take(115)

            val pdf = try {
                PdfDocument()
            } catch (t: Throwable) {
                if (t is IllegalStateException || t is UnsatisfiedLinkError) {
                    writeFallbackSummaryRegisterPdf(file, project, records, flatRows, reportType, filterNote)
                    return@withContext Result.success(file)
                }
                throw t
            }
            val prepSignBmp = decodeDataUriBitmap(project.preparedBySignatureDataUri)
            try {
                // Page 1: Custom Engineering Cover Page with 4-logo header, KPI summary & Digital Signature Block
                run {
                    val coverPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
                    val cc = coverPage.canvas
                    drawThreeEntityTopHeader(cc, empLogoBmp, conLogoBmp, ctrLogoBmp, subLogoBmp)

                    val coverNavy = Paint().apply { color = Color.rgb(13, 37, 63); isAntiAlias = true }
                    val coverAccent = Paint().apply { color = Color.rgb(29, 95, 167); isAntiAlias = true }
                    val coverCardBg = Paint().apply { color = Color.rgb(245, 248, 252); isAntiAlias = true }
                    val coverTitle = Paint().apply { color = Color.WHITE; textSize = 18f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; isAntiAlias = true }
                    val coverSub = Paint().apply { color = Color.rgb(215, 228, 245); textSize = 10f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
                    val kpiLbl = Paint().apply { color = Color.rgb(82, 102, 122); textSize = 7.5f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; isAntiAlias = true }
                    val kpiVal = Paint().apply { color = Color.rgb(13, 37, 63); textSize = 16f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; isAntiAlias = true }
                    val infoLbl = Paint().apply { color = Color.rgb(82, 102, 122); textSize = 8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                    val infoVal = Paint().apply { color = Color.rgb(16, 42, 67); textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                    val sigLbl = Paint().apply { color = Color.rgb(13, 37, 63); textSize = 7.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                    val sigBody = Paint().apply { color = Color.rgb(60, 72, 90); textSize = 7.5f; isAntiAlias = true }

                    val bannerTop = logoBoxTop + logoBoxH + 18f
                    val bannerH = 66f
                    cc.drawRect(margin, bannerTop, pageW - margin, bannerTop + bannerH, coverNavy)
                    cc.drawRect(margin, bannerTop + bannerH - 4f, pageW - margin, bannerTop + bannerH, coverAccent)
                    cc.drawText("FIELD DENSITY TEST (FDT) — QA/QC SUBMISSION REPORT", pageW / 2f, bannerTop + 30f, coverTitle)
                    cc.drawText(
                        "${project.projectName.ifBlank { "Project Register" }}   •   Contract: ${project.contractNumber.ifBlank { "-" }}",
                        pageW / 2f,
                        bannerTop + 49f,
                        coverSub
                    )

                    // Project details card
                    val detailsTop = bannerTop + bannerH + 18f
                    val detailsH = 92f
                    cc.drawRect(margin, detailsTop, pageW - margin, detailsTop + detailsH, coverCardBg)
                    cc.drawRect(margin, detailsTop, pageW - margin, detailsTop + detailsH, blackStroke)
                    val halfW = contentW / 2f
                    val detailRows = listOf(
                        Triple("Client / Employer", project.employer ?: "-", "Consultant" to (project.consultant ?: "-")),
                        Triple("Main Contractor", project.contractor ?: "-", "Sub-Contractor" to (project.subContractor ?: "-")),
                        Triple("Site Location", project.location ?: "-", "Generated Date" to todayStr)
                    )
                    detailRows.forEachIndexed { idx, (l1, v1, rightPair) ->
                        val ry = detailsTop + 20f + idx * 24f
                        cc.drawText("$l1:", margin + 12f, ry, infoLbl)
                        cc.drawText(v1.take(40), margin + 106f, ry, infoVal)
                        cc.drawText("${rightPair.first}:", margin + halfW + 12f, ry, infoLbl)
                        cc.drawText(rightPair.second.take(36), margin + halfW + 106f, ry, infoVal)
                    }
                    if (consultantFormatNote.isNotBlank()) {
                        cc.drawText("Template Note: ${consultantFormatNote.take(125)}", margin + 12f, detailsTop + detailsH - 8f, sigBody)
                    }

                    // Executive KPI strip
                    val activeRecs = records.filter { !it.archived }
                    val passCnt = activeRecs.count { it.overallResult.equals("PASS", ignoreCase = true) }
                    val failCnt = activeRecs.count { it.overallResult.equals("FAIL", ignoreCase = true) }
                    val pendCnt = activeRecs.size - passCnt - failCnt
                    val passRateTxt = if (passCnt + failCnt > 0) String.format(Locale.US, "%.1f%%", passCnt * 100.0 / (passCnt + failCnt)) else "-"
                    val kpiTop = detailsTop + detailsH + 18f
                    val kpiH = 54f
                    val kpis = listOf(
                        "TOTAL FDT RECORDS" to activeRecs.size.toString(),
                        "PASS" to passCnt.toString(),
                        "FAIL" to failCnt.toString(),
                        "PENDING" to pendCnt.toString(),
                        "PASS RATE" to passRateTxt
                    )
                    val kpiW = contentW / kpis.size.toFloat()
                    kpis.forEachIndexed { idx, (lbl, v) ->
                        val kx = margin + idx * kpiW
                        cc.drawRect(kx, kpiTop, kx + kpiW, kpiTop + kpiH, coverCardBg)
                        cc.drawRect(kx, kpiTop, kx + kpiW, kpiTop + kpiH, blackStroke)
                        cc.drawText(lbl, kx + kpiW / 2f, kpiTop + 18f, kpiLbl)
                        val valPaint = Paint(kpiVal).apply {
                            color = when (lbl) {
                                "PASS" -> Color.rgb(20, 108, 67)
                                "FAIL" -> Color.rgb(180, 35, 24)
                                else -> Color.rgb(13, 37, 63)
                            }
                        }
                        cc.drawText(v, kx + kpiW / 2f, kpiTop + 42f, valPaint)
                    }

                    // Digital Signature & Approval Block on Cover Page
                    val sigTop = kpiTop + kpiH + 22f
                    val sigH = 98f
                    val sigColW = contentW / 3f
                    val signers = listOf(
                        Triple("PREPARED BY (QA/QC / LAB TECH)", project.preparedByName?.takeIf { it.isNotBlank() } ?: "__________________________", prepSignBmp),
                        Triple("CHECKED / WITNESSED BY (SITE ENG.)", project.checkedByName?.takeIf { it.isNotBlank() } ?: "__________________________", null),
                        Triple("APPROVED BY (CONSULTANT RE)", project.approvedByName?.takeIf { it.isNotBlank() } ?: "__________________________", null)
                    )
                    cc.drawRect(margin, sigTop, pageW - margin, sigTop + sigH, blackStroke)
                    signers.forEachIndexed { idx, (roleTitle, signerName, sigBmp) ->
                        val sx = margin + idx * sigColW
                        if (idx > 0) cc.drawLine(sx, sigTop, sx, sigTop + sigH, blackStroke)
                        cc.drawRect(sx, sigTop, sx + sigColW, sigTop + 20f, coverCardBg)
                        cc.drawLine(sx, sigTop + 20f, sx + sigColW, sigTop + 20f, blackStroke)
                        cc.drawText(roleTitle, sx + 8f, sigTop + 13f, sigLbl)
                        cc.drawText("Name: $signerName", sx + 8f, sigTop + 36f, sigBody)
                        if (sigBmp != null && sigBmp.width > 0 && sigBmp.height > 0) {
                            val maxW = sigColW - 24f
                            val maxH = 34f
                            val sc = minOf(maxW / sigBmp.width.toFloat(), maxH / sigBmp.height.toFloat())
                            val dw = sigBmp.width * sc
                            val dh = sigBmp.height * sc
                            cc.drawBitmap(
                                sigBmp,
                                Rect(0, 0, sigBmp.width, sigBmp.height),
                                RectF(sx + 12f, sigTop + 42f, sx + 12f + dw, sigTop + 42f + dh),
                                null
                            )
                        } else {
                            cc.drawText("Signature: _______________________", sx + 8f, sigTop + 64f, sigBody)
                        }
                        cc.drawText("Date: $todayStr", sx + 8f, sigTop + 88f, sigBody)
                    }

                    val estDocRowsPerPage = ((tableBottom - tableTop - totalHeaderH) / rowHeight).toInt().coerceAtLeast(1)
                    val estDocPages = records.count { !it.archived }.let { cnt -> if (cnt == 0) 1 else (cnt + estDocRowsPerPage - 1) / estDocRowsPerPage }
                    cc.drawText(
                        "FDT Pro QA/QC Documentation   •   Cover Page (1 of ${1 + chunks.size + estDocPages})",
                        pageW / 2f,
                        pageH - 16f,
                        footerCenterPaint
                    )
                    pdf.finishPage(coverPage)
                }
                prepSignBmp?.recycle()

                chunks.forEachIndexed { pageIdx, pageRows ->
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 2).create()
                    val page = pdf.startPage(pageInfo)
                    val canvas: Canvas = page.canvas

                    // 1. Top 4-logo dynamic project frame
                    drawThreeEntityTopHeader(canvas, empLogoBmp, conLogoBmp, ctrLogoBmp, subLogoBmp)

                    // 2. Centered, bold, underlined Project & Summary Titles
                    val contractMeta = listOfNotNull(
                        project.contractNumber.takeIf { it.isNotBlank() }?.let { "Contract: $it" },
                        project.location?.takeIf { it.isNotBlank() },
                        project.startDate?.takeIf { it.isNotBlank() }?.let { "Start: $it" },
                        project.completionDate?.takeIf { it.isNotBlank() }?.let { "End: $it" }
                    ).joinToString("  |  ")
                    canvas.drawText(
                        "Project: ${project.projectName}${if (contractMeta.isNotBlank()) "  ($contractMeta)" else ""}",
                        pageW / 2f,
                        title1Y,
                        bannerBoldPaint
                    )
                    val subtitle = when (reportType) {
                        ReportType.FAILED_TESTS -> "SUMMARY OF FAILED FDT RESULTS & CORRECTIVE ACTIONS"
                        ReportType.RETEST_REGISTER -> "SUMMARY OF FDT RETESTS & TRACEABILITY REGISTER"
                        ReportType.DEEP_TEST_REGISTER -> "SUMMARY OF DEEP EMBANKMENT FDT REGISTER"
                        ReportType.PACKAGE_WISE -> "SUMMARY OF FDT RESULTS – PACKAGE WISE REGISTER"
                        ReportType.LAYER_WISE -> "SUMMARY OF FDT RESULTS – LAYER WISE REGISTER"
                        ReportType.DAILY, ReportType.WEEKLY, ReportType.MONTHLY ->
                            "SUMMARY OF FDT RESULTS – ${reportType.title.uppercase(Locale.US)}"
                        ReportType.COMPLETE_REGISTER,
                        ReportType.PROJECT_WISE,
                        ReportType.ROAD_WISE,
                        ReportType.PASS_FAIL_SUMMARY ->
                            "SUMMARY OF FDT RESULTS – ${reportType.title.uppercase(Locale.US)}"
                    }
                    val subtitleBase = if (filterNote.isNotBlank()) "$subtitle  [$filterNote]" else subtitle
                    canvas.drawText(
                        if (consultantFormatNote.isNotBlank()) "$subtitleBase  |  $consultantFormatNote" else subtitleBase,
                        pageW / 2f,
                        title2Y,
                        bannerBoldPaint
                    )

                    // 3. 2-Row Merged Table Header
                    var curY = tableTop
                    canvas.drawRect(margin, curY, pageW - margin, curY + totalHeaderH, headerFill)

                    val singleHeaderLabels = mapOf(
                        0 to listOf("S. No."),
                        1 to listOf("Test", "No"),
                        2 to listOf("Testing Date"),
                        3 to listOf("ITR No:"),
                        4 to listOf("Request No:"),
                        5 to listOf("Location /Road No:"),
                        6 to listOf("Total", "Chainage/ Trial", "Trench No"),
                        7 to listOf("Zone"),
                        8 to listOf("Sheet No:"),
                        9 to listOf("Test spot", "Chainage"),
                        10 to listOf("Offset"),
                        11 to listOf("Layer"),
                        12 to listOf("MDD"),
                        13 to listOf("OMC"),
                        16 to listOf("SPEC.", "REQ."),
                        17 to listOf("PASSED /", "FAILED"),
                        18 to listOf("Remarks")
                    )

                    var hx = margin
                    for (colIdx in 0..18) {
                        val cw = colWidths[colIdx]
                        when (colIdx) {
                            14 -> {
                                // Super-header spanning cols 14 and 15
                                val spanW = cw + colWidths[15]
                                canvas.drawRect(hx, curY, hx + spanW, curY + superHeaderH, blackStroke)
                                drawWrappedCenteredText(canvas, listOf("Test Results"), hx + spanW / 2f, curY, superHeaderH, hdrTextPaint)
                                // Sub-header col 14
                                canvas.drawRect(hx, curY + superHeaderH, hx + cw, curY + totalHeaderH, blackStroke)
                                drawWrappedCenteredText(canvas, listOf("Dry", "Density"), hx + cw / 2f, curY + superHeaderH, subHeaderH, hdrTextPaint)
                            }
                            15 -> {
                                // Sub-header col 15
                                canvas.drawRect(hx, curY + superHeaderH, hx + cw, curY + totalHeaderH, blackStroke)
                                drawWrappedCenteredText(canvas, listOf("Compaction"), hx + cw / 2f, curY + superHeaderH, subHeaderH, hdrTextPaint)
                            }
                            else -> {
                                canvas.drawRect(hx, curY, hx + cw, curY + totalHeaderH, blackStroke)
                                val lines = singleHeaderLabels[colIdx] ?: listOf("")
                                drawWrappedCenteredText(canvas, lines, hx + cw / 2f, curY, totalHeaderH, hdrTextPaint)
                            }
                        }
                        hx += cw
                    }
                    curY += totalHeaderH

                    // 4. Data Rows (repeating ALL 19 columns on every spot row)
                    pageRows.forEach { sRow ->
                        val cells = sRow.toCellList()
                        var rx = margin
                        cells.forEachIndexed { colIdx, textVal ->
                            val cw = colWidths[colIdx]
                            if (colIdx == 15 && sRow.isCompactionRed) {
                                canvas.drawRect(rx, curY, rx + cw, curY + rowHeight, redFill)
                            }
                            canvas.drawRect(rx, curY, rx + cw, curY + rowHeight, blackStroke)

                            val pad = 2.5f
                            when (colIdx) {
                                5, 18 -> {
                                    val wrapped = wrapTextLines(textVal, cw - pad * 2f, cellLeftPaint, maxLines = 2)
                                    val lineH = cellLeftPaint.textSize + 1.5f
                                    var ty = curY + (rowHeight - wrapped.size * lineH) / 2f + cellLeftPaint.textSize - 1f
                                    wrapped.forEach { ln ->
                                        canvas.drawText(ln, rx + pad, ty, cellLeftPaint)
                                        ty += lineH
                                    }
                                }
                                4, 6, 7, 9 -> {
                                    val wrapped = wrapTextLines(textVal, cw - pad * 2f, cellCenterPaint, maxLines = 2)
                                    drawWrappedCenteredText(canvas, wrapped, rx + cw / 2f, curY, rowHeight, cellCenterPaint)
                                }
                                15, 17 -> {
                                    drawWrappedCenteredText(canvas, listOf(textVal), rx + cw / 2f, curY, rowHeight, cellBoldCenterPaint)
                                }
                                else -> {
                                    val singleLine = wrapTextLines(textVal, cw - pad * 2f, cellCenterPaint, maxLines = 1).firstOrNull().orEmpty()
                                    drawWrappedCenteredText(canvas, listOf(singleLine), rx + cw / 2f, curY, rowHeight, cellCenterPaint)
                                }
                            }
                            rx += cw
                        }
                        curY += rowHeight
                    }

                    // 5. Footer with contract & page info
                    val footerY = pageH - 12f
                    canvas.drawText(
                        "${project.contractNumber.ifBlank { "FDT-REG" }}  •  Page ${pageIdx + 2} of ${chunks.size + 1}",
                        pageW / 2f,
                        footerY,
                        footerCenterPaint
                    )
                    canvas.drawText(todayStr, pageW - margin, footerY, footerRightPaint)
                    pdf.finishPage(page)
                }

                // 6. Append Main Register Document Receiving Visibility Pages (Soft Copy & Original Hard Copy Status)
                val docCols = listOf(
                    "FDT Test No.", "Lab Report No.", "Laboratory Name", "Test Date", "Chainage",
                    "Layer", "Result", "Soft Copy", "Soft Date", "Original Status",
                    "Orig. Date", "Received By", "Doc Verif.", "Overall Doc", "Pending", "Remarks"
                )
                val docWeights = floatArrayOf(
                    0.072f, 0.068f, 0.072f, 0.052f, 0.078f,
                    0.062f, 0.044f, 0.052f, 0.052f, 0.088f,
                    0.052f, 0.066f, 0.064f, 0.066f, 0.036f, 0.076f
                )
                val docWidths = docWeights.map { it * contentW }
                val activeDocRecords = records.filter { !it.archived }
                val docRowsPerPage = ((tableBottom - tableTop - totalHeaderH) / rowHeight).toInt().coerceAtLeast(1)
                val docChunks = activeDocRecords.chunked(docRowsPerPage).ifEmpty { listOf(emptyList()) }
                val docHdrBg = Paint().apply { color = Color.rgb(15, 39, 71) }
                val docHdrTxt = Paint().apply { color = Color.WHITE; textSize = 5.5f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; isAntiAlias = true }
                val docPassBg = Paint().apply { color = Color.rgb(220, 252, 231) }
                val docFailBg = Paint().apply { color = Color.rgb(254, 226, 226) }
                val docWarnBg = Paint().apply { color = Color.rgb(254, 243, 199) }
                val docBlueBg = Paint().apply { color = Color.rgb(219, 234, 254) }

                docChunks.forEachIndexed { dIdx, dRows ->
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, chunks.size + dIdx + 2).create()
                    val page = pdf.startPage(pageInfo)
                    val canvas: Canvas = page.canvas
                    drawThreeEntityTopHeader(canvas, empLogoBmp, conLogoBmp, ctrLogoBmp, subLogoBmp)
                    canvas.drawText(
                        "Project: ${project.projectName} (${project.contractNumber}) — DOCUMENT RECEIVING STATUS REGISTER",
                        pageW / 2f,
                        title1Y,
                        bannerBoldPaint
                    )
                    canvas.drawText(
                        if (filterNote.isNotBlank()) "SOFT COPY & ORIGINAL PHYSICAL REPORT TRACKING [$filterNote]"
                        else "SOFT COPY & ORIGINAL PHYSICAL REPORT TRACKING",
                        pageW / 2f,
                        title2Y,
                        bannerBoldPaint
                    )

                    var cy = tableTop
                    canvas.drawRect(margin, cy, pageW - margin, cy + totalHeaderH, docHdrBg)
                    var dx = margin
                    docCols.forEachIndexed { cIdx, title ->
                        val cw = docWidths[cIdx]
                        canvas.drawRect(dx, cy, dx + cw, cy + totalHeaderH, blackStroke)
                        drawWrappedCenteredText(canvas, title.split(" "), dx + cw / 2f, cy, totalHeaderH, docHdrTxt)
                        dx += cw
                    }
                    cy += totalHeaderH

                    dRows.forEach { rec ->
                        val pendDays = FdtCalculations.computePendingDays(rec)
                        val chainageTxt = FdtCalculations.formatFullChainageOrTrench(
                            rec.chainageFrom,
                            rec.chainageTo,
                            rec.resolvedLocation(),
                            rec.spots.firstOrNull()?.trenchNo
                        )
                        val softLbl = rec.resolvedSoftCopyVisibility().label
                        val origLbl = rec.resolvedOriginalVisibility().label
                        val overallLbl = rec.resolvedOverallDocumentStatus().shortLabel
                        val vals = listOf(
                            rec.senderRefNumber.ifBlank { "-" },
                            rec.labReportNumber?.takeIf { it.isNotBlank() } ?: "-",
                            rec.laboratoryName?.takeIf { it.isNotBlank() } ?: "-",
                            FdtCalculations.formatRegisterDateDot(rec.testingDate),
                            chainageTxt,
                            rec.resolvedSoilType(),
                            rec.overallResultEnum.label,
                            softLbl,
                            rec.softCopyReceivedDate?.takeIf { it.isNotBlank() } ?: "-",
                            origLbl,
                            rec.originalReceivedDate?.takeIf { it.isNotBlank() } ?: "-",
                            rec.originalReceivedBy?.takeIf { it.isNotBlank() } ?: "-",
                            rec.originalVerificationStatusEnum.label,
                            overallLbl,
                            if (pendDays > 0) "${pendDays}d" else "0d",
                            rec.docControllerRemarks?.takeIf { it.isNotBlank() } ?: rec.remarks?.takeIf { it.isNotBlank() } ?: "-"
                        )
                        var rx = margin
                        vals.forEachIndexed { cIdx, textVal ->
                            val cw = docWidths[cIdx]
                            val bg = when (cIdx) {
                                7 -> if (softLbl == "Received") docPassBg else docFailBg
                                9 -> when (origLbl) {
                                    "Original Received" -> docPassBg
                                    "Original Pending" -> docWarnBg
                                    "Received – Verification Pending" -> docBlueBg
                                    else -> docFailBg
                                }
                                13 -> when (overallLbl) {
                                    "COMPLETE" -> docPassBg
                                    "VERIFICATION PENDING" -> docBlueBg
                                    else -> docFailBg
                                }
                                else -> null
                            }
                            if (bg != null) canvas.drawRect(rx, cy, rx + cw, cy + rowHeight, bg)
                            canvas.drawRect(rx, cy, rx + cw, cy + rowHeight, blackStroke)
                            val singleLine = wrapTextLines(textVal, cw - 4f, cellCenterPaint, maxLines = 1).firstOrNull().orEmpty()
                            drawWrappedCenteredText(canvas, listOf(singleLine), rx + cw / 2f, cy, rowHeight, cellCenterPaint)
                            rx += cw
                        }
                        cy += rowHeight
                    }

                    val footerY = pageH - 12f
                    canvas.drawText(
                        "${project.contractNumber.ifBlank { "FDT-REG" }}  •  Doc Control Page ${dIdx + 1} of ${docChunks.size}",
                        pageW / 2f,
                        footerY,
                        footerCenterPaint
                    )
                    canvas.drawText(todayStr, pageW - margin, footerY, footerRightPaint)
                    pdf.finishPage(page)
                }

                appendSitePhotoAppendixPages(
                    pdf = pdf,
                    project = project,
                    records = records,
                    pageW = pageW,
                    pageH = pageH,
                    margin = margin,
                    todayStr = todayStr
                )

                FileOutputStream(file).use { out -> pdf.writeTo(out) }
            } catch (e: IllegalStateException) {
                writeFallbackSummaryRegisterPdf(file, project, records, flatRows, reportType, filterNote)
            } catch (e: UnsatisfiedLinkError) {
                writeFallbackSummaryRegisterPdf(file, project, records, flatRows, reportType, filterNote)
            } finally {
                empLogoBmp?.recycle()
                conLogoBmp?.recycle()
                ctrLogoBmp?.recycle()
                subLogoBmp?.recycle()
                runCatching { pdf.close() }
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Appends captioned Site Photo Appendix pages (3x2 grid on landscape A4) to the end of
     * a PDF register report whenever any record contains non-PDF image attachments.
     */
    private fun appendSitePhotoAppendixPages(
        pdf: PdfDocument,
        project: FdtProject,
        records: List<FdtRecord>,
        pageW: Int,
        pageH: Int,
        margin: Float,
        todayStr: String
    ) {
        data class AppendixPhoto(val record: FdtRecord, val photo: com.example.model.SitePhotoAttachment)
        val photoItems = records.flatMap { rec ->
            rec.sitePhotos
                .filter { photo ->
                    val mime = photo.mimeType.lowercase(Locale.US)
                    photo.dataUri.isNotBlank() && !mime.contains("pdf") && !photo.dataUri.startsWith("data:application/pdf")
                }
                .map { photo -> AppendixPhoto(rec, photo) }
        }
        if (photoItems.isEmpty()) return

        val headerBg = Paint().apply { color = Color.parseColor("#0B2A5B"); style = Paint.Style.FILL }
        val cardBorder = Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val imgBg = Paint().apply { color = Color.parseColor("#F1F5F9"); style = Paint.Style.FILL }
        val titlePaint = Paint().apply { color = Color.WHITE; textSize = 12f; isFakeBoldText = true; isAntiAlias = true }
        val subPaint = Paint().apply { color = Color.parseColor("#E2E8F0"); textSize = 8f; isAntiAlias = true }
        val capBold = Paint().apply { color = Color.parseColor("#0F172A"); textSize = 7.5f; isFakeBoldText = true; isAntiAlias = true }
        val capMeta = Paint().apply { color = Color.parseColor("#475569"); textSize = 6.5f; isAntiAlias = true }
        val footerPaint = Paint().apply { color = Color.parseColor("#64748B"); textSize = 7f; isAntiAlias = true; textAlign = Paint.Align.CENTER }

        val cols = 3
        val rows = 2
        val perPage = cols * rows
        val chunks = photoItems.chunked(perPage)
        val contentW = pageW - margin * 2f
        val gap = 10f
        val cardW = (contentW - gap * (cols - 1)) / cols
        val topOffset = margin + 40f
        val availH = pageH - topOffset - margin - 20f
        val cardH = (availH - gap * (rows - 1)) / rows
        val captionH = 34f
        val imgH = (cardH - captionH).coerceAtLeast(60f)

        chunks.forEachIndexed { pageIdx, group ->
            val info = PdfDocument.PageInfo.Builder(pageW, pageH, 900 + pageIdx).create()
            val page = pdf.startPage(info)
            val canvas = page.canvas

            canvas.drawRect(margin, margin, pageW - margin, margin + 32f, headerBg)
            canvas.drawText(
                "APPENDIX — SITE PHOTO LOG (${photoItems.size} photo${if (photoItems.size == 1) "" else "s"})",
                margin + 10f,
                margin + 14f,
                titlePaint
            )
            canvas.drawText(
                "${project.projectName}  •  Contract: ${project.contractNumber}",
                margin + 10f,
                margin + 26f,
                subPaint
            )

            group.forEachIndexed { idx, item ->
                val c = idx % cols
                val r = idx / cols
                val bx = margin + c * (cardW + gap)
                val by = topOffset + r * (cardH + gap)

                canvas.drawRect(bx, by, bx + cardW, by + cardH, cardBorder)
                val imgRect = RectF(bx + 3f, by + 3f, bx + cardW - 3f, by + imgH - 3f)
                canvas.drawRect(imgRect, imgBg)

                val bmp = decodeDataUriBitmap(item.photo.dataUri)
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    val scale = minOf(imgRect.width() / bmp.width.toFloat(), imgRect.height() / bmp.height.toFloat())
                    val dw = bmp.width * scale
                    val dh = bmp.height * scale
                    val left = imgRect.centerX() - dw / 2f
                    val top = imgRect.centerY() - dh / 2f
                    canvas.drawBitmap(
                        bmp,
                        Rect(0, 0, bmp.width, bmp.height),
                        RectF(left, top, left + dw, top + dh),
                        null
                    )
                    bmp.recycle()
                } else {
                    canvas.drawText("Image unavailable", imgRect.left + 8f, imgRect.centerY(), capMeta)
                }

                val line1 = "${item.record.senderRefNumber}  •  ${item.record.testingDate}"
                val rawCap = item.photo.caption.ifBlank { item.photo.attachmentKindEnum.label }
                val line2 = if (rawCap.length > 42) rawCap.take(41) + "…" else rawCap
                val tester = item.record.createdByName?.takeIf { it.isNotBlank() } ?: item.photo.capturedByName
                val line3 = listOfNotNull(
                    item.record.resolvedLocation().takeIf { it.isNotBlank() },
                    tester.takeIf { it.isNotBlank() }?.let { "By: $it" }
                ).joinToString(" • ").take(48)

                canvas.drawText(line1.take(44), bx + 5f, by + imgH + 10f, capBold)
                canvas.drawText(line2, bx + 5f, by + imgH + 20f, capMeta)
                canvas.drawText(line3, bx + 5f, by + imgH + 29f, capMeta)
            }

            canvas.drawText(
                "${project.contractNumber.ifBlank { "FDT-REG" }}  •  Site Photo Appendix ${pageIdx + 1} of ${chunks.size}  •  $todayStr",
                pageW / 2f,
                pageH - 12f,
                footerPaint
            )
            pdf.finishPage(page)
        }
    }

    private fun writeFallbackSummaryRegisterPdf(
        file: File,
        project: FdtProject,
        records: List<FdtRecord>,
        flatRows: List<SummaryRegisterRow>,
        reportType: ReportType,
        filterNote: String
    ) {
        fun pdfEsc(s: String): String = s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        val lines = buildList {
            add("FDT SUMMARY REGISTER & DOCUMENT RECEIVING STATUS — ${project.projectName}")
            add("Report: ${reportType.title} | Contract: ${project.contractNumber} | Scope: ${filterNote.ifBlank { "All" }}")
            add("Summary Spot Rows: ${flatRows.size} | Active FDT Records: ${records.count { !it.archived }}")
            records.filter { !it.archived }.take(38).forEach { rec ->
                add("${rec.senderRefNumber} | Lab:${rec.labReportNumber ?: "-"} | Soft:${rec.resolvedSoftCopyVisibility().label} (${rec.softCopyReceivedDate ?: "-"}) | Orig:${rec.resolvedOriginalVisibility().label} (${rec.originalReceivedDate ?: "-"}) | By:${rec.originalReceivedBy ?: "-"} | ${rec.resolvedOverallDocumentStatus().shortLabel}")
            }
        }
        val streamBody = buildString {
            append("BT\n/F1 9 Tf\n")
            var y = 800
            lines.forEach { ln ->
                append("1 0 0 1 28 $y Tm (${pdfEsc(ln)}) Tj\n")
                y -= 15
            }
            append("ET\n")
        }
        val streamBytes = streamBody.toByteArray(Charsets.US_ASCII)
        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamBody\nendstream\nendobj\n"
        )
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEach { obj ->
            offsets.add(out.toString().toByteArray(Charsets.US_ASCII).size)
            out.append(obj)
        }
        val xrefStart = out.toString().toByteArray(Charsets.US_ASCII).size
        out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off -> out.append(String.format(Locale.US, "%010d 00000 n \n", off)) }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        file.writeBytes(out.toString().toByteArray(Charsets.US_ASCII))
    }

    /**
     * Generates a formatted A4 Portrait civil engineering Field Density Test report PDF for a single
     * FDT record, including contract metadata, lab MDD/OMC, spot density/moisture table, embedded
     * site QA/QC photos, remarks/corrective action, and multi-party engineering sign-off blocks.
     */
    suspend fun exportSingleFdtReportToPdf(
        context: Context,
        project: FdtProject,
        record: FdtRecord
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeRef = record.senderRefNumber.replace("[^A-Za-z0-9_-]".toRegex(), "_")
            val file = File(exportDir, "FDT_Report_${safeRef}_$timestamp.pdf")

            val pdf = try {
                PdfDocument()
            } catch (t: Throwable) {
                if (t is IllegalStateException || t is UnsatisfiedLinkError) {
                    writeFallbackSingleFdtPdf(file, project, record)
                    return@withContext Result.success(file)
                }
                throw t
            }
            try {
                val pageW = 595
                val pageH = 842
                val margin = 28f
                val contentW = pageW - margin * 2f

                val navyPaint = Paint().apply { color = Color.rgb(15, 39, 71); isAntiAlias = true }
                val subHeaderBg = Paint().apply { color = Color.rgb(236, 242, 250) }
                val tableHeaderBg = Paint().apply { color = Color.rgb(22, 58, 108) }
                val altRowBg = Paint().apply { color = Color.rgb(246, 249, 253) }
                val borderPaint = Paint().apply { color = Color.rgb(175, 188, 206); style = Paint.Style.STROKE; strokeWidth = 0.7f }

                val bannerTitlePaint = Paint().apply { color = Color.WHITE; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val bannerSubPaint = Paint().apply { color = Color.rgb(215, 228, 245); textSize = 8.5f; isAntiAlias = true }
                val sectionTitlePaint = Paint().apply { color = Color.rgb(15, 39, 71); textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val labelPaint = Paint().apply { color = Color.rgb(75, 90, 110); textSize = 7.8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val valuePaint = Paint().apply { color = Color.rgb(20, 30, 45); textSize = 8.2f; isAntiAlias = true }
                val tableHeaderText = Paint().apply { color = Color.WHITE; textSize = 7.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val cellPaint = Paint().apply { color = Color.rgb(25, 35, 50); textSize = 7.0f; isAntiAlias = true }
                val cellBoldPaint = Paint().apply { color = Color.rgb(15, 39, 71); textSize = 7.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val passPaint = Paint().apply { color = Color.rgb(21, 128, 61); textSize = 7.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val failPaint = Paint().apply { color = Color.rgb(220, 38, 38); textSize = 7.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val pendingPaint = Paint().apply { color = Color.rgb(234, 88, 12); textSize = 7.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val captionPaint = Paint().apply { color = Color.rgb(60, 72, 90); textSize = 7.0f; isAntiAlias = true }

                var pageNumber = 1
                var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
                var canvas = currentPage.canvas
                var curY = margin

                fun drawPageFooter(targetCanvas: Canvas, pNum: Int) {
                    targetCanvas.drawLine(margin, pageH - 28f, pageW - margin, pageH - 28f, borderPaint)
                    targetCanvas.drawText(
                        "FDT Pro QA/QC Documentation  •  Contract: ${project.contractNumber}  •  Ref: ${record.senderRefNumber}",
                        margin,
                        pageH - 16f,
                        captionPaint
                    )
                    targetCanvas.drawText("Page $pNum", pageW - margin - 34f, pageH - 16f, captionPaint)
                }

                fun startNewPage() {
                    drawPageFooter(canvas, pageNumber)
                    pdf.finishPage(currentPage)
                    pageNumber++
                    currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
                    canvas = currentPage.canvas
                    curY = margin
                    canvas.drawRect(margin, curY, pageW - margin, curY + 22f, navyPaint)
                    canvas.drawText(
                        "FIELD DENSITY TEST REPORT (CONT.) — ${record.senderRefNumber}",
                        margin + 8f,
                        curY + 14.5f,
                        bannerTitlePaint.apply { textSize = 9.5f }
                    )
                    bannerTitlePaint.textSize = 11.5f
                    curY += 32f
                }

                fun ensureSpace(neededHeight: Float) {
                    if (curY + neededHeight > pageH - 42f) {
                        startNewPage()
                    }
                }

                // 4-Logo Project Parties Header Strip (above title banner)
                val empLogo = decodeDataUriBitmap(project.resolvedEmployerLogo())
                val conLogo = decodeDataUriBitmap(project.resolvedConsultantLogo())
                val ctrLogo = decodeDataUriBitmap(project.resolvedContractorLogo())
                val subLogo = decodeDataUriBitmap(project.resolvedSubContractorLogo())
                val showSubParty = !project.subContractor.isNullOrBlank() || subLogo != null
                if (empLogo != null || conLogo != null || ctrLogo != null || subLogo != null) {
                    val logoStripH = 40f
                    val slotCount = if (showSubParty) 4 else 3
                    canvas.drawRect(margin, curY, pageW - margin, curY + logoStripH, borderPaint)
                    val partyW = contentW / slotCount.toFloat()
                    for (i in 1 until slotCount) {
                        canvas.drawLine(margin + partyW * i, curY, margin + partyW * i, curY + logoStripH, borderPaint)
                    }
                    fun drawSingleLogoSlot(idx: Int, role: String, org: String?, bmp: Bitmap?) {
                        val sx = margin + idx * partyW
                        var tx = sx + 5f
                        if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                            val maxLw = if (showSubParty) 34f else 44f
                            val sc = minOf(maxLw / bmp.width.toFloat(), 32f / bmp.height.toFloat())
                            val dw = bmp.width * sc
                            val dh = bmp.height * sc
                            val ly = curY + (logoStripH - dh) / 2f
                            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(sx + 4f, ly, sx + 4f + dw, ly + dh), null)
                            tx = sx + 8f + dw
                            bmp.recycle()
                        }
                        canvas.drawText(role, tx, curY + 14f, captionPaint)
                        canvas.drawText((org ?: "-").take(if (showSubParty) 15 else 22), tx, curY + 27f, cellBoldPaint)
                    }
                    drawSingleLogoSlot(0, "CLIENT / EMPLOYER", project.employer, empLogo)
                    drawSingleLogoSlot(1, "CONSULTANT", project.consultant, conLogo)
                    drawSingleLogoSlot(2, "MAIN CONTRACTOR", project.contractor, ctrLogo)
                    if (showSubParty) {
                        drawSingleLogoSlot(3, "SUB-CONTRACTOR", project.subContractor, subLogo)
                    }
                    curY += logoStripH + 4f
                }

                // Main Report Header Banner
                canvas.drawRect(margin, curY, pageW - margin, curY + 46f, navyPaint)
                canvas.drawText("FIELD DENSITY TEST (FDT) ENGINEERING REPORT", margin + 10f, curY + 18f, bannerTitlePaint)
                canvas.drawText(
                    "Ref: ${record.senderRefNumber}   |   Sl. No: #${record.serialNumber}",
                    pageW - margin - 175f,
                    curY + 18f,
                    bannerTitlePaint
                )
                canvas.drawText(
                    "Project: ${project.projectName}   |   Contract: ${project.contractNumber}",
                    margin + 10f,
                    curY + 34f,
                    bannerSubPaint
                )
                curY += 46f

                // Parties & Dates Strip
                canvas.drawRect(margin, curY, pageW - margin, curY + 20f, subHeaderBg)
                canvas.drawRect(margin, curY, pageW - margin, curY + 20f, borderPaint)
                canvas.drawText(
                    "Location: ${project.location ?: "-"}   |   Start: ${project.startDate ?: "-"}   |   Completion: ${project.completionDate ?: "-"}   |   Lab Report: ${record.labReportNumber ?: record.labReportStatusEnum.label}",
                    margin + 8f,
                    curY + 13f,
                    valuePaint
                )
                curY += 20f

                val singleTemplateNote = listOfNotNull(
                    project.consultantRequestTemplateFileName?.takeIf { it.isNotBlank() }?.let { "Sample: $it" },
                    project.consultantRequestTemplateNotes?.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (singleTemplateNote.isNotBlank()) {
                    canvas.drawRect(margin, curY, pageW - margin, curY + 15f, altRowBg)
                    canvas.drawRect(margin, curY, pageW - margin, curY + 15f, borderPaint)
                    canvas.drawText(
                        "Consultant Format: ${singleTemplateNote.take(102)}",
                        margin + 8f,
                        curY + 10.5f,
                        captionPaint
                    )
                    curY += 19f
                } else {
                    curY += 8f
                }

                // Section 1: Test & Layer Details Grid
                canvas.drawText("1. GENERAL & LAYER PARAMETERS", margin, curY, sectionTitlePaint)
                curY += 6f

                val updatedDisplay = record.updatedAt?.toDate()?.let {
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(it)
                } ?: "Local / Pending Sync"
                val generatedDisplay = SimpleDateFormat("dd-MMM-yyyy HH:mm", Locale.US).format(Date())

                val groupLabel = when {
                    record.spots.any { !it.sheetNo.isNullOrBlank() } -> "Sheet"
                    record.spots.any { !it.zone.isNullOrBlank() } -> "Zone"
                    else -> "Package / Zone / Sheet"
                }
                val labDensitySummary = buildList {
                    record.labFieldDensity?.let { add("Dry ${FdtCalculations.formatNumber(it, 3)} g/cc") }
                    record.labCompactionPct?.let { add("Comp ${FdtCalculations.formatPercent(it)}") }
                }.joinToString(" • ").ifBlank { record.labReportStatusEnum.label }

                val metadataPairs: List<Pair<Pair<String, String>, Pair<String, String>>> = listOf(
                    ("Testing Date" to record.testingDate) to ("WIR Number" to (record.wirNumber ?: "-")),
                    (groupLabel to (record.packageName ?: "-")) to ("Road / Structure" to (record.roadStructure ?: "-")),
                    ("Location / Chainage" to record.resolvedLocation()) to ("Side" to (record.side ?: "-")),
                    ("Soil Type" to record.resolvedSoilType().ifBlank { "-" }) to ("Layer Reference" to "${record.layerReference ?: "-"} (${record.layerRefNo ?: "-"})"),
                    ("Layer Thickness" to (record.layerThicknessMm?.toInt()?.let { "$it mm" } ?: "-")) to ("Tests (Done / Req)" to "${record.spots.size} / ${record.requiredTests}"),
                    ("Lab MDD" to "${FdtCalculations.formatNumber(record.mdd, 3)} g/cc") to ("Lab OMC" to "${FdtCalculations.formatNumber(record.omc, 1)} %"),
                    ("Lab Report / Result" to "${record.labReportNumber ?: "-"} ($labDensitySummary)") to ("Compaction Criteria" to (record.acceptanceThreshold?.let { ">= $it %" } ?: "Manual")),
                    ("Category / Status" to "${record.testCategoryEnum.label} • ${record.statusEnum.label}") to ("Overall Outcome" to record.overallResult)
                )

                val halfW = contentW / 2f
                val infoRowH = 19f
                metadataPairs.forEachIndexed { idx, (left, right) ->
                    if (idx % 2 == 1) {
                        canvas.drawRect(margin, curY, pageW - margin, curY + infoRowH, altRowBg)
                    }
                    canvas.drawRect(margin, curY, pageW - margin, curY + infoRowH, borderPaint)
                    canvas.drawLine(margin + halfW, curY, margin + halfW, curY + infoRowH, borderPaint)

                    canvas.drawText("${left.first}:", margin + 6f, curY + 12.5f, labelPaint)
                    canvas.drawText(left.second.take(34), margin + 96f, curY + 12.5f, valuePaint)

                    canvas.drawText("${right.first}:", margin + halfW + 6f, curY + 12.5f, labelPaint)
                    val rightPaint = if (right.first == "Overall Outcome") {
                        when (record.overallResultEnum) {
                            FdtResult.PASS -> passPaint
                            FdtResult.FAIL -> failPaint
                            else -> pendingPaint
                        }
                    } else valuePaint
                    canvas.drawText(right.second.take(34), margin + halfW + 96f, curY + 12.5f, rightPaint)
                    curY += infoRowH
                }
                curY += 12f
                canvas.drawText(
                    "Logged By: ${record.createdByName ?: record.createdBy.ifBlank { "-" }}   |   Last Updated: $updatedDisplay   |   Generated: $generatedDisplay",
                    margin,
                    curY,
                    captionPaint
                )
                curY += 16f

                // Section 2: Spot Test Results & Density/Moisture Measurements
                ensureSpace(70f)
                canvas.drawText("2. FIELD DENSITY & MOISTURE TEST SPOTS", margin, curY, sectionTitlePaint)
                curY += 6f

                val spotRatios = floatArrayOf(0.05f, 0.12f, 0.06f, 0.09f, 0.09f, 0.08f, 0.09f, 0.08f, 0.09f, 0.09f, 0.16f)
                val spotWidths = spotRatios.map { it * contentW }
                val spotHeaders = listOf("Spot", "Chainage", "Pos", "Wet (g/cc)", "Sand (g)", "Moist (%)", "Dry (g/cc)", "MDD", "Comp (%)", "Result", "Remarks")

                fun drawSpotTableHeader() {
                    canvas.drawRect(margin, curY, pageW - margin, curY + 20f, tableHeaderBg)
                    var sx = margin
                    spotHeaders.forEachIndexed { idx, h ->
                        canvas.drawText(h, sx + 3f, curY + 13f, tableHeaderText)
                        sx += spotWidths[idx]
                    }
                    curY += 20f
                }

                drawSpotTableHeader()

                val spots = record.spots.ifEmpty { listOf(FdtTestSpot(spotChainage = "-", result = record.overallResult)) }
                val spotRowH = 18f
                spots.forEachIndexed { idx, spot ->
                    if (curY + spotRowH > pageH - 42f) {
                        startNewPage()
                        drawSpotTableHeader()
                    }
                    if (idx % 2 == 1) {
                        canvas.drawRect(margin, curY, pageW - margin, curY + spotRowH, altRowBg)
                    }
                    canvas.drawRect(margin, curY, pageW - margin, curY + spotRowH, borderPaint)

                    val effDry = spot.fieldDryDensity ?: FdtCalculations.calculateDryDensity(spot.wetDensity, spot.moistureContentPct)
                    val effMdd = spot.mddOverride ?: record.mdd
                    val cells = listOf(
                        "${idx + 1}",
                        spot.spotChainage.ifBlank { "-" },
                        spot.spotPosition.ifBlank { "-" },
                        FdtCalculations.formatNumber(spot.wetDensity, 3),
                        spot.sandWeightGrams?.let { String.format(Locale.US, "%.0f", it) } ?: "-",
                        FdtCalculations.formatNumber(spot.moistureContentPct, 1),
                        FdtCalculations.formatNumber(effDry, 3),
                        FdtCalculations.formatNumber(effMdd, 3),
                        FdtCalculations.formatPercent(spot.compactionPct),
                        spot.result,
                        spot.remarks.ifBlank { "-" }
                    )

                    var cx = margin
                    cells.forEachIndexed { cIdx, txt ->
                        val maxChars = (spotWidths[cIdx] / 4.0f).toInt().coerceAtLeast(3)
                        val clipped = if (txt.length > maxChars) txt.take(maxChars - 1) + "…" else txt
                        val p = if (cIdx == 9) {
                            when (spot.resultEnum) {
                                FdtResult.PASS -> passPaint
                                FdtResult.FAIL -> failPaint
                                else -> pendingPaint
                            }
                        } else cellPaint
                        canvas.drawText(clipped, cx + 3f, curY + 12f, p)
                        canvas.drawLine(cx, curY, cx, curY + spotRowH, borderPaint)
                        cx += spotWidths[cIdx]
                    }
                    curY += spotRowH
                }

                // Statistical Averages Strip
                val wetVals = spots.mapNotNull { it.wetDensity }
                val moistVals = spots.mapNotNull { it.moistureContentPct }
                val dryVals = spots.mapNotNull { it.fieldDryDensity ?: FdtCalculations.calculateDryDensity(it.wetDensity, it.moistureContentPct) }
                val compVals = spots.mapNotNull { it.compactionPct }

                ensureSpace(24f)
                canvas.drawRect(margin, curY, pageW - margin, curY + 19f, subHeaderBg)
                canvas.drawRect(margin, curY, pageW - margin, curY + 19f, borderPaint)
                val avgWet = if (wetVals.isNotEmpty()) String.format(Locale.US, "%.3f", wetVals.average()) else "-"
                val avgMoist = if (moistVals.isNotEmpty()) String.format(Locale.US, "%.1f%%", moistVals.average()) else "-"
                val avgDry = if (dryVals.isNotEmpty()) String.format(Locale.US, "%.3f", dryVals.average()) else "-"
                val avgComp = if (compVals.isNotEmpty()) String.format(Locale.US, "%.1f%%", compVals.average()) else "-"
                canvas.drawText(
                    "Averages — Wet Density: $avgWet g/cc   |   Moisture: $avgMoist   |   Field Dry Density: $avgDry g/cc   |   Compaction: $avgComp",
                    margin + 6f,
                    curY + 12.5f,
                    cellBoldPaint
                )
                curY += 28f

                // Section 3: Remarks & Corrective Action
                if (!record.remarks.isNullOrBlank() || !record.correctiveAction.isNullOrBlank() || !record.parentFdtRef.isNullOrBlank()) {
                    ensureSpace(64f)
                    canvas.drawText("3. QA/QC REMARKS & CORRECTIVE ACTION", margin, curY, sectionTitlePaint)
                    curY += 6f
                    val notes = buildList {
                        if (!record.parentFdtRef.isNullOrBlank()) add("Linked Parent Failed FDT: ${record.parentFdtRef}")
                        if (!record.remarks.isNullOrBlank()) add("Remarks: ${record.remarks}")
                        if (!record.correctiveAction.isNullOrBlank()) add("Corrective Action: ${record.correctiveAction}")
                    }
                    val boxH = (notes.size * 14f + 10f).coerceAtLeast(28f)
                    canvas.drawRect(margin, curY, pageW - margin, curY + boxH, altRowBg)
                    canvas.drawRect(margin, curY, pageW - margin, curY + boxH, borderPaint)
                    notes.forEachIndexed { idx, line ->
                        val maxLen = 110
                        val clipped = if (line.length > maxLen) line.take(maxLen - 1) + "…" else line
                        canvas.drawText(clipped, margin + 6f, curY + 14f + idx * 14f, valuePaint)
                    }
                    curY += boxH + 14f
                }

                // Section 4: Embedded Site QA/QC Photos, Field Notes & Technical Sketches
                if (record.sitePhotos.isNotEmpty()) {
                    ensureSpace(40f)
                    canvas.drawText("4. SITE PHOTOS, FIELD NOTES & TECHNICAL SKETCHES (${record.sitePhotos.size})", margin, curY, sectionTitlePaint)
                    curY += 8f

                    val gap = 12f
                    val photoBoxW = (contentW - gap) / 2f
                    val photoImgH = 132f
                    val photoCardH = photoImgH + 28f

                    record.sitePhotos.chunked(2).forEach { pair ->
                        ensureSpace(photoCardH + 10f)
                        pair.forEachIndexed { colIdx, photo ->
                            val bx = margin + colIdx * (photoBoxW + gap)
                            canvas.drawRect(bx, curY, bx + photoBoxW, curY + photoCardH, borderPaint)

                            val decodedBitmap = runCatching {
                                val b64 = photo.dataUri.substringAfter("base64,", photo.dataUri)
                                val bytes = Base64.decode(b64, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }.getOrNull()

                            val imgPad = 4f
                            val destRect = RectF(
                                bx + imgPad,
                                curY + imgPad,
                                bx + photoBoxW - imgPad,
                                curY + photoImgH - imgPad
                            )
                            if (decodedBitmap != null) {
                                val srcW = decodedBitmap.width.toFloat().coerceAtLeast(1f)
                                val srcH = decodedBitmap.height.toFloat().coerceAtLeast(1f)
                                val scale = minOf(destRect.width() / srcW, destRect.height() / srcH)
                                val drawW = srcW * scale
                                val drawH = srcH * scale
                                val left = destRect.centerX() - drawW / 2f
                                val top = destRect.centerY() - drawH / 2f
                                canvas.drawBitmap(
                                    decodedBitmap,
                                    Rect(0, 0, decodedBitmap.width, decodedBitmap.height),
                                    RectF(left, top, left + drawW, top + drawH),
                                    null
                                )
                                decodedBitmap.recycle()
                            } else {
                                canvas.drawRect(destRect, subHeaderBg)
                                canvas.drawText("Photo attached", destRect.left + 12f, destRect.centerY(), captionPaint)
                            }

                            val rawCap = photo.caption.ifBlank { photo.attachmentKindEnum.label }
                            val cap = if (photo.attachmentKindEnum != AttachmentKind.SITE_PHOTO) {
                                "[${photo.attachmentKindEnum.badgeLabel}] $rawCap"
                            } else {
                                rawCap
                            }
                            val clippedCap = if (cap.length > 42) cap.take(41) + "…" else cap
                            canvas.drawText(clippedCap, bx + 6f, curY + photoImgH + 10f, cellBoldPaint)
                            val metaStr = listOf(photo.capturedByName, photo.capturedAtDisplay)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            canvas.drawText(metaStr.take(48), bx + 6f, curY + photoImgH + 21f, captionPaint)
                        }
                        curY += photoCardH + 10f
                    }
                }

                // Section 5: Engineering Digital Sign-Off Block
                val signBoxH = 82f
                if (curY + signBoxH + 20f > pageH - 34f) {
                    startNewPage()
                }
                val signTop = maxOf(curY + 8f, pageH - 124f)
                val colW = contentW / 3f
                val singlePrepSig = decodeDataUriBitmap(project.preparedBySignatureDataUri)
                val signEntries = listOf(
                    Triple("Prepared By (Contractor QA/QC)", project.preparedByName?.takeIf { it.isNotBlank() } ?: "_______________________", singlePrepSig),
                    Triple("Witnessed By (Site Engineer)", project.checkedByName?.takeIf { it.isNotBlank() } ?: "_______________________", null),
                    Triple("Approved By (Consultant RE)", project.approvedByName?.takeIf { it.isNotBlank() } ?: "_______________________", null)
                )
                val signDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                canvas.drawRect(margin, signTop, pageW - margin, signTop + signBoxH, borderPaint)
                signEntries.forEachIndexed { idx, (title, nameVal, sigBmp) ->
                    val sx = margin + idx * colW
                    if (idx > 0) {
                        canvas.drawLine(sx, signTop, sx, signTop + signBoxH, borderPaint)
                    }
                    canvas.drawRect(sx, signTop, sx + colW, signTop + 18f, subHeaderBg)
                    canvas.drawLine(sx, signTop + 18f, sx + colW, signTop + 18f, borderPaint)
                    canvas.drawText(title, sx + 6f, signTop + 12f, labelPaint)
                    canvas.drawText("Name: ${nameVal.take(26)}", sx + 6f, signTop + 32f, captionPaint)
                    if (sigBmp != null && sigBmp.width > 0 && sigBmp.height > 0) {
                        val maxW = colW - 18f
                        val maxH = 26f
                        val sc = minOf(maxW / sigBmp.width.toFloat(), maxH / sigBmp.height.toFloat())
                        val dw = sigBmp.width * sc
                        val dh = sigBmp.height * sc
                        canvas.drawBitmap(
                            sigBmp,
                            Rect(0, 0, sigBmp.width, sigBmp.height),
                            RectF(sx + 8f, signTop + 37f, sx + 8f + dw, signTop + 37f + dh),
                            null
                        )
                    } else {
                        canvas.drawText("Sign:  _______________________", sx + 6f, signTop + 56f, captionPaint)
                    }
                    canvas.drawText("Date:  $signDateStr", sx + 6f, signTop + 74f, captionPaint)
                }
                singlePrepSig?.recycle()

                drawPageFooter(canvas, pageNumber)
                pdf.finishPage(currentPage)

                FileOutputStream(file).use { out -> pdf.writeTo(out) }
            } catch (e: IllegalStateException) {
                writeFallbackSingleFdtPdf(file, project, record)
            } catch (e: UnsatisfiedLinkError) {
                writeFallbackSingleFdtPdf(file, project, record)
            } finally {
                runCatching { pdf.close() }
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeFallbackSingleFdtPdf(
        file: File,
        project: FdtProject,
        record: FdtRecord
    ) {
        fun pdfEsc(s: String): String =
            s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")

        val lines = buildList {
            add("FIELD DENSITY TEST (FDT) ENGINEERING REPORT")
            add("Project: ${project.projectName.ifBlank { "Active Project" }} | Contract: ${project.contractNumber.ifBlank { "N/A" }}")
            add("Ref: ${record.senderRefNumber} | WIR: ${record.wirNumber ?: "-"} | Date: ${record.testingDate}")
            add("Location: ${record.resolvedLocation()} | Side: ${record.side ?: "-"} | Road: ${record.roadStructure ?: "-"}")
            add("Soil Type: ${record.resolvedSoilType().ifBlank { "-" }} | Layer: ${record.layerReference ?: "-"} (${record.layerRefNo ?: "-"})")
            add("MDD: ${FdtCalculations.formatNumber(record.mdd, 3)} g/cc | OMC: ${FdtCalculations.formatNumber(record.omc, 1)} % | Overall: ${record.overallResult}")
            add("Lab Report: ${record.labReportNumber ?: record.labReportStatusEnum.label} | Lab Dry: ${FdtCalculations.formatNumber(record.labFieldDensity, 3)} | Comp: ${FdtCalculations.formatPercent(record.labCompactionPct)}")
            add("Site Photos / Attachments: ${record.sitePhotos.size}")
            add("----------------------------------------------------------------------")
            record.spots.forEachIndexed { idx, s ->
                val dry = s.fieldDryDensity ?: FdtCalculations.calculateDryDensity(s.wetDensity, s.moistureContentPct)
                add(
                    "Spot ${idx + 1}: ${s.spotChainage.ifBlank { "-" }} (${s.spotPosition}) | Wet=${FdtCalculations.formatNumber(s.wetDensity, 3)} | Moist=${FdtCalculations.formatNumber(s.moistureContentPct, 1)}% | Dry=${FdtCalculations.formatNumber(dry, 3)} | Comp=${FdtCalculations.formatPercent(s.compactionPct)} | ${s.result}"
                )
            }
        }

        val streamBody = buildString {
            append("BT\n/F1 10 Tf\n")
            var y = 800
            lines.take(45).forEach { ln ->
                append("1 0 0 1 36 $y Tm (${pdfEsc(ln)}) Tj\n")
                y -= 15
            }
            append("ET\n")
        }
        val streamBytes = streamBody.toByteArray(Charsets.US_ASCII)

        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamBody\nendstream\nendobj\n"
        )

        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEach { obj ->
            offsets.add(out.toString().toByteArray(Charsets.US_ASCII).size)
            out.append(obj)
        }
        val xrefStart = out.toString().toByteArray(Charsets.US_ASCII).size
        out.append("xref\n0 ${objects.size + 1}\n")
        out.append("0000000000 65535 f \n")
        offsets.forEach { off ->
            out.append(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        file.writeBytes(out.toString().toByteArray(Charsets.US_ASCII))
    }

    /**
     * Generates a formatted single-record FDT QA/QC PDF report and saves a persistent copy
     * to device Downloads/FDT_Pro (Android 10+) or Documents/FDT_Pro (API < 29) without requiring
     * broad storage permissions.
     */
    suspend fun generateFormattedTestReportPdf(
        context: Context,
        project: FdtProject,
        record: FdtRecord,
        saveToDeviceDownloads: Boolean = true
    ): Result<SavedPdfResult> = withContext(Dispatchers.IO) {
        val pdfRes = exportSingleFdtReportToPdf(context, project, record)
        val cacheFile = pdfRes.getOrElse { return@withContext Result.failure(it) }
        if (!saveToDeviceDownloads) {
            return@withContext Result.success(
                SavedPdfResult(
                    cacheFile = cacheFile,
                    savedPathLabel = "App Cache (${cacheFile.name})",
                    savedUri = null
                )
            )
        }

        val savedInfo = savePdfCopyToDevice(context, cacheFile)
        Result.success(
            SavedPdfResult(
                cacheFile = cacheFile,
                savedPathLabel = savedInfo.first,
                savedUri = savedInfo.second
            )
        )
    }

    /**
     * Generates a formatted A4 Portrait PDF report summarizing Recent Field Density Test (FDT)
     * results including total test count, overall compliance percentage, and per-test measurements
     * (Project Reference, Location, Soil/Layer, Wet Density, Moisture %, Dry Density, Compaction %, Compliance).
     */
    suspend fun exportRecentFieldDensityTestsToPdf(
        context: Context,
        project: FdtProject,
        summary: FieldDensityTestSummary,
        filterScopeNote: String = ""
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_Recent_Results_$timestamp.pdf")

            val pdf = try {
                PdfDocument()
            } catch (t: Throwable) {
                if (t is IllegalStateException || t is UnsatisfiedLinkError) {
                    writeFallbackRecentSummaryPdf(file, project, summary, filterScopeNote)
                    return@withContext Result.success(file)
                }
                throw t
            }
            try {
                val pageW = 595
                val pageH = 842
                val margin = 28f
                val contentW = pageW - margin * 2f

                val navyPaint = Paint().apply { color = Color.rgb(15, 39, 71); isAntiAlias = true }
                val subHeaderBg = Paint().apply { color = Color.rgb(236, 242, 250) }
                val tableHeaderBg = Paint().apply { color = Color.rgb(22, 58, 108) }
                val altRowBg = Paint().apply { color = Color.rgb(246, 249, 253) }
                val borderPaint = Paint().apply { color = Color.rgb(175, 188, 206); style = Paint.Style.STROKE; strokeWidth = 0.7f }

                val bannerTitlePaint = Paint().apply { color = Color.WHITE; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val bannerSubPaint = Paint().apply { color = Color.rgb(215, 228, 245); textSize = 8.2f; isAntiAlias = true }
                val sectionTitlePaint = Paint().apply { color = Color.rgb(15, 39, 71); textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val labelPaint = Paint().apply { color = Color.rgb(75, 90, 110); textSize = 7.4f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val valuePaint = Paint().apply { color = Color.rgb(20, 30, 45); textSize = 8.0f; isAntiAlias = true }
                val kpiValuePaint = Paint().apply { color = Color.rgb(15, 39, 71); textSize = 14.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val tableHeaderText = Paint().apply { color = Color.WHITE; textSize = 6.8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val cellPaint = Paint().apply { color = Color.rgb(25, 35, 50); textSize = 6.9f; isAntiAlias = true }
                val cellBoldPaint = Paint().apply { color = Color.rgb(15, 39, 71); textSize = 7.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val passPaint = Paint().apply { color = Color.rgb(21, 128, 61); textSize = 7.1f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val failPaint = Paint().apply { color = Color.rgb(220, 38, 38); textSize = 7.1f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val pendingPaint = Paint().apply { color = Color.rgb(234, 88, 12); textSize = 7.1f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val captionPaint = Paint().apply { color = Color.rgb(60, 72, 90); textSize = 7.0f; isAntiAlias = true }

                val generatedDisplay = SimpleDateFormat("dd-MMM-yyyy HH:mm", Locale.US).format(Date())
                var pageNumber = 1
                var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
                var canvas = currentPage.canvas
                var curY = margin

                fun drawPageFooter(targetCanvas: Canvas, pNum: Int) {
                    targetCanvas.drawLine(margin, pageH - 28f, pageW - margin, pageH - 28f, borderPaint)
                    targetCanvas.drawText(
                        "FDT Pro QA/QC • ${project.projectName} (${project.contractNumber.ifBlank { "N/A" }}) • Generated $generatedDisplay",
                        margin,
                        pageH - 16f,
                        captionPaint
                    )
                    targetCanvas.drawText("Page $pNum", pageW - margin - 34f, pageH - 16f, captionPaint)
                }

                fun startNewPage() {
                    drawPageFooter(canvas, pageNumber)
                    pdf.finishPage(currentPage)
                    pageNumber++
                    currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
                    canvas = currentPage.canvas
                    curY = margin
                    canvas.drawRect(margin, curY, pageW - margin, curY + 22f, navyPaint)
                    canvas.drawText(
                        "RECENT FIELD DENSITY TEST RESULTS (CONT.) — ${project.projectName}",
                        margin + 8f,
                        curY + 14.5f,
                        bannerSubPaint
                    )
                    curY += 30f
                }

                fun ensureSpace(neededHeight: Float) {
                    if (curY + neededHeight > pageH - 42f) {
                        startNewPage()
                    }
                }

                // 1. Optional 4-Logo Project Parties Strip
                val empLogo = decodeDataUriBitmap(project.resolvedEmployerLogo())
                val conLogo = decodeDataUriBitmap(project.resolvedConsultantLogo())
                val ctrLogo = decodeDataUriBitmap(project.resolvedContractorLogo())
                val subLogo = decodeDataUriBitmap(project.resolvedSubContractorLogo())
                val showSubParty = !project.subContractor.isNullOrBlank() || subLogo != null
                if (empLogo != null || conLogo != null || ctrLogo != null || subLogo != null) {
                    val logoStripH = 40f
                    val slotCount = if (showSubParty) 4 else 3
                    canvas.drawRect(margin, curY, pageW - margin, curY + logoStripH, borderPaint)
                    val partyW = contentW / slotCount.toFloat()
                    for (i in 1 until slotCount) {
                        canvas.drawLine(margin + partyW * i, curY, margin + partyW * i, curY + logoStripH, borderPaint)
                    }
                    fun drawSlot(idx: Int, role: String, org: String?, bmp: Bitmap?) {
                        val sx = margin + idx * partyW
                        var tx = sx + 5f
                        if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                            val maxLw = if (showSubParty) 34f else 44f
                            val sc = minOf(maxLw / bmp.width.toFloat(), 32f / bmp.height.toFloat())
                            val dw = bmp.width * sc
                            val dh = bmp.height * sc
                            val ly = curY + (logoStripH - dh) / 2f
                            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF(sx + 4f, ly, sx + 4f + dw, ly + dh), null)
                            tx = sx + 8f + dw
                            bmp.recycle()
                        }
                        canvas.drawText(role, tx, curY + 14f, captionPaint)
                        canvas.drawText((org ?: "-").take(if (showSubParty) 15 else 22), tx, curY + 27f, cellBoldPaint)
                    }
                    drawSlot(0, "CLIENT / EMPLOYER", project.employer, empLogo)
                    drawSlot(1, "CONSULTANT", project.consultant, conLogo)
                    drawSlot(2, "MAIN CONTRACTOR", project.contractor, ctrLogo)
                    if (showSubParty) {
                        drawSlot(3, "SUB-CONTRACTOR", project.subContractor, subLogo)
                    }
                    curY += logoStripH + 4f
                }

                // 2. Title Banner
                canvas.drawRect(margin, curY, pageW - margin, curY + 46f, navyPaint)
                canvas.drawText("RECENT FIELD DENSITY TEST (FDT) RESULTS REPORT", margin + 10f, curY + 19f, bannerTitlePaint)
                canvas.drawText(
                    "Project: ${project.projectName.ifBlank { "Active Project" }}   |   Contract: ${project.contractNumber.ifBlank { "N/A" }}   |   Date: $generatedDisplay",
                    margin + 10f,
                    curY + 35f,
                    bannerSubPaint
                )
                curY += 46f

                // 3. Filter Scope Strip
                val scopeLabel = filterScopeNote.ifBlank { "Dashboard Filter: All Recent Records" }
                canvas.drawRect(margin, curY, pageW - margin, curY + 19f, subHeaderBg)
                canvas.drawRect(margin, curY, pageW - margin, curY + 19f, borderPaint)
                canvas.drawText(
                    "Scope: ${scopeLabel.take(92)}   |   Site: ${project.location ?: "-"}",
                    margin + 8f,
                    curY + 12.5f,
                    valuePaint
                )
                curY += 19f

                val recentTemplateNote = listOfNotNull(
                    project.consultantRequestTemplateFileName?.takeIf { it.isNotBlank() }?.let { "Sample: $it" },
                    project.consultantRequestTemplateNotes?.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (recentTemplateNote.isNotBlank()) {
                    canvas.drawRect(margin, curY, pageW - margin, curY + 15f, altRowBg)
                    canvas.drawRect(margin, curY, pageW - margin, curY + 15f, borderPaint)
                    canvas.drawText(
                        "Consultant Format: ${recentTemplateNote.take(102)}",
                        margin + 8f,
                        curY + 10.5f,
                        captionPaint
                    )
                    curY += 19f
                } else {
                    curY += 8f
                }

                // 4. Executive Compliance Summary Cards (4 cells)
                canvas.drawText("1. EXECUTIVE COMPLIANCE SUMMARY", margin, curY, sectionTitlePaint)
                curY += 6f

                val kpiBoxH = 44f
                val kpiW = contentW / 4f
                val kpiCells = listOf(
                    Triple("TOTAL TESTS", "${summary.totalCount}", kpiValuePaint),
                    Triple(
                        "COMPLIANCE",
                        "${String.format(Locale.US, "%.1f", summary.compliancePercentage)}%",
                        when {
                            summary.totalCount == 0 -> kpiValuePaint
                            summary.compliancePercentage >= 90.0 -> Paint(kpiValuePaint).apply { color = Color.rgb(21, 128, 61) }
                            summary.compliancePercentage >= 75.0 -> Paint(kpiValuePaint).apply { color = Color.rgb(234, 88, 12) }
                            else -> Paint(kpiValuePaint).apply { color = Color.rgb(220, 38, 38) }
                        }
                    ),
                    Triple("COMPLIANT (PASS)", "${summary.compliantCount}", Paint(kpiValuePaint).apply { color = Color.rgb(21, 128, 61) }),
                    Triple("NON-COMPL / PEND", "${summary.nonCompliantCount} / ${summary.pendingCount}", Paint(kpiValuePaint).apply { color = Color.rgb(220, 38, 38) })
                )
                canvas.drawRect(margin, curY, pageW - margin, curY + kpiBoxH, altRowBg)
                canvas.drawRect(margin, curY, pageW - margin, curY + kpiBoxH, borderPaint)
                kpiCells.forEachIndexed { idx, (title, bigVal, valPaint) ->
                    val kx = margin + idx * kpiW
                    if (idx > 0) canvas.drawLine(kx, curY, kx, curY + kpiBoxH, borderPaint)
                    canvas.drawText(title, kx + 8f, curY + 14f, labelPaint)
                    canvas.drawText(bigVal, kx + 8f, curY + 33f, valPaint)
                }
                curY += kpiBoxH + 16f

                // 5. Recent Field Density Test Results Table
                canvas.drawText("2. RECENT FIELD DENSITY TEST RESULTS (${summary.recentTests.size})", margin, curY, sectionTitlePaint)
                curY += 6f

                val colRatios = floatArrayOf(0.04f, 0.10f, 0.19f, 0.17f, 0.12f, 0.08f, 0.08f, 0.08f, 0.07f, 0.07f)
                val colWidths = colRatios.map { it * contentW }
                val headers = listOf("#", "Date", "Project Reference", "Location", "Soil / Layer", "Wet", "Moist %", "Dry", "Comp %", "Status")

                fun drawTableHeader() {
                    canvas.drawRect(margin, curY, pageW - margin, curY + 20f, tableHeaderBg)
                    var tx = margin
                    headers.forEachIndexed { idx, h ->
                        canvas.drawText(h, tx + 3f, curY + 13f, tableHeaderText)
                        tx += colWidths[idx]
                    }
                    curY += 20f
                }

                drawTableHeader()

                val rows = summary.recentTests
                if (rows.isEmpty()) {
                    canvas.drawRect(margin, curY, pageW - margin, curY + 24f, borderPaint)
                    canvas.drawText("No recent Field Density Test records match the current filter.", margin + 8f, curY + 15f, valuePaint)
                    curY += 24f
                } else {
                    val rowH = 19f
                    rows.forEachIndexed { idx, test ->
                        if (curY + rowH > pageH - 42f) {
                            startNewPage()
                            drawTableHeader()
                        }
                        if (idx % 2 == 1) {
                            canvas.drawRect(margin, curY, pageW - margin, curY + rowH, altRowBg)
                        }
                        canvas.drawRect(margin, curY, pageW - margin, curY + rowH, borderPaint)

                        val statusText = when (test.resolvedCompliance()) {
                            true -> "PASS"
                            false -> "FAIL"
                            null -> test.resultEnum.label
                        }
                        val cells = listOf(
                            "${idx + 1}",
                            test.testingDate.ifBlank { "-" },
                            test.projectReference.ifBlank { "-" },
                            test.location.ifBlank { "-" },
                            test.soilType?.takeIf { it.isNotBlank() } ?: "-",
                            FdtCalculations.formatNumber(test.wetDensity, 3),
                            FdtCalculations.formatNumber(test.moistureContent, 1),
                            FdtCalculations.formatNumber(test.dryDensity, 3),
                            FdtCalculations.formatPercent(test.compactionPct),
                            statusText
                        )

                        var cx = margin
                        cells.forEachIndexed { cIdx, txt ->
                            val maxChars = (colWidths[cIdx] / 4.0f).toInt().coerceAtLeast(3)
                            val clipped = if (txt.length > maxChars) txt.take(maxChars - 1) + "…" else txt
                            val p = if (cIdx == 9) {
                                when (test.resolvedCompliance()) {
                                    true -> passPaint
                                    false -> failPaint
                                    null -> pendingPaint
                                }
                            } else if (cIdx == 2) cellBoldPaint else cellPaint
                            canvas.drawText(clipped, cx + 3f, curY + 12.5f, p)
                            canvas.drawLine(cx, curY, cx, curY + rowH, borderPaint)
                            cx += colWidths[cIdx]
                        }
                        curY += rowH
                    }

                    // Averages summary row
                    val avgMoist = rows.map { it.moistureContent }.filter { it > 0.0 }.let {
                        if (it.isNotEmpty()) String.format(Locale.US, "%.1f%%", it.average()) else "-"
                    }
                    val avgDry = rows.map { it.dryDensity }.filter { it > 0.0 }.let {
                        if (it.isNotEmpty()) String.format(Locale.US, "%.3f g/cc", it.average()) else "-"
                    }
                    val avgComp = rows.mapNotNull { it.compactionPct }.let {
                        if (it.isNotEmpty()) String.format(Locale.US, "%.1f%%", it.average()) else "-"
                    }
                    ensureSpace(24f)
                    canvas.drawRect(margin, curY, pageW - margin, curY + 19f, subHeaderBg)
                    canvas.drawRect(margin, curY, pageW - margin, curY + 19f, borderPaint)
                    canvas.drawText(
                        "Averages (${rows.size} tests) — Moisture: $avgMoist   |   Dry Density: $avgDry   |   Compaction: $avgComp   |   Compliance: ${String.format(Locale.US, "%.1f", summary.compliancePercentage)}%",
                        margin + 6f,
                        curY + 12.5f,
                        cellBoldPaint
                    )
                    curY += 28f
                }

                // 6. QA/QC Sign-Off Block
                val signBoxH = 68f
                ensureSpace(signBoxH + 14f)
                val signTop = maxOf(curY + 6f, pageH - 110f)
                val signW = contentW / 3f
                val signTitles = listOf(
                    "Prepared By (Contractor QA/QC)",
                    "Witnessed By (Site Engineer)",
                    "Approved By (Consultant RE)"
                )
                canvas.drawRect(margin, signTop, pageW - margin, signTop + signBoxH, borderPaint)
                signTitles.forEachIndexed { idx, title ->
                    val sx = margin + idx * signW
                    if (idx > 0) canvas.drawLine(sx, signTop, sx, signTop + signBoxH, borderPaint)
                    canvas.drawRect(sx, signTop, sx + signW, signTop + 17f, subHeaderBg)
                    canvas.drawLine(sx, signTop + 17f, sx + signW, signTop + 17f, borderPaint)
                    canvas.drawText(title, sx + 6f, signTop + 11.5f, labelPaint)
                    canvas.drawText("Name: _______________________", sx + 6f, signTop + 34f, captionPaint)
                    canvas.drawText("Sign:  _______________________", sx + 6f, signTop + 48f, captionPaint)
                    canvas.drawText("Date:  _______________________", sx + 6f, signTop + 61f, captionPaint)
                }

                drawPageFooter(canvas, pageNumber)
                pdf.finishPage(currentPage)

                FileOutputStream(file).use { out -> pdf.writeTo(out) }
            } catch (e: IllegalStateException) {
                writeFallbackRecentSummaryPdf(file, project, summary, filterScopeNote)
            } catch (e: UnsatisfiedLinkError) {
                writeFallbackRecentSummaryPdf(file, project, summary, filterScopeNote)
            } finally {
                runCatching { pdf.close() }
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeFallbackRecentSummaryPdf(
        file: File,
        project: FdtProject,
        summary: FieldDensityTestSummary,
        filterScopeNote: String
    ) {
        fun pdfEsc(s: String): String =
            s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")

        val lines = buildList {
            add("RECENT FIELD DENSITY TEST (FDT) RESULTS REPORT")
            add("Project: ${project.projectName.ifBlank { "Active Project" }} | Contract: ${project.contractNumber.ifBlank { "N/A" }}")
            add("Scope: ${filterScopeNote.ifBlank { "All Recent Records" }}")
            add(
                "Summary: Total=${summary.totalCount} | Compliance=${
                    String.format(Locale.US, "%.1f", summary.compliancePercentage)
                }% | Pass=${summary.compliantCount} | Fail=${summary.nonCompliantCount} | Pending=${summary.pendingCount}"
            )
            add("----------------------------------------------------------------------")
            summary.recentTests.forEachIndexed { idx, t ->
                val status = when (t.resolvedCompliance()) {
                    true -> "PASS"
                    false -> "FAIL"
                    null -> t.resultEnum.label
                }
                add(
                    "${idx + 1}. ${t.projectReference} | ${t.location} | Moist: ${
                        FdtCalculations.formatNumber(t.moistureContent, 1)
                    }% | Dry: ${FdtCalculations.formatNumber(t.dryDensity, 3)} g/cc | $status"
                )
            }
        }

        val streamBody = buildString {
            append("BT\n/F1 10 Tf\n")
            var y = 800
            lines.take(45).forEach { ln ->
                append("1 0 0 1 36 $y Tm (${pdfEsc(ln)}) Tj\n")
                y -= 15
            }
            append("ET\n")
        }
        val streamBytes = streamBody.toByteArray(Charsets.US_ASCII)

        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamBody\nendstream\nendobj\n"
        )

        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEach { obj ->
            offsets.add(out.toString().toByteArray(Charsets.US_ASCII).size)
            out.append(obj)
        }
        val xrefStart = out.toString().toByteArray(Charsets.US_ASCII).size
        out.append("xref\n0 ${objects.size + 1}\n")
        out.append("0000000000 65535 f \n")
        offsets.forEach { off ->
            out.append(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        file.writeBytes(out.toString().toByteArray(Charsets.US_ASCII))
    }

    suspend fun generateRecentFieldDensityReportPdf(
        context: Context,
        project: FdtProject,
        summary: FieldDensityTestSummary,
        filterScopeNote: String = "",
        saveToDeviceDownloads: Boolean = true
    ): Result<SavedPdfResult> = withContext(Dispatchers.IO) {
        val pdfRes = exportRecentFieldDensityTestsToPdf(context, project, summary, filterScopeNote)
        val cacheFile = pdfRes.getOrElse { return@withContext Result.failure(it) }
        if (!saveToDeviceDownloads) {
            return@withContext Result.success(
                SavedPdfResult(
                    cacheFile = cacheFile,
                    savedPathLabel = "App Cache (${cacheFile.name})",
                    savedUri = null
                )
            )
        }
        val savedInfo = savePdfCopyToDevice(context, cacheFile)
        Result.success(
            SavedPdfResult(
                cacheFile = cacheFile,
                savedPathLabel = savedInfo.first,
                savedUri = savedInfo.second
            )
        )
    }

    private fun savePdfCopyToDevice(context: Context, sourcePdf: File): Pair<String, Uri?> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, sourcePdf.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FDT_Pro")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourcePdf.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return "Downloads/FDT_Pro/${sourcePdf.name}" to uri
                }
            }
        }
        val fallbackDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?.resolve("FDT_Pro")
            ?: File(context.filesDir, "FDT_Reports")
        fallbackDir.mkdirs()
        val destFile = File(fallbackDir, sourcePdf.name)
        sourcePdf.inputStream().use { input ->
            FileOutputStream(destFile).use { out -> input.copyTo(out) }
        }
        return "Documents/FDT_Pro/${sourcePdf.name}" to Uri.fromFile(destFile)
    }

    private fun saveGenericFileCopyToDevice(
        context: Context,
        sourceFile: File,
        mimeType: String,
        displayName: String
    ): Pair<String, Uri?> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FDT_Pro")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return "Downloads/FDT_Pro/$displayName" to uri
                }
            }
        }
        val fallbackDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?.resolve("FDT_Pro")
            ?: File(context.filesDir, "FDT_Attachments")
        fallbackDir.mkdirs()
        val destFile = File(fallbackDir, displayName)
        sourceFile.inputStream().use { input ->
            FileOutputStream(destFile).use { out -> input.copyTo(out) }
        }
        return "Documents/FDT_Pro/$displayName" to Uri.fromFile(destFile)
    }

    suspend fun saveAttachmentCopyToDevice(
        context: Context,
        attachment: SitePhotoAttachment,
        recordRef: String
    ): Result<SavedPdfResult> = withContext(Dispatchers.IO) {
        try {
            val bytes = decodeDataUriBytes(attachment.dataUri)
                ?: return@withContext Result.failure(IllegalArgumentException("Attachment file data is empty."))
            val isPdf = attachment.dataUri.startsWith("data:application/pdf", ignoreCase = true) ||
                attachment.mimeType.equals("application/pdf", ignoreCase = true)
            val ext = if (attachment.dataUri.startsWith("data:application/pdf", true)) "pdf"
            else if (attachment.dataUri.startsWith("data:image/png", true)) "png"
            else "jpg"
            val mime = when (ext) {
                "pdf" -> "application/pdf"
                "png" -> "image/png"
                else -> "image/jpeg"
            }
            val safeRef = recordRef.replace("[^A-Za-z0-9_-]".toRegex(), "_")
            val baseName = attachment.fileName.takeIf { it.isNotBlank() }
                ?.substringBeforeLast('.')
                ?.replace("[^A-Za-z0-9_-]".toRegex(), "_")
                ?: attachment.attachmentKindEnum.name.lowercase(Locale.US)
            val finalName = "${safeRef}_${baseName}_${attachment.photoId.take(6)}.$ext"
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val cacheFile = File(exportDir, finalName).apply { writeBytes(bytes) }
            val savedInfo = saveGenericFileCopyToDevice(context, cacheFile, mime, finalName)
            Result.success(
                SavedPdfResult(
                    cacheFile = cacheFile,
                    savedPathLabel = if (isPdf && ext != "pdf") "${savedInfo.first} (rendered image copy)" else savedInfo.first,
                    savedUri = savedInfo.second
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportDocControlRegisterToCsv(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_Complete_DocControl_Register_$timestamp.csv")
            val rows = buildDocControlRegisterRows(project, records)
            val sb = StringBuilder()
            sb.appendLine(DOC_CONTROL_REGISTER_FULL_COLUMNS.joinToString(",") { csvEscape(it) })
            rows.forEach { r ->
                sb.appendLine(r.toFullCellList().joinToString(",") { csvEscape(it) })
            }
            file.writeText(sb.toString())
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportDocControlRegisterToXlsx(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_Complete_DocControl_Register_$timestamp.xlsx")
            val rows = buildDocControlRegisterRows(project, records)
            val sheetRows = mutableListOf<List<Any?>>()
            sheetRows.add(listOf("FDT TEST MANAGEMENT & LABORATORY DOCUMENT CONTROL REGISTER (WITH SOFT & ORIGINAL STATUSES)"))
            sheetRows.add(
                listOf(
                    "Project: ${project.projectName}",
                    "Contract: ${project.contractNumber}",
                    "Employer: ${project.employer ?: "-"}",
                    "Consultant: ${project.consultant ?: "-"}",
                    "Contractor: ${project.contractor ?: "-"}"
                )
            )
            sheetRows.add(DOC_CONTROL_REGISTER_FULL_COLUMNS)
            rows.forEach { r ->
                sheetRows.add(r.toFullCellList())
            }
            writeMinimalXlsx(file, sheetRows)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportDocControlRegisterToPdf(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>,
        filterNote: String = ""
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_Complete_DocControl_Register_$timestamp.pdf")
            val rows = buildDocControlRegisterRows(project, records)

            val pdf = try {
                PdfDocument()
            } catch (t: Throwable) {
                if (t is IllegalStateException || t is UnsatisfiedLinkError) {
                    writeFallbackDocControl22Pdf(file, project, rows, filterNote)
                    return@withContext Result.success(file)
                }
                throw t
            }
            try {
                val pageW = 1684 // A2 landscape width in points for full 31-col visibility
                val pageH = 1191
                val margin = 24f
                val contentW = pageW - margin * 2f
                val colWeights = floatArrayOf(
                    0.018f, 0.040f, 0.038f, 0.038f, 0.038f, 0.038f, 0.048f, 0.040f, 0.040f, 0.020f, 0.024f,
                    0.032f, 0.040f, 0.026f, 0.026f, 0.024f, 0.026f, 0.026f, 0.028f, 0.030f, 0.036f, 0.052f,
                    0.036f, 0.030f, 0.032f, 0.046f, 0.032f, 0.036f, 0.042f, 0.040f, 0.024f, 0.032f, 0.036f
                )
                val weightSum = colWeights.sum()
                val colWidths = colWeights.map { (it / weightSum) * contentW }
                val rowH = 24f
                val headerH = 34f
                val tableTop = 78f
                val rowsPerPage = ((pageH - 38f - tableTop - headerH) / rowH).toInt().coerceAtLeast(1)
                val chunks = rows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

                val navyFill = Paint().apply { color = Color.rgb(15, 39, 71) }
                val altFill = Paint().apply { color = Color.rgb(244, 247, 252) }
                val passFill = Paint().apply { color = Color.rgb(220, 252, 231) }
                val failFill = Paint().apply { color = Color.rgb(254, 226, 226) }
                val warnFill = Paint().apply { color = Color.rgb(254, 243, 199) }
                val blueFill = Paint().apply { color = Color.rgb(219, 234, 254) }
                val stroke = Paint().apply { color = Color.rgb(160, 174, 192); style = Paint.Style.STROKE; strokeWidth = 0.6f }
                val titlePaint = Paint().apply { color = Color.WHITE; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val subPaint = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 9.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val hdrPaint = Paint().apply { color = Color.WHITE; textSize = 5.8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val cellPaint = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 5.9f; isAntiAlias = true }

                chunks.forEachIndexed { pageIdx, pageRows ->
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create())
                    val canvas = page.canvas
                    canvas.drawRect(margin, margin, pageW - margin, margin + 34f, navyFill)
                    canvas.drawText(
                        "FDT TEST REGISTER & DOCUMENT RECEIVING CONTROL — ${project.projectName} (${project.contractNumber})",
                        margin + 8f,
                        margin + 22f,
                        titlePaint
                    )
                    canvas.drawText(
                        filterNote.ifBlank { "Complete Civil QA/QC Compaction, Soft Copy & Original Physical Report Register" },
                        margin,
                        margin + 50f,
                        subPaint
                    )

                    var cy = tableTop
                    canvas.drawRect(margin, cy, pageW - margin, cy + headerH, navyFill)
                    var hx = margin
                    DOC_CONTROL_REGISTER_FULL_COLUMNS.forEachIndexed { idx, h ->
                        val cw = colWidths[idx]
                        canvas.drawRect(hx, cy, hx + cw, cy + headerH, stroke)
                        val clipped = if (h.length > 15) h.take(14) + "…" else h
                        canvas.drawText(clipped, hx + 2f, cy + 20f, hdrPaint)
                        hx += cw
                    }
                    cy += headerH

                    pageRows.forEachIndexed { rIdx, row ->
                        val cells = row.toFullCellList()
                        var rx = margin
                        cells.forEachIndexed { cIdx, txt ->
                            val cw = colWidths[cIdx]
                            val bg = when {
                                cIdx == 19 && txt.equals("PASS", true) -> passFill
                                cIdx == 19 && txt.equals("FAIL", true) -> failFill
                                cIdx == 23 && txt.equals("Received", true) -> passFill
                                cIdx == 23 && txt.equals("Pending", true) -> failFill
                                cIdx == 25 && txt == "Original Received" -> passFill
                                cIdx == 25 && txt == "Original Pending" -> warnFill
                                cIdx == 25 && txt.startsWith("Received") -> blueFill
                                cIdx == 25 && txt == "Not Received" -> failFill
                                cIdx == 29 && txt == "COMPLETE" -> passFill
                                cIdx == 29 && txt == "VERIFICATION PENDING" -> blueFill
                                cIdx == 29 && txt == "INCOMPLETE" -> failFill
                                rIdx % 2 == 1 -> altFill
                                else -> null
                            }
                            if (bg != null) canvas.drawRect(rx, cy, rx + cw, cy + rowH, bg)
                            canvas.drawRect(rx, cy, rx + cw, cy + rowH, stroke)
                            val maxC = (cw / 3.4f).toInt().coerceAtLeast(3)
                            val clipped = if (txt.length > maxC) txt.take(maxC - 1) + "…" else txt
                            canvas.drawText(clipped, rx + 2f, cy + 14.5f, cellPaint)
                            rx += cw
                        }
                        cy += rowH
                    }

                    canvas.drawText(
                        "Page ${pageIdx + 1} of ${chunks.size}  •  Total Rows: ${rows.size}",
                        margin,
                        pageH - 14f,
                        subPaint
                    )
                    pdf.finishPage(page)
                }
                FileOutputStream(file).use { out -> pdf.writeTo(out) }
            } catch (e: IllegalStateException) {
                writeFallbackDocControl22Pdf(file, project, rows, filterNote)
            } catch (e: UnsatisfiedLinkError) {
                writeFallbackDocControl22Pdf(file, project, rows, filterNote)
            } finally {
                runCatching { pdf.close() }
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeFallbackDocControl22Pdf(
        file: File,
        project: FdtProject,
        rows: List<DocControlRegisterRow>,
        filterNote: String
    ) {
        fun pdfEsc(s: String): String = s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        val lines = buildList {
            add("FDT TEST REGISTER & DOCUMENT RECEIVING STATUS — ${project.projectName}")
            add("Contract: ${project.contractNumber} | Scope: ${filterNote.ifBlank { "All" }}")
            add("Columns: ${DOC_CONTROL_REGISTER_FULL_COLUMNS.size} | Total Rows: ${rows.size}")
            rows.take(38).forEach { r ->
                add("#${r.serialNumber} | ${r.testRequestNumber} | Lab:${r.labReportNumber} | Soft:${r.softCopyStatus} (${r.softCopyReceivedDate}) | Orig:${r.originalHardCopyStatus} (${r.originalReceivedDate}) | By:${r.receivedBy} | Verif:${r.documentVerificationStatus} | ${r.overallDocumentStatus} | Pend:${r.pendingDays}d")
            }
        }
        val streamBody = buildString {
            append("BT\n/F1 9 Tf\n")
            var y = 800
            lines.forEach { ln ->
                append("1 0 0 1 28 $y Tm (${pdfEsc(ln)}) Tj\n")
                y -= 15
            }
            append("ET\n")
        }
        val streamBytes = streamBody.toByteArray(Charsets.US_ASCII)
        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamBody\nendstream\nendobj\n"
        )
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEach { obj ->
            offsets.add(out.toString().toByteArray(Charsets.US_ASCII).size)
            out.append(obj)
        }
        val xrefStart = out.toString().toByteArray(Charsets.US_ASCII).size
        out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off -> out.append(String.format(Locale.US, "%010d 00000 n \n", off)) }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        file.writeBytes(out.toString().toByteArray(Charsets.US_ASCII))
    }

    val MATERIAL_QUALITY_REGISTER_COLUMNS: List<String> = listOf(
        "Sr.",
        "Request No.",
        "Request Date",
        "FDT Material",
        "Scope",
        "Standard (ASTM/BSEN)",
        "Source / Quarry",
        "Layer / Structure",
        "Required Lab Tests",
        "Project Requirements",
        "Laboratory",
        "Lab Report No.",
        "MDD (g/cc)",
        "OMC (%)",
        "CBR (%)",
        "Status",
        "Soft Copy",
        "Original Report",
        "Linked FDT Ref",
        "Remarks"
    )

    suspend fun exportMaterialQualityRegister(
        context: Context,
        project: FdtProject,
        requests: List<MaterialTestingRequest>,
        format: String = "XLSX"
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val fdtOnly = requests.filter { !it.archived && it.relatedToFdt }
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fmt = format.uppercase(Locale.US)
            val rows = fdtOnly.map { m ->
                listOf(
                    m.serialNumber.toString(),
                    m.requestNumber,
                    m.requestDate,
                    m.materialName,
                    m.scopeEnum.label,
                    m.standardEnum.code,
                    m.materialSource ?: "-",
                    m.layerOrStructure ?: "-",
                    m.requiredTests.joinToString("; ").ifBlank { "-" },
                    m.projectRequirementNotes ?: "-",
                    m.laboratoryName ?: "-",
                    m.labReportNumber ?: "-",
                    m.mddValue?.let { FdtCalculations.formatNumber(it, 3) } ?: "-",
                    m.omcValue?.let { FdtCalculations.formatNumber(it, 1) } ?: "-",
                    m.cbrValue?.let { FdtCalculations.formatNumber(it, 1) } ?: "-",
                    m.statusEnum.label,
                    if (m.softCopyReceived) "Received" else "Pending",
                    if (m.originalReceived) "Received" else "Pending",
                    m.linkedFdtRef ?: "-",
                    m.remarks ?: "-"
                )
            }

            when (fmt) {
                "CSV" -> {
                    val file = File(exportDir, "FDT_Material_Quality_Register_$timestamp.csv")
                    val sb = StringBuilder()
                    sb.appendLine(MATERIAL_QUALITY_REGISTER_COLUMNS.joinToString(",") { csvEscape(it) })
                    rows.forEach { r ->
                        sb.appendLine(r.joinToString(",") { csvEscape(it) })
                    }
                    file.writeText(sb.toString())
                    Result.success(file)
                }
                "PDF" -> {
                    val file = File(exportDir, "FDT_Material_Quality_Register_$timestamp.pdf")
                    val pdf = try {
                        PdfDocument()
                    } catch (t: Throwable) {
                        if (t is IllegalStateException || t is UnsatisfiedLinkError) {
                            writeFallbackMaterialQualityPdf(file, project, fdtOnly)
                            return@withContext Result.success(file)
                        }
                        throw t
                    }
                    try {
                        val pageW = 1191
                        val pageH = 842
                        val margin = 24f
                        val contentW = pageW - margin * 2f
                        val colWeights = floatArrayOf(
                            0.025f, 0.055f, 0.048f, 0.070f, 0.052f, 0.045f, 0.060f, 0.060f, 0.080f, 0.075f,
                            0.058f, 0.052f, 0.040f, 0.036f, 0.036f, 0.056f, 0.040f, 0.042f, 0.052f, 0.068f
                        )
                        val wSum = colWeights.sum()
                        val colWidths = colWeights.map { (it / wSum) * contentW }
                        val rowH = 22f
                        val headerH = 28f
                        val tableTop = 74f
                        val rowsPerPage = ((pageH - 36f - tableTop - headerH) / rowH).toInt().coerceAtLeast(1)
                        val chunks = rows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

                        val navyFill = Paint().apply { color = Color.rgb(15, 39, 71) }
                        val altFill = Paint().apply { color = Color.rgb(244, 247, 252) }
                        val stroke = Paint().apply { color = Color.rgb(160, 174, 192); style = Paint.Style.STROKE; strokeWidth = 0.6f }
                        val titlePaint = Paint().apply { color = Color.WHITE; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                        val subPaint = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 8.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                        val hdrPaint = Paint().apply { color = Color.WHITE; textSize = 5.6f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                        val cellPaint = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 5.6f; isAntiAlias = true }

                        chunks.forEachIndexed { pIdx, pageRows ->
                            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pIdx + 1).create())
                            val canvas = page.canvas
                            canvas.drawRect(margin, margin, pageW - margin, margin + 30f, navyFill)
                            canvas.drawText(
                                "MATERIAL QUALITY TESTING REGISTER (FDT-RELATED MATERIALS ONLY) — ${project.projectName}",
                                margin + 8f,
                                margin + 20f,
                                titlePaint
                            )
                            canvas.drawText(
                                "Contract: ${project.contractNumber}  •  FDT Materials Count: ${fdtOnly.size}  •  Standards: ASTM / BSEN",
                                margin,
                                margin + 44f,
                                subPaint
                            )
                            var cy = tableTop
                            canvas.drawRect(margin, cy, pageW - margin, cy + headerH, navyFill)
                            var hx = margin
                            MATERIAL_QUALITY_REGISTER_COLUMNS.forEachIndexed { idx, h ->
                                val cw = colWidths[idx]
                                canvas.drawRect(hx, cy, hx + cw, cy + headerH, stroke)
                                val clipped = if (h.length > 14) h.take(13) + "…" else h
                                canvas.drawText(clipped, hx + 2f, cy + 17f, hdrPaint)
                                hx += cw
                            }
                            cy += headerH
                            pageRows.forEachIndexed { rIdx, cells ->
                                var rx = margin
                                cells.forEachIndexed { cIdx, txt ->
                                    val cw = colWidths[cIdx]
                                    if (rIdx % 2 == 1) canvas.drawRect(rx, cy, rx + cw, cy + rowH, altFill)
                                    canvas.drawRect(rx, cy, rx + cw, cy + rowH, stroke)
                                    val maxC = (cw / 3.2f).toInt().coerceAtLeast(3)
                                    val clipped = if (txt.length > maxC) txt.take(maxC - 1) + "…" else txt
                                    canvas.drawText(clipped, rx + 2f, cy + 13.5f, cellPaint)
                                    rx += cw
                                }
                                cy += rowH
                            }
                            canvas.drawText(
                                "Page ${pIdx + 1} of ${chunks.size}  •  FDT-Related Material Records: ${fdtOnly.size}",
                                margin,
                                pageH - 12f,
                                subPaint
                            )
                            pdf.finishPage(page)
                        }
                        FileOutputStream(file).use { out -> pdf.writeTo(out) }
                    } catch (e: IllegalStateException) {
                        writeFallbackMaterialQualityPdf(file, project, fdtOnly)
                    } catch (e: UnsatisfiedLinkError) {
                        writeFallbackMaterialQualityPdf(file, project, fdtOnly)
                    } finally {
                        runCatching { pdf.close() }
                    }
                    Result.success(file)
                }
                else -> {
                    val file = File(exportDir, "FDT_Material_Quality_Register_$timestamp.xlsx")
                    val sheetRows = mutableListOf<List<Any?>>()
                    sheetRows.add(listOf("MATERIAL QUALITY TESTING REGISTER (FDT-RELATED MATERIALS ONLY)"))
                    sheetRows.add(listOf("Project: ${project.projectName}", "Contract: ${project.contractNumber}", "Total FDT Material Records: ${fdtOnly.size}"))
                    sheetRows.add(MATERIAL_QUALITY_REGISTER_COLUMNS)
                    rows.forEach { sheetRows.add(it) }
                    writeMinimalXlsx(file, sheetRows)
                    Result.success(file)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeFallbackMaterialQualityPdf(
        file: File,
        project: FdtProject,
        fdtOnly: List<MaterialTestingRequest>
    ) {
        fun pdfEsc(s: String): String = s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        val lines = buildList {
            add("MATERIAL QUALITY TESTING REGISTER (FDT-RELATED MATERIALS ONLY)")
            add("Project: ${project.projectName} | Contract: ${project.contractNumber} | Count: ${fdtOnly.size}")
            fdtOnly.take(38).forEach { m ->
                add("#${m.serialNumber} | ${m.requestNumber} | ${m.materialName} | Std:${m.standardEnum.code} | MDD:${m.mddValue ?: "-"} | OMC:${m.omcValue ?: "-"} | ${m.statusEnum.label}")
            }
        }
        val streamBody = buildString {
            append("BT\n/F1 9 Tf\n")
            var y = 800
            lines.forEach { ln ->
                append("1 0 0 1 28 $y Tm (${pdfEsc(ln)}) Tj\n")
                y -= 15
            }
            append("ET\n")
        }
        val streamBytes = streamBody.toByteArray(Charsets.US_ASCII)
        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamBody\nendstream\nendobj\n"
        )
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEach { obj ->
            offsets.add(out.toString().toByteArray(Charsets.US_ASCII).size)
            out.append(obj)
        }
        val xrefStart = out.toString().toByteArray(Charsets.US_ASCII).size
        out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off -> out.append(String.format(Locale.US, "%010d 00000 n \n", off)) }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        file.writeBytes(out.toString().toByteArray(Charsets.US_ASCII))
    }

    suspend fun generateIndividualFdtHistoryPdf(
        context: Context,
        project: FdtProject,
        record: FdtRecord,
        recordAuditLogs: List<AuditLogEntry>,
        saveToDeviceDownloads: Boolean = true
    ): Result<SavedPdfResult> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeRef = record.senderRefNumber.replace("[^A-Za-z0-9_-]".toRegex(), "_")
            val file = File(exportDir, "FDT_History_${safeRef}_$timestamp.pdf")

            val pdf = try {
                PdfDocument()
            } catch (t: Throwable) {
                if (t is IllegalStateException || t is UnsatisfiedLinkError) {
                    writeFallbackHistoryPdf(file, project, record, recordAuditLogs)
                    val savedInfo = if (saveToDeviceDownloads) savePdfCopyToDevice(context, file) else ("App Cache" to null)
                    return@withContext Result.success(SavedPdfResult(file, savedInfo.first, savedInfo.second))
                }
                throw t
            }
            try {
                val pageW = 595
                val pageH = 842
                val margin = 28f
                val contentW = pageW - margin * 2f
                val navyPaint = Paint().apply { color = Color.rgb(15, 39, 71) }
                val altBg = Paint().apply { color = Color.rgb(245, 248, 253) }
                val border = Paint().apply { color = Color.rgb(180, 192, 208); style = Paint.Style.STROKE; strokeWidth = 0.7f }
                val titlePaint = Paint().apply { color = Color.WHITE; textSize = 11f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val secPaint = Paint().apply { color = Color.rgb(15, 39, 71); textSize = 9.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val lblPaint = Paint().apply { color = Color.rgb(71, 85, 105); textSize = 7.6f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
                val valPaint = Paint().apply { color = Color.rgb(17, 24, 39); textSize = 7.8f; isAntiAlias = true }

                var pageNum = 1
                var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                var canvas = page.canvas
                var cy = margin

                fun nextPage() {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    canvas = page.canvas
                    cy = margin
                }

                canvas.drawRect(margin, cy, pageW - margin, cy + 40f, navyPaint)
                canvas.drawText("INDIVIDUAL FDT TEST HISTORY & DOCUMENT CONTROL", margin + 8f, cy + 16f, titlePaint)
                canvas.drawText("Ref: ${record.senderRefNumber} | Report: ${record.resolvedFdtReportNumber()} | Project: ${project.projectName}", margin + 8f, cy + 31f, Paint(titlePaint).apply { textSize = 8f })
                cy += 52f

                canvas.drawText("1. DOCUMENT CONTROL & CONSULTANT APPROVAL", margin, cy, secPaint)
                cy += 8f
                val docLines = listOf(
                    "Document Control Status" to record.resolvedDocControlStatus().label,
                    "Laboratory / Report No." to "${record.laboratoryName ?: "-"} / ${record.labReportNumber ?: "-"}",
                    "Test Method" to record.resolvedTestMethodLabel(),
                    "Soft Copy Received" to "${if (record.hasSoftCopyAttachmentOrFlag()) "YES" else "NO"} (${record.softCopyReceivedDate ?: "-"})",
                    "Soft Copy File" to (record.softCopyFileName ?: "-"),
                    "Original Hard Copy" to "${record.originalHardCopyStatusEnum.label} (${record.originalReceivedTimestamp ?: record.originalReceivedDate ?: "-"})",
                    "Original Received By" to (record.originalReceivedBy ?: "-"),
                    "Original Scan File" to (record.originalScanFileName ?: "-"),
                    "Original Verification" to "${record.originalVerificationStatusEnum.label} (${record.originalVerifiedBy ?: "-"})",
                    "Consultant Approval" to "${record.consultantApprovalStatusEnum.label} (${record.consultantApprovedBy ?: "-"} • ${record.consultantApprovedDate ?: "-"})",
                    "Doc Controller Remarks" to (record.docControllerRemarks ?: "-")
                )
                docLines.forEachIndexed { idx, (k, v) ->
                    if (idx % 2 == 1) canvas.drawRect(margin, cy, pageW - margin, cy + 16f, altBg)
                    canvas.drawRect(margin, cy, pageW - margin, cy + 16f, border)
                    canvas.drawText(k, margin + 6f, cy + 11f, lblPaint)
                    canvas.drawText(v.take(62), margin + 150f, cy + 11f, valPaint)
                    cy += 16f
                }

                cy += 16f
                canvas.drawText("2. TEST RESULTS & COMPACTION MEASUREMENTS (${record.overallResult})", margin, cy, secPaint)
                cy += 8f
                record.spots.forEachIndexed { idx, s ->
                    if (cy + 18f > pageH - 40f) nextPage()
                    val eval = DensityCalculator.evaluateSpot(s, record.mdd, DensityCalculator.resolveProjectThreshold(project, record))
                    canvas.drawRect(margin, cy, pageW - margin, cy + 16f, border)
                    val line = "Point ${s.testNo ?: (idx + 1)} (${s.spotChainage.ifBlank { "-" }}, ${s.spotPosition}) | Moist ${FdtCalculations.formatNumber(s.moistureContentPct, 1)}% | FDD ${FdtCalculations.formatNumber(eval.fieldDryDensity, 3)} | Comp ${FdtCalculations.formatPercent(eval.compactionPct)} | ${eval.status.name}"
                    canvas.drawText(line.take(96), margin + 6f, cy + 11f, valPaint)
                    cy += 16f
                }

                cy += 16f
                if (cy + 40f > pageH - 40f) nextPage()
                canvas.drawText("3. AUDIT TRAIL (${recordAuditLogs.size} EVENTS)", margin, cy, secPaint)
                cy += 8f
                if (recordAuditLogs.isEmpty()) {
                    canvas.drawText("No audit events logged yet for this FDT record.", margin + 6f, cy + 12f, valPaint)
                } else {
                    recordAuditLogs.take(30).forEach { log ->
                        if (cy + 18f > pageH - 40f) nextPage()
                        canvas.drawRect(margin, cy, pageW - margin, cy + 16f, border)
                        val logText = "${log.timestampDisplay} | ${log.actorName} (${log.actorRole}) | ${log.action}: ${log.details}"
                        canvas.drawText(logText.take(96), margin + 6f, cy + 11f, valPaint)
                        cy += 16f
                    }
                }

                pdf.finishPage(page)
                FileOutputStream(file).use { out -> pdf.writeTo(out) }
            } catch (e: IllegalStateException) {
                writeFallbackHistoryPdf(file, project, record, recordAuditLogs)
            } catch (e: UnsatisfiedLinkError) {
                writeFallbackHistoryPdf(file, project, record, recordAuditLogs)
            } finally {
                runCatching { pdf.close() }
            }

            val savedInfo = if (saveToDeviceDownloads) savePdfCopyToDevice(context, file) else ("App Cache" to null)
            Result.success(SavedPdfResult(file, savedInfo.first, savedInfo.second))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeFallbackHistoryPdf(
        file: File,
        project: FdtProject,
        record: FdtRecord,
        logs: List<AuditLogEntry>
    ) {
        fun pdfEsc(s: String): String = s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        val lines = buildList {
            add("INDIVIDUAL FDT TEST HISTORY — ${record.senderRefNumber}")
            add("Project: ${project.projectName} | Doc Control: ${record.resolvedDocControlStatus().label}")
            add("Soft Copy: ${if (record.hasSoftCopyAttachmentOrFlag()) "YES" else "NO"} | Original: ${record.originalHardCopyStatusEnum.label}")
            add("Received By: ${record.originalReceivedBy ?: "-"} | Consultant: ${record.consultantApprovalStatusEnum.label}")
            logs.take(25).forEach { l -> add("${l.timestampDisplay} | ${l.action} | ${l.actorName} | ${l.details}") }
        }
        val streamBody = buildString {
            append("BT\n/F1 9 Tf\n")
            var y = 800
            lines.forEach { ln ->
                append("1 0 0 1 28 $y Tm (${pdfEsc(ln)}) Tj\n")
                y -= 15
            }
            append("ET\n")
        }
        val streamBytes = streamBody.toByteArray(Charsets.US_ASCII)
        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$streamBody\nendstream\nendobj\n"
        )
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEach { obj ->
            offsets.add(out.toString().toByteArray(Charsets.US_ASCII).size)
            out.append(obj)
        }
        val xrefStart = out.toString().toByteArray(Charsets.US_ASCII).size
        out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off -> out.append(String.format(Locale.US, "%010d 00000 n \n", off)) }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        file.writeBytes(out.toString().toByteArray(Charsets.US_ASCII))
    }

    suspend fun exportToCsv(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>,
        reportType: ReportType
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_${reportType.name}_$timestamp.csv")

            val flatRows = buildSummaryRegisterRows(records)
            val sb = StringBuilder()
            sb.appendLine(TRIAL_TRENCH_SUMMARY_COLUMNS.joinToString(",") { csvEscape(it) })
            flatRows.forEach { sRow ->
                sb.appendLine(sRow.toCellList().joinToString(",") { csvEscape(it) })
            }
            file.writeText(sb.toString())
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToXlsx(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>,
        reportType: ReportType
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_${reportType.name}_$timestamp.xlsx")

            val flatRows = buildSummaryRegisterRows(records)
            val sheetRows = mutableListOf<List<Any?>>()
            sheetRows.add(listOf("Project: ${project.projectName}", "", "Contract No: ${project.contractNumber}", "", "Location: ${project.location ?: "-"}"))
            sheetRows.add(
                listOf(
                    "Employer: ${project.employer ?: "-"}",
                    "",
                    "Consultant: ${project.consultant ?: "-"}",
                    "",
                    "Contractor: ${project.contractor ?: "-"}",
                    "",
                    "Dates: ${project.startDate ?: "-"} to ${project.completionDate ?: "-"}"
                )
            )
            sheetRows.add(listOf("Report: ${reportType.title} | Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}"))
            sheetRows.add(List(14) { "" } + listOf("Test Results", "", "", "", ""))
            sheetRows.add(TRIAL_TRENCH_SUMMARY_COLUMNS + DOC_VISIBILITY_EXPORT_COLUMNS)

            val docRowByReq = records.associateBy { it.senderRefNumber.ifBlank { "-" } }
            flatRows.forEach { sRow ->
                val srcRec = docRowByReq[sRow.requestNo]
                val pendDays = srcRec?.let { FdtCalculations.computePendingDays(it) } ?: 0
                sheetRows.add(
                    listOf(
                        sRow.serialNo,
                        sRow.testNo,
                        sRow.testingDateDot,
                        sRow.itrNo,
                        sRow.requestNo,
                        sRow.locationRoadNo,
                        sRow.totalChainageTrenchNo,
                        sRow.zone,
                        sRow.sheetNo,
                        sRow.testSpotChainage,
                        sRow.offset,
                        sRow.layer,
                        sRow.mdd.toDoubleOrNull() ?: sRow.mdd,
                        sRow.omc.toDoubleOrNull() ?: sRow.omc,
                        sRow.dryDensity.toDoubleOrNull() ?: sRow.dryDensity,
                        sRow.compactionIntStr.toIntOrNull() ?: sRow.compactionIntStr,
                        sRow.specReq,
                        sRow.passedFailed,
                        sRow.remarks,
                        srcRec?.resolvedFdtReportNumber()?.ifBlank { "-" } ?: "-",
                        srcRec?.labReportNumber?.takeIf { it.isNotBlank() } ?: "-",
                        srcRec?.laboratoryName?.takeIf { it.isNotBlank() } ?: "-",
                        srcRec?.resolvedSoftCopyVisibility()?.label ?: "Pending",
                        srcRec?.softCopyReceivedDate?.takeIf { it.isNotBlank() } ?: "-",
                        srcRec?.resolvedOriginalVisibility()?.label ?: "Not Received",
                        srcRec?.originalReceivedDate?.takeIf { it.isNotBlank() } ?: "-",
                        srcRec?.originalReceivedBy?.takeIf { it.isNotBlank() } ?: "-",
                        srcRec?.originalVerificationStatusEnum?.label ?: "Not Uploaded",
                        srcRec?.resolvedOverallDocumentStatus()?.shortLabel ?: "INCOMPLETE",
                        pendDays
                    )
                )
            }

            val metrics = FdtCalculations.computeDashboardMetrics(records)
            sheetRows.add(emptyList())
            sheetRows.add(
                listOf(
                    "Summary Totals",
                    "FDT Refs: ${metrics.totalFdtReferences}",
                    "Spots: ${metrics.totalIndividualTests}",
                    "PASS: ${metrics.totalPassTests}",
                    "FAIL: ${metrics.totalFailTests}",
                    "Pass Rate: ${metrics.passPercentage}%",
                    "Soft Copies: ${metrics.softCopiesReceivedCount}",
                    "Originals Received: ${metrics.originalReportsReceivedCount}",
                    "Originals Pending: ${metrics.originalReportsPendingCount}"
                )
            )

            writeMinimalXlsx(file, sheetRows)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Pure Kotlin OpenXML Word (.docx) register generator including all 3 dynamic company logos,
     * project contract details, 19-column FDT results table, laboratory tracking summary, and sign-off block.
     */
    suspend fun exportToDocx(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>,
        reportType: ReportType,
        filterNote: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(exportDir, "FDT_${reportType.name}_$timestamp.docx")

            val logos = buildList {
                add(Triple("rIdLogo1", "EMPLOYER / CLIENT", Pair(project.employer, project.resolvedEmployerLogo())))
                add(Triple("rIdLogo2", "CONSULTANT", Pair(project.consultant, project.resolvedConsultantLogo())))
                add(Triple("rIdLogo3", "MAIN CONTRACTOR", Pair(project.contractor, project.resolvedContractorLogo())))
                if (!project.subContractor.isNullOrBlank() || !project.resolvedSubContractorLogo().isNullOrBlank()) {
                    add(Triple("rIdLogo4", "SUB-CONTRACTOR", Pair(project.subContractor, project.resolvedSubContractorLogo())))
                }
            }

            data class EmbeddedLogo(
                val relId: String,
                val fileName: String,
                val mimeExt: String,
                val bytes: ByteArray,
                val emuW: Long,
                val emuH: Long
            )

            val mediaLogos = mutableMapOf<String, EmbeddedLogo>()
            logos.forEachIndexed { idx, (relId, _, nameAndUri) ->
                val bmp = decodeDataUriBitmap(nameAndUri.second)
                val rawBytes = decodeDataUriBytes(nameAndUri.second)
                if (bmp != null && rawBytes != null && bmp.width > 0 && bmp.height > 0) {
                    val isPng = nameAndUri.second?.contains("image/png", ignoreCase = true) == true
                    val ext = if (isPng) "png" else "jpg"
                    val maxW = 1_350_000L // ~1.5 inches in EMU
                    val maxH = 520_000L  // ~0.57 inches in EMU
                    val scale = minOf(maxW.toDouble() / bmp.width, maxH.toDouble() / bmp.height)
                    val ew = (bmp.width * scale).toLong().coerceAtLeast(180_000L)
                    val eh = (bmp.height * scale).toLong().coerceAtLeast(120_000L)
                    mediaLogos[relId] = EmbeddedLogo(
                        relId = relId,
                        fileName = "logo_${idx + 1}.$ext",
                        mimeExt = ext,
                        bytes = rawBytes,
                        emuW = ew,
                        emuH = eh
                    )
                }
                bmp?.recycle()
            }

            fun drawingParagraph(logo: EmbeddedLogo, docPrId: Int): String = """
                <w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"><wp:extent cx="${logo.emuW}" cy="${logo.emuH}"/><wp:docPr id="$docPrId" name="${logo.fileName}"/><a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:nvPicPr><pic:cNvPr id="$docPrId" name="${logo.fileName}"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="${logo.relId}"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="${logo.emuW}" cy="${logo.emuH}"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>
            """.trimIndent()

            fun textParagraph(text: String, bold: Boolean = false, sizeHalfPt: Int = 18, align: String = "left", colorHex: String = "111827"): String {
                val bTag = if (bold) "<w:b/>" else ""
                return """<w:p><w:pPr><w:jc w:val="$align"/><w:spacing w:before="20" w:after="20"/></w:pPr><w:r><w:rPr>$bTag<w:color w:val="$colorHex"/><w:sz w:val="$sizeHalfPt"/></w:rPr><w:t xml:space="preserve">${xmlEscape(text)}</w:t></w:r></w:p>"""
            }

            fun tableBordersXml(): String = """
                <w:tblBorders>
                  <w:top w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:left w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:bottom w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:right w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>
                  <w:insideH w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>
                  <w:insideV w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>
                </w:tblBorders>
            """.trimIndent()

            val metrics = FdtCalculations.computeDashboardMetrics(records)
            val flatRows = buildSummaryRegisterRows(records)
            val generatedDate = SimpleDateFormat("dd-MMM-yyyy HH:mm", Locale.US).format(Date())

            val docXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
                append("<w:body>")

                // 1. Dynamic 3- or 4-Logo Party Header Table
                val colW = 15600 / logos.size
                append("""<w:tbl><w:tblPr><w:tblW w:w="15600" w:type="dxa"/>${tableBordersXml()}</w:tblPr><w:tr>""")
                logos.forEachIndexed { idx, (relId, roleTitle, nameAndUri) ->
                    append("""<w:tc><w:tcPr><w:tcW w:w="$colW" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="F8FAFC"/></w:tcPr>""")
                    mediaLogos[relId]?.let { append(drawingParagraph(it, idx + 1)) }
                    append(textParagraph(roleTitle, bold = true, sizeHalfPt = 14, align = "center", colorHex = "475569"))
                    append(textParagraph(nameAndUri.first ?: "-", bold = true, sizeHalfPt = 18, align = "center", colorHex = "0F2747"))
                    append("</w:tc>")
                }
                append("</w:tr></w:tbl>")

                // 2. Title & Contract Metadata
                append(textParagraph("FIELD DENSITY TEST (FDT) REGISTER & QA/QC REPORT", bold = true, sizeHalfPt = 28, align = "center", colorHex = "0F2747"))
                append(textParagraph("${project.projectName}  •  ${reportType.title}${if (filterNote.isNotBlank()) " ($filterNote)" else ""}", bold = true, sizeHalfPt = 20, align = "center", colorHex = "1D4ED8"))
                append(
                    textParagraph(
                        "Contract No: ${project.contractNumber}  |  Location: ${project.location ?: "-"}  |  Duration: ${project.startDate ?: "-"} to ${project.completionDate ?: "-"}  |  Generated: $generatedDate",
                        bold = false,
                        sizeHalfPt = 16,
                        align = "center",
                        colorHex = "475569"
                    )
                )
                val docxTemplateNote = listOfNotNull(
                    project.consultantRequestTemplateFileName?.takeIf { it.isNotBlank() }?.let { "Sample Request Form: $it" },
                    project.consultantRequestTemplateNotes?.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (docxTemplateNote.isNotBlank()) {
                    append(
                        textParagraph(
                            "Consultant Request Format Notes: $docxTemplateNote",
                            bold = false,
                            sizeHalfPt = 14,
                            align = "center",
                            colorHex = "1E3A5F"
                        )
                    )
                }

                // 3. Executive Summary Table
                append("""<w:tbl><w:tblPr><w:tblW w:w="15600" w:type="dxa"/>${tableBordersXml()}</w:tblPr><w:tr>""")
                listOf(
                    "Total FDT Refs: ${metrics.totalFdtReferences}",
                    "Test Spots: ${metrics.totalIndividualTests}",
                    "PASS: ${metrics.totalPassTests} (${metrics.passPercentage}%)",
                    "FAIL: ${metrics.totalFailTests}",
                    "Pending Lab Reports: ${metrics.pendingLabReports}"
                ).forEach { summaryCell ->
                    append("""<w:tc><w:tcPr><w:tcW w:w="3120" w:type="dxa"/><w:shd w:val="clear" w:color="auto" w:fill="EFF6FF"/></w:tcPr>${textParagraph(summaryCell, bold = true, sizeHalfPt = 16, align = "center", colorHex = "0F2747")}</w:tc>""")
                }
                append("</w:tr></w:tbl>")
                append(textParagraph("1. SUMMARY OF FDT RESULTS (19-COLUMN REGISTER)", bold = true, sizeHalfPt = 20, colorHex = "0F2747"))

                // 4. 19-Column FDT Register Table
                append("""<w:tbl><w:tblPr><w:tblW w:w="15600" w:type="dxa"/>${tableBordersXml()}</w:tblPr>""")
                append("<w:tr>")
                TRIAL_TRENCH_SUMMARY_COLUMNS.forEach { hdr ->
                    append("""<w:tc><w:tcPr><w:shd w:val="clear" w:color="auto" w:fill="0F2747"/></w:tcPr>${textParagraph(hdr, bold = true, sizeHalfPt = 13, align = "center", colorHex = "FFFFFF")}</w:tc>""")
                }
                append("</w:tr>")
                flatRows.forEach { sRow ->
                    append("<w:tr>")
                    sRow.toCellList().forEachIndexed { cIdx, cellText ->
                        val bg = if (cIdx == 15 && sRow.isCompactionRed) "FEE2E2" else if (cIdx == 17 && cellText.equals("FAIL", true)) "FEE2E2" else "FFFFFF"
                        val fg = if ((cIdx == 15 && sRow.isCompactionRed) || (cIdx == 17 && cellText.equals("FAIL", true))) "B91C1C" else "111827"
                        append("""<w:tc><w:tcPr><w:shd w:val="clear" w:color="auto" w:fill="$bg"/></w:tcPr>${textParagraph(cellText, bold = cIdx == 17, sizeHalfPt = 13, align = if (cIdx == 5 || cIdx == 18) "left" else "center", colorHex = fg)}</w:tc>""")
                    }
                    append("</w:tr>")
                }
                append("</w:tbl>")

                // 5. Laboratory Report & Original Document Control Tracking Section
                append(textParagraph("2. LABORATORY & ORIGINAL DOCUMENT RECEIVING STATUS", bold = true, sizeHalfPt = 20, colorHex = "0F2747"))
                append("""<w:tbl><w:tblPr><w:tblW w:w="15600" w:type="dxa"/>${tableBordersXml()}</w:tblPr><w:tr>""")
                listOf(
                    "FDT Test No.", "Lab Report No.", "Laboratory", "Test Date", "Chainage",
                    "Soft Copy", "Soft Date", "Original Status", "Orig. Date",
                    "Received By", "Verification", "Overall Doc", "Pending Days"
                ).forEach { h ->
                    append("""<w:tc><w:tcPr><w:shd w:val="clear" w:color="auto" w:fill="1E3A5F"/></w:tcPr>${textParagraph(h, bold = true, sizeHalfPt = 13, align = "center", colorHex = "FFFFFF")}</w:tc>""")
                }
                append("</w:tr>")
                records.take(150).forEach { rec ->
                    append("<w:tr>")
                    val pendDays = FdtCalculations.computePendingDays(rec)
                    listOf(
                        rec.senderRefNumber,
                        rec.labReportNumber ?: "-",
                        rec.laboratoryName ?: "-",
                        rec.testingDate,
                        FdtCalculations.formatFullChainageOrTrench(rec.chainageFrom, rec.chainageTo, rec.resolvedLocation()),
                        rec.resolvedSoftCopyVisibility().label,
                        rec.softCopyReceivedDate ?: "-",
                        rec.resolvedOriginalVisibility().label,
                        rec.originalReceivedDate ?: "-",
                        rec.originalReceivedBy ?: "-",
                        rec.originalVerificationStatusEnum.label,
                        rec.resolvedOverallDocumentStatus().shortLabel,
                        "${pendDays}d"
                    ).forEachIndexed { idx, v ->
                        append("""<w:tc>${textParagraph(v, sizeHalfPt = 13, align = if (idx == 4) "left" else "center")}</w:tc>""")
                    }
                    append("</w:tr>")
                }
                append("</w:tbl>")

                // 6. 3-Party Sign-Off Section
                append(textParagraph("3. QA/QC APPROVAL SIGN-OFF", bold = true, sizeHalfPt = 20, colorHex = "0F2747"))
                append("""<w:tbl><w:tblPr><w:tblW w:w="15600" w:type="dxa"/>${tableBordersXml()}</w:tblPr><w:tr>""")
                listOf(
                    "Prepared By (Contractor QA/QC)" to (project.contractor ?: "Main Contractor"),
                    "Reviewed By (Consultant RE)" to (project.consultant ?: "Consultant"),
                    "Approved By (Client / Employer)" to (project.employer ?: "Client / Employer")
                ).forEach { (role, org) ->
                    append("""<w:tc><w:tcPr><w:tcW w:w="5200" w:type="dxa"/></w:tcPr>""")
                    append(textParagraph(role, bold = true, sizeHalfPt = 15, colorHex = "0F2747"))
                    append(textParagraph(org, bold = false, sizeHalfPt = 14, colorHex = "475569"))
                    append(textParagraph("Name: ________________________", sizeHalfPt = 14))
                    append(textParagraph("Sign & Date: ___________________", sizeHalfPt = 14))
                    append("</w:tc>")
                }
                append("</w:tr></w:tbl>")

                append("""<w:sectPr><w:pgSz w:w="16838" w:h="11906" w:orient="landscape"/><w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720"/></w:sectPr>""")
                append("</w:body></w:document>")
            }

            val hasPng = mediaLogos.values.any { it.mimeExt == "png" }
            val hasJpg = mediaLogos.values.any { it.mimeExt == "jpg" }
            val contentTypesXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                append("""<Default Extension="xml" ContentType="application/xml"/>""")
                if (hasPng) append("""<Default Extension="png" ContentType="image/png"/>""")
                if (hasJpg) append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
                append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
                append("</Types>")
            }
            val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            val docRelsXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                mediaLogos.values.forEach { logo ->
                    append("""<Relationship Id="${logo.relId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/${logo.fileName}"/>""")
                }
                append("</Relationships>")
            }

            ZipOutputStream(FileOutputStream(file)).use { zos ->
                fun writeEntry(name: String, bytes: ByteArray) {
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(bytes)
                    zos.closeEntry()
                }
                writeEntry("[Content_Types].xml", contentTypesXml.toByteArray(Charsets.UTF_8))
                writeEntry("_rels/.rels", rootRelsXml.toByteArray(Charsets.UTF_8))
                writeEntry("word/_rels/document.xml.rels", docRelsXml.toByteArray(Charsets.UTF_8))
                writeEntry("word/document.xml", docXml.toByteArray(Charsets.UTF_8))
                mediaLogos.values.forEach { logo ->
                    writeEntry("word/media/${logo.fileName}", logo.bytes)
                }
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeDataUriBytes(dataUri: String?): ByteArray? = runCatching {
        if (dataUri.isNullOrBlank()) return null
        val b64 = dataUri.substringAfter("base64,", "")
        if (b64.isBlank()) return null
        Base64.decode(b64, Base64.DEFAULT)
    }.getOrNull()

    private fun decodeDataUriBitmap(dataUri: String?): Bitmap? {
        val bytes = decodeDataUriBytes(dataUri) ?: return null
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
    }

    fun shareExportedFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String = "Share FDT Report",
        subject: String? = null
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!subject.isNullOrBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, subject)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun printPdfFile(
        context: Context,
        pdfFile: File,
        jobName: String = pdfFile.nameWithoutExtension
    ): Result<Unit> = runCatching {
        require(pdfFile.exists()) { "PDF file does not exist for printing." }
        val activity = context.findActivity()
        val hostContext = activity ?: context
        val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Print service is unavailable on this device.")
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    val dest = destination ?: error("No destination file descriptor")
                    pdfFile.inputStream().use { input ->
                        FileOutputStream(dest.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message ?: "Failed to write PDF print stream")
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    suspend fun writeFileToSafUri(context: Context, sourceFile: File, targetUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Unable to open target document for writing.")
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // --- Internal Parsing & OpenXML Helpers ---

    private fun parseCsvRows(context: Context, uri: Uri): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).use { reader ->
                reader.lineSequence().forEach { line ->
                    if (line.isNotBlank()) rows.add(parseCsvLine(line))
                }
            }
        }
        return rows
    }

    private fun parseCsvLine(line: String): List<String> {
        val cols = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    cols.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        cols.add(sb.toString())
        return cols
    }

    private fun parseXlsxRows(context: Context, uri: Uri): List<List<String>> {
        val sharedStrings = mutableListOf<String>()
        var sheetXml: ByteArray? = null

        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (name == "xl/sharedStrings.xml") {
                        val bytes = zis.readBytes()
                        sharedStrings.addAll(parseSharedStringsXml(bytes))
                    } else if (name == "xl/worksheets/sheet1.xml" ||
                        (sheetXml == null && name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))
                    ) {
                        sheetXml = zis.readBytes()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        val xml = sheetXml ?: return emptyList()
        return parseWorksheetXml(xml, sharedStrings)
    }

    private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        current.clear()
                    } else if (inSi && parser.name == "t") {
                        inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "t") inT = false
                    else if (parser.name == "si") {
                        list.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")

        var currentRow = mutableMapOf<Int, String>()
        var cellType = ""
        var cellColIndex = 0
        var inVal = false
        var inInlineT = false
        val textBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableMapOf()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        val ref = parser.getAttributeValue(null, "r") ?: ""
                        cellColIndex = columnRefToIndex(ref)
                    }
                    "v" -> {
                        inVal = true
                        textBuf.clear()
                    }
                    "t" -> {
                        inInlineT = true
                        textBuf.clear()
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inVal || inInlineT) textBuf.append(parser.text)
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> {
                        inVal = false
                        val raw = textBuf.toString()
                        val resolved = if (cellType == "s") {
                            raw.toIntOrNull()?.let { idx -> sharedStrings.getOrNull(idx) } ?: raw
                        } else raw
                        currentRow[cellColIndex] = resolved
                    }
                    "t" -> {
                        inInlineT = false
                        if (cellType == "inlineStr") {
                            currentRow[cellColIndex] = textBuf.toString()
                        }
                    }
                    "row" -> {
                        val maxCol = currentRow.keys.maxOrNull() ?: -1
                        if (maxCol >= 0) {
                            val rowList = MutableList(maxCol + 1) { idx -> currentRow[idx] ?: "" }
                            rows.add(rowList)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnRefToIndex(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        var idx = 0
        for (ch in letters) {
            idx = idx * 26 + (ch - 'A' + 1)
        }
        return (idx - 1).coerceAtLeast(0)
    }

    private fun detectHeaderRowIndex(rows: List<List<String>>): Int {
        val limit = rows.size.coerceAtMost(10)
        for (i in 0 until limit) {
            val joined = rows[i].joinToString(" ").lowercase()
            if (joined.contains("wir") || joined.contains("sender") || joined.contains("compaction") || joined.contains("mdd")) {
                return i
            }
        }
        return 0
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun writeMinimalXlsx(file: File, rows: List<List<Any?>>) {
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                cols.forEachIndexed { cIdx, v ->
                    val colRef = indexToColumnRef(cIdx) + rowNum
                    val strVal = v?.toString().orEmpty()
                    if (v is Number) {
                        append("""<c r="$colRef"><v>$strVal</v></c>""")
                    } else if (strVal.isNotEmpty()) {
                        append("""<c r="$colRef" t="inlineStr"><is><t>${xmlEscape(strVal)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="FDT Register" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            fun add(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            add("[Content_Types].xml", contentTypes)
            add("_rels/.rels", rootRels)
            add("xl/workbook.xml", workbook)
            add("xl/_rels/workbook.xml.rels", workbookRels)
            add("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun indexToColumnRef(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
