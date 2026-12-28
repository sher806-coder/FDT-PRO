package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.domain.FdtCalculations
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.WirEntry
import com.example.model.WirStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class AiParsedFdtBatch(
    val records: List<FdtRecord>,
    val skippedBlankCount: Int,
    val notes: String
)

data class ScannedProjectSpecification(
    val sourceFileName: String,
    val defaultCompactionPct: Double? = null,
    val layerCriteria: Map<String, Double> = emptyMap(),
    val summaryNotes: String = "",
    val testingFrequencyNote: String? = null,
    val moistureToleranceNote: String? = null,
    val liftThicknessNote: String? = null
)

data class ScannedFdtRequestPage(
    val projectName: String? = null,
    val contractNumber: String? = null,
    val contractorRefNumber: String? = null,
    val testingDate: String? = null,
    val wirNumber: String? = null,
    val senderRefNumber: String? = null,
    val packageName: String? = null,
    val roadStructure: String? = null,
    val testLocation: String? = null,
    val chainageFrom: String? = null,
    val chainageTo: String? = null,
    val side: String? = null,
    val zone: String? = null,
    val sheetNo: String? = null,
    val trenchNo: String? = null,
    val layerReference: String? = null,
    val layerRefNo: String? = null,
    val layerThicknessMm: Double? = null,
    val mdd: Double? = null,
    val omc: Double? = null,
    val specRequiredPct: Double? = null,
    val requiredTests: Int? = null,
    val remarks: String? = null,
    val spots: List<FdtTestSpot> = emptyList(),
    val confidenceScore: Double? = null,
    val uncertainFields: List<String> = emptyList()
)

data class ScannedLabReport(
    val reportNumber: String? = null,
    val wirNumber: String? = null,
    val senderRefNumber: String? = null,
    val projectName: String? = null,
    val reportDate: String? = null,
    val location: String? = null,
    val layerReference: String? = null,
    val layerRefNo: String? = null,
    val mdd: Double? = null,
    val omc: Double? = null,
    val wetDensity: Double? = null,
    val moistureContentPct: Double? = null,
    val fieldDensity: Double? = null,
    val compactionPct: Double? = null,
    val result: String? = null,
    val recommendedStatus: String = "RECEIVED",
    val notes: String? = null,
    val confidenceScore: Double? = null,
    val uncertainFields: List<String> = emptyList(),
    val sourceFileName: String? = null
)

data class AiCorrectiveActionAdvice(
    val likelyRootCause: String,
    val moistureDiagnosis: String,
    val ncrRiskLevel: String,
    val recommendedAction: String,
    val retestPlan: String,
    val suggestedRemarks: String,
    val confidenceNote: String
)

data class FailingSpotDiagnostic(
    val spotLabel: String,
    val compactionPct: Double?,
    val requiredPct: Double?,
    val compactionShortfall: Double?,
    val moisturePct: Double?,
    val omcPct: Double?,
    val moistureDeltaVsOmc: Double?,
    val moistureStatus: String
)

data class CorrectiveActionDiagnosticContext(
    val targetRef: String,
    val layerLabel: String,
    val locationLabel: String,
    val requiredPct: Double?,
    val omcPct: Double?,
    val failingSpotDiagnostics: List<FailingSpotDiagnostic>,
    val repeatedSiblingFailureRefs: List<String>,
    val specSummary: String?,
    val promptSummary: String
)

class AiAssistantRepository {

