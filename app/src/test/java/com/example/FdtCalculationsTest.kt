package com.example

import com.example.data.ColumnMapping
import com.example.data.ImportExportManager
import com.example.data.TabularSheetData
import com.example.domain.DensityCalculator
import com.example.domain.FdtCalculations
import com.example.model.AcceptanceCriteria
import com.example.model.AttachmentKind
import com.example.model.ConsultantApprovalStatus
import com.example.model.DensityTestMethod
import com.example.model.DocumentControlStatus
import com.example.model.FdtAlertType
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestRecord
import com.example.model.FdtTestSpot
import com.example.model.FdtTestSpotRecord
import com.example.model.FdtTestingStandard
import com.example.model.FieldDensityTest
import com.example.model.MaterialCatalogDefaults
import com.example.model.MaterialGroupScope
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalPhysicalVisibilityStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.OverallDocumentStatus
import com.example.model.ProjectRole
import com.example.model.SoilLayerType
import com.example.model.RegisterDocVisibilityFilter
import com.example.model.SitePhotoAttachment
import com.example.model.SoftCopyVisibilityStatus
import com.example.model.toFdtTestRecord
import com.example.model.toFdtRecord
import com.example.model.toFieldDensityTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FdtCalculationsTest {

    @Test
    fun dryDensityAndCompactionChainComputesAccurately() {
        // gamma_wet = 2.25 g/cc, moisture = 7.1% -> gamma_dry = 2.25 / 1.071 = 2.1008 -> 2.101
        val dry = FdtCalculations.calculateDryDensity(2.25, 7.1)
        assertEquals(2.101, dry!!, 0.001)
        assertEquals(96.4, FdtCalculations.calculateCompactionPct(dry, 2.18)!!, 0.05)

        assertNull(FdtCalculations.calculateDryDensity(null, 7.1))
        assertNull(FdtCalculations.calculateDryDensity(2.25, null))
        assertNull(FdtCalculations.calculateDryDensity(0.0, 7.1))
        assertNull(FdtCalculations.calculateDryDensity(2.25, -1.0))
    }

    @Test
    fun compactionFormulaComputesWhenBothFddAndMddProvided() {
        assertEquals(96.3, FdtCalculations.calculateCompactionPct(2.10, 2.18)!!, 0.05)
        assertNull(FdtCalculations.calculateCompactionPct(null, 2.18))
        assertNull(FdtCalculations.calculateCompactionPct(2.10, 0.0))
    }

    @Test
    fun evaluationUsesConfiguredLayerThresholdOrFlagsManual() {
        val project = FdtProject(
            id = "p1",
            defaultAcceptanceCriteria = 95.0,
            layerAcceptanceCriteria = mapOf("Subgrade" to 98.0)
        )
        assertEquals(98.0, FdtCalculations.resolveAcceptanceThreshold(project, "Subgrade")!!, 0.01)
        assertEquals(95.0, FdtCalculations.resolveAcceptanceThreshold(project, "Embankment")!!, 0.01)

        val (passRes, passManual) = FdtCalculations.evaluateSpotResult(98.2, 98.0, null)
        assertEquals(FdtResult.PASS, passRes)
        assertFalse(passManual)

        val (failRes, failManual) = FdtCalculations.evaluateSpotResult(96.5, 98.0, null)
        assertEquals(FdtResult.FAIL, failRes)
        assertFalse(failManual)

        val (manualRes, isManual) = FdtCalculations.evaluateSpotResult(94.0, null, FdtResult.PASS)
        assertEquals(FdtResult.PASS, manualRes)
        assertTrue(isManual)
    }

    @Test
    fun incompleteTestsAreNeverMarkedPass() {
        val oneSpotPass = listOf(FdtTestSpot(compactionPct = 97.5, result = FdtResult.PASS.name))
        val overall = FdtCalculations.evaluateOverallResult(
            spots = oneSpotPass,
            requiredTests = 3,
            status = FdtStatus.SAVED,
            hasConfiguredCriteria = true
        )
        assertEquals(FdtResult.PENDING, overall)

        val oneSpotFail = listOf(FdtTestSpot(compactionPct = 92.0, result = FdtResult.FAIL.name))
        assertEquals(
            FdtResult.FAIL,
            FdtCalculations.evaluateOverallResult(oneSpotFail, 3, FdtStatus.SAVED, true)
        )
    }

    @Test
    fun blankTemplateRowsAreSkippedDuringImportPreview() {
        val sheet = TabularSheetData(
            fileName = "register.csv",
            fileType = "CSV",
            headers = listOf("Sl. No.", "Testing Date", "WIR NO", "Sender's Ref No", "Spot Ch:", "Compaction(%)", "FAIL/PASS"),
            rows = listOf(
                listOf("1", "2026-11-10", "WIR-1", "GTL-EW-FDT-1539", "10+100", "96.4", "PASS"),
                listOf("4324", "", "", "", "", "", "FAIL"), // stray template text without date/WIR/ref/compaction -> wait: has no date/WIR/ref/spotCh/compaction/mdd!
                listOf("4325", "", "", "", "", "", "")
            )
        )
        val mapping = ImportExportManager.inferColumnMapping(sheet.headers)
        val project = FdtProject(id = "p1", defaultAcceptanceCriteria = 95.0)
        val summary = ImportExportManager.buildImportPreview(sheet, mapping, project, emptyList<FdtRecord>())

        assertEquals(2, summary.skippedBlankRows)
        assertEquals(1, summary.items.size)
        assertEquals("GTL-EW-FDT-1539", summary.items.first().record.senderRefNumber)
        assertEquals(FdtResult.PASS, summary.items.first().record.overallResultEnum)
    }

    @Test
    fun extractDensityMoistureTrendsComputesDerivedDryDensityAndFiltersByLayer() {
        val r1 = FdtRecord(
            serialNumber = 2L,
            testingDate = "2026-11-12",
            senderRefNumber = "FDT-2",
            layerReference = "Subgrade",
            mdd = 2.21,
            omc = 6.8,
            spots = listOf(
                FdtTestSpot(
                    spotChainage = "04+430",
                    spotPosition = "L",
                    wetDensity = 2.33,
                    moistureContentPct = 6.9,
                    fieldDryDensity = null,
                    compactionPct = 98.6,
                    result = FdtResult.PASS.name
                )
            )
        )
        val r2 = FdtRecord(
            serialNumber = 1L,
            testingDate = "2026-11-10",
            senderRefNumber = "FDT-1",
            layerReference = "Embankment",
            mdd = 2.16,
            omc = 7.2,
            spots = listOf(
                FdtTestSpot(
                    spotChainage = "12+120",
                    spotPosition = "L",
                    wetDensity = 2.24,
                    moistureContentPct = 7.1,
                    fieldDryDensity = 2.091,
                    compactionPct = 96.8,
                    result = FdtResult.PASS.name
                )
            )
        )
        val archived = r2.copy(senderRefNumber = "FDT-ARCH", archived = true)

        val allPoints = FdtCalculations.extractDensityMoistureTrends(listOf(r1, r2, archived))
        assertEquals(2, allPoints.size)
        assertEquals("FDT-1", allPoints[0].senderRefNumber)
        assertEquals("FDT-2", allPoints[1].senderRefNumber)
        // Derived dry density = 2.33 / 1.069 = 2.180
        assertEquals(2.180, allPoints[1].fieldDryDensity!!, 0.002)

        val subgradeOnly = FdtCalculations.extractDensityMoistureTrends(listOf(r1, r2), layerFilter = "Subgrade")
        assertEquals(1, subgradeOnly.size)
        assertEquals("Subgrade", subgradeOnly.first().layerReference)
    }

    @Test
    fun engineeringRangeValidationRejectsOutOfRangeValuesAndAcceptsValidEntries() {
        val raiseOnlySpot = FdtTestSpot(
            spotId = "s1",
            spotChainage = "10+150",
            spotPosition = "CL"
        )
        val validResult = FdtCalculations.validateEntryFields(
            projectName = "Al Fujairah Corridor",
            testLocation = "Ch. 10+150 Embankment",
            senderRefNumber = "GTL-EW-FDT-1540",
            mddRaw = "2.18",
            omcRaw = "7.0",
            spots = listOf(raiseOnlySpot),
            requireCompletedMeasurements = true,
            acceptanceThresholdRaw = "95.0"
        )
        assertTrue(validResult.isValid)

        val invalidSpot = FdtTestSpot(
            spotId = "s2",
            wetDensity = 2.10,
            sandWeightGrams = 10.0, // < MIN_SAND_WEIGHT_G (50 g)
            moistureContentPct = 62.5, // > 50%
            fieldDryDensity = 2.85     // > 2.65 g/cc and > wet density
        )
        val emptyMeasurementsSpot = FdtTestSpot(
            spotId = "s3",
            wetDensity = null,
            sandWeightGrams = null,
            moistureContentPct = null,
            fieldDryDensity = null
        )
        val invalidResult = FdtCalculations.validateEntryFields(
            projectName = "",
            testLocation = "",
            senderRefNumber = "FDT-1",
            mddRaw = "3.10", // > 2.65 g/cc
            omcRaw = "55.0", // > 40.0%
            spots = listOf(invalidSpot, emptyMeasurementsSpot),
            requireCompletedMeasurements = true,
            acceptanceThresholdRaw = "120.0" // > 105%
        )
        assertFalse(invalidResult.isValid)
        assertTrue(invalidResult.projectNameError != null)
        assertTrue(invalidResult.testLocationError != null)
        assertTrue(invalidResult.mddError != null)
        assertTrue(invalidResult.omcError != null)
        assertTrue(invalidResult.acceptanceThresholdError != null)
        val sErr = invalidResult.spotErrors["s2"]!!
        assertTrue(sErr.sandWeightError != null)
        assertTrue(sErr.moistureError != null)
        assertTrue(sErr.dryDensityError != null)

        // Spot without wet/sand/moisture/dry fields has zero errors on FDT raise
        val sEmptyErr = invalidResult.spotErrors["s3"]!!
        assertFalse(sEmptyErr.hasErrors)
    }

    @Test
    fun chainageSpanParserComputesTotalLengthAndFormatsLabRegisterColumn() {
        val len = FdtCalculations.computeChainageLengthMeters("0+010", "0+150")
        assertNotNull(len)
        assertEquals(140.0, len!!, 0.01)

        val formatted = FdtCalculations.formatChainageSpanAndLength("0+010", "0+150", fallbackLocation = "Main Road", trenchNo = null)
        assertEquals("0+010 to 0+150 (140 m)", formatted)

        val formattedTrench = FdtCalculations.formatChainageSpanAndLength("10+000", "10+250", fallbackLocation = "", trenchNo = "TT-09")
        assertEquals("10+000 to 10+250 (250 m) • Trench TT-09", formattedTrench)
    }

    @Test
    fun retestRevisionNumberingIncrementsSequentiallyFromParentFdt() {
        val parent = FdtRecord(
            id = "rec_parent_1",
            senderRefNumber = "GTL-EW-FDT-1540",
            overallResult = FdtResult.FAIL.name
        )
        val (rev1Ref, rev1Num) = FdtCalculations.formatRetestRevisionRef(
            parentRef = parent.senderRefNumber,
            existingRecords = listOf(parent),
            parentId = parent.id
        )
        assertEquals(1, rev1Num)
        assertEquals("GTL-EW-FDT-1540 - Rev 01", rev1Ref)

        val rev1Rec = FdtRecord(
            id = "rec_rev_1",
            senderRefNumber = rev1Ref,
            parentFdtId = parent.id,
            parentFdtRef = parent.senderRefNumber,
            testCategory = FdtTestCategory.RETEST.name
        )
        val (rev2Ref, rev2Num) = FdtCalculations.formatRetestRevisionRef(
            parentRef = rev1Rec.senderRefNumber,
            existingRecords = listOf(parent, rev1Rec),
            parentId = parent.id
        )
        assertEquals(2, rev2Num)
        assertEquals("GTL-EW-FDT-1540 - Rev 02", rev2Ref)
    }

    @Test
    fun fieldDensityTestStationOffsetDepthMapCleanlyToFdtRecord() {
        val project = FdtProject(
            id = "p_map",
            projectName = "Corridor A",
            defaultAcceptanceCriteria = 95.0
        )
        val input = FieldDensityTest(
            id = "fdt_1",
            station = "0+150",
            offset = "3.5m RHS",
            depth = "200",
            moistureContent = 6.8,
            dryDensity = 2.15,
            wetDensity = 2.296,
            maxDryDensity = 2.22,
            projectReference = "FDT-STA-001",
            soilType = "Silty Gravel (GM)",
            testingDate = "2026-11-30",
            projectId = project.id
        )
        val map = input.toFirestoreMap()
        assertEquals("0+150", map["station"])
        assertEquals("3.5m RHS", map["offset"])
        assertEquals("200", map["depth"])

        val record = input.toFdtRecord(
            project = project,
            senderRefNumber = "FDT-STA-001",
            actorUid = "uid_1",
            actorName = "Engineer"
        )
        assertEquals("0+150", record.chainageFrom)
        assertEquals("3.5m RHS", record.side)
        assertEquals(200.0, record.layerThicknessMm!!, 0.01)
        assertEquals("Silty Gravel (GM)", record.resolvedSoilType())

        val roundTrip = record.toFieldDensityTest(project.projectName)
        assertEquals("0+150", roundTrip.station)
        assertEquals("3.5m RHS", roundTrip.offset)
        assertEquals("200 mm", roundTrip.depth)
    }

    @Test
    fun fullChainageRangeAppearsInRegisterAndSummaryExport() {
        assertEquals(
            "0+000 to 0+150",
            FdtCalculations.formatFullChainageOrTrench("0+000", "0+150", fallbackLocation = null, trenchNo = null)
        )
        assertEquals(
            "0+000 to 0+150",
            FdtCalculations.formatFullChainageOrTrench("0+000", "0+150", fallbackLocation = "0+000", trenchNo = "0+000")
        )
        assertEquals(
            "0+000 to 0+150 / TT-14",
            FdtCalculations.formatFullChainageOrTrench("0+000", "0+150", fallbackLocation = null, trenchNo = "TT-14")
        )

        val record = FdtRecord(
            serialNumber = 1L,
            testingDate = "2026-12-02",
            senderRefNumber = "GTL-EW-FDT-1555",
            chainageFrom = "0+000",
            chainageTo = "0+150",
            locationDisplay = "0+000 to 0+150",
            spots = listOf(FdtTestSpot(spotChainage = "0+075", spotPosition = "CL", result = FdtResult.PENDING.name))
        )
        val rows = ImportExportManager.buildSummaryRegisterRows(listOf(record))
        assertEquals(1, rows.size)
        assertEquals("0+000 to 0+150", rows.first().totalChainageTrenchNo)
    }

    @Test
    fun zeroCompactionAndUnmeasuredSpotsRemainPendingUntilLabReport() {
        val (zeroRes, zeroManual) = FdtCalculations.evaluateSpotResult(0.0, 98.0, FdtResult.FAIL)
        assertEquals(FdtResult.PENDING, zeroRes)
        assertFalse(zeroManual)

        val (negRes, _) = FdtCalculations.evaluateSpotResult(-1.0, 95.0, null)
        assertEquals(FdtResult.PENDING, negRes)

        val (nanRes, _) = FdtCalculations.evaluateSpotResult(Double.NaN, 95.0, null)
        assertEquals(FdtResult.PENDING, nanRes)

        val project = FdtProject(id = "p_pend", defaultAcceptanceCriteria = 98.0)
        val recordWithBogusZeroSpot2 = FdtRecord(
            id = "rec_p1",
            projectId = project.id,
            senderRefNumber = "001",
            acceptanceThreshold = 98.0,
            hasConfiguredCriteria = true,
            requiredTests = 2L,
            spots = listOf(
                FdtTestSpot(spotId = "s1", spotChainage = "0+040", spotPosition = "CL", testNo = 1),
                FdtTestSpot(
                    spotId = "s2",
                    spotChainage = "0+100",
                    spotPosition = "LHS",
                    compactionPct = 0.0,
                    result = FdtResult.FAIL.name,
                    testNo = 2
                )
            )
        )
        val merged = FdtCalculations.applyLabReportToRecord(
            project = project,
            record = recordWithBogusZeroSpot2,
            labReportNumber = "LAB-01",
            labReportStatus = com.example.model.LabReportStatus.APPROVED,
            labReportDate = "2026-12-02",
            labFieldDensity = 2.18,
            labCompactionPct = 98.6,
            labReportNotes = null,
            mdd = 2.21,
            omc = 6.5,
            applyToRegister = true
        )
        assertEquals(2, merged.spots.size)
        assertEquals(FdtResult.PASS, merged.spots[0].resultEnum)
        assertEquals(FdtResult.PASS, merged.spots[1].resultEnum)
        assertEquals(98.6, merged.spots[1].compactionPct!!, 0.01)
    }

    @Test
    fun searchBarFiltersBySiteLocationIsoDateDotDateAndDateRange() {
        val dec02 = FdtRecord(
            id = "rec_dec02",
            senderRefNumber = "FDT-101",
            testingDate = "2026-12-02",
            chainageFrom = "0+000",
            chainageTo = "0+150",
            locationDisplay = "0+000 to 0+150",
            roadStructure = "Main Carriageway",
            spots = listOf(FdtTestSpot(spotChainage = "0+075", spotPosition = "CL"))
        )
        val dec04 = FdtRecord(
            id = "rec_dec04",
            senderRefNumber = "FDT-102",
            testingDate = "2026-12-04",
            chainageFrom = "1+200",
            chainageTo = "1+350",
            locationDisplay = "Service Road North",
            roadStructure = "Interchange Loop",
            spots = listOf(FdtTestSpot(spotChainage = "1+250", spotPosition = "LHS"))
        )
        val records = listOf(dec02, dec04)

        // Site location / chainage query
        assertEquals(
            listOf("rec_dec02"),
            FdtCalculations.applyFilters(records, FdtFilters(searchQuery = "0+150")).map { it.id }
        )
        assertEquals(
            listOf("rec_dec02"),
            FdtCalculations.applyFilters(records, FdtFilters(searchQuery = "Main Carriageway")).map { it.id }
        )
        assertEquals(
            listOf("rec_dec04"),
            FdtCalculations.applyFilters(records, FdtFilters(searchQuery = "Service Road North")).map { it.id }
        )

        // Date query in ISO format and dot format (DD.MM.YYYY)
        assertEquals(
            listOf("rec_dec04"),
            FdtCalculations.applyFilters(records, FdtFilters(searchQuery = "2026-12-04")).map { it.id }
        )
        assertEquals(
            listOf("rec_dec02"),
            FdtCalculations.applyFilters(records, FdtFilters(searchQuery = "02.12.2026")).map { it.id }
        )

        // Date range filter
        assertEquals(
            listOf("rec_dec04"),
            FdtCalculations.applyFilters(
                records,
                FdtFilters(dateFrom = "2026-12-03", dateTo = "2026-12-04")
            ).map { it.id }
        )
    }

    @Test
    fun densityCalculatorEvaluatesPassFailPendingAgainstProjectThreshold() {
        assertEquals(96.3, DensityCalculator.calculateCompactionPercentage(2.10, 2.18)!!, 0.05)
        assertNull(DensityCalculator.calculateCompactionPercentage(0.0, 2.18))
        assertEquals(FdtResult.PASS, DensityCalculator.evaluateCompactionStatus(98.1, 98.0))
        assertEquals(FdtResult.FAIL, DensityCalculator.evaluateCompactionStatus(97.9, 98.0))
        assertEquals(FdtResult.PENDING, DensityCalculator.evaluateCompactionStatus(null, 98.0))

        val proj = FdtProject(
            id = "p_dc",
            defaultAcceptanceCriteria = 95.0,
            layerAcceptanceCriteria = mapOf("Subgrade" to 98.0)
        )
        val raw = FdtRecord(
            id = "r_dc",
            projectId = proj.id,
            senderRefNumber = "FDT-DC-01",
            layerReference = "Subgrade",
            mdd = 2.20,
            requiredTests = 2L,
            spots = listOf(
                FdtTestSpot(spotId = "s1", fieldDryDensity = 2.16), // 98.2% -> PASS
                FdtTestSpot(spotId = "s2", fieldDryDensity = 2.12)  // 96.4% -> FAIL against 98%
            )
        )
        val evaluated = DensityCalculator.evaluateAndApplyToRecord(proj, raw)
        assertEquals(98.0, evaluated.acceptanceThreshold!!, 0.01)
        assertEquals(FdtResult.PASS, evaluated.spots[0].resultEnum)
        assertEquals(FdtResult.FAIL, evaluated.spots[1].resultEnum)
        assertEquals(FdtResult.FAIL, evaluated.overallResultEnum)
    }

    @Test
    fun documentControlWorkflowAndRegisterVisibilityStatusesTransitionAccurately() {
        val initial = FdtRecord(
            id = "r_doc_1",
            senderRefNumber = "FDT-DOC-01",
            testingDate = "2026-11-25"
        )
        assertEquals(DocumentControlStatus.MISSING_SOFT_COPY, initial.resolvedDocControlStatus())
        assertEquals(SoftCopyVisibilityStatus.PENDING, initial.resolvedSoftCopyVisibility())
        assertEquals(OriginalPhysicalVisibilityStatus.NOT_RECEIVED, initial.resolvedOriginalVisibility())
        assertEquals(OverallDocumentStatus.INCOMPLETE, initial.resolvedOverallDocumentStatus())

        // Soft copy upload NEVER marks original hard copy received
        val softAtt = SitePhotoAttachment(
            photoId = "att_soft",
            dataUri = "data:application/pdf;base64,JVBERi0=",
            attachmentType = AttachmentKind.LAB_REPORT.name,
            fileName = "soft_report.pdf",
            mimeType = "application/pdf"
        )
        val afterSoft = FdtCalculations.applySoftCopyUploadToRecord(
            record = initial,
            attachment = softAtt,
            receivedDate = "2026-11-26",
            labReportNumber = "LAB-2026-01",
            laboratoryName = "Al Hoty Stanger",
            remarks = "Soft PDF logged"
        )
        assertEquals(DocumentControlStatus.SOFT_COPY_RECEIVED_ORIGINAL_PENDING, afterSoft.resolvedDocControlStatus())
        assertEquals(OriginalHardCopyStatus.PENDING, afterSoft.originalHardCopyStatusEnum)
        assertEquals(SoftCopyVisibilityStatus.RECEIVED, afterSoft.resolvedSoftCopyVisibility())
        assertEquals(OriginalPhysicalVisibilityStatus.ORIGINAL_PENDING, afterSoft.resolvedOriginalVisibility())
        assertEquals(OverallDocumentStatus.INCOMPLETE, afterSoft.resolvedOverallDocumentStatus())

        // Reject physical original receipt without scan or receiver name
        val blankScanFail = FdtCalculations.applyReceiveOriginalReportToRecord(
            record = afterSoft,
            scanAttachment = SitePhotoAttachment(photoId = "x", dataUri = ""),
            receivedByName = "A. Khan",
            receivedByUid = "u1",
            receivedDate = "2026-11-29",
            receivedTimestamp = "2026-11-29 10:15:00"
        )
        assertTrue(blankScanFail.isFailure)

        // Physical receipt with scan + employee confirmation
        val origScan = SitePhotoAttachment(
            photoId = "att_orig",
            dataUri = "data:image/jpeg;base64,/9j/4AAQ",
            attachmentType = AttachmentKind.ORIGINAL_LAB_SCAN.name,
            fileName = "orig_signed.jpg",
            mimeType = "image/jpeg"
        )
        val afterOrig = FdtCalculations.applyReceiveOriginalReportToRecord(
            record = afterSoft,
            scanAttachment = origScan,
            receivedByName = "A. Khan",
            receivedByUid = "u1",
            receivedDate = "2026-11-29",
            receivedTimestamp = "2026-11-29 10:15:00",
            remarks = "Signed original received"
        ).getOrThrow()
        assertEquals(OriginalHardCopyStatus.YES, afterOrig.originalHardCopyStatusEnum)
        assertEquals(OriginalVerificationStatus.AWAITING_VERIFICATION, afterOrig.originalVerificationStatusEnum)
        assertEquals(DocumentControlStatus.ORIGINAL_RECEIVED_SCANNED_RECORDED, afterOrig.resolvedDocControlStatus())
        assertEquals(OriginalPhysicalVisibilityStatus.RECEIVED_VERIFICATION_PENDING, afterOrig.resolvedOriginalVisibility())
        assertEquals(OverallDocumentStatus.VERIFICATION_PENDING, afterOrig.resolvedOverallDocumentStatus())

        // Verify & Archive completes full document lifecycle
        val afterVerify = FdtCalculations.applyOriginalVerificationToRecord(
            record = afterOrig,
            verificationStatus = OriginalVerificationStatus.VERIFIED,
            verifiedByName = "Doc Controller",
            verifiedDate = "2026-11-30",
            remarks = "Verified & archived"
        )
        assertEquals(DocumentControlStatus.VERIFIED_ARCHIVED, afterVerify.resolvedDocControlStatus())
        assertEquals(OriginalPhysicalVisibilityStatus.ORIGINAL_RECEIVED, afterVerify.resolvedOriginalVisibility())
        assertEquals(OverallDocumentStatus.COMPLETE, afterVerify.resolvedOverallDocumentStatus())
        assertEquals(0, FdtCalculations.computePendingDays(afterVerify))
    }

    @Test
    fun docVisibilityFiltersPendingDaysCountersAndAutomaticAlertsWorkTogether() {
        val refMillis = FdtCalculations.parseFlexibleDateMillis("2026-12-06")!!

        val recMissingSoft = FdtRecord(
            id = "r1",
            senderRefNumber = "FDT-001",
            testingDate = "2026-12-01",
            labReportNumber = "LAB-DUP",
            overallResult = FdtResult.FAIL.name,
            requiredTests = 2L,
            spots = listOf(FdtTestSpot(spotId = "s1", compactionPct = 92.0, result = FdtResult.FAIL.name))
        )
        val recSoftPendingOrig = FdtRecord(
            id = "r2",
            senderRefNumber = "FDT-002",
            testingDate = "2026-11-28",
            labReportNumber = "LAB-DUP",
            softCopyReceived = true,
            softCopyReceivedDate = "2026-12-02",
            originalHardCopyStatus = OriginalHardCopyStatus.PENDING.name
        )
        val recOrigNoScanVerifPending = FdtRecord(
            id = "r3",
            senderRefNumber = "FDT-003",
            testingDate = "2026-12-01",
            labReportNumber = "LAB-003",
            softCopyReceived = true,
            softCopyReceivedDate = "2026-12-01",
            originalHardCopyStatus = OriginalHardCopyStatus.YES.name,
            originalReceivedDate = "2026-12-03",
            originalVerificationStatus = OriginalVerificationStatus.AWAITING_VERIFICATION.name
        )
        val recComplete = FdtRecord(
            id = "r4",
            senderRefNumber = "FDT-004",
            testingDate = "2026-12-01",
            labReportNumber = "LAB-004",
            mdd = 2.20,
            softCopyReceived = true,
            softCopyReceivedDate = "2026-12-02",
            originalHardCopyStatus = OriginalHardCopyStatus.YES.name,
            originalReceivedDate = "2026-12-04",
            originalVerificationStatus = OriginalVerificationStatus.VERIFIED.name,
            consultantApprovalStatus = ConsultantApprovalStatus.APPROVED.name,
            requiredTests = 1L,
            spots = listOf(FdtTestSpot(spotId = "s4", fieldDryDensity = 2.16, compactionPct = 98.2, result = FdtResult.PASS.name)),
            sitePhotos = listOf(
                SitePhotoAttachment(photoId = "p1", attachmentType = AttachmentKind.LAB_REPORT.name, dataUri = "data:application/pdf;base64,A"),
                SitePhotoAttachment(photoId = "p2", attachmentType = AttachmentKind.ORIGINAL_LAB_SCAN.name, dataUri = "data:image/jpeg;base64,B")
            )
        )
        val all = listOf(recMissingSoft, recSoftPendingOrig, recOrigNoScanVerifPending, recComplete)

        assertEquals(5, FdtCalculations.computePendingDays(recMissingSoft, refMillis))
        assertEquals(4, FdtCalculations.computePendingDays(recSoftPendingOrig, refMillis))
        assertEquals(0, FdtCalculations.computePendingDays(recComplete, refMillis))
        assertTrue(FdtCalculations.latestReceivingDateMillis(recComplete) > FdtCalculations.latestReceivingDateMillis(recSoftPendingOrig))

        // All 6 visibility filters
        assertEquals(4, FdtCalculations.applyFilters(all, FdtFilters(docVisibilityFilter = RegisterDocVisibilityFilter.ALL_REPORTS)).size)
        assertEquals(listOf("r1"), FdtCalculations.applyFilters(all, FdtFilters(docVisibilityFilter = RegisterDocVisibilityFilter.SOFT_COPY_PENDING)).map { it.id })
        assertEquals(listOf("r1", "r2"), FdtCalculations.applyFilters(all, FdtFilters(docVisibilityFilter = RegisterDocVisibilityFilter.ORIGINAL_HARD_COPY_PENDING)).map { it.id })
        assertEquals(listOf("r3", "r4"), FdtCalculations.applyFilters(all, FdtFilters(docVisibilityFilter = RegisterDocVisibilityFilter.ORIGINAL_RECEIVED)).map { it.id })
        assertEquals(listOf("r3"), FdtCalculations.applyFilters(all, FdtFilters(docVisibilityFilter = RegisterDocVisibilityFilter.VERIFICATION_PENDING)).map { it.id })
        assertEquals(listOf("r4"), FdtCalculations.applyFilters(all, FdtFilters(docVisibilityFilter = RegisterDocVisibilityFilter.FULLY_COMPLETED)).map { it.id })

        // Dashboard counters
        val metrics = FdtCalculations.computeDashboardMetrics(all)
        assertEquals(4, metrics.totalFdtReferences)
        assertEquals(1, metrics.totalPassTests)
        assertEquals(1, metrics.totalFailTests)
        assertEquals(2, metrics.pendingTests)
        assertEquals(3, metrics.softCopiesReceivedCount)
        assertEquals(2, metrics.originalReportsPendingCount)
        assertEquals(2, metrics.originalReportsReceivedCount)
        assertEquals(1, metrics.originalAwaitingVerificationCount)
        assertEquals(3, metrics.consultantApprovalPendingCount)

        // All 7 automatic alert types generated
        val alertTypes = FdtCalculations.computeAutomaticAlerts(all).map { it.type }.toSet()
        assertTrue(alertTypes.contains(FdtAlertType.MISSING_SOFT_COPY))
        assertTrue(alertTypes.contains(FdtAlertType.ORIGINAL_REPORT_PENDING))
        assertTrue(alertTypes.contains(FdtAlertType.ORIGINAL_RECEIVED_NOT_SCANNED))
        assertTrue(alertTypes.contains(FdtAlertType.FAILED_FDT_RESULT))
        assertTrue(alertTypes.contains(FdtAlertType.AWAITING_CONSULTANT_APPROVAL))
        assertTrue(alertTypes.contains(FdtAlertType.DUPLICATE_LAB_REPORT_NO))
        assertTrue(alertTypes.contains(FdtAlertType.INCOMPLETE_FDT_RECORD))

        // Role permission checks across all 7 roles
        assertTrue(ProjectRole.Administrator.canAdminProject)
        assertTrue(ProjectRole.Laboratory_Coordinator.canUploadSoftCopy)
        assertFalse(ProjectRole.Laboratory_Coordinator.canReceiveOriginalReport)
        assertTrue(ProjectRole.Document_Controller.canUploadSoftCopy)
        assertTrue(ProjectRole.Document_Controller.canReceiveOriginalReport)
        assertTrue(ProjectRole.Document_Controller.canVerifyOriginalReport)
        assertFalse(ProjectRole.Viewer.canUploadSoftCopy)
        assertFalse(ProjectRole.Site_Engineer.canVerifyOriginalReport)
    }

    @Test
    fun densityTestMethodAndFieldDensityTestRoundTripPreservesMethodOmcSandWeightAndPhotos() {
        assertEquals(DensityTestMethod.SAND_CONE, DensityTestMethod.fromRaw("Sand Cone (ASTM D1556)"))
        assertEquals(DensityTestMethod.NUCLEAR_GAUGE, DensityTestMethod.fromRaw("Nuclear Gauge (ASTM D6938)"))
        assertEquals(DensityTestMethod.NUCLEAR_GAUGE, DensityTestMethod.fromRaw("D6938"))

        val project = FdtProject(
            id = "proj_methods",
            ownerUid = "uid_1",
            memberUids = listOf("uid_1"),
            projectName = "Corridor Phase 2",
            contractNumber = "C-202",
            defaultAcceptanceCriteria = 95.0
        )
        val photo = SitePhotoAttachment(
            photoId = "photo_abc123",
            dataUri = "data:image/jpeg;base64,/9j/4AAQ",
            caption = "Test hole at 10+250",
            attachmentType = AttachmentKind.SITE_PHOTO.name,
            fileName = "camerax_site_1.jpg",
            mimeType = "image/jpeg"
        )
        val sandConeTest = FieldDensityTest(
            station = "10+250",
            offset = "3.5m LHS",
            depth = "250 mm",
            moistureContent = 7.4,
            dryDensity = 2.115,
            wetDensity = 2.272,
            maxDryDensity = 2.18,
            omc = 7.0,
            sandWeightGrams = 1650.0,
            testMethod = DensityTestMethod.SAND_CONE.label,
            sitePhotos = listOf(photo),
            projectReference = "FDT-101",
            soilType = "Subgrade",
            testingDate = "2026-12-07"
        )

        val record = sandConeTest.toFdtRecord(project, "FDT-101", "uid_1", "Site Eng", "Subgrade")
        assertEquals(DensityTestMethod.SAND_CONE.label, record.testMethod)
        assertEquals(7.0, record.omc!!, 0.01)
        assertEquals(1650.0, record.spots.first().sandWeightGrams!!, 0.1)
        assertEquals(1, record.sitePhotos.size)
        assertEquals("photo_abc123", record.sitePhotos.first().photoId)
        assertEquals(97.0, record.spots.first().compactionPct!!, 0.1)
        assertEquals(FdtResult.PASS, record.overallResultEnum)

        val roundTrip = record.toFieldDensityTest(project.projectName)
        assertEquals(DensityTestMethod.SAND_CONE, roundTrip.testMethodEnum)
        assertEquals("10+250", roundTrip.station)
        assertEquals("250 mm", roundTrip.depth)
        assertEquals(7.0, roundTrip.omc!!, 0.01)
        assertEquals(1650.0, roundTrip.sandWeightGrams!!, 0.1)
        assertEquals(1, roundTrip.sitePhotos.size)
        assertEquals("photo_abc123", roundTrip.sitePhotos.first().photoId)
    }

    @Test
    fun fdtTestingStandardRestrictedToAstmAndBsenAndInsideWetDensityCalculatesAccurately() {
        assertEquals(2, FdtTestingStandard.entries.size)
        assertEquals("ASTM", FdtTestingStandard.ASTM.code)
        assertEquals("BSEN", FdtTestingStandard.BS_EN.code)
        assertEquals(FdtTestingStandard.ASTM, FdtTestingStandard.fromRaw("ASTM D1556"))
        assertEquals(FdtTestingStandard.BS_EN, FdtTestingStandard.fromRaw("BS 1377-9"))
        assertEquals(FdtTestingStandard.BS_EN, FdtTestingStandard.fromRaw("BSEN"))

        val sandResult = FdtCalculations.calculateInsideWetDensitySandReplacement(
            wetSoilPlusTrayGrams = 3650.0,
            trayGrams = 150.0,
            sandBeforeGrams = 6000.0,
            sandAfterGrams = 2400.0,
            sandInConeGrams = 1350.0,
            sandBulkDensityGcc = 1.42
        )
        assertNull(sandResult.validationError)
        assertEquals(3500.0, sandResult.netWetSoilGrams!!, 0.1)
        assertEquals(2250.0, sandResult.sandInHoleGrams!!, 0.1)
        assertNotNull(sandResult.holeVolumeCc)
        assertNotNull(sandResult.wetDensityGcc)
        assertTrue(sandResult.wetDensityGcc!! in 2.15..2.30)

        val vol = FdtCalculations.calculateCutterVolumeCc(diameterMm = 100.0, heightMm = 127.3)
        assertEquals(999.8, vol!!, 1.0)
        val cutterResult = FdtCalculations.calculateInsideWetDensityCoreCutter(
            cutterPlusWetSoilGrams = 3150.0,
            emptyCutterGrams = 950.0,
            cutterVolumeCc = vol
        )
        assertNull(cutterResult.validationError)
        assertEquals(2200.0, cutterResult.netWetSoilGrams!!, 0.1)
        assertEquals(2.200, cutterResult.wetDensityGcc!!, 0.005)
    }

    @Test
    fun materialCatalogDefaultsAndMaterialTestingRequestMapCorrectly() {
        assertTrue(MaterialCatalogDefaults.isFdtRelatedMaterial("Subgrade"))
        assertTrue(MaterialCatalogDefaults.isFdtRelatedMaterial("Embankment Fill"))
        assertTrue(MaterialCatalogDefaults.isFdtRelatedMaterial("Road Base / Wet Mix Macadam"))
        assertFalse(MaterialCatalogDefaults.isFdtRelatedMaterial("Structural Concrete"))
        assertFalse(MaterialCatalogDefaults.isFdtRelatedMaterial("Reinforcement Steel"))
        assertFalse(MaterialCatalogDefaults.isFdtRelatedMaterial("Bituminous / Asphalt Mix"))

        val req = MaterialTestingRequest(
            id = "mtr_1",
            projectId = "proj_1",
            ownerUid = "uid_1",
            memberUids = listOf("uid_1"),
            serialNumber = 1L,
            requestNumber = "MTR-001",
            requestDate = "2026-12-09",
            materialName = "Subbase (Granular)",
            materialSource = "Quarry A",
            layerOrStructure = "Subbase Layer 1",
            requestScope = MaterialGroupScope.AS_PER_REQUIREMENTS.name,
            relatedToFdt = true,
            testMethodStandard = "BS 1377",
            requiredTests = listOf("MDD & OMC (Proctor)", "CBR"),
            projectRequirementNotes = "BSEN BS 1377 Proctor",
            status = MaterialTestingRequestStatus.REQUESTED.name,
            createdBy = "uid_1"
        )
        val map = req.toCreateMap()
        assertEquals("BSEN", map["testMethodStandard"])
        assertEquals("AS_PER_REQUIREMENTS", map["requestScope"])
        assertEquals(true, map["relatedToFdt"])
        assertEquals("REQUESTED", map["status"])
    }

    @Test
    fun densityCalculatorCivilUtilitiesAndProctorComparisonEvaluateCorrectly() {
        // 1. Wet density = 2250 g / 1000 cc = 2.250 g/cc
        assertEquals(2.250, DensityCalculator.calculateWetDensity(2250.0, 1000.0)!!, 0.001)
        assertNull(DensityCalculator.calculateWetDensity(0.0, 1000.0))
        assertNull(DensityCalculator.calculateWetDensity(2250.0, 0.0))

        // 2. Moisture content direct and from tin weights:
        //    (270 - 250) / (250 - 50) * 100 = 20 / 200 * 100 = 10.0%
        assertEquals(10.0, DensityCalculator.calculateMoistureContent(220.0, 200.0)!!, 0.1)
        assertEquals(10.0, DensityCalculator.calculateMoistureContentFromTin(270.0, 250.0, 50.0)!!, 0.1)
        assertNull(DensityCalculator.calculateMoistureContent(190.0, 200.0))

        // 3. Dry density = 2.250 / (1 + 10.0 / 100) = 2.045 g/cc
        val dry = DensityCalculator.calculateFieldDryDensity(2.250, 10.0)!!
        assertEquals(2.045, dry, 0.001)

        // 4. Proctor comparison against MDD=2.120 g/cc, OMC=8.5%, Req=95%, Tol=±2.0%
        //    Compaction = (2.045 / 2.120) * 100 = 96.5% (>= 95% -> PASS, +1.5% margin, moisture +1.5% within ±2.0%)
        val passComparison = DensityCalculator.compareWithProctorTest(
            wetDensityGcc = 2.250,
            moistureContentPct = 10.0,
            proctorMddGcc = 2.120,
            proctorOmcPct = 8.5,
            requiredCompactionPct = 95.0,
            moistureTolerancePct = 2.0
        )
        assertEquals(2.045, passComparison.fieldDryDensityGcc!!, 0.001)
        assertEquals(96.5, passComparison.compactionPct!!, 0.1)
        assertEquals(1.5, passComparison.compactionMarginPct!!, 0.1)
        assertEquals(1.5, passComparison.moistureDeviationFromOmcPct!!, 0.1)
        assertEquals(true, passComparison.withinMoistureTolerance)
        assertEquals(true, passComparison.meetsCompactionRequirement)
        assertEquals(FdtResult.PASS, passComparison.status)

        // 5. Out-of-tolerance moisture when enforceMoistureTolerance = true -> FAIL even if density passes
        val moistureFail = DensityCalculator.compareWithProctorTest(
            wetDensityGcc = 2.250,
            moistureContentPct = 11.5,
            proctorMddGcc = 2.120,
            proctorOmcPct = 8.5,
            requiredCompactionPct = 95.0,
            moistureTolerancePct = 2.0,
            enforceMoistureTolerance = true
        )
        assertEquals(false, moistureFail.withinMoistureTolerance)
        assertEquals(FdtResult.FAIL, moistureFail.status)

        // 6. Missing MDD -> PENDING
        val pending = DensityCalculator.compareWithProctorTest(
            wetDensityGcc = 2.250,
            moistureContentPct = 10.0,
            proctorMddGcc = null,
            requiredCompactionPct = 95.0
        )
        assertEquals(FdtResult.PENDING, pending.status)
    }

    @Test
    fun schemaModelsMatchSqlColumnsAndEvaluateWithAcceptanceCriteria() {
        val layerType = SoilLayerType(
            id = "11111111-1111-1111-1111-111111111111",
            projectId = "22222222-2222-2222-2222-222222222222",
            layerName = "Subgrade",
            defaultSoilType = "Clayey Sand (SC)",
            typicalThicknessMm = 300.0,
            fdtRequired = true,
            sortOrder = 2
        )
        val layerSql = layerType.toSqlMap()
        assertEquals("Subgrade", layerSql["layer_name"])
        assertEquals("Clayey Sand (SC)", layerSql["default_soil_type"])
        assertEquals(300.0, layerSql["typical_thickness_mm"])
        assertEquals(true, layerSql["fdt_required"])

        val criteria = AcceptanceCriteria(
            id = "33333333-3333-3333-3333-333333333333",
            projectId = layerType.projectId,
            layerTypeId = layerType.id,
            layerName = "Subgrade",
            minCompactionPct = 98.0,
            moistureTolerancePct = 2.0,
            maxLiftThicknessMm = 300.0,
            testingStandard = "BSEN",
            specClauseReference = "BS 1377-9 / Spec Sec 302"
        )
        assertEquals(FdtTestingStandard.BS_EN, criteria.testingStandardEnum)
        assertEquals(true, criteria.isCompactionSatisfied(98.2))
        assertEquals(false, criteria.isCompactionSatisfied(97.5))
        assertEquals(true, criteria.isMoistureWithinTolerance(9.5, 8.0))
        assertEquals(false, criteria.isMoistureWithinTolerance(10.6, 8.0))
        val criteriaSql = criteria.toSqlMap()
        assertEquals(98.0, criteriaSql["min_compaction_pct"])
        assertEquals(2.0, criteriaSql["moisture_tolerance_pct"])
        assertEquals("BSEN", criteriaSql["testing_standard"])

        val spot1 = FdtTestSpotRecord(
            id = "44444444-4444-4444-4444-444444444444",
            projectId = layerType.projectId,
            fdtRecordId = "55555555-5555-5555-5555-555555555555",
            testNo = 1,
            spotChainage = "1+200",
            spotPosition = "CL",
            offsetDistance = "0.0m",
            depthMm = 250.0,
            wetDensity = 2.260,
            sandWeightGrams = 1580.0,
            moistureContentPct = 8.2
        )
        val spotSql = spot1.toSqlMap()
        assertEquals(250.0, spotSql["depth_mm"])
        assertEquals("0.0m", spotSql["offset_distance"])
        assertEquals(1580.0, spotSql["sand_weight_grams"])

        val schemaRecord = FdtTestRecord(
            id = spot1.fdtRecordId,
            projectId = layerType.projectId,
            layerTypeId = layerType.id,
            serialNumber = 12,
            testingDate = "2026-12-10",
            testRequestNumber = "TR-2026-012",
            senderRefNumber = "GTL-EW-FDT-1550",
            layerReference = "Subgrade",
            soilType = "Clayey Sand (SC)",
            testMethod = "BSEN",
            mdd = 2.100,
            omc = 8.0,
            acceptanceThreshold = 95.0,
            requiredTests = 1,
            createdBy = "66666666-6666-6666-6666-666666666666",
            spots = listOf(spot1)
        )
        val evaluated = DensityCalculator.evaluateSchemaRecord(schemaRecord, criteria)
        assertEquals(criteria.id, evaluated.acceptanceCriteriaId)
        assertEquals(98.0, evaluated.acceptanceThreshold, 0.01)
        // dry = 2.260 / 1.082 = 2.089 g/cc; compaction = 2.089 / 2.100 * 100 = 99.5% >= 98.0% -> PASS
        assertEquals(2.089, evaluated.spots.first().fieldDryDensity!!, 0.002)
        assertEquals(99.5, evaluated.spots.first().compactionPct!!, 0.2)
        assertEquals(FdtResult.PASS.name, evaluated.spots.first().result)
        assertEquals(FdtResult.PASS.name, evaluated.overallResult)

        val recordSql = evaluated.toSqlMap()
        assertEquals("TR-2026-012", recordSql["test_request_number"])
        assertEquals("BSEN", recordSql["test_method"])
        assertEquals(98.0, recordSql["acceptance_threshold"])

        // Round-trip conversion to existing FdtRecord and back
        val domainRecord = evaluated.toFdtRecord()
        assertEquals("GTL-EW-FDT-1550", domainRecord.senderRefNumber)
        assertEquals(FdtResult.PASS, domainRecord.overallResultEnum)
        val roundTrippedSchema = domainRecord.toFdtTestRecord(
            layerTypeId = layerType.id,
            acceptanceCriteriaId = criteria.id,
            testRequestNumber = "TR-2026-012"
        )
        assertEquals(evaluated.senderRefNumber, roundTrippedSchema.senderRefNumber)
        assertEquals(evaluated.spots.first().compactionPct!!, roundTrippedSchema.spots.first().compactionPct!!, 0.01)
    }

    @Test
    fun moistureTinAndPerMaterialSerialCountersAssignSeparately() {
        val tin = FdtCalculations.calculateMoistureTinResult(
            wetSoilPlusTinGrams = 158.0,
            drySoilPlusTinGrams = 148.0,
            emptyTinGrams = 48.0
        )
        assertNull(tin.validationError)
        assertEquals(10.0, tin.waterMassGrams!!, 0.01)
        assertEquals(100.0, tin.drySoilMassGrams!!, 0.01)
        assertEquals(10.0, tin.moistureContentPct!!, 0.1)

        val invalidTin = FdtCalculations.calculateMoistureTinResult(
            wetSoilPlusTinGrams = 130.0,
            drySoilPlusTinGrams = 140.0,
            emptyTinGrams = 40.0
        )
        assertNotNull(invalidTin.validationError)

        val existing = listOf(
            FdtRecord(id = "r1", senderRefNumber = "FDT-1", layerReference = "Embankment", materialSerialNumber = 2L, materialSerialLabel = "EMB-002"),
            FdtRecord(id = "r2", senderRefNumber = "FDT-2", layerReference = "Subbase", materialSerialNumber = 1L, materialSerialLabel = "SB-001"),
            FdtRecord(id = "r3", senderRefNumber = "FDT-3", layerReference = "Road Base", materialSerialNumber = 4L, materialSerialLabel = "RB-004")
        )
        val project = FdtProject(
            id = "p1",
            materialSerialCounters = mapOf("WET_MIX" to 5L)
        )

        val nextEmb = FdtCalculations.computeNextMaterialSerial(project, existing, "Embankment")
        assertEquals("EMB-003", nextEmb.formattedLabel)
        assertEquals(3L, nextEmb.nextNumber)

        val nextBkf = FdtCalculations.computeNextMaterialSerial(project, existing, "Backfilling")
        assertEquals("BF-001", nextBkf.formattedLabel)
        assertEquals(1L, nextBkf.nextNumber)

        val nextSb = FdtCalculations.computeNextMaterialSerial(project, existing, "Subbase")
        assertEquals("SB-002", nextSb.formattedLabel)

        val nextRb = FdtCalculations.computeNextMaterialSerial(project, existing, "Road Base")
        assertEquals("RB-005", nextRb.formattedLabel)

        val nextWmm = FdtCalculations.computeNextMaterialSerial(project, existing, "Wet Mix Macadam")
        assertEquals("WMM-006", nextWmm.formattedLabel)
    }

    @Test
    fun proctorCurveAndPerMaterialTrendsGroupAndEvaluateAccurately() {
        val curve = FdtCalculations.generateProctorCurvePoints(mdd = 2.18, omc = 8.5, pointsCount = 25)
        assertEquals(25, curve.size)
        val peak = curve.maxByOrNull { it.second }!!
        assertEquals(2.18, peak.second, 0.005)
        assertEquals(8.5, peak.first, 0.6)

        val records = listOf(
            FdtRecord(
                id = "r1",
                senderRefNumber = "FDT-101",
                testingDate = "2026-12-10",
                layerReference = "Embankment",
                soilType = "Clayey Sand",
                mdd = 2.12,
                omc = 9.0,
                spots = listOf(
                    FdtTestSpot(spotPosition = "CL", wetDensity = 2.25, moistureContentPct = 8.8, fieldDryDensity = 2.068, compactionPct = 97.5, result = FdtResult.PASS.name)
                )
            ),
            FdtRecord(
                id = "r2",
                senderRefNumber = "FDT-102",
                testingDate = "2026-12-11",
                layerReference = "Subbase",
                soilType = "Crushed Aggregate",
                mdd = 2.28,
                omc = 6.2,
                spots = listOf(
                    FdtTestSpot(spotPosition = "LHS", wetDensity = 2.38, moistureContentPct = 6.1, fieldDryDensity = 2.243, compactionPct = 98.4, result = FdtResult.PASS.name)
                )
            )
        )
        val perMat = FdtCalculations.extractPerMaterialTrends(records)
        assertEquals(2, perMat.size)
        assertTrue(perMat.containsKey("Embankment"))
        assertTrue(perMat.containsKey("Subbase"))
        assertEquals(1, perMat["Embankment"]?.size)
        assertEquals(1, perMat["Subbase"]?.size)
    }

    @Test
    fun laboratoryMemberRoleAndMidProjectImportExtractionPreserveDataSafely() {
        assertTrue(ProjectRole.Laboratory_Coordinator.canRaiseFdtRequest)
        assertTrue(ProjectRole.Laboratory_Coordinator.canManageLabReports)
        assertFalse(ProjectRole.Laboratory_Coordinator.canAdminProject)

        val headers = listOf(
            "Testing Date",
            "FDT Ref",
            "Material",
            "Test Method",
            "Quality Test Report",
            "Material Serial",
            "Chainage",
            "Wet Density",
            "Field Moisture",
            "MDD",
            "Compaction %"
        )
        val mapping = ImportExportManager.inferColumnMapping(headers)
        assertTrue(mapping.qualityReportRefCol >= 0)
        assertTrue(mapping.materialSerialCol >= 0)
        assertTrue(mapping.testMethodCol >= 0)

        val sheet = TabularSheetData(
            fileName = "mid_project_register.csv",
            fileType = "CSV",
            headers = headers,
            rows = listOf(
                listOf("2026-12-12", "FDT-050", "Subbase", "BSEN", "QTR-SB-009", "SB-004", "3+400", "2.35", "6.2", "2.26", "97.9"),
                listOf("2026-12-12", "FDT-001", "Embankment", "ASTM", "QTR-EMB-001", "EMB-001", "0+100", "2.20", "8.5", "2.10", "96.5")
            )
        )
        val project = FdtProject(id = "p1", projectName = "Highway Pkg 2", defaultAcceptanceCriteria = 95.0)
        val existing = listOf(FdtRecord(id = "ex1", senderRefNumber = "FDT-001", layerReference = "Embankment"))
        val summary = ImportExportManager.buildImportPreview(sheet, mapping, project, existing)
        assertEquals(2, summary.items.size)
        val newItem = summary.items.first { it.record.senderRefNumber == "FDT-050" }
        val dupItem = summary.items.first { it.record.senderRefNumber == "FDT-001" }
        assertFalse(newItem.isDuplicateRef)
        assertTrue(dupItem.isDuplicateRef)
        assertEquals("BSEN", newItem.record.testMethod)
        assertEquals("QTR-SB-009", newItem.record.qualityTestReportRef)
        assertEquals("SB-004", newItem.record.materialSerialLabel)
    }
}