    private val chatModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val fdtImportSchema = Schema.obj(
        properties = mapOf(
            "skippedBlankRows" to Schema.integer("Count of empty or blank template rows ignored"),
            "notes" to Schema.string("Summary of extraction confidence or anomalies"),
            "records" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "serialNumber" to Schema.integer("Serial number if visible"),
                        "testingDate" to Schema.string("Testing date normalized as YYYY-MM-DD or original string"),
                        "wirNumber" to Schema.string("WIR number"),
                        "senderRefNumber" to Schema.string("Sender's FDT Reference Number e.g. GTL-EW-FDT-1539"),
                        "packageName" to Schema.string("Construction package"),
                        "roadStructure" to Schema.string("Road or structure name"),
                        "locationDisplay" to Schema.string("Chainage range or location"),
                        "side" to Schema.string("LHS, RHS, LHS & RHS, or N/A"),
                        "requiredTests" to Schema.integer("Required number of tests"),
                        "layerReference" to Schema.string("Layer type e.g. Embankment, Formation, Emb FDN, Backfilling"),
                        "layerRefNo" to Schema.string("Layer reference number"),
                        "layerThicknessMm" to Schema.double("Layer thickness in mm"),
                        "mdd" to Schema.double("Maximum Dry Density"),
                        "omc" to Schema.double("Optimum Moisture Content"),
                        "testCategory" to Schema.enumeration(listOf("REGULAR", "RETEST", "DEEP_TEST")),
                        "remarks" to Schema.string("Remarks including RETEST or DEEP TEST notes"),
                        "spots" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "spotChainage" to Schema.string("Spot chainage"),
                                    "spotPosition" to Schema.string("Position L, C, R, LHS, RHS"),
                                    "compactionPct" to Schema.double("Compaction percentage"),
                                    "result" to Schema.enumeration(listOf("PASS", "FAIL", "PENDING", "CANCELLED")),
                                    "remarks" to Schema.string("Spot remarks")
                                ),
                                optionalProperties = listOf("spotPosition", "compactionPct", "remarks")
                            )
                        )
                    ),
                    optionalProperties = listOf(
                        "serialNumber", "wirNumber", "packageName", "roadStructure",
                        "locationDisplay", "side", "requiredTests", "layerReference",
                        "layerRefNo", "layerThicknessMm", "mdd", "omc", "testCategory", "remarks"
                    )
                )
            )
        ),
        optionalProperties = listOf("skippedBlankRows", "notes")
    )

    private val wirScanSchema = Schema.obj(
        properties = mapOf(
            "entries" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "wirNumber" to Schema.string("WIR reference number"),
                        "packageName" to Schema.string("Package"),
                        "roadStructure" to Schema.string("Road or structure"),
                        "location" to Schema.string("Chainage or location"),
                        "materialCategory" to Schema.enumeration(
                            listOf(
                                "Existing Material",
                                "Excavated Material",
                                "Imported Fill / Embankment",
                                "Structural Fill",
                                "Backfilling",
                                "Subbase",
                                "Road Base",
                                "Wet Mix Road Base",
                                "Other Non-FDT"
                            )
                        ),
                        "fdtRequired" to Schema.boolean("True if compaction/FDT testing applies to this WIR"),
                        "notes" to Schema.string("Reasoning or scope note")
                    ),
                    optionalProperties = listOf("packageName", "roadStructure", "location", "notes")
                )
            )
        )
    )

    private val specScanSchema = Schema.obj(
        properties = mapOf(
            "defaultCompactionPct" to Schema.double("General/default minimum compaction percentage (e.g. 95.0) if stated"),
            "layerCriteria" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "layerName" to Schema.string("Civil earthworks layer name e.g. Embankment, Subgrade, Formation, Backfilling, Subbase, Road Base"),
                        "minCompactionPct" to Schema.double("Minimum required compaction % for this layer e.g. 95.0 or 98.0")
                    )
                )
            ),
            "testingFrequencyNote" to Schema.string("Required FDT testing frequency e.g. 1 test per 500 m2 or per 100 m per layer"),
            "moistureToleranceNote" to Schema.string("Allowable moisture tolerance relative to OMC e.g. +/- 2% of OMC"),
            "liftThicknessNote" to Schema.string("Maximum compacted lift/layer thickness requirement in mm"),
            "summaryNotes" to Schema.string("Concise civil QA/QC summary of extracted specification clauses")
        ),
        optionalProperties = listOf(
            "defaultCompactionPct",
            "testingFrequencyNote",
            "moistureToleranceNote",
            "liftThicknessNote"
        )
    )

    private val fdtRequestPageSchema = Schema.obj(
        properties = mapOf(
            "projectName" to Schema.string("Project title if printed on the WIR/request header"),
            "contractNumber" to Schema.string("Contract number if visible"),
            "contractorRefNumber" to Schema.string("Contractor internal reference number if different from sender ref"),
            "testingDate" to Schema.string("Testing date normalized as YYYY-MM-DD if visible"),
            "wirNumber" to Schema.string("ITR No: or Work Inspection Request (WIR) reference number e.g. WIR-2025-0147 or GI-0011"),
            "senderRefNumber" to Schema.string("Request No: or Sender's FDT Reference e.g. ISTL-130626-552-1"),
            "packageName" to Schema.string("Construction package name"),
            "roadStructure" to Schema.string("Location /Road No: or road/structure description"),
            "testLocation" to Schema.string("Location or chainage description"),
            "chainageFrom" to Schema.string("Start chainage e.g. 10+100"),
            "chainageTo" to Schema.string("End chainage e.g. 10+300"),
            "side" to Schema.string("Offset or side e.g. LHS, RHS, Both, CL, LHS & RHS, or N/A"),
            "zone" to Schema.string("Zone designation e.g. Zone-06(3B) or Zone 01(3B1)"),
            "sheetNo" to Schema.string("Drawing or Sheet No: e.g. Sheet-09"),
            "trenchNo" to Schema.string("Total Chainage / Trial Trench No e.g. TT-3B1-175A or Location-08"),
            "layerReference" to Schema.string("Layer description or lift e.g. Embankment, Subgrade, Backfilling, 3rd, 5th Final, SB"),
            "layerRefNo" to Schema.string("Layer number or lift number e.g. L1, EMB-L14"),
            "layerThicknessMm" to Schema.double("Layer thickness in millimeters"),
            "mdd" to Schema.double("Maximum Dry Density in g/cc"),
            "omc" to Schema.double("Optimum Moisture Content in %"),
            "specRequiredPct" to Schema.double("SPEC. REQ. minimum compaction % e.g. 95.0 or 98.0"),
            "requiredTests" to Schema.integer("Requested or required number of FDT spots"),
            "remarks" to Schema.string("Inspector notes or request remarks"),
            "confidenceScore" to Schema.double("Extraction confidence from 0.0 to 1.0"),
            "uncertainFields" to Schema.array(Schema.string("Field names whose handwriting or print was faint or uncertain")),
            "spots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "testNo" to Schema.integer("Test No integer for this spot e.g. 1, 2"),
                        "spotChainage" to Schema.string("Test spot Chainage or location"),
                        "spotPosition" to Schema.string("Offset or position CL, L, C, R, LHS, RHS"),
                        "trenchNo" to Schema.string("Trial Trench No if spot-specific"),
                        "zone" to Schema.string("Zone if spot-specific"),
                        "sheetNo" to Schema.string("Sheet No if spot-specific"),
                        "wetDensity" to Schema.double("Field wet density in g/cc if shown"),
                        "sandWeightGrams" to Schema.double("Weight of sand in hole / sand used in grams if shown"),
                        "moistureContentPct" to Schema.double("Field moisture content in % if shown"),
                        "fieldDryDensity" to Schema.double("Field dry density in g/cc if shown"),
                        "compactionPct" to Schema.double("Compaction percentage if shown"),
                        "remarks" to Schema.string("Spot note")
                    ),
                    optionalProperties = listOf(
                        "testNo", "spotPosition", "trenchNo", "zone", "sheetNo",
                        "wetDensity", "sandWeightGrams", "moistureContentPct",
                        "fieldDryDensity", "compactionPct", "remarks"
                    )
                )
            )
        ),
        optionalProperties = listOf(
            "projectName", "contractNumber", "contractorRefNumber",
            "testingDate", "wirNumber", "senderRefNumber", "packageName", "roadStructure",
            "testLocation", "chainageFrom", "chainageTo", "side", "zone", "sheetNo", "trenchNo",
            "layerReference", "layerRefNo", "layerThicknessMm", "mdd", "omc", "specRequiredPct",
            "requiredTests", "remarks", "confidenceScore", "uncertainFields"
        )
    )

    private val labReportSchema = Schema.obj(
        properties = mapOf(
            "reportNumber" to Schema.string("Laboratory report reference number e.g. LAB-2025-1187"),
            "wirNumber" to Schema.string("Referenced WIR or ITR number e.g. WIR-2025-0147"),
            "senderRefNumber" to Schema.string("Referenced FDT / Request No e.g. GTL-EW-FDT-1539"),
            "projectName" to Schema.string("Project name on the laboratory sheet"),
            "reportDate" to Schema.string("Report issue or test date formatted as YYYY-MM-DD"),
            "location" to Schema.string("Chainage, station, or test location"),
            "layerReference" to Schema.string("Layer type or material description"),
            "layerRefNo" to Schema.string("Layer number e.g. L1"),
            "mdd" to Schema.double("Maximum Dry Density in g/cc or Mg/m3"),
            "omc" to Schema.double("Optimum Moisture Content in %"),
            "wetDensity" to Schema.double("Field Wet / Bulk Density in g/cc or Mg/m3 if shown"),
            "moistureContentPct" to Schema.double("Field Moisture Content in % if shown"),
            "fieldDensity" to Schema.double("Field Dry Density or Dry Density in g/cc or Mg/m3"),
            "compactionPct" to Schema.double("Achieved relative compaction %"),
            "result" to Schema.enumeration(listOf("PASS", "FAIL", "PENDING")),
            "recommendedStatus" to Schema.enumeration(listOf("RECEIVED", "UNDER_REVIEW", "APPROVED", "REJECTED")),
            "notes" to Schema.string("Lab observations, stamp text e.g. APPROVED, or remarks"),
            "confidenceScore" to Schema.double("Extraction confidence from 0.0 to 1.0"),
            "uncertainFields" to Schema.array(Schema.string("Field names with uncertain OCR values"))
        ),
        optionalProperties = listOf(
            "reportNumber", "wirNumber", "senderRefNumber", "projectName", "reportDate",
            "location", "layerReference", "layerRefNo", "mdd", "omc", "wetDensity",
            "moistureContentPct", "fieldDensity", "compactionPct", "result",
            "recommendedStatus", "notes", "confidenceScore", "uncertainFields"
        )
    )

    private val fdtImportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = fdtImportSchema
            }
        )
    }

    private val wirScanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = wirScanSchema
            }
        )
    }

    private val specScanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = specScanSchema
            }
        )
    }

    private val fdtRequestModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = fdtRequestPageSchema
            }
        )
    }

    private val labReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = labReportSchema
            }
        )
    }

    private val correctiveActionSchema = Schema.obj(
        properties = mapOf(
            "likelyRootCause" to Schema.string("Likely geotechnical root cause grounded in the compaction shortfall, moisture delta vs OMC, and repeat history"),
            "moistureDiagnosis" to Schema.string("Short moisture condition summary (e.g., DRY of OMC by -3.2%, WET of OMC by +2.8%, Near OMC ±2.0%, or missing data)"),
            "ncrRiskLevel" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH"),
                description = "NCR escalation risk level: LOW, MEDIUM, or HIGH"
            ),
            "recommendedAction" to Schema.string("Concrete field corrective action plan for the site/contractor team"),
            "retestPlan" to Schema.string("Recommended retest locations, spot count, and verification conditions"),
            "suggestedRemarks" to Schema.string("Concise register remarks line ready to save with the record"),
            "confidenceNote" to Schema.string("Note flagging missing inputs such as OMC, moisture content, spec threshold, or lab verification")
        )
    )

    private fun correctiveActionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = correctiveActionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryCorrectiveActionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = correctiveActionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCorrectiveActionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = correctiveActionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamAssistantAnswer(
        question: String,
        project: FdtProject?,
        records: List<FdtRecord>,
        wirEntries: List<WirEntry>
    ): Flow<String> = flow {
        val contextBlock = buildGroundedContext(project, records, wirEntries)
        val prompt = """
            You are FDT Pro Assistant, an expert Civil Engineering QA/QC Analyst.
            Answer strictly using ONLY the verified database records below. Never invent numbers, FDT references, chainages, or thresholds not present in the context. If data is missing or unconfigured, state that clearly.

            $contextBlock

            USER QUESTION:
            $question
        """.trimIndent()

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                chatModel.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("AI Assistant returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI stream timed out", e)
            throw IllegalStateException("Request timed out after 60 seconds. Please retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI stream failed", e)
            throw e
        }
    }

    suspend fun extractFdtFromPdfOrImage(
        context: Context,
        uri: Uri,
        mimeType: String,
        project: FdtProject
    ): Result<AiParsedFdtBatch> = withContext(Dispatchers.IO) {
        try {
            val bitmaps = loadBitmapsFromUri(context, uri, mimeType, maxPages = 6)
            require(bitmaps.isNotEmpty()) { "Could not render any pages or image content from the selected file." }

            val threshold = project.defaultAcceptanceCriteria
            val promptText = """
                Extract Field Density Test (FDT) register entries from the attached register pages/image.
                Rules:
                1. Group child test spots under their parent FDT reference (matching Sender's Ref No).
                2. Ignore empty template rows or rows with only a serial number and no testing date, WIR, or compaction result. Count skipped blank rows in skippedBlankRows.
                3. Never convert a blank row or OCR artifact into a FAIL result.
                4. Detect RETEST or DEEP TEST from remarks or reference labels.
                5. Format dates as YYYY-MM-DD when possible.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                fdtImportModel.generateContent(
                    content {
                        text(promptText)
                        bitmaps.forEach { bmp -> image(bmp) }
                    }
                )
            }
            bitmaps.forEach { it.recycle() }

            val rawJson = response.text?.takeIf { it.isNotBlank() }
                ?: error("Model returned empty extraction JSON.")
            val root = JSONObject(rawJson)
            val skippedBlanks = root.optInt("skippedBlankRows", 0)
            val notes = root.optString("notes", "")
            val arr = root.optJSONArray("records") ?: JSONArray()

            val parsed = mutableListOf<FdtRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val senderRef = obj.optString("senderRefNumber", "").trim()
                val date = obj.optString("testingDate", "").trim()
                if (senderRef.isBlank() && date.isBlank()) continue

                val spotsArr = obj.optJSONArray("spots") ?: JSONArray()
                val spots = mutableListOf<FdtTestSpot>()
                for (j in 0 until spotsArr.length()) {
                    val sObj = spotsArr.optJSONObject(j) ?: continue
                    val comp = if (sObj.has("compactionPct") && !sObj.isNull("compactionPct")) {
                        FdtCalculations.validPositiveDoubleOrNull(sObj.optDouble("compactionPct"))
                    } else null
                    val rawRes = FdtResult.fromRaw(sObj.optString("result", "PENDING"))
                    val layerRef = obj.optString("layerReference", "")
                    val layerThreshold = FdtCalculations.resolveAcceptanceThreshold(project, layerRef) ?: threshold
                    val (evalRes, manual) = if (comp != null && layerThreshold != null) {
                        FdtCalculations.evaluateSpotResult(comp, layerThreshold, rawRes)
                    } else {
                        rawRes to (layerThreshold == null && (rawRes == FdtResult.PASS || rawRes == FdtResult.FAIL))
                    }
                    spots.add(
                        FdtTestSpot(
                            spotChainage = sObj.optString("spotChainage", ""),
                            spotPosition = sObj.optString("spotPosition", "L").ifBlank { "L" },
                            compactionPct = comp,
                            result = evalRes.name,
                            manualAssessed = manual,
                            remarks = sObj.optString("remarks", "")
                        )
                    )
                }

                val reqTests = obj.optInt("requiredTests", spots.size.coerceAtLeast(1)).coerceAtLeast(1)
                val cat = FdtTestCategory.fromRaw(obj.optString("testCategory", "REGULAR"))
                val layerRef = obj.optString("layerReference", "")
                val effThreshold = FdtCalculations.resolveAcceptanceThreshold(project, layerRef) ?: threshold
                val overall = FdtCalculations.evaluateOverallResult(
                    spots = spots,
                    requiredTests = reqTests,
                    status = FdtStatus.SAVED,
                    hasConfiguredCriteria = effThreshold != null
                )

                parsed.add(
                    FdtRecord(
                        projectId = project.id,
                        serialNumber = obj.optLong("serialNumber", (i + 1).toLong()),
                        testingDate = date.ifBlank { "Unknown" },
                        wirNumber = obj.optString("wirNumber", "").ifBlank { null },
                        senderRefNumber = senderRef.ifBlank { "IMP-${i + 1}" },
                        packageName = obj.optString("packageName", "").ifBlank { null },
                        roadStructure = obj.optString("roadStructure", "").ifBlank { null },
                        locationDisplay = obj.optString("locationDisplay", "").ifBlank { null },
                        side = obj.optString("side", "").ifBlank { null },
                        requiredTests = reqTests.toLong(),
                        totalTestsDone = spots.size.toLong(),
                        layerRefNo = obj.optString("layerRefNo", "").ifBlank { null },
                        layerReference = layerRef.ifBlank { null },
                        layerThicknessMm = if (obj.has("layerThicknessMm") && !obj.isNull("layerThicknessMm")) obj.optDouble("layerThicknessMm") else null,
                        mdd = if (obj.has("mdd") && !obj.isNull("mdd")) obj.optDouble("mdd") else null,
                        omc = if (obj.has("omc") && !obj.isNull("omc")) obj.optDouble("omc") else null,
                        acceptanceThreshold = effThreshold,
                        hasConfiguredCriteria = effThreshold != null,
                        overallResult = overall.name,
                        testCategory = cat.name,
                        status = FdtStatus.SAVED.name,
                        remarks = obj.optString("remarks", "").ifBlank { null },
                        spots = spots
                    )
                )
            }

            Result.success(AiParsedFdtBatch(parsed, skippedBlanks, notes))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "PDF/Image FDT extraction timed out", e)
            Result.failure(IllegalStateException("Extraction timed out after 60s. Try a smaller file or CSV/XLSX."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "PDF/Image FDT extraction failed", e)
            Result.failure(e)
        }
    }

    suspend fun scanWirRegister(
        context: Context,
        uri: Uri,
        mimeType: String,
        tabularTextFallback: String?,
        project: FdtProject
    ): Result<List<WirEntry>> = withContext(Dispatchers.IO) {
        try {
            val bitmaps = if (tabularTextFallback.isNullOrBlank()) {
                loadBitmapsFromUri(context, uri, mimeType, maxPages = 6)
            } else emptyList()

            val promptText = """
                Scan this Civil Engineering Work Inspection Request (WIR) register and identify every WIR entry.
                Classify each item's materialCategory into:
                Existing Material, Excavated Material, Imported Fill / Embankment, Structural Fill, Backfilling, Subbase, Road Base, Wet Mix Road Base, or Other Non-FDT.
                Set fdtRequired = true for all earthworks, embankment, subgrade, fill, backfilling, subbase, road base, and wet mix road base works requiring Field Density Testing.
                ${if (!tabularTextFallback.isNullOrBlank()) "\nREGISTER DATA:\n${tabularTextFallback.take(30000)}" else ""}
            """.trimIndent()

            val response = withTimeout(60_000L) {
                wirScanModel.generateContent(
                    content {
                        text(promptText)
                        bitmaps.forEach { image(it) }
                    }
                )
            }
            bitmaps.forEach { it.recycle() }

            val root = JSONObject(response.text ?: "{}")
            val arr = root.optJSONArray("entries") ?: JSONArray()
            val results = mutableListOf<WirEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val wirNo = obj.optString("wirNumber", "").trim()
                if (wirNo.isBlank()) continue
                val fdtReq = obj.optBoolean("fdtRequired", true)
                results.add(
                    WirEntry(
                        projectId = project.id,
                        wirNumber = wirNo,
                        packageName = obj.optString("packageName", "").ifBlank { null },
                        roadStructure = obj.optString("roadStructure", "").ifBlank { null },
                        location = obj.optString("location", "").ifBlank { null },
                        materialCategory = obj.optString("materialCategory", "Imported Fill / Embankment"),
                        fdtRequired = fdtReq,
                        status = if (fdtReq) WirStatus.PENDING_FDT.name else WirStatus.NOT_REQUIRED.name,
                        notes = obj.optString("notes", "").ifBlank { null }
                    )
                )
            }
            Result.success(results)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "WIR scan timed out", e)
            Result.failure(IllegalStateException("WIR scan timed out after 60s."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "WIR scan failed", e)
            Result.failure(e)
        }
    }

    suspend fun scanProjectSpecification(
        context: Context,
        uri: Uri,
        mimeType: String,
        project: FdtProject
    ): Result<ScannedProjectSpecification> = withContext(Dispatchers.IO) {
        val fileName = ImportExportManager.resolveFileName(context, uri)
        val isTextDoc = mimeType.startsWith("text/", ignoreCase = true) ||
            fileName.endsWith(".txt", ignoreCase = true) ||
            fileName.endsWith(".csv", ignoreCase = true)

        var bitmaps: List<Bitmap> = emptyList()
        try {
            val textPayload = if (isTextDoc) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    reader.readText().take(30000)
                }
            } else null

            bitmaps = if (textPayload.isNullOrBlank()) {
                loadBitmapsFromUri(context, uri, mimeType, maxPages = 8)
            } else emptyList()

            require(!textPayload.isNullOrBlank() || bitmaps.isNotEmpty()) {
                "Could not read specification content from $fileName."
            }

            val promptText = """
                Scan this Civil Engineering Project Specification document for Field Density Test (FDT) and earthworks compaction requirements.
                Active project: ${project.projectName} (${project.contractNumber}).
                Known layer types: ${project.layerOptions.joinToString(", ")}.
                Extract:
                1. defaultCompactionPct (overall/default minimum relative compaction %, e.g. 95.0)
                2. layerCriteria (exact minimum compaction % per layer such as Embankment, Subgrade, Formation, Emb FDN, Backfilling, Subbase, Road Base, Wet Mix Road Base)
                3. testingFrequencyNote (e.g., tests per m2 / linear meter / lift)
                4. moistureToleranceNote (allowable OMC deviation %)
                5. liftThicknessNote (max compacted thickness mm)
                6. summaryNotes (concise civil QA/QC summary)
                Only report criteria explicitly stated in the document.
                ${if (!textPayload.isNullOrBlank()) "\nSPECIFICATION TEXT:\n$textPayload" else ""}
            """.trimIndent()

            val response = withTimeout(60_000L) {
                specScanModel.generateContent(
                    content {
                        text(promptText)
                        bitmaps.forEach { image(it) }
                    }
                )
            }
            val rawJson = response.text?.takeIf { it.isNotBlank() }
                ?: error("Model returned empty specification extraction JSON.")
            Result.success(parseScannedSpecificationJson(rawJson, fileName))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Specification scan timed out", e)
            Result.failure(IllegalStateException("Specification scan timed out after 60s. Try a smaller PDF or excerpt."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Specification scan failed", e)
            Result.failure(e)
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun scanFdtRequestPage(
        context: Context,
        project: FdtProject?,
        uri: Uri? = null,
        mimeType: String? = null,
        capturedPhotoDataUri: String? = null
    ): Result<ScannedFdtRequestPage> = withContext(Dispatchers.IO) {
        var bitmaps: List<Bitmap> = emptyList()
        try {
            bitmaps = when {
                !capturedPhotoDataUri.isNullOrBlank() -> listOfNotNull(decodeDataUriBitmap(capturedPhotoDataUri))
                uri != null -> loadBitmapsFromUri(context, uri, mimeType ?: "image/*", maxPages = 4)
                else -> emptyList()
            }
            require(bitmaps.isNotEmpty()) {
                "Could not load image or PDF pages from the FDT request sheet."
            }

            val projectHint = project?.let {
                "Project: ${it.projectName} (${it.contractNumber}). Packages: ${it.packageOptions.joinToString()}. Roads: ${it.roadOptions.joinToString()}. Layers: ${it.layerOptions.joinToString()}. Sides: ${it.sideOptions.joinToString()}."
            }.orEmpty()

            val promptText = """
                Scan this Civil Engineering Field Density Test (FDT) Request / WIR Inspection Sheet and extract only verified visible fields.
                $projectHint
                STRICT RULES:
                1. Never invent missing information. Leave unreadable or absent fields null.
                2. List any faint or uncertain field names in uncertainFields and estimate overall extraction confidenceScore (0.0 to 1.0).
                3. Extract: projectName, contractNumber, contractorRefNumber, senderRefNumber (Request No), wirNumber (ITR/WIR No), testingDate (YYYY-MM-DD), packageName, roadStructure, testLocation, chainageFrom, chainageTo, side (LHS/RHS/Both/CL), zone, sheetNo, trenchNo, layerReference, layerRefNo, layerThicknessMm, mdd, omc, specRequiredPct, requiredTests, remarks, and spots.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                fdtRequestModel.generateContent(
                    content {
                        text(promptText)
                        bitmaps.forEach { image(it) }
                    }
                )
            }
            val rawJson = response.text?.takeIf { it.isNotBlank() }
                ?: error("Model returned empty FDT request extraction JSON.")
            Result.success(parseScannedFdtRequestJson(rawJson, project))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "FDT request scan timed out", e)
            Result.failure(IllegalStateException("FDT request scan timed out after 60s. Please retry with a clearer photo."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "FDT request scan failed", e)
            Result.failure(e)
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun scanLabReport(
        context: Context,
        project: FdtProject?,
        uri: Uri? = null,
        mimeType: String? = null,
        capturedPhotoDataUri: String? = null
    ): Result<ScannedLabReport> = withContext(Dispatchers.IO) {
        var bitmaps: List<Bitmap> = emptyList()
        try {
            bitmaps = when {
                !capturedPhotoDataUri.isNullOrBlank() -> listOfNotNull(decodeDataUriBitmap(capturedPhotoDataUri))
                uri != null -> loadBitmapsFromUri(context, uri, mimeType ?: "image/*", maxPages = 6)
                else -> emptyList()
            }
            require(bitmaps.isNotEmpty()) {
                "Could not read image or PDF pages from the laboratory report."
            }

            val projectHint = project?.let {
                "Active Project: ${it.projectName} (${it.contractNumber})."
            }.orEmpty()

            val promptText = """
                Scan this Geotechnical Laboratory Field Density Test Report PDF/image using OCR.
                $projectHint
                STRICT RULES:
                1. Never invent missing information. Leave unreadable or absent fields null.
                2. Extract: reportNumber (Lab Report No), wirNumber (WIR No), senderRefNumber (FDT Request No if present), projectName, reportDate (YYYY-MM-DD if clear), location, layerReference, layerRefNo, mdd, omc, wetDensity, moistureContentPct, fieldDensity (dry density), compactionPct, result (PASS/FAIL/PENDING), recommendedStatus (APPROVED if stamped/signed approved, REJECTED if stamped rejected, UNDER_REVIEW if provisional, else RECEIVED), notes, confidenceScore (0.0-1.0), and uncertainFields.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                labReportModel.generateContent(
                    content {
                        text(promptText)
                        bitmaps.forEach { image(it) }
                    }
                )
            }
            val rawJson = response.text?.takeIf { it.isNotBlank() }
                ?: error("Model returned empty laboratory report extraction JSON.")
            Result.success(parseScannedLabReportJson(rawJson, project))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Lab report scan timed out", e)
            Result.failure(IllegalStateException("Laboratory report scan timed out after 60s. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Lab report scan failed", e)
            Result.failure(e)
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    internal fun parseScannedSpecificationJson(
        rawJson: String,
        sourceFileName: String
    ): ScannedProjectSpecification {
        val root = JSONObject(rawJson)
        val defaultPct = root.optDoubleOrNull("defaultCompactionPct")
            ?.takeIf { it in 50.0..115.0 }

        val layerMap = linkedMapOf<String, Double>()
        val layersArr = root.optJSONArray("layerCriteria") ?: JSONArray()
        for (i in 0 until layersArr.length()) {
            val item = layersArr.optJSONObject(i) ?: continue
            val name = item.optString("layerName", "").trim()
            val pct = item.optDoubleOrNull("minCompactionPct")?.takeIf { it in 50.0..115.0 }
            if (name.isNotBlank() && pct != null) {
                layerMap[name] = pct
            }
        }

        return ScannedProjectSpecification(
            sourceFileName = sourceFileName,
            defaultCompactionPct = defaultPct,
            layerCriteria = layerMap,
            summaryNotes = root.optString("summaryNotes", "").trim(),
            testingFrequencyNote = root.optNonBlankString("testingFrequencyNote"),
            moistureToleranceNote = root.optNonBlankString("moistureToleranceNote"),
            liftThicknessNote = root.optNonBlankString("liftThicknessNote")
        )
    }

    internal fun parseScannedFdtRequestJson(
        rawJson: String,
        project: FdtProject?
    ): ScannedFdtRequestPage {
        val root = JSONObject(rawJson)
        val layerRef = root.optNonBlankString("layerReference")
        val rootSpecPct = root.optDoubleOrNull("specRequiredPct")?.takeIf { it in 50.0..115.0 }
        val threshold = FdtCalculations.resolveAcceptanceThreshold(project, layerRef) ?: rootSpecPct
        val parentMdd = FdtCalculations.validPositiveDoubleOrNull(root.optDoubleOrNull("mdd"))
        val parentZone = root.optNonBlankString("zone").orEmpty()
        val parentSheetNo = root.optNonBlankString("sheetNo").orEmpty()
        val parentTrenchNo = root.optNonBlankString("trenchNo").orEmpty()

        val spotsArr = root.optJSONArray("spots") ?: JSONArray()
        val parsedSpots = mutableListOf<FdtTestSpot>()
        for (i in 0 until spotsArr.length()) {
            val sObj = spotsArr.optJSONObject(i) ?: continue
            val spotCh = sObj.optString("spotChainage", "").trim()
            val pos = sObj.optString("spotPosition", "CL").trim().ifBlank { "CL" }
            val wet = FdtCalculations.validPositiveDoubleOrNull(sObj.optDoubleOrNull("wetDensity"))
            val sandWt = FdtCalculations.validPositiveDoubleOrNull(sObj.optDoubleOrNull("sandWeightGrams"))
            val moist = sObj.optDoubleOrNull("moistureContentPct")?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
            val rawFdd = FdtCalculations.validPositiveDoubleOrNull(sObj.optDoubleOrNull("fieldDryDensity"))
            val effFdd = rawFdd ?: FdtCalculations.calculateDryDensity(wet, moist)
            val rawComp = FdtCalculations.validPositiveDoubleOrNull(sObj.optDoubleOrNull("compactionPct"))
            val effComp = rawComp ?: FdtCalculations.calculateCompactionPct(effFdd, parentMdd)
            val sZone = sObj.optNonBlankString("zone") ?: parentZone
            val sSheet = sObj.optNonBlankString("sheetNo") ?: parentSheetNo
            val sTrench = sObj.optNonBlankString("trenchNo") ?: parentTrenchNo
            val sTestNo = if (sObj.has("testNo") && !sObj.isNull("testNo")) {
                sObj.optInt("testNo", i + 1).takeIf { it > 0 }
            } else i + 1
            val remarks = sObj.optString("remarks", "").trim()

            if (spotCh.isBlank() && wet == null && sandWt == null && moist == null && effFdd == null && effComp == null && remarks.isBlank()) {
                continue
            }
            val (evalRes, manual) = FdtCalculations.evaluateSpotResult(effComp, threshold, FdtResult.PENDING)
            parsedSpots.add(
                FdtTestSpot(
                    spotChainage = spotCh,
                    spotPosition = pos,
                    wetDensity = wet,
                    moistureContentPct = moist,
                    sandWeightGrams = sandWt,
                    fieldDryDensity = effFdd,
                    compactionPct = effComp,
                    result = evalRes.name,
                    manualAssessed = manual,
                    remarks = remarks,
                    zone = sZone,
                    sheetNo = sSheet,
                    trenchNo = sTrench,
                    testNo = sTestNo
                )
            )
        }

        val reqTests = if (root.has("requiredTests") && !root.isNull("requiredTests")) {
            root.optInt("requiredTests", 0).takeIf { it > 0 }
        } else null

        val chainFrom = root.optNonBlankString("chainageFrom")
        val chainTo = root.optNonBlankString("chainageTo")
        val loc = root.optNonBlankString("testLocation")
            ?: parentTrenchNo.takeIf { it.isNotBlank() }
            ?: listOfNotNull(chainFrom, chainTo).joinToString(" to ").ifBlank { null }

        val uncertainArr = root.optJSONArray("uncertainFields") ?: JSONArray()
        val uncertain = (0 until uncertainArr.length()).mapNotNull {
            uncertainArr.optString(it, "").trim().takeIf { s -> s.isNotBlank() }
        }

        return ScannedFdtRequestPage(
            projectName = root.optNonBlankString("projectName"),
            contractNumber = root.optNonBlankString("contractNumber"),
            contractorRefNumber = root.optNonBlankString("contractorRefNumber"),
            testingDate = root.optNonBlankString("testingDate"),
            wirNumber = root.optNonBlankString("wirNumber"),
            senderRefNumber = root.optNonBlankString("senderRefNumber"),
            packageName = root.optNonBlankString("packageName"),
            roadStructure = root.optNonBlankString("roadStructure"),
            testLocation = loc,
            chainageFrom = chainFrom,
            chainageTo = chainTo,
            side = root.optNonBlankString("side"),
            zone = parentZone.ifBlank { null },
            sheetNo = parentSheetNo.ifBlank { null },
            trenchNo = parentTrenchNo.ifBlank { null },
            layerReference = layerRef,
            layerRefNo = root.optNonBlankString("layerRefNo"),
            layerThicknessMm = root.optDoubleOrNull("layerThicknessMm"),
            mdd = parentMdd,
            omc = root.optDoubleOrNull("omc"),
            specRequiredPct = rootSpecPct,
            requiredTests = reqTests,
            remarks = root.optNonBlankString("remarks"),
            spots = parsedSpots,
            confidenceScore = root.optDoubleOrNull("confidenceScore")?.coerceIn(0.0, 1.0),
            uncertainFields = uncertain
        )
    }

    internal fun parseScannedLabReportJson(
        rawJson: String,
        project: FdtProject?
    ): ScannedLabReport {
        val root = JSONObject(rawJson)
        val layerRef = root.optNonBlankString("layerReference")
        val mdd = FdtCalculations.validPositiveDoubleOrNull(root.optDoubleOrNull("mdd"))
        val wet = FdtCalculations.validPositiveDoubleOrNull(root.optDoubleOrNull("wetDensity"))
        val moist = root.optDoubleOrNull("moistureContentPct")?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
        val dry = FdtCalculations.validPositiveDoubleOrNull(root.optDoubleOrNull("fieldDensity"))
            ?: FdtCalculations.calculateDryDensity(wet, moist)
        val rawComp = FdtCalculations.validPositiveDoubleOrNull(root.optDoubleOrNull("compactionPct"))
            ?: FdtCalculations.calculateCompactionPct(dry, mdd)
        val threshold = FdtCalculations.resolveAcceptanceThreshold(project, layerRef)
        val rawRes = root.optNonBlankString("result")
        val computedRes = when {
            rawComp != null && threshold != null -> if (rawComp >= threshold) "PASS" else "FAIL"
            rawRes != null -> rawRes
            else -> null
        }
        val uncertainArr = root.optJSONArray("uncertainFields") ?: JSONArray()
        val uncertain = (0 until uncertainArr.length()).mapNotNull {
            uncertainArr.optString(it, "").trim().takeIf { s -> s.isNotBlank() }
        }
        return ScannedLabReport(
            reportNumber = root.optNonBlankString("reportNumber"),
            wirNumber = root.optNonBlankString("wirNumber"),
            senderRefNumber = root.optNonBlankString("senderRefNumber"),
            projectName = root.optNonBlankString("projectName"),
            reportDate = root.optNonBlankString("reportDate"),
            location = root.optNonBlankString("location"),
            layerReference = layerRef,
            layerRefNo = root.optNonBlankString("layerRefNo"),
            mdd = mdd,
            omc = root.optDoubleOrNull("omc"),
            wetDensity = wet,
            moistureContentPct = moist,
            fieldDensity = dry,
            compactionPct = rawComp,
            result = computedRes,
            recommendedStatus = root.optNonBlankString("recommendedStatus") ?: "RECEIVED",
            notes = root.optNonBlankString("notes"),
            confidenceScore = root.optDoubleOrNull("confidenceScore")?.coerceIn(0.0, 1.0),
            uncertainFields = uncertain
        )
    }

    private fun JSONObject.optNonBlankString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = optString(key, "").trim()
        return if (v.isBlank() || v.equals("null", ignoreCase = true)) null else v
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN() || d.isInfinite()) null else d
    }

    private fun decodeDataUriBitmap(dataUri: String): Bitmap? = runCatching {
        val b64 = dataUri.substringAfter("base64,", dataUri)
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    private fun buildGroundedContext(
        project: FdtProject?,
        records: List<FdtRecord>,
        wirEntries: List<WirEntry>
    ): String {
        if (project == null) return "NO PROJECT SELECTED."
        val metrics = FdtCalculations.computeDashboardMetrics(records)
        val sb = StringBuilder()
        sb.appendLine("ACTIVE PROJECT: ${project.projectName} | Contract: ${project.contractNumber}")
        sb.appendLine("Employer: ${project.employer ?: "-"} | Consultant: ${project.consultant ?: "-"} | Contractor: ${project.contractor ?: "-"}")
        sb.appendLine("Default Acceptance Criteria: ${project.defaultAcceptanceCriteria?.let { "$it%" } ?: "Not configured"}")
        if (project.layerAcceptanceCriteria.isNotEmpty()) {
            sb.appendLine("Layer Acceptance Criteria: ${project.layerAcceptanceCriteria.entries.joinToString { "${it.key}=${it.value}%" }}")
        }
        sb.appendLine("KPI SUMMARY: Total Refs=${metrics.totalFdtReferences}, Total Spots=${metrics.totalIndividualTests}, PASS=${metrics.totalPassTests}, FAIL=${metrics.totalFailTests}, Retests=${metrics.retestReferences}, DeepTests=${metrics.deepTestReferences}, Pending=${metrics.pendingTests}, Pass%=${metrics.passPercentage}%")
        sb.appendLine("RECORDS (${records.size} total, showing up to 80 most recent):")
        records.take(80).forEach { r ->
            val spotsSummary = r.spots.joinToString("; ") { s ->
                "${s.spotChainage}(${s.spotPosition}):${s.compactionPct ?: "-"}%[${s.result}]"
            }
            sb.appendLine(
                "- ${r.senderRefNumber} | Date:${r.testingDate} | WIR:${r.wirNumber ?: "-"} | Pkg:${r.packageName ?: "-"} | Road:${r.roadStructure ?: "-"} | Loc:${r.resolvedLocation()} | Side:${r.side ?: "-"} | Layer:${r.layerReference ?: "-"}(${r.layerRefNo ?: "-"}) | MDD:${r.mdd ?: "-"} OMC:${r.omc ?: "-"} | Cat:${r.testCategory} | Result:${r.overallResult} | Parent:${r.parentFdtRef ?: "-"} | Action:${r.correctiveAction ?: "-"} | Remarks:${r.remarks ?: "-"} | Spots:[$spotsSummary]"
            )
        }
        if (wirEntries.isNotEmpty()) {
            sb.appendLine("SCANNED WIR ENTRIES (${wirEntries.size}):")
            wirEntries.take(30).forEach { w ->
                sb.appendLine("- WIR:${w.wirNumber} | Cat:${w.materialCategory} | Loc:${w.location ?: "-"} | ReqFDT:${w.fdtRequired} | Status:${w.status} | Linked:${w.linkedFdtRef ?: "-"}")
            }
        }
        return sb.toString()
    }

    private fun loadBitmapsFromUri(
        context: Context,
        uri: Uri,
        mimeType: String,
        maxPages: Int
    ): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        if (mimeType.contains("pdf", ignoreCase = true) || uri.toString().endsWith(".pdf", ignoreCase = true)) {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 1.6f
                            val width = (page.width * scale).toInt().coerceIn(800, 1800)
                            val height = (page.height * scale).toInt().coerceIn(600, 2200)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            result.add(bmp)
                        }
                    }
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream)
                if (raw != null) {
                    val maxDim = 1600
                    val scaled = if (raw.width > maxDim || raw.height > maxDim) {
                        val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
                        Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt(), (raw.height * ratio).toInt(), true)
                    } else raw
                    if (scaled !== raw) raw.recycle()
                    result.add(scaled)
                }
            }
        }
        return result
    }

    internal fun buildCorrectiveActionDiagnostics(
        project: FdtProject?,
        record: FdtRecord,
        allRecords: List<FdtRecord>,
        specSummary: String? = null
    ): CorrectiveActionDiagnosticContext {
        val layerLabel = record.layerReference?.takeIf { it.isNotBlank() }
            ?: record.layerRefNo?.takeIf { it.isNotBlank() }
            ?: "Unspecified Layer"
        val locationLabel = record.resolvedLocation()
        val requiredPct = record.acceptanceThreshold
            ?: FdtCalculations.resolveAcceptanceThreshold(project, record.layerReference)
        val omcPct = record.omc

        val targetSpots = record.spots.filter { it.resultEnum == FdtResult.FAIL }
            .ifEmpty { record.spots }

        val spotDiagnostics = targetSpots.mapIndexed { idx, spot ->
            val label = buildString {
                append(spot.spotChainage.ifBlank { "Spot ${idx + 1}" })
                if (spot.spotPosition.isNotBlank()) append(" (${spot.spotPosition})")
            }
            val shortfall = if (spot.compactionPct != null && requiredPct != null) {
                spot.compactionPct - requiredPct
            } else null
            val moistureDelta = if (spot.moistureContentPct != null && omcPct != null) {
                spot.moistureContentPct - omcPct
            } else null
            val moistureStatus = when {
                moistureDelta == null -> "Moisture / OMC unavailable"
                moistureDelta < -2.0 -> "DRY of OMC (${formatSigned(moistureDelta)}%)"
                moistureDelta > 2.0 -> "WET of OMC (${formatSigned(moistureDelta)}%)"
                else -> "Near OMC ±2.0% (${formatSigned(moistureDelta)}%)"
            }
            FailingSpotDiagnostic(
                spotLabel = label,
                compactionPct = spot.compactionPct,
                requiredPct = requiredPct,
                compactionShortfall = shortfall,
                moisturePct = spot.moistureContentPct,
                omcPct = omcPct,
                moistureDeltaVsOmc = moistureDelta,
                moistureStatus = moistureStatus
            )
        }

        val normalizedLayer = record.layerReference?.trim()?.lowercase().orEmpty()
        val normalizedLocation = locationLabel.trim().lowercase()
        val siblingFailures = allRecords.filter { other ->
            val isSameRecord = (record.id.isNotBlank() && other.id == record.id) ||
                (record.senderRefNumber.isNotBlank() && other.senderRefNumber.equals(record.senderRefNumber, ignoreCase = true))
            if (isSameRecord || other.overallResultEnum != FdtResult.FAIL) return@filter false
            val otherLayer = other.layerReference?.trim()?.lowercase().orEmpty()
            val otherLoc = other.resolvedLocation().trim().lowercase()
            val sameLayer = normalizedLayer.isNotBlank() && otherLayer == normalizedLayer
            val sameLocation = normalizedLocation.isNotBlank() && normalizedLocation != "-" && otherLoc == normalizedLocation
            sameLayer || sameLocation
        }.map { it.senderRefNumber.ifBlank { it.id } }

        val cleanSpec = specSummary?.trim()?.takeIf { it.isNotBlank() }
        val promptSummary = buildString {
            appendLine("FAILED FDT DIAGNOSTIC CONTEXT")
            appendLine("Project: ${project?.projectName ?: "-"} | Contract: ${project?.contractNumber ?: "-"}")
            appendLine("FDT Ref: ${record.senderRefNumber} | WIR: ${record.wirNumber ?: "-"} | Date: ${record.testingDate}")
            appendLine("Location: $locationLabel | Side: ${record.side ?: "-"} | Package: ${record.packageName ?: "-"} | Road: ${record.roadStructure ?: "-"}")
            appendLine("Layer: $layerLabel | Layer Ref No: ${record.layerRefNo ?: "-"} | Thickness (mm): ${record.layerThicknessMm ?: "-"}")
            appendLine("Method: ${record.resolvedTestMethodLabel()} | MDD: ${record.mdd ?: "-"} | OMC: ${omcPct?.let { "$it%" } ?: "-"} | Required Compaction: ${requiredPct?.let { "$it%" } ?: "Not configured"}")
            appendLine("Retest Count: ${record.retestCount} | Parent FDT: ${record.parentFdtRef ?: "-"} | Existing Remarks: ${record.remarks ?: "-"}")
            if (spotDiagnostics.isEmpty()) {
                appendLine("Failing Spots: None recorded yet (spot measurements missing).")
            } else {
                appendLine("Failing Spot Pre-Computed Diagnostics:")
                spotDiagnostics.forEach { d ->
                    val achievedStr = d.compactionPct?.let { String.format(Locale.US, "%.2f%%", it) } ?: "N/A"
                    val shortStr = d.compactionShortfall?.let { "${formatSigned(it)}%" } ?: "N/A"
                    val moistStr = d.moisturePct?.let { String.format(Locale.US, "%.2f%%", it) } ?: "N/A"
                    appendLine("- ${d.spotLabel}: achieved=$achievedStr, shortfall=$shortStr, moisture=$moistStr, status=${d.moistureStatus}")
                }
            }
            if (siblingFailures.isNotEmpty()) {
                appendLine("Repeated Historical Failures (same layer/location): ${siblingFailures.joinToString(", ")} (${siblingFailures.size} sibling failure(s))")
            } else {
                appendLine("Repeated Historical Failures (same layer/location): None found")
            }
            if (cleanSpec != null) {
                appendLine("Scanned Project Specification Summary:")
                appendLine(cleanSpec)
            } else {
                appendLine("Scanned Project Specification Summary: Not provided")
            }
        }

        return CorrectiveActionDiagnosticContext(
            targetRef = record.senderRefNumber,
            layerLabel = layerLabel,
            locationLabel = locationLabel,
            requiredPct = requiredPct,
            omcPct = omcPct,
            failingSpotDiagnostics = spotDiagnostics,
            repeatedSiblingFailureRefs = siblingFailures,
            specSummary = cleanSpec,
            promptSummary = promptSummary
        )
    }

    internal fun normalizeNcrRiskLevel(raw: String?): String = when (raw?.trim()?.uppercase(Locale.US)) {
        "LOW" -> "LOW"
        "HIGH" -> "HIGH"
        "MEDIUM" -> "MEDIUM"
        else -> "MEDIUM"
    }

    internal fun parseCorrectiveActionAdviceJson(rawJson: String): AiCorrectiveActionAdvice {
        val root = JSONObject(rawJson)
        return AiCorrectiveActionAdvice(
            likelyRootCause = root.optString("likelyRootCause", "").trim()
                .ifBlank { "Insufficient compaction energy or moisture deviation suspected." },
            moistureDiagnosis = root.optString("moistureDiagnosis", "").trim()
                .ifBlank { "Moisture vs OMC data incomplete." },
            ncrRiskLevel = normalizeNcrRiskLevel(root.optNonBlankString("ncrRiskLevel")),
            recommendedAction = root.optString("recommendedAction", "").trim()
                .ifBlank { "Scarify, adjust moisture toward OMC, re-compact in compliant lifts, and request retest." },
            retestPlan = root.optString("retestPlan", "").trim()
                .ifBlank { "Perform retest across the failed chainage span after rework is complete." },
            suggestedRemarks = root.optString("suggestedRemarks", "").trim(),
            confidenceNote = root.optString("confidenceNote", "").trim()
        )
    }

    suspend fun draftCorrectiveActionAdvice(
        project: FdtProject?,
        record: FdtRecord,
        allRecords: List<FdtRecord>,
        specSummary: String? = null
    ): Result<AiCorrectiveActionAdvice> = withContext(Dispatchers.IO) {
        try {
            val diagnostics = buildCorrectiveActionDiagnostics(project, record, allRecords, specSummary)
            val prompt = """
                You are a senior Geotechnical QA/QC Engineer advising on a failed Field Density Test (FDT).
                Use ONLY the pre-computed diagnostics below. Never invent missing test values.
                If OMC, moisture, lift thickness, or compaction threshold is missing, explicitly flag that in confidenceNote.
                Classify ncrRiskLevel strictly as LOW, MEDIUM, or HIGH (consider magnitude of compaction shortfall, moisture deviation, and repeated sibling failures).
                Keep every field practical, concise, and ready for an engineer to review before saving.

                ${diagnostics.promptSummary}
            """.trimIndent()

            val jsonText = runWithFallback(
                primary = primaryCorrectiveActionModel,
                fallback = fallbackCorrectiveActionModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("AI returned an empty corrective action draft.")
                )
            }
            Result.success(parseCorrectiveActionAdviceJson(jsonText))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Corrective action AI draft timed out after fallback attempt", e)
            Result.failure(
                IllegalStateException("AI corrective action draft timed out. Please retry.")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Corrective action AI draft failed", e)
            Result.failure(e)
        }
    }

    private fun formatSigned(value: Double): String =
        String.format(Locale.US, "%+.2f", value)

    private companion object {
        const val TAG = "AiAssistantRepo"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
