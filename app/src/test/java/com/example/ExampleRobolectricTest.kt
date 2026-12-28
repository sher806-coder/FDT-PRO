package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.content.FileProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.AiAssistantRepository
import com.example.data.DataRepository
import com.example.data.FieldDensityTestRepository
import com.example.data.ImportExportManager
import com.example.data.LocalGuestFdtRepository
import com.example.data.NetworkMonitor
import com.example.data.UserPreferences
import com.example.domain.FdtCalculations
import com.example.model.AttachmentKind
import com.example.model.ConsultantApprovalStatus
import com.example.model.DataSyncStatus
import com.example.model.DensityTestMethod
import com.example.model.DocumentControlStatus
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.FieldDensityTest
import com.example.model.FieldDensityTestSummary
import com.example.model.LabReportStatus
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.OverallDocumentStatus
import com.example.model.ProjectRole
import com.example.model.ReportType
import com.example.model.SitePhotoAttachment
import com.example.model.toFdtRecord
import com.example.model.toFieldDensityTest
import com.example.ui.FdtEntryFormState
import com.example.ui.FdtViewModel
import com.example.ui.buildDashboardFilterScopeNote
import com.example.ui.components.SitePhotoUtils
import com.example.ui.formatSpecSummary
import com.example.ui.mergeScannedRequestIntoForm
import com.example.ui.mergeSpecificationIntoProject
import android.app.Application
import android.content.Intent
import java.util.zip.ZipFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.model.FdtTestingStandard
import com.example.model.MaterialGroupScope
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.ui.screens.DataEntryScreen
import android.net.Uri
import com.example.data.GoogleDriveBackupManager
import com.example.model.ProjectChatMessage
import com.example.ui.DataUiState
import com.example.ui.components.SyncStatusChip
import com.example.ui.screens.FdtEntryScreen
import com.example.ui.screens.FieldDensityFormScreen
import com.example.ui.screens.MasterRegisterScreen
import com.example.ui.screens.MaterialTestingScreen
import com.example.ui.screens.ProjectsAndAdminScreen
import com.example.ui.screens.SummaryTrendsScreen
import com.example.ui.screens.TeamChatScreen
import com.example.ui.theme.FdtProTheme
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("FDT Pro", appName)
  }

  @Test
  fun `guest repository starts clean empty and persists projects FDTs and reset locally`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo1 = LocalGuestFdtRepository(context)
    repo1.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)
    assertFalse(repo1.isCloudBacked)

    // Module 1: clean initial state with no auto-seeded demo projects
    val initialProjects = repo1.observeProjects(LocalGuestFdtRepository.GUEST_UID).first()
    assertTrue(initialProjects.isEmpty())

    // Create a clean project with 3 company logos
    val createdId = repo1.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Green Valley Expressway",
        contractNumber = "CV-2025-001",
        employer = "National Highway Authority",
        consultant = "AECOM",
        contractor = "BuildRight Construction",
        location = "Corridor Section A",
        startDate = "2026-01-01",
        completionDate = "2027-12-31",
        description = "Highway earthworks and compaction QA/QC"
      )
    ).getOrThrow()

    val projectsAfterCreate = repo1.observeProjects(LocalGuestFdtRepository.GUEST_UID).first()
    assertEquals(1, projectsAfterCreate.size)
    val proj = projectsAfterCreate.first()
    assertEquals(createdId, proj.id)
    assertTrue(proj.active)

    val newRec = FdtRecord(
      projectId = proj.id,
      testingDate = "2026-11-18",
      wirNumber = "WIR-2026-0147",
      senderRefNumber = "GTL-EW-FDT-9999",
      layerReference = "Subgrade",
      mdd = 2.20,
      omc = 7.0,
      requiredTests = 1L,
      totalTestsDone = 1L,
      overallResult = FdtResult.PASS.name,
      spots = listOf(
        FdtTestSpot(
          spotChainage = "05+100",
          spotPosition = "C",
          wetDensity = 2.33,
          moistureContentPct = 7.1,
          fieldDryDensity = 2.176,
          compactionPct = 98.9,
          result = FdtResult.PASS.name
        )
      )
    )
    val saveResult = repo1.saveFdtRecord(proj, newRec, emptyList(), "Guest", null)
    assertTrue(saveResult.isSuccess)

    // Re-instantiate repository to verify JSON disk persistence
    val repo2 = LocalGuestFdtRepository(context)
    val reloaded = repo2.observeFdtRecords(proj.id, LocalGuestFdtRepository.GUEST_UID).first()
    assertTrue(reloaded.any { it.senderRefNumber == "GTL-EW-FDT-9999" })

    // Verify Reset Application Data wipes everything cleanly and does NOT re-seed demo data
    assertTrue(repo2.resetApplicationData(LocalGuestFdtRepository.GUEST_UID).isSuccess)
    val repo3 = LocalGuestFdtRepository(context)
    assertTrue(repo3.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().isEmpty())
  }

  @Test
  fun `csv and xlsx exporters produce non-empty valid files`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val proj = FdtProject(
      id = "p_export",
      projectName = "Al Fujairah Corridor",
      contractNumber = "CMW-2016-NO15",
      employer = "Ministry",
      consultant = "Parsons",
      contractor = "GTL"
    )
    val rec = FdtRecord(
      serialNumber = 1L,
      testingDate = "2026-11-18",
      wirNumber = "WIR-101",
      senderRefNumber = "GTL-EW-FDT-1550",
      packageName = "Pkg-1",
      roadStructure = "Main Road",
      chainageFrom = "10+000",
      chainageTo = "10+200",
      side = "LHS",
      layerReference = "Embankment",
      layerRefNo = "EMB-L10",
      layerThicknessMm = 250.0,
      mdd = 2.16,
      omc = 7.2,
      acceptanceThreshold = 95.0,
      overallResult = FdtResult.PASS.name,
      spots = listOf(
        FdtTestSpot(
          spotChainage = "10+050",
          spotPosition = "L",
          wetDensity = 2.25,
          moistureContentPct = 7.1,
          fieldDryDensity = 2.101,
          compactionPct = 97.3,
          result = FdtResult.PASS.name
        )
      )
    )

    val xlsxRes = ImportExportManager.exportToXlsx(context, proj, listOf(rec), ReportType.COMPLETE_REGISTER)
    assertTrue(xlsxRes.isSuccess)
    val xlsxFile = xlsxRes.getOrThrow()
    assertTrue(xlsxFile.exists() && xlsxFile.name.endsWith(".xlsx") && xlsxFile.length() > 100)

    val csvRes = ImportExportManager.exportToCsv(context, proj, listOf(rec), ReportType.COMPLETE_REGISTER)
    assertTrue(csvRes.isSuccess)
    val csvFile = csvRes.getOrThrow()
    assertTrue(csvFile.exists() && csvFile.length() > 50)
    assertTrue(csvFile.readText().contains("GTL-EW-FDT-1550"))

    val scopeNote = buildDashboardFilterScopeNote(FdtFilters(packageFilter = "Pkg-1", resultFilter = FdtResult.PASS))
    assertTrue(scopeNote.contains("Pkg: Pkg-1"))
    assertTrue(scopeNote.contains("Result: PASS"))
  }

  @Test
  fun `specification scan JSON parses criteria and merges into project`() {
    val aiRepo = AiAssistantRepository()
    val rawJson = """
      {
        "defaultCompactionPct": 95.0,
        "layerCriteria": [
          { "layerName": "Embankment", "minCompactionPct": 95.0 },
          { "layerName": "Subgrade", "minCompactionPct": 98.0 },
          { "layerName": "Capping Layer", "minCompactionPct": 98.5 }
        ],
        "testingFrequencyNote": "1 test per 500 m2 per compacted lift",
        "moistureToleranceNote": "+/- 2% of OMC",
        "liftThicknessNote": "Max 250 mm compacted thickness",
        "summaryNotes": "Section 305 Earthworks Specification"
      }
    """.trimIndent()

    val parsed = aiRepo.parseScannedSpecificationJson(rawJson, "Contract_Specs_Sec305.pdf")
    assertEquals(95.0, parsed.defaultCompactionPct!!, 0.01)
    assertEquals(98.0, parsed.layerCriteria["Subgrade"]!!, 0.01)
    assertEquals(98.5, parsed.layerCriteria["Capping Layer"]!!, 0.01)

    val project = FdtProject(id = "p_spec", projectName = "Highway Pkg 1", contractNumber = "CON-01")
    val updated = mergeSpecificationIntoProject(project, parsed)
    assertEquals(95.0, updated.defaultAcceptanceCriteria!!, 0.01)
    assertEquals(98.0, updated.layerAcceptanceCriteria["Subgrade"]!!, 0.01)
    assertTrue(updated.layerOptions.contains("Capping Layer"))

    val summary = formatSpecSummary(parsed)
    assertTrue(summary.contains("Contract_Specs_Sec305.pdf"))
    assertTrue(summary.contains("1 test per 500 m2"))
  }

  @Test
  fun `fdt request scan JSON parses fields and auto-evaluates spots`() {
    val aiRepo = AiAssistantRepository()
    val project = FdtProject(
      id = "p_req",
      projectName = "Corridor Project",
      contractNumber = "CON-02",
      layerAcceptanceCriteria = mapOf("Subgrade" to 98.0)
    )
    val rawJson = """
      {
        "testingDate": "2026-11-19",
        "wirNumber": "WIR-EW-402",
        "senderRefNumber": "GTL-EW-FDT-1601",
        "packageName": "Pkg-2",
        "roadStructure": "Main Carriageway",
        "chainageFrom": "12+100",
        "chainageTo": "12+250",
        "side": "RHS",
        "layerReference": "Subgrade",
        "layerRefNo": "SG-01",
        "layerThicknessMm": 200,
        "mdd": 2.20,
        "omc": 6.5,
        "requiredTests": 2,
        "remarks": "Ready for QA inspection",
        "spots": [
          {
            "spotChainage": "12+150",
            "spotPosition": "L",
            "wetDensity": 2.31,
            "moistureContentPct": 6.6
          },
          {
            "spotChainage": "12+220",
            "spotPosition": "R",
            "compactionPct": 96.2
          }
        ]
      }
    """.trimIndent()

    val scanned = aiRepo.parseScannedFdtRequestJson(rawJson, project)
    val merged = mergeScannedRequestIntoForm(
      prev = FdtEntryFormState(projectName = project.projectName),
      scanned = scanned,
      project = project
    )
    assertEquals("WIR-EW-402", merged.wirNumber)
    assertEquals("GTL-EW-FDT-1601", merged.senderRefNumber)
    assertTrue(merged.isManualRefOverride)
    assertEquals("12+100 to 12+250", merged.testLocation)
    assertEquals("Subgrade", merged.layerReference)
    assertEquals("200", merged.layerThicknessMm)
    assertEquals("2.2", merged.mdd)
    assertEquals("2", merged.requiredTests)
    assertEquals(2, merged.spots.size)
    // First spot: 2.31 / 1.066 = 2.167 dry density -> 2.167 / 2.20 = 98.5% >= 98.0% -> PASS
    assertEquals(FdtResult.PASS, merged.spots[0].resultEnum)
    // Second spot: 96.2% < 98.0% -> FAIL
    assertEquals(FdtResult.FAIL, merged.spots[1].resultEnum)
  }

  @Test
  fun `filtered dashboard scope note summarizes active filters`() {
    val allNote = buildDashboardFilterScopeNote(FdtFilters())
    assertTrue(allNote.contains("All Project Records"))

    val filteredNote = buildDashboardFilterScopeNote(
      FdtFilters(packageFilter = "Pkg-2", layerFilter = "Subgrade", resultFilter = FdtResult.FAIL)
    )
    assertTrue(filteredNote.contains("Pkg: Pkg-2"))
    assertTrue(filteredNote.contains("Layer: Subgrade"))
    assertTrue(filteredNote.contains("Result: FAIL"))
  }

  @Test
  fun `site wet-density calculator computes dry density, compaction, and pass-fail verdict`() {
    val wetDensity = FdtCalculations.calculateWetDensityFromMassVolume(3850.0, 1710.0)
    assertNotNull(wetDensity)
    assertEquals(2.251, wetDensity!!, 0.002)

    val moisture = FdtCalculations.calculateMoistureFromWeights(214.4, 200.0)
    assertNotNull(moisture)
    assertEquals(7.2, moisture!!, 0.01)

    val passEval = FdtCalculations.evaluateSiteFdtFromWetDensity(
      wetDensity = 2.31,
      moistureContentPct = 6.6,
      mdd = 2.20,
      acceptanceThresholdPct = 98.0
    )
    assertEquals(2.167, passEval.fieldDryDensity!!, 0.002)
    assertEquals(98.5, passEval.compactionPct!!, 0.1)
    assertEquals(0.5, passEval.marginPct!!, 0.1)
    assertEquals(FdtResult.PASS, passEval.result)

    val failEval = FdtCalculations.evaluateSiteFdtFromWetDensity(
      wetDensity = 2.18,
      moistureContentPct = 8.0,
      mdd = 2.20,
      acceptanceThresholdPct = 98.0
    )
    assertEquals(FdtResult.FAIL, failEval.result)
    assertTrue((failEval.marginPct ?: 0.0) < 0.0)
  }

  @Test
  fun `ink contrast enhancement and record note-sketch attachment persist across reloads`() = runBlocking {
    val bmp = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.WHITE)
    }
    val dataUri = SitePhotoUtils.encodeBitmapToDataUri(
      bitmap = bmp,
      maxDimensionPx = 1024,
      initialQuality = 76,
      enhanceContrast = true
    )
    assertTrue(dataUri.startsWith("data:image/jpeg;base64,"))
    assertTrue(dataUri.length <= SitePhotoUtils.MAX_DATA_URI_LENGTH)

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo1 = LocalGuestFdtRepository(context)
    repo1.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)
    val projId = repo1.seedReferenceDemoProject("Guest").getOrThrow()
    val proj = repo1.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }
    val records = repo1.observeFdtRecords(proj.id, LocalGuestFdtRepository.GUEST_UID).first()
    val target = records.first()

    val attachments = listOf(
      SitePhotoAttachment(
        photoId = "att_note_1",
        dataUri = dataUri,
        caption = "Sand Cone Calibration Note",
        attachmentType = AttachmentKind.HANDWRITTEN_NOTE.name,
        capturedByUid = LocalGuestFdtRepository.GUEST_UID,
        capturedByName = "Guest",
        capturedAtDisplay = "2026-11-19 10:15"
      ),
      SitePhotoAttachment(
        photoId = "att_sketch_1",
        dataUri = dataUri,
        caption = "Ch 10+200 Trench Cross-Section",
        attachmentType = AttachmentKind.TECHNICAL_SKETCH.name,
        capturedByUid = LocalGuestFdtRepository.GUEST_UID,
        capturedByName = "Guest",
        capturedAtDisplay = "2026-11-19 10:16"
      )
    )

    val updateRes = repo1.updateRecordAttachments(
      project = proj,
      record = target,
      attachments = attachments,
      actionNote = "Attached field note & trench sketch",
      actorName = "Guest"
    )
    assertTrue(updateRes.isSuccess)

    val logs = repo1.observeAuditLogs(proj.id, LocalGuestFdtRepository.GUEST_UID).first()
    assertTrue(logs.any { it.action == "ATTACH_NOTE_SKETCH" && it.entityRef == target.senderRefNumber })

    val repo2 = LocalGuestFdtRepository(context)
    val reloadedTarget = repo2.observeFdtRecords(proj.id, LocalGuestFdtRepository.GUEST_UID)
      .first()
      .first { it.id == target.id }
    assertEquals(2, reloadedTarget.sitePhotos.size)
    assertEquals(AttachmentKind.HANDWRITTEN_NOTE, reloadedTarget.sitePhotos[0].attachmentKindEnum)
    assertEquals(AttachmentKind.TECHNICAL_SKETCH, reloadedTarget.sitePhotos[1].attachmentKindEnum)
  }

  @Test
  fun `sand weight and trial trench fields persist cleanly in guest repository`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo1 = LocalGuestFdtRepository(context)
    repo1.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)
    val projId = repo1.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "R1181/3B1 Trial Trench Works",
        contractNumber = "R1181/3B1"
      )
    ).getOrThrow()
    val proj = repo1.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }

    val rec = FdtRecord(
      projectId = proj.id,
      testingDate = "2026-09-08",
      wirNumber = "ITR-TT-88",
      senderRefNumber = "REQ-TT-2026-088",
      packageName = "Zone-3",
      roadStructure = "Al Khawaneej St",
      chainageFrom = "TT-14",
      layerReference = "5th Final",
      layerRefNo = "SH-04",
      mdd = 2.18,
      omc = 7.2,
      requiredTests = 1L,
      totalTestsDone = 1L,
      overallResult = FdtResult.PASS.name,
      spots = listOf(
        FdtTestSpot(
          spotChainage = "0+025",
          spotPosition = "CL",
          wetDensity = 2.26,
          sandWeightGrams = 3620.0,
          moistureContentPct = 7.1,
          fieldDryDensity = 2.11,
          compactionPct = 96.8,
          result = FdtResult.PASS.name,
          zone = "Zone-3",
          sheetNo = "SH-04",
          trenchNo = "TT-14",
          testNo = 1
        )
      )
    )
    assertTrue(repo1.saveFdtRecord(proj, rec, emptyList(), "Guest", null).isSuccess)

    val repo2 = LocalGuestFdtRepository(context)
    val reloaded = repo2.observeFdtRecords(proj.id, LocalGuestFdtRepository.GUEST_UID)
      .first()
      .first { it.senderRefNumber == "REQ-TT-2026-088" }
    val spot = reloaded.spots.first()
    assertEquals(3620.0, spot.sandWeightGrams!!, 0.01)
    assertEquals(2.26, spot.wetDensity!!, 0.001)
    assertEquals("Zone-3", spot.zone)
    assertEquals("SH-04", spot.sheetNo)
    assertEquals("TT-14", spot.trenchNo)
    assertEquals(1, spot.testNo)

    val filtered = FdtCalculations.applyFilters(listOf(reloaded), FdtFilters(searchQuery = "TT-14"))
    assertEquals(1, filtered.size)
  }

  @Test
  fun `fdt request scan parses trial trench summary fields and sand weight`() {
    val aiRepo = AiAssistantRepository()
    val project = FdtProject(
      id = "p_tt",
      projectName = "R1181/3B1 Trial Trench Works",
      contractNumber = "R1181/3B1",
      defaultAcceptanceCriteria = 95.0
    )
    val rawJson = """
      {
        "testingDate": "2026-09-08",
        "wirNumber": "ITR-1094",
        "senderRefNumber": "R1181-3B1-FDT-312",
        "roadStructure": "Umm Suqeim St",
        "trenchNo": "TT-09",
        "zone": "Zone-2",
        "sheetNo": "S-03",
        "side": "CL",
        "layerReference": "5th Final",
        "mdd": 2.15,
        "omc": 7.5,
        "specRequiredPct": 95.0,
        "requiredTests": 2,
        "spots": [
          {
            "testNo": 1,
            "trenchNo": "TT-09",
            "zone": "Zone-2",
            "sheetNo": "S-03",
            "spotChainage": "Ch 0+010",
            "spotPosition": "CL",
            "wetDensity": 2.22,
            "sandWeightGrams": 3510.0,
            "moistureContentPct": 7.4
          }
        ]
      }
    """.trimIndent()

    val scanned = aiRepo.parseScannedFdtRequestJson(rawJson, project)
    assertEquals("Zone-2", scanned.zone)
    assertEquals("S-03", scanned.sheetNo)
    assertEquals("TT-09", scanned.trenchNo)
    assertEquals(95.0, scanned.specRequiredPct!!, 0.01)
    assertEquals(3510.0, scanned.spots.first().sandWeightGrams!!, 0.01)

    val merged = mergeScannedRequestIntoForm(
      prev = FdtEntryFormState(projectName = project.projectName),
      scanned = scanned,
      project = project
    )
    assertEquals("Zone-2", merged.zone)
    assertEquals("S-03", merged.sheetNo)
    assertEquals("TT-09", merged.trenchNo)
    assertEquals(3510.0, merged.spots.first().sandWeightGrams!!, 0.01)
  }

  @Test
  fun `summary register pdf csv and xlsx exports match exact 19-column layout`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val proj = FdtProject(
      id = "p_summary_parity",
      projectName = "R1181/3B & 3B1 Trial Trench Utility Works",
      contractNumber = "R1181/3B1",
      defaultAcceptanceCriteria = 95.0
    )
    val rec = FdtRecord(
      serialNumber = 1L,
      testingDate = "2026-11-18",
      wirNumber = "ITR-055",
      senderRefNumber = "REQ-3B1-210",
      packageName = "Z-1",
      roadStructure = "Airport Rd",
      chainageFrom = "TT-21",
      side = "CL",
      layerReference = "5th Final",
      layerRefNo = "SH-02",
      mdd = 2.16,
      omc = 7.2,
      acceptanceThreshold = 95.0,
      overallResult = FdtResult.FAIL.name,
      remarks = "Spot 2 low compaction",
      spots = listOf(
        FdtTestSpot(
          spotId = "sp1",
          spotChainage = "0+015",
          spotPosition = "CL",
          wetDensity = 2.25,
          sandWeightGrams = 3490.0,
          moistureContentPct = 7.1,
          fieldDryDensity = 2.10,
          compactionPct = 97.2,
          result = FdtResult.PASS.name,
          zone = "Z-1",
          sheetNo = "SH-02",
          trenchNo = "TT-21",
          testNo = 1
        ),
        FdtTestSpot(
          spotId = "sp2",
          spotChainage = "0+030",
          spotPosition = "L",
          wetDensity = 2.10,
          sandWeightGrams = 3380.0,
          moistureContentPct = 7.5,
          fieldDryDensity = 1.95,
          compactionPct = 90.3,
          result = FdtResult.FAIL.name,
          zone = "Z-1",
          sheetNo = "SH-02",
          trenchNo = "TT-21",
          testNo = 2
        )
      )
    )

    val csvFile = ImportExportManager.exportToCsv(context, proj, listOf(rec), ReportType.COMPLETE_REGISTER).getOrThrow()
    val csvLines = csvFile.readLines().filter { it.isNotBlank() }
    val headerLine = csvLines.first()
    ImportExportManager.TRIAL_TRENCH_SUMMARY_COLUMNS.forEach { colName ->
      assertTrue("Missing column '$colName' in CSV header: $headerLine", headerLine.contains(colName))
    }
    // 1 header + 2 repeating spot rows
    assertEquals(3, csvLines.size)
    assertTrue(csvLines[1].contains("\"18.11.2026\""))
    assertTrue(csvLines[1].contains("\"REQ-3B1-210\""))
    assertTrue(csvLines[1].contains(",\"97\",\"95%\",\"Passed\","))
    assertTrue(csvLines[2].contains("\"18.11.2026\""))
    assertTrue(csvLines[2].contains("\"REQ-3B1-210\""))
    assertTrue(csvLines[2].contains(",\"90\",\"95%\",\"FAIL\","))

    val summaryRows = ImportExportManager.buildSummaryRegisterRows(listOf(rec))
    assertEquals(2, summaryRows.size)
    assertEquals(19, summaryRows[0].toCellList().size)
    assertEquals("1", summaryRows[0].serialNo.toString())
    assertEquals("18.11.2026", summaryRows[0].testingDateDot)
    assertEquals("97", summaryRows[0].compactionIntStr)
    assertFalse(summaryRows[0].isCompactionRed)
    assertEquals("Passed", summaryRows[0].passedFailed)
    assertEquals("2", summaryRows[1].serialNo.toString())
    assertEquals("18.11.2026", summaryRows[1].testingDateDot)
    assertEquals("90", summaryRows[1].compactionIntStr)
    assertTrue(summaryRows[1].isCompactionRed)
    assertEquals("FAIL", summaryRows[1].passedFailed)

    val xlsxFile = ImportExportManager.exportToXlsx(context, proj, listOf(rec), ReportType.COMPLETE_REGISTER).getOrThrow()
    assertTrue(xlsxFile.exists() && xlsxFile.length() > 300)
  }

  @Test
  fun `lab report AI parsing, lab status metrics, and docx export with 3 logos work cleanly`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val aiRepo = AiAssistantRepository()
    val rawLabJson = """
      {
        "reportNumber": "LAB-2025-1187",
        "wirNumber": "WIR-2025-0147",
        "location": "Ch.1+200",
        "reportDate": "2025-11-05",
        "fieldDensity": 2.09,
        "mdd": 2.12,
        "omc": 8.5,
        "compactionPct": 98.6,
        "resultVerdict": "PASS",
        "recommendedStatus": "Approved",
        "confidenceScore": 0.94,
        "uncertainFields": ["omc"],
        "notes": "Verified by ABC Laboratories"
      }
    """.trimIndent()

    val logoBmp = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.BLUE)
    }
    val logoUri = SitePhotoUtils.encodeLogoBitmapToDataUri(logoBmp)
    val proj = FdtProject(
      id = "p_docx",
      projectName = "Green Valley Expressway",
      contractNumber = "CV-2025-001",
      employer = "Ministry of Works",
      consultant = "AECOM",
      contractor = "BuildRight",
      employerLogoDataUri = logoUri,
      consultantLogoDataUri = logoUri,
      contractorLogoDataUri = logoUri,
      defaultAcceptanceCriteria = 95.0
    )

    val parsedLab = aiRepo.parseScannedLabReportJson(rawLabJson, proj)
    assertEquals("LAB-2025-1187", parsedLab.reportNumber)
    assertEquals("WIR-2025-0147", parsedLab.wirNumber)
    assertEquals(2.09, parsedLab.fieldDensity!!, 0.001)
    assertEquals(98.6, parsedLab.compactionPct!!, 0.01)
    assertEquals(0.94, parsedLab.confidenceScore!!, 0.01)
    assertTrue(parsedLab.uncertainFields.contains("omc"))
    assertEquals(LabReportStatus.APPROVED, LabReportStatus.fromRaw(parsedLab.recommendedStatus))

    val recPending = FdtRecord(
      id = "r1",
      projectId = proj.id,
      serialNumber = 1L,
      testingDate = "2025-11-01",
      wirNumber = "WIR-001",
      senderRefNumber = "FDT-001",
      chainageFrom = "Ch.0+100",
      layerReference = "Embankment",
      mdd = 2.12,
      omc = 8.5,
      overallResult = FdtResult.PASS.name,
      labReportStatus = LabReportStatus.PENDING.name
    )
    val recApproved = recPending.copy(
      id = "r2",
      serialNumber = 2L,
      wirNumber = "WIR-2025-0147",
      senderRefNumber = "FDT-002",
      labReportNumber = parsedLab.reportNumber,
      labReportStatus = LabReportStatus.APPROVED.name,
      labReportDate = parsedLab.reportDate,
      labFieldDensity = parsedLab.fieldDensity,
      labCompactionPct = parsedLab.compactionPct
    )

    val metrics = FdtCalculations.computeDashboardMetrics(listOf(recPending, recApproved))
    assertEquals(1, metrics.pendingLabReports)
    assertEquals(1, metrics.approvedLabReports)

    val docxFile = ImportExportManager.exportToDocx(
      context = context,
      project = proj,
      records = listOf(recPending, recApproved),
      reportType = ReportType.COMPLETE_REGISTER,
      filterNote = "All Records"
    ).getOrThrow()

    assertTrue(docxFile.exists() && docxFile.name.endsWith(".docx") && docxFile.length() > 500)
    ZipFile(docxFile).use { zip ->
      val docXml = zip.getEntry("word/document.xml")?.let {
        zip.getInputStream(it).bufferedReader().readText()
      } ?: ""
      assertTrue(docXml.contains("Green Valley Expressway"))
      assertTrue(docXml.contains("CV-2025-001"))
      assertTrue(docXml.contains("LAB-2025-1187"))
      assertNotNull(zip.getEntry("word/media/logo_1.png"))
      assertNotNull(zip.getEntry("word/media/logo_2.png"))
      assertNotNull(zip.getEntry("word/media/logo_3.png"))
    }
  }

  @Test
  fun `calculateCompactionPercentage computes compaction pct and guards invalid inputs`() {
    // 2.13 / 2.20 * 100 = 96.818... -> 96.8
    assertEquals(96.8, FdtCalculations.calculateCompactionPercentage(2.13, 2.20)!!, 0.001)
    // 2.09 / 2.12 * 100 = 98.584... -> 98.6
    assertEquals(98.6, FdtCalculations.calculateCompactionPercentage(2.09, 2.12)!!, 0.001)
    // 1.98 / 2.16 * 100 = 91.666... -> 91.7
    assertEquals(91.7, FdtCalculations.calculateCompactionPercentage(1.98, 2.16)!!, 0.001)

    // Invalid / boundary inputs
    assertNull(FdtCalculations.calculateCompactionPercentage(null, 2.20))
    assertNull(FdtCalculations.calculateCompactionPercentage(2.10, null))
    assertNull(FdtCalculations.calculateCompactionPercentage(0.0, 2.20))
    assertNull(FdtCalculations.calculateCompactionPercentage(2.10, 0.0))
    assertNull(FdtCalculations.calculateCompactionPercentage(-1.5, 2.20))
    assertNull(FdtCalculations.calculateCompactionPercentage(2.10, -2.20))
    assertNull(FdtCalculations.calculateCompactionPercentage(Double.NaN, 2.20))
    assertNull(FdtCalculations.calculateCompactionPercentage(2.10, Double.POSITIVE_INFINITY))
  }

  @Test
  fun `soilType persists across guest repository reload and populates resolvedSoilType and createMap`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo1 = LocalGuestFdtRepository(context)
    repo1.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val projId = repo1.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Soil Type QA Corridor",
        contractNumber = "CON-ST-01",
        defaultAcceptanceCriteria = 95.0
      )
    ).getOrThrow()
    val proj = repo1.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }

    val record = FdtRecord(
      projectId = proj.id,
      testingDate = "2026-11-23",
      wirNumber = "WIR-ST-01",
      senderRefNumber = "FDT-ST-101",
      chainageFrom = "14+200",
      layerReference = "Embankment",
      soilType = "Clayey Sand (SC)",
      mdd = 2.18,
      omc = 7.2,
      requiredTests = 1L,
      totalTestsDone = 1L,
      overallResult = FdtResult.PASS.name,
      spots = listOf(
        FdtTestSpot(
          spotChainage = "14+200",
          spotPosition = "CL",
          wetDensity = 2.28,
          sandWeightGrams = 3450.0,
          moistureContentPct = 7.1,
          fieldDryDensity = 2.129,
          compactionPct = 97.7,
          result = FdtResult.PASS.name
        )
      )
    )

    assertEquals("Clayey Sand (SC)", record.resolvedSoilType())
    assertEquals("Clayey Sand (SC)", record.toCreateMap()["soilType"])
    assertTrue(repo1.saveFdtRecord(proj, record, emptyList(), "Guest", null).isSuccess)

    val repo2 = LocalGuestFdtRepository(context)
    val reloaded = repo2.observeFdtRecords(proj.id, LocalGuestFdtRepository.GUEST_UID).first()
      .first { it.senderRefNumber == "FDT-ST-101" }
    assertEquals("Clayey Sand (SC)", reloaded.soilType)
    assertEquals("Clayey Sand (SC)", reloaded.resolvedSoilType())

    val fallbackRecord = FdtRecord(layerReference = "Subgrade", soilType = null)
    assertEquals("Subgrade", fallbackRecord.resolvedSoilType())
  }

  @Test
  fun `FieldDensityTestRepository validates saves observes recent tests and summarizes compliance`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val localRepo = LocalGuestFdtRepository(context)
    localRepo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val projId = localRepo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "North Corridor Highway",
        contractNumber = "NCH-2026-01",
        defaultAcceptanceCriteria = 95.0
      )
    ).getOrThrow()
    val project = localRepo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }
    val testRepo = FieldDensityTestRepository(localRepo)

    // Validation rejections
    assertTrue(
      testRepo.saveFieldDensityTest(
        project = project,
        test = FieldDensityTest(
          location = "A",
          moistureContent = 7.2,
          dryDensity = 2.12,
          projectReference = "NCH-FDT-001"
        )
      ).isFailure
    )
    assertTrue(
      testRepo.saveFieldDensityTest(
        project = project,
        test = FieldDensityTest(
          location = "Ch 10+100",
          moistureContent = 7.2,
          dryDensity = 2.12,
          projectReference = ""
        )
      ).isFailure
    )
    assertTrue(
      testRepo.saveFieldDensityTest(
        project = project,
        test = FieldDensityTest(
          location = "Ch 10+100",
          moistureContent = 99.0,
          dryDensity = 2.12,
          projectReference = "NCH-FDT-001"
        )
      ).isFailure
    )
    assertTrue(
      testRepo.saveFieldDensityTest(
        project = project,
        test = FieldDensityTest(
          location = "Ch 10+100",
          moistureContent = 7.2,
          dryDensity = 0.2,
          projectReference = "NCH-FDT-001"
        )
      ).isFailure
    )

    // Save two evaluated FDT records (1 PASS, 1 FAIL) and one PENDING
    val passSave = testRepo.saveFieldDensityTest(
      project = project,
      test = FieldDensityTest(
        location = "Ch 10+100 LHS",
        moistureContent = 7.1,
        dryDensity = 2.14,
        projectReference = "North Corridor Highway • NCH-FDT-001",
        wetDensity = 2.292,
        maxDryDensity = 2.20,
        soilType = "Well-Graded Sand (SW)",
        testingDate = "2026-11-24"
      ),
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Guest"
    )
    assertTrue(passSave.isSuccess)

    val failSave = testRepo.saveFieldDensityTest(
      project = project,
      test = FieldDensityTest(
        location = "Ch 10+250 RHS",
        moistureContent = 8.4,
        dryDensity = 1.98,
        projectReference = "North Corridor Highway • NCH-FDT-002",
        wetDensity = 2.146,
        maxDryDensity = 2.20,
        soilType = "Silty Sand (SM)",
        testingDate = "2026-11-24"
      ),
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Guest"
    )
    assertTrue(failSave.isSuccess)

    val pendingSave = testRepo.saveFieldDensityTest(
      project = project,
      test = FieldDensityTest(
        location = "Ch 10+400 CL",
        moistureContent = 7.5,
        dryDensity = 2.08,
        projectReference = "North Corridor Highway • NCH-FDT-003",
        testingDate = "2026-11-24"
      ),
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Guest"
    )
    assertTrue(pendingSave.isSuccess)

    val recent = testRepo.observeRecentTests(project.id, LocalGuestFdtRepository.GUEST_UID, project.projectName).first()
    assertEquals(3, recent.size)
    assertTrue(recent.any { it.location == "Ch 10+100 LHS" && it.resolvedCompliance() == true })
    assertTrue(recent.any { it.location == "Ch 10+250 RHS" && it.resolvedCompliance() == false })

    val summary = testRepo.observeComplianceSummary(project.id, LocalGuestFdtRepository.GUEST_UID, project.projectName).first()
    assertEquals(3, summary.totalCount)
    assertEquals(1, summary.compliantCount)
    assertEquals(1, summary.nonCompliantCount)
    assertEquals(1, summary.pendingCount)
    assertEquals(50.0, summary.compliancePercentage, 0.01)

    // Empty summary edge case
    val emptySummary = FieldDensityTestRepository.summarizeCompliance(emptyList())
    assertEquals(0, emptySummary.totalCount)
    assertEquals(0.0, emptySummary.compliancePercentage, 0.01)
  }

  @Test
  fun `FieldDensityTest and FdtRecord mappers preserve key engineering fields`() {
    val project = FdtProject(
      id = "proj_map",
      ownerUid = "user_1",
      memberUids = listOf("user_1"),
      projectName = "Marina Bridge Approach",
      defaultAcceptanceCriteria = 95.0
    )
    val fdt = FieldDensityTest(
      location = "Abutment B - Ch 0+450",
      moistureContent = 6.8,
      dryDensity = 2.16,
      projectReference = "Marina Bridge Approach • FDT-099",
      wetDensity = 2.307,
      maxDryDensity = 2.22,
      soilType = "Granular Subbase",
      testingDate = "2026-11-24"
    )

    val record = fdt.toFdtRecord(
      project = project,
      senderRefNumber = "FDT-099",
      actorUid = "user_1",
      actorName = "Engineer"
    )
    assertEquals("Abutment B - Ch 0+450", record.resolvedLocation())
    assertEquals("FDT-099", record.senderRefNumber)
    assertEquals(FdtResult.PASS.name, record.overallResult)
    assertEquals(97.3, record.spots.first().compactionPct!!, 0.1)

    val roundTrip = record.toFieldDensityTest(project.projectName)
    assertEquals("Abutment B - Ch 0+450", roundTrip.location)
    assertEquals(6.8, roundTrip.moistureContent, 0.01)
    assertEquals(2.16, roundTrip.dryDensity, 0.001)
    assertEquals("Marina Bridge Approach • FDT-099", roundTrip.projectReference)
    assertEquals(true, roundTrip.resolvedCompliance())
  }

  @Test
  fun `search and location filters find FDT records by project reference, location, and result`() {
    val rec1 = FdtRecord(
      id = "r_1",
      senderRefNumber = "NCH-FDT-101",
      chainageFrom = "Ch. 10+100 LHS",
      locationDisplay = "Ch. 10+100 LHS",
      roadStructure = "Main Carriageway",
      overallResult = FdtResult.PASS.name,
      testingDate = "2026-11-26"
    )
    val rec2 = FdtRecord(
      id = "r_2",
      senderRefNumber = "NCH-FDT-102",
      chainageFrom = "Bridge Abutment South",
      locationDisplay = "Bridge Abutment South",
      roadStructure = "Interchange Ramp",
      overallResult = FdtResult.FAIL.name,
      testingDate = "2026-11-27"
    )
    val all = listOf(rec1, rec2)

    val byRef = FdtCalculations.applyFilters(
      records = all,
      filters = FdtFilters(searchQuery = "North Corridor • NCH-FDT-101"),
      projectName = "North Corridor",
      contractNumber = "NC-2026"
    )
    assertEquals(listOf("r_1"), byRef.map { it.id })

    val byLocQuery = FdtCalculations.applyFilters(
      records = all,
      filters = FdtFilters(searchQuery = "Abutment"),
      projectName = "North Corridor",
      contractNumber = "NC-2026"
    )
    assertEquals(listOf("r_2"), byLocQuery.map { it.id })

    val byLocationFilter = FdtCalculations.applyFilters(
      records = all,
      filters = FdtFilters(locationFilter = "Ch. 10+100 LHS")
    )
    assertEquals(listOf("r_1"), byLocationFilter.map { it.id })

    val distinctLocations = FdtCalculations.extractDistinctLocations(all)
    assertEquals(listOf("Bridge Abutment South", "Ch. 10+100 LHS"), distinctLocations)

    val fdtTests = listOf(
      FieldDensityTest(
        location = "Ch. 10+100 LHS",
        moistureContent = 7.1,
        dryDensity = 2.14,
        projectReference = "North Corridor • NCH-FDT-101",
        result = FdtResult.PASS.name
      ),
      FieldDensityTest(
        location = "Bridge Abutment South",
        moistureContent = 8.4,
        dryDensity = 1.98,
        projectReference = "North Corridor • NCH-FDT-102",
        result = FdtResult.FAIL.name
      )
    )
    val filteredTests = FdtCalculations.filterFieldDensityTests(
      tests = fdtTests,
      searchQuery = "NCH-FDT-102",
      locationFilter = "Abutment",
      resultFilter = FdtResult.FAIL
    )
    assertEquals(1, filteredTests.size)
    assertEquals("Bridge Abutment South", filteredTests.first().location)
  }

  @Test
  fun `recent Field Density Test summary PDF report generates valid PDF and FileProvider share URI`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val project = FdtProject(
      id = "proj_pdf",
      projectName = "Green Valley Expressway",
      contractNumber = "CV-2026-09",
      employer = "Highway Authority",
      consultant = "AECOM",
      contractor = "BuildRight",
      location = "Sector B"
    )
    val tests = listOf(
      FieldDensityTest(
        id = "t1",
        location = "Ch. 12+100 LHS",
        moistureContent = 6.9,
        dryDensity = 2.155,
        projectReference = "Green Valley Expressway • GVE-FDT-01",
        wetDensity = 2.304,
        maxDryDensity = 2.20,
        compactionPct = 98.0,
        soilType = "Clayey Sand (SC)",
        testingDate = "2026-11-27",
        result = FdtResult.PASS.name,
        compliant = true
      ),
      FieldDensityTest(
        id = "t2",
        location = "Ch. 12+250 RHS",
        moistureContent = 8.3,
        dryDensity = 1.995,
        projectReference = "Green Valley Expressway • GVE-FDT-02",
        wetDensity = 2.161,
        maxDryDensity = 2.20,
        compactionPct = 90.7,
        soilType = "Silty Sand (SM)",
        testingDate = "2026-11-28",
        result = FdtResult.FAIL.name,
        compliant = false
      )
    )
    val summary = FieldDensityTestRepository.summarizeCompliance(tests)
    val result = ImportExportManager.generateRecentFieldDensityReportPdf(
      context = context,
      project = project,
      summary = summary,
      filterScopeNote = "Search: GVE | Result: All",
      saveToDeviceDownloads = false
    )
    assertTrue("Expected PDF success but failed with: ${result.exceptionOrNull()?.stackTraceToString()}", result.isSuccess)
    val pdfFile = result.getOrThrow().cacheFile
    assertTrue(pdfFile.exists() && pdfFile.length() > 500)
    val header = pdfFile.inputStream().use { input ->
      val buf = ByteArray(5)
      val read = input.read(buf)
      if (read > 0) String(buf, 0, read) else ""
    }
    assertEquals("%PDF-", header)

    val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
    assertTrue(shareUri.toString().contains("fileprovider"))
    assertTrue(shareUri.toString().contains("FDT_Recent_Results_"))

    ImportExportManager.shareExportedFile(
      context = context,
      file = pdfFile,
      mimeType = "application/pdf",
      chooserTitle = "Share Recent FDT Results PDF",
      subject = "Recent FDT Results Report — Green Valley Expressway (50.0% Compliance)"
    )
    val chooserIntent = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(chooserIntent)
    assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
    @Suppress("DEPRECATION")
    val targetIntent = chooserIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
    assertNotNull(targetIntent)
    assertEquals(Intent.ACTION_SEND, targetIntent!!.action)
    assertEquals("application/pdf", targetIntent.type)
    @Suppress("DEPRECATION")
    val streamedUri = targetIntent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
    assertEquals(shareUri, streamedUri)
  }

  @Test
  fun `sand replacement wet density calculator and soil-only layer options compute accurately`() {
    // Sand Cone: Before = 6500 g, After = 2720 g, Cone = 1350 g -> Sand in hole = 2430 g
    val sandInHole = FdtCalculations.calculateSandInHoleGrams(6500.0, 2720.0, 1350.0)
    assertEquals(2430.0, sandInHole!!, 0.1)

    // Bulk Density of calibration sand = 1.42 g/cc -> Hole volume = 2430 / 1.42 = 1711.3 cc
    val holeVol = FdtCalculations.calculateHoleVolumeFromSandCone(sandInHole, 1.42)
    assertEquals(1711.3, holeVol!!, 0.2)

    // Excavated wet soil = 3850 g -> Wet density = 3850 / 1711.3 = 2.250 g/cc
    val wetDensity = FdtCalculations.calculateWetDensityFromMassVolume(3850.0, holeVol)
    assertEquals(2.250, wetDensity!!, 0.002)

    // Oven moisture with tin: Wet+Tin = 244.4 g, Dry+Tin = 230.0 g, Tin = 30.0 g -> (14.4 / 200.0) * 100 = 7.2%
    val moisture = FdtCalculations.calculateMoistureFromTinWeights(244.4, 230.0, 30.0)
    assertEquals(7.2, moisture!!, 0.05)

    val eval = FdtCalculations.evaluateSiteFdtFromWetDensity(
      wetDensity = wetDensity,
      moistureContentPct = moisture,
      mdd = 2.18,
      acceptanceThresholdPct = 95.0
    )
    assertEquals(2.099, eval.fieldDryDensity!!, 0.002)
    assertEquals(96.3, eval.compactionPct!!, 0.1)
    assertEquals(FdtResult.PASS, eval.result)

    // Layer Reference dropdown shows soil types only (excludes Embankment, Formation, 5th Final, etc.)
    val filteredSoilTypes = FdtCalculations.filterSoilTypeOptions(
      projectLayerOptions = listOf("Embankment", "Formation", "5th Final", "Lateritic Gravel (GC)"),
      extraSoilType = "Custom Red Clay"
    )
    assertFalse(filteredSoilTypes.contains("Embankment"))
    assertFalse(filteredSoilTypes.contains("Formation"))
    assertFalse(filteredSoilTypes.contains("5th Final"))
    assertTrue(filteredSoilTypes.contains("Clayey Sand (SC)"))
    assertTrue(filteredSoilTypes.contains("Lateritic Gravel (GC)"))
    assertTrue(filteredSoilTypes.contains("Custom Red Clay"))
  }

  @Test
  fun `lab report OCR auto-collects wet density moisture MDD OMC and compaction into FDT register`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo1 = LocalGuestFdtRepository(context)
    repo1.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val projId = repo1.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Lab OCR Auto-Collect Corridor",
        contractNumber = "CON-LAB-01",
        defaultAcceptanceCriteria = 95.0
      )
    ).getOrThrow()
    val proj = repo1.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }

    val initialRecord = FdtRecord(
      projectId = proj.id,
      serialNumber = 1L,
      testingDate = "2026-11-29",
      wirNumber = "WIR-LAB-001",
      senderRefNumber = "FDT-LAB-101",
      chainageFrom = "18+100",
      layerReference = "Clayey Sand (SC)",
      soilType = "Clayey Sand (SC)",
      acceptanceThreshold = 95.0,
      hasConfiguredCriteria = true,
      requiredTests = 1L,
      totalTestsDone = 0L,
      status = FdtStatus.SAVED.name,
      overallResult = FdtResult.PENDING.name,
      labReportStatus = LabReportStatus.PENDING.name,
      spots = listOf(FdtTestSpot(spotChainage = "18+100", spotPosition = "CL", testNo = 1))
    )
    val savedId = repo1.saveFdtRecord(proj, initialRecord, emptyList(), "Engineer", null).getOrThrow()
    val savedRecord = repo1.observeFdtRecords(proj.id, LocalGuestFdtRepository.GUEST_UID).first().first { it.id == savedId }

    val labAttachment = SitePhotoAttachment(
      photoId = "lab_pdf_1",
      dataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      caption = "Lab Report LAB-2026-901",
      attachmentType = AttachmentKind.LAB_REPORT.name
    )

    val updateRes = repo1.updateLabReport(
      project = proj,
      record = savedRecord,
      labReportNumber = "LAB-2026-901",
      labReportStatus = LabReportStatus.APPROVED,
      labReportDate = "2026-11-29",
      labFieldDensity = null,
      labCompactionPct = null,
      labReportNotes = "Auto-collected from PDF OCR",
      attachedReport = labAttachment,
      actorName = "Engineer",
      mdd = 2.20,
      omc = 7.0,
      wetDensity = 2.31,
      moistureContentPct = 6.6,
      applyToRegister = true
    )
    assertTrue(updateRes.isSuccess)

    val repo2 = LocalGuestFdtRepository(context)
    val updated = repo2.observeFdtRecords(proj.id, LocalGuestFdtRepository.GUEST_UID).first().first { it.id == savedId }
    assertEquals(2.20, updated.mdd!!, 0.001)
    assertEquals(7.0, updated.omc!!, 0.01)
    // 2.31 / 1.066 = 2.167 dry density -> 2.167 / 2.20 = 98.5% -> PASS (>= 95%)
    assertEquals(2.167, updated.labFieldDensity!!, 0.002)
    assertEquals(98.5, updated.labCompactionPct!!, 0.2)
    assertEquals(FdtResult.PASS.name, updated.overallResult)
    assertEquals(1L, updated.totalTestsDone)
    assertEquals(2.31, updated.spots.first().wetDensity!!, 0.001)
    assertEquals(6.6, updated.spots.first().moistureContentPct!!, 0.01)
    assertEquals(FdtResult.PASS.name, updated.spots.first().result)
    assertEquals(LabReportStatus.APPROVED.name, updated.labReportStatus)
    assertEquals("LAB-2026-901", updated.labReportNumber)
    assertTrue(updated.sitePhotos.any { it.attachmentKindEnum == AttachmentKind.LAB_REPORT })
  }

  @Test
  fun `exportSingleFdtReportToPdf produces valid PDF document with soil type and photo`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val photoBmp = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888).apply {
      eraseColor(Color.DKGRAY)
    }
    val photoUri = SitePhotoUtils.encodeBitmapToDataUri(photoBmp)
    val project = FdtProject(
      id = "p_single_pdf",
      projectName = "South Ring Highway",
      contractNumber = "SRH-2026-04",
      employer = "Road Authority",
      consultant = "Dar Al-Handasah",
      contractor = "InfraBuild"
    )
    val record = FdtRecord(
      id = "rec_pdf_1",
      projectId = project.id,
      serialNumber = 4L,
      testingDate = "2026-11-29",
      wirNumber = "WIR-SRH-044",
      senderRefNumber = "SRH-FDT-044",
      packageName = "Zone-2",
      roadStructure = "Main Carriageway",
      chainageFrom = "04+200",
      side = "RHS",
      layerReference = "Well-Graded Gravel (GW)",
      soilType = "Well-Graded Gravel (GW)",
      layerThicknessMm = 200.0,
      mdd = 2.24,
      omc = 6.2,
      acceptanceThreshold = 98.0,
      hasConfiguredCriteria = true,
      requiredTests = 1L,
      totalTestsDone = 1L,
      overallResult = FdtResult.PASS.name,
      labReportNumber = "LAB-044",
      labReportStatus = LabReportStatus.APPROVED.name,
      labFieldDensity = 2.21,
      labCompactionPct = 98.7,
      spots = listOf(
        FdtTestSpot(
          spotChainage = "04+200",
          spotPosition = "CL",
          wetDensity = 2.345,
          moistureContentPct = 6.1,
          fieldDryDensity = 2.21,
          compactionPct = 98.7,
          result = FdtResult.PASS.name,
          zone = "Zone-2",
          testNo = 1
        )
      ),
      sitePhotos = listOf(
        SitePhotoAttachment(
          photoId = "cam_1",
          dataUri = photoUri,
          caption = "Test Hole Ch 04+200",
          attachmentType = AttachmentKind.SITE_PHOTO.name
        )
      )
    )

    val pdfRes = ImportExportManager.exportSingleFdtReportToPdf(context, project, record)
    assertTrue("Expected single PDF success but got: ${pdfRes.exceptionOrNull()?.stackTraceToString()}", pdfRes.isSuccess)
    val pdfFile = pdfRes.getOrThrow()
    assertTrue(pdfFile.exists() && pdfFile.length() > 400)
    val header = pdfFile.inputStream().use { input ->
      val buf = ByteArray(5)
      val read = input.read(buf)
      if (read > 0) String(buf, 0, read) else ""
    }
    assertEquals("%PDF-", header)
  }

  @Test
  fun `viewModel applies previous FDT reference and unsaved lab OCR report to entry form`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LocalGuestFdtRepository(context)
    repo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val vm = FdtViewModel(
      repository = repo,
      aiRepository = AiAssistantRepository(),
      prefs = UserPreferences(context),
      networkMonitor = NetworkMonitor(context),
      currentUserId = LocalGuestFdtRepository.GUEST_UID,
      userDisplayName = "QA Engineer",
      userEmail = "qa@fdtpro.app",
      userPhotoUrl = null,
      isGuestMode = true
    )

    val prevRecord = FdtRecord(
      id = "prev_1",
      senderRefNumber = "FDT-PREV-010",
      packageName = "Zone-A",
      roadStructure = "East Ramp",
      layerReference = "Silty Gravel (GM)",
      soilType = "Silty Gravel (GM)",
      layerThicknessMm = 225.0,
      mdd = 2.22,
      omc = 6.8,
      acceptanceThreshold = 97.5,
      hasConfiguredCriteria = true
    )

    vm.applyPreviousRecordReference(prevRecord)
    val afterRef = vm.entryForm.value
    assertEquals("Zone-A", afterRef.packageName)
    assertEquals("East Ramp", afterRef.roadStructure)
    assertEquals("Silty Gravel (GM)", afterRef.soilType)
    assertEquals("Silty Gravel (GM)", afterRef.layerReference)
    assertEquals("225", afterRef.layerThicknessMm)
    assertEquals("2.22", afterRef.mdd)
    assertEquals("6.8", afterRef.omc)
    assertEquals("97.5", afterRef.acceptanceThreshold)

    vm.applyScannedLabReportToCurrentForm(
      reportNumber = "LAB-OCR-55",
      status = LabReportStatus.APPROVED,
      reportDate = "2026-11-29",
      fieldDensity = 2.18,
      compactionPct = 98.2,
      notes = "Lab certificate verified",
      attachedDataUri = "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      mdd = 2.22,
      omc = 6.8,
      wetDensity = 2.328,
      moistureContentPct = 6.8
    )

    val afterLab = vm.entryForm.value
    assertEquals("LAB-OCR-55", afterLab.labReportNumber)
    assertEquals(LabReportStatus.APPROVED.name, afterLab.labReportStatus)
    assertEquals(2.18, afterLab.labFieldDensity!!, 0.001)
    assertEquals(98.2, afterLab.labCompactionPct!!, 0.01)
    assertEquals(FdtResult.PASS, afterLab.spots.first().resultEnum)
    assertTrue(afterLab.sitePhotos.any { it.attachmentKindEnum == AttachmentKind.LAB_REPORT })
  }

  @Test
  fun `FieldDensityTestRepository supports full Create Read Update Delete CRUD lifecycle`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val localRepo = LocalGuestFdtRepository(context)
    localRepo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val projId = localRepo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "CRUD QA Highway",
        contractNumber = "CRUD-2026-01",
        defaultAcceptanceCriteria = 95.0
      )
    ).getOrThrow()
    val project = localRepo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }
    val crudRepo = FieldDensityTestRepository(localRepo)

    // 1. CREATE
    val newTest = FieldDensityTest(
      location = "Ch 05+100 LHS",
      moistureContent = 7.4,
      dryDensity = 2.01,
      projectReference = "CRUD QA Highway • FDT-CRUD-01",
      wetDensity = 2.159,
      maxDryDensity = 2.20,
      soilType = "Clayey Sand (SC)",
      testingDate = "2026-11-29",
      remarks = "Initial field test",
      projectId = project.id,
      ownerUid = LocalGuestFdtRepository.GUEST_UID
    )
    val firestoreMap = newTest.toFirestoreMap()
    assertEquals("Ch 05+100 LHS", firestoreMap["location"])
    assertEquals(7.4, firestoreMap["moistureContent"])
    assertEquals(2.01, firestoreMap["dryDensity"])
    assertNotNull(firestoreMap["createdAt"])
    assertNotNull(firestoreMap["updatedAt"])

    val createdId = crudRepo.createFieldDensityTest(
      project = project,
      test = newTest,
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Engineer"
    ).getOrThrow()
    assertTrue(createdId.isNotBlank())

    // 2. READ (single lookup + Flow observation)
    val fetched = crudRepo.getFieldDensityTestById(project.id, createdId, project.projectName).getOrThrow()
    assertNotNull(fetched)
    assertEquals("Ch 05+100 LHS", fetched!!.location)
    assertEquals(FdtResult.FAIL, fetched.resultEnum) // 2.01 / 2.20 = 91.4% < 95%
    assertEquals(false, fetched.resolvedCompliance())

    val allBefore = crudRepo.observeAllTests(project.id, LocalGuestFdtRepository.GUEST_UID, project.projectName).first()
    assertEquals(1, allBefore.size)

    // 3. UPDATE (re-compacted area passes)
    val updatedTest = fetched.copy(
      location = "Ch 05+100 LHS (Re-rolled)",
      moistureContent = 6.9,
      dryDensity = 2.14,
      wetDensity = 2.288,
      maxDryDensity = 2.20,
      compactionPct = null,
      result = FdtResult.PENDING.name,
      compliant = null,
      remarks = "Re-compacted and passed"
    )
    val updateRes = crudRepo.updateFieldDensityTest(
      project = project,
      test = updatedTest,
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Engineer"
    )
    assertTrue(updateRes.isSuccess)

    val refetched = crudRepo.getFieldDensityTestById(project.id, createdId, project.projectName).getOrThrow()
    assertNotNull(refetched)
    assertEquals("Ch 05+100 LHS (Re-rolled)", refetched!!.location)
    assertEquals(2.14, refetched.dryDensity, 0.001)
    assertEquals(FdtResult.PASS, refetched.resultEnum)
    assertEquals(true, refetched.resolvedCompliance())

    val summaryAfterUpdate = crudRepo.observeComplianceSummary(project.id, LocalGuestFdtRepository.GUEST_UID, project.projectName).first()
    assertEquals(1, summaryAfterUpdate.totalCount)
    assertEquals(1, summaryAfterUpdate.compliantCount)
    assertEquals(100.0, summaryAfterUpdate.compliancePercentage, 0.01)

    // 4. DELETE (archive)
    val deleteRes = crudRepo.deleteFieldDensityTest(
      project = project,
      testId = createdId,
      reason = "Duplicate entry removed",
      actorName = "Engineer"
    )
    assertTrue(deleteRes.isSuccess)

    val afterDelete = crudRepo.getFieldDensityTestById(project.id, createdId, project.projectName).getOrThrow()
    assertNull(afterDelete)
    val allAfter = crudRepo.observeAllTests(project.id, LocalGuestFdtRepository.GUEST_UID, project.projectName).first()
    assertTrue(allAfter.isEmpty())
  }

  @Test
  fun `chainage span parser computes total length and formats lab register column cleanly`() {
    val len1 = FdtCalculations.computeChainageLengthMeters("0+010", "0+150")
    assertNotNull(len1)
    assertEquals(140.0, len1!!, 0.01)

    val formatted1 = FdtCalculations.formatChainageSpanAndLength("0+010", "0+150", fallbackLocation = "Main Road", trenchNo = null)
    assertEquals("0+010 to 0+150 (140 m)", formatted1)

    val formattedWithTrench = FdtCalculations.formatChainageSpanAndLength("10+000", "10+250", fallbackLocation = "", trenchNo = "TT-09")
    assertEquals("10+000 to 10+250 (250 m) • Trench TT-09", formattedWithTrench)
  }

  @Test
  fun `retest revision numbering increments sequentially from parent FDT reference`() {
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

    val rev1Record = FdtRecord(
      id = "rec_rev_1",
      senderRefNumber = rev1Ref,
      parentFdtId = parent.id,
      parentFdtRef = parent.senderRefNumber,
      testCategory = FdtTestCategory.RETEST.name
    )
    val (rev2Ref, rev2Num) = FdtCalculations.formatRetestRevisionRef(
      parentRef = rev1Record.senderRefNumber,
      existingRecords = listOf(parent, rev1Record),
      parentId = parent.id
    )
    assertEquals(2, rev2Num)
    assertEquals("GTL-EW-FDT-1540 - Rev 02", rev2Ref)
  }

  @Test
  fun `FieldDensityTest station offset depth persist and hydrate through repository`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val localRepo = LocalGuestFdtRepository(context)
    localRepo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val projId = localRepo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Station Offset QA Corridor",
        contractNumber = "STA-2026-01",
        defaultAcceptanceCriteria = 95.0
      )
    ).getOrThrow()
    val project = localRepo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }
    val crudRepo = FieldDensityTestRepository(localRepo)

    val testInput = FieldDensityTest(
      station = "0+150",
      offset = "3.5m RHS",
      depth = "200",
      location = "",
      moistureContent = 6.8,
      dryDensity = 2.15,
      wetDensity = 2.296,
      maxDryDensity = 2.22,
      projectReference = "FDT-STA-001",
      soilType = "Silty Gravel (GM)",
      testingDate = "2026-11-30",
      projectId = project.id,
      ownerUid = LocalGuestFdtRepository.GUEST_UID
    )

    val savedId = crudRepo.createFieldDensityTest(
      project = project,
      test = testInput,
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Engineer"
    ).getOrThrow()

    val loaded = crudRepo.getFieldDensityTestById(project.id, savedId, project.projectName).getOrThrow()
    assertNotNull(loaded)
    assertEquals("0+150", loaded!!.station)
    assertEquals("3.5m RHS", loaded.offset)
    assertEquals("200 mm", loaded.depth)
    assertTrue(loaded.location.contains("0+150"))
    assertEquals(FdtResult.PASS, loaded.resultEnum) // 2.15 / 2.22 = 96.8% >= 95%
  }

  @Test
  fun `viewModel starts with blank manual soil and road fields and links retest revision cleanly`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LocalGuestFdtRepository(context)
    repo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val projId = repo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Manual Entry Corridor",
        contractNumber = "MAN-2026-01"
      )
    ).getOrThrow()
    val proj = repo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }

    val failedRec = FdtRecord(
      id = "rec_fail_1",
      projectId = proj.id,
      senderRefNumber = "MAN-FDT-101",
      packageName = "Zone-2",
      roadStructure = "Ramp B",
      soilType = "Crushed Rock Base",
      layerReference = "Crushed Rock Base",
      mdd = 2.25,
      omc = 6.0,
      overallResult = FdtResult.FAIL.name
    )
    repo.saveFdtRecord(proj, failedRec, emptyList(), "Guest", null).getOrThrow()

    val vm = FdtViewModel(
      repository = repo,
      aiRepository = AiAssistantRepository(),
      prefs = UserPreferences(context),
      networkMonitor = NetworkMonitor(context),
      currentUserId = LocalGuestFdtRepository.GUEST_UID,
      userDisplayName = "QA Engineer",
      userEmail = "qa@fdtpro.app",
      userPhotoUrl = null,
      isGuestMode = true
    )

    vm.prepareNewEntry(promptRequestScan = false)
    val fresh = vm.entryForm.value
    assertEquals("", fresh.soilType)
    assertEquals("", fresh.layerReference)
    assertEquals("", fresh.roadStructure)

    vm.prepareRetestFromFailed(failedRec)
    val retestForm = vm.entryForm.value
    assertEquals(FdtTestCategory.RETEST, retestForm.testCategory)
    assertEquals("MAN-FDT-101 - Rev 01", retestForm.senderRefNumber)
    assertEquals("rec_fail_1", retestForm.parentFdtId)
    assertEquals("MAN-FDT-101", retestForm.parentFdtRef)
    assertTrue(retestForm.isManualRefOverride)

    var savedQuick = false
    vm.saveQuickFieldDensityTest(
      FieldDensityTest(
        station = "0+050",
        offset = "CL",
        depth = "150",
        moistureContent = 6.5,
        dryDensity = 2.18,
        maxDryDensity = 2.24,
        projectReference = "MAN-FDT-102",
        soilType = "Well-Graded Sand (SW)",
        testingDate = "2026-11-30"
      )
    ) {
      savedQuick = true
    }
    repeat(20) {
      if (!savedQuick) {
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        kotlinx.coroutines.delay(50)
      }
    }
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    assertTrue(savedQuick)
  }

  @Test
  fun `adding multiple spots and editing legacy zero compaction spots keeps all unmeasured spots PENDING until lab report`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LocalGuestFdtRepository(context)
    repo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)

    val projId = repo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "snksnk",
        contractNumber = "SNK-001",
        defaultAcceptanceCriteria = 98.0
      )
    ).getOrThrow()

    val vm = FdtViewModel(
      repository = repo,
      aiRepository = AiAssistantRepository(),
      prefs = UserPreferences(context),
      networkMonitor = NetworkMonitor(context),
      currentUserId = LocalGuestFdtRepository.GUEST_UID,
      userDisplayName = "Guest Local",
      userEmail = "guest@fdtpro.app",
      userPhotoUrl = null,
      isGuestMode = true
    )

    repeat(10) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (vm.activeProject.value == null) kotlinx.coroutines.delay(40)
    }
    vm.selectProject(projId)
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    vm.prepareNewEntry(promptRequestScan = false)
    vm.updateEntryForm {
      it.copy(
        senderRefNumber = "001",
        chainageFrom = "0+000",
        chainageTo = "0+150",
        testLocation = "0+000 to 0+150",
        acceptanceThreshold = "98.0",
        requiredTests = "3"
      )
    }
    // Add Test #2 and Test #3
    vm.addTestSpot()
    vm.addTestSpot()

    val spots = vm.entryForm.value.spots
    assertEquals(3, spots.size)

    // Update chainage & offset and even simulate accidental "0" compaction input
    vm.updateSpot(spotId = spots[0].spotId, chainage = "0+040", position = "CL")
    vm.updateSpot(spotId = spots[1].spotId, chainage = "0+100", position = "LHS", compactionStr = "0")
    vm.updateSpot(spotId = spots[2].spotId, chainage = "0+140", position = "RHS", compactionStr = "0.0")

    val afterUpdate = vm.entryForm.value.spots
    afterUpdate.forEach { s ->
      assertNull("Spot #${s.testNo} compactionPct should remain null before lab report", s.compactionPct)
      assertEquals("Spot #${s.testNo} should remain PENDING before lab report", FdtResult.PENDING, s.resultEnum)
    }

    // Also verify editing an existing record that previously had a bogus 0.0% FAIL spot normalizes it to PENDING
    val legacyRecord = FdtRecord(
      id = "rec_legacy_zero",
      projectId = projId,
      senderRefNumber = "001",
      acceptanceThreshold = 98.0,
      hasConfiguredCriteria = true,
      requiredTests = 2L,
      spots = listOf(
        FdtTestSpot(spotId = "ls1", spotChainage = "0+040", spotPosition = "CL", result = FdtResult.PENDING.name, testNo = 1),
        FdtTestSpot(spotId = "ls2", spotChainage = "0+100", spotPosition = "LHS", compactionPct = 0.0, result = FdtResult.FAIL.name, testNo = 2)
      )
    )
    vm.prepareEditEntry(legacyRecord)
    val editedSpots = vm.entryForm.value.spots
    assertEquals(2, editedSpots.size)
    assertNull(editedSpots[1].compactionPct)
    assertEquals(FdtResult.PENDING, editedSpots[1].resultEnum)

    // Once Lab Report is scanned & applied, all spots update cleanly
    vm.applyScannedLabReportToCurrentForm(
      reportNumber = "LAB-001",
      status = LabReportStatus.APPROVED,
      reportDate = "2026-12-02",
      fieldDensity = 2.19,
      compactionPct = 99.1,
      notes = "Lab OCR collected",
      attachedDataUri = null,
      mdd = 2.21,
      omc = 6.5
    )
    val afterLab = vm.entryForm.value.spots
    assertTrue(afterLab.all { it.resultEnum == FdtResult.PASS })
  }

  @Test
  fun `doc control repository workflow and 31-col xlsx pdf exports include soft copy and original status`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LocalGuestFdtRepository(context)
    repo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)
    val projId = repo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Doc Control Expressway",
        contractNumber = "DC-2026-01",
        defaultAcceptanceCriteria = 98.0
      )
    ).getOrThrow()
    val project = repo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }

    val record = FdtRecord(
      projectId = project.id,
      ownerUid = project.ownerUid,
      memberUids = project.memberUids,
      serialNumber = 77L,
      testingDate = "2026-12-01",
      wirNumber = "IR-2026-077",
      senderRefNumber = "FDT-2026-077",
      fdtReportNumber = "FDT-RPT-077",
      laboratoryName = "GeoLab International",
      roadStructure = "Mainline Highway",
      chainageFrom = "1+100",
      chainageTo = "1+250",
      layerReference = "Subgrade",
      mdd = 2.20,
      omc = 6.5,
      acceptanceThreshold = 98.0,
      hasConfiguredCriteria = true,
      requiredTests = 1L,
      totalTestsDone = 1L,
      spots = listOf(
        FdtTestSpot(
          spotId = "sp_doc_1",
          spotChainage = "1+150",
          spotPosition = "CL",
          moistureContentPct = 6.4,
          fieldDryDensity = 2.17,
          compactionPct = 98.6,
          result = FdtResult.PASS.name,
          testNo = 1
        )
      ),
      overallResult = FdtResult.PASS.name,
      status = FdtStatus.SAVED.name
    )
    val savedId = repo.saveFdtRecord(project, record, emptyList(), "Guest Engineer", null).getOrThrow()
    val savedRec = repo.observeFdtRecords(project.id, LocalGuestFdtRepository.GUEST_UID).first().first { it.id == savedId }

    // 1) Upload Soft Copy -> SOFT COPY RECEIVED – ORIGINAL PENDING
    val softAtt = SitePhotoAttachment(
      photoId = "soft_robo_1",
      dataUri = "data:application/pdf;base64,JVBERi0=",
      attachmentType = AttachmentKind.LAB_REPORT.name,
      fileName = "fdt_077_soft.pdf",
      mimeType = "application/pdf"
    )
    repo.uploadSoftCopyReport(
      project = project,
      record = savedRec,
      attachment = softAtt,
      receivedDate = "2026-12-02",
      labReportNumber = "LAB-077",
      laboratoryName = "GeoLab International",
      remarks = "Soft PDF uploaded",
      actorName = "Lab Coordinator"
    ).getOrThrow()

    val afterSoft = repo.observeFdtRecords(project.id, LocalGuestFdtRepository.GUEST_UID).first().first { it.id == savedId }
    assertTrue(afterSoft.softCopyReceived)
    assertEquals(OriginalHardCopyStatus.PENDING, afterSoft.originalHardCopyStatusEnum)
    assertEquals(DocumentControlStatus.SOFT_COPY_RECEIVED_ORIGINAL_PENDING, afterSoft.resolvedDocControlStatus())

    // 2) Receive Original Physical Report + scan -> ORIGINAL RECEIVED – SCANNED & RECORDED
    val origAtt = SitePhotoAttachment(
      photoId = "orig_robo_1",
      dataUri = "data:image/jpeg;base64,/9j/4AAQ",
      attachmentType = AttachmentKind.ORIGINAL_LAB_SCAN.name,
      fileName = "fdt_077_orig.jpg",
      mimeType = "image/jpeg"
    )
    repo.receiveOriginalReport(
      project = project,
      record = afterSoft,
      scanAttachment = origAtt,
      receivedDate = "2026-12-04",
      receivedTimestamp = "2026-12-04 14:30:00",
      receivedByName = "Doc Controller",
      labReportNumber = "LAB-077",
      laboratoryName = "GeoLab International",
      remarks = "Original signed received"
    ).getOrThrow()

    val afterOrig = repo.observeFdtRecords(project.id, LocalGuestFdtRepository.GUEST_UID).first().first { it.id == savedId }
    assertEquals(OriginalHardCopyStatus.YES, afterOrig.originalHardCopyStatusEnum)
    assertEquals("Doc Controller", afterOrig.originalReceivedBy)
    assertEquals(DocumentControlStatus.ORIGINAL_RECEIVED_SCANNED_RECORDED, afterOrig.resolvedDocControlStatus())

    // 3) Verify Original + Consultant Approval -> VERIFIED & ARCHIVED / COMPLETE
    repo.verifyOriginalReport(
      project = project,
      record = afterOrig,
      verificationStatus = OriginalVerificationStatus.VERIFIED,
      verifiedDate = "2026-12-05",
      remarks = "Verified OK",
      actorName = "QA/QC Manager"
    ).getOrThrow()
    val afterVerify = repo.observeFdtRecords(project.id, LocalGuestFdtRepository.GUEST_UID).first().first { it.id == savedId }
    assertEquals(OverallDocumentStatus.COMPLETE, afterVerify.resolvedOverallDocumentStatus())

    repo.updateConsultantApproval(
      project = project,
      record = afterVerify,
      approvalStatus = ConsultantApprovalStatus.APPROVED,
      approvedDate = "2026-12-05",
      remarks = "Consultant Approved",
      actorName = "QA/QC Manager"
    ).getOrThrow()

    val finalRec = repo.observeFdtRecords(project.id, LocalGuestFdtRepository.GUEST_UID).first().first { it.id == savedId }
    val logs = repo.observeAuditLogs(project.id, LocalGuestFdtRepository.GUEST_UID).first().filter { it.entityId == savedId }
    assertTrue(logs.any { it.action == "UPLOAD_SOFT_COPY" })
    assertTrue(logs.any { it.action == "RECEIVE_ORIGINAL_REPORT" })
    assertTrue(logs.any { it.action == "VERIFY_ORIGINAL_REPORT" })
    assertTrue(logs.any { it.action == "CONSULTANT_APPROVAL" })

    // 4) Verify 33-col register rows & all exports (CSV, XLSX, PDF, History PDF)
    assertEquals(33, ImportExportManager.DOC_CONTROL_REGISTER_FULL_COLUMNS.size)
    val fullRows = ImportExportManager.buildDocControlRegisterRows(project, listOf(finalRec))
    assertEquals(1, fullRows.size)
    assertEquals(33, fullRows[0].toFullCellList().size)
    assertEquals("Received", fullRows[0].softCopyStatus)
    assertEquals("Original Received", fullRows[0].originalHardCopyStatus)
    assertEquals("Doc Controller", fullRows[0].receivedBy)

    val csv31 = ImportExportManager.exportDocControlRegisterToCsv(context, project, listOf(finalRec)).getOrThrow()
    val csvText = csv31.readText()
    assertTrue(csvText.contains("Soft Copy Status"))
    assertTrue(csvText.contains("Original Hard Copy Status"))
    assertTrue(csvText.contains("Original Received"))

    val xlsx31 = ImportExportManager.exportDocControlRegisterToXlsx(context, project, listOf(finalRec)).getOrThrow()
    assertTrue(xlsx31.exists() && xlsx31.length() > 400)

    val pdf31 = ImportExportManager.exportDocControlRegisterToPdf(context, project, listOf(finalRec), "Test Scope").getOrThrow()
    assertTrue(pdf31.exists() && pdf31.length() > 400)

    val mainPdf = ImportExportManager.exportToPdf(context, project, listOf(finalRec), ReportType.COMPLETE_REGISTER, "Test Scope").getOrThrow()
    assertTrue(mainPdf.exists() && mainPdf.length() > 400)

    val histPdf = ImportExportManager.generateIndividualFdtHistoryPdf(
      context = context,
      project = project,
      record = finalRec,
      recordAuditLogs = logs,
      saveToDeviceDownloads = false
    ).getOrThrow()
    assertTrue(histPdf.cacheFile.exists() && histPdf.cacheFile.length() > 400)
  }

  @Test
  fun `data repository stores retrieves syncs and restores cloud backups for sand cone and nuclear gauge`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val guestRepo = LocalGuestFdtRepository(context)
    guestRepo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)
    val dataRepo = DataRepository(fdtRepository = guestRepo)

    val projId = guestRepo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Data Repo Expressway",
        contractNumber = "DR-2026-01",
        defaultAcceptanceCriteria = 95.0
      )
    ).getOrThrow()
    val project = guestRepo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }

    // Validation catches missing station or depth before persistence
    val invalidStation = FieldDensityTest(
      station = "",
      depth = "250 mm",
      moistureContent = 7.0,
      dryDensity = 2.10,
      projectReference = "FDT-BAD-1"
    )
    assertTrue(dataRepo.storeDensityTest(project, invalidStation).isFailure)

    val invalidDepth = FieldDensityTest(
      station = "10+100",
      depth = "",
      moistureContent = 7.0,
      dryDensity = 2.10,
      projectReference = "FDT-BAD-2"
    )
    assertTrue(dataRepo.storeDensityTest(project, invalidDepth).isFailure)

    // Store Sand Cone entry with site photo & calibration sand weight
    val sitePhoto = SitePhotoAttachment(
      photoId = "photo_site_01",
      dataUri = "data:image/jpeg;base64,/9j/4AAQ",
      caption = "Sand Cone Test at 10+100",
      attachmentType = AttachmentKind.SITE_PHOTO.name,
      fileName = "camerax_site_1.jpg",
      mimeType = "image/jpeg"
    )
    val sandConeEntry = FieldDensityTest(
      station = "10+100",
      offset = "CL",
      depth = "250 mm",
      moistureContent = 7.4,
      dryDensity = 2.12,
      wetDensity = 2.277,
      maxDryDensity = 2.18,
      omc = 7.1,
      sandWeightGrams = 1620.0,
      testMethod = DensityTestMethod.SAND_CONE.label,
      sitePhotos = listOf(sitePhoto),
      projectReference = "Data Repo Expressway • FDT-SC-01",
      testingDate = "2026-12-07"
    )
    val scId = dataRepo.storeDensityTest(
      project = project,
      test = sandConeEntry,
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Engineer"
    ).getOrThrow()

    // Store Nuclear Gauge entry
    val nuclearEntry = FieldDensityTest(
      station = "10+350",
      offset = "LHS",
      depth = "200 mm",
      moistureContent = 6.8,
      dryDensity = 2.04,
      wetDensity = 2.179,
      maxDryDensity = 2.20,
      omc = 6.9,
      testMethod = DensityTestMethod.NUCLEAR_GAUGE.label,
      projectReference = "Data Repo Expressway • FDT-NG-02",
      testingDate = "2026-12-07"
    )
    val ngId = dataRepo.storeDensityTest(
      project = project,
      test = nuclearEntry,
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Engineer"
    ).getOrThrow()

    val retrieved = dataRepo.retrieveProjectTests(projId, LocalGuestFdtRepository.GUEST_UID, project.projectName).getOrThrow()
    assertEquals(2, retrieved.size)

    val scLoaded = dataRepo.getTestById(projId, scId, project.projectName).getOrThrow()
    assertNotNull(scLoaded)
    assertEquals(DensityTestMethod.SAND_CONE, scLoaded!!.testMethodEnum)
    assertEquals("10+100", scLoaded.station)
    assertEquals("250 mm", scLoaded.depth)
    assertEquals(1620.0, scLoaded.sandWeightGrams!!, 0.1)
    assertEquals(1, scLoaded.sitePhotos.size)
    assertEquals(FdtResult.PASS, scLoaded.resultEnum)

    val ngLoaded = dataRepo.getTestById(projId, ngId, project.projectName).getOrThrow()
    assertNotNull(ngLoaded)
    assertEquals(DensityTestMethod.NUCLEAR_GAUGE, ngLoaded!!.testMethodEnum)
    assertEquals(FdtResult.FAIL, ngLoaded.resultEnum)

    // Sync & Backup Export / Restore into second project
    assertTrue(dataRepo.syncProjectToCloud().isSuccess)
    val backupFile = dataRepo.exportProjectCloudBackup(context, project, LocalGuestFdtRepository.GUEST_UID).getOrThrow()
    assertTrue(backupFile.exists() && backupFile.readText().contains("FDT-NG-02"))

    val targetProjId = guestRepo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Restored Backup Project",
        contractNumber = "DR-RESTORE-02"
      )
    ).getOrThrow()
    val targetProject = guestRepo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == targetProjId }

    val restoredCount = dataRepo.restoreProjectBackupJson(
      targetProject = targetProject,
      backupJson = backupFile.readText(),
      existingRecords = emptyList(),
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Engineer"
    ).getOrThrow()
    assertEquals(2, restoredCount)

    // Second restore skips duplicates
    val existingTarget = guestRepo.observeFdtRecords(targetProjId, LocalGuestFdtRepository.GUEST_UID).first()
    val dupRestore = dataRepo.restoreProjectBackupJson(
      targetProject = targetProject,
      backupJson = backupFile.readText(),
      existingRecords = existingTarget,
      actorUid = LocalGuestFdtRepository.GUEST_UID,
      actorName = "Engineer"
    ).getOrThrow()
    assertEquals(0, dupRestore)
  }

  @Test
  fun `data entry screen validates empty station and depth and shows recent firestore tests`() {
    var savedCalled = 0
    val sampleRecent = listOf(
      FieldDensityTest(
        id = "rec_recent_1",
        station = "12+400",
        offset = "CL",
        depth = "250 mm",
        moistureContent = 7.2,
        dryDensity = 2.14,
        compactionPct = 98.2,
        testMethod = DensityTestMethod.NUCLEAR_GAUGE.label,
        projectReference = "Corridor • FDT-201",
        testingDate = "2026-12-07",
        result = FdtResult.PASS.name,
        compliant = true
      )
    )

    composeTestRule.setContent {
      FdtProTheme {
        DataEntryScreen(
          project = FdtProject(
            id = "p_ui",
            projectName = "Corridor UI Test",
            contractNumber = "C-UI-1"
          ),
          recentTests = sampleRecent,
          syncStatus = DataSyncStatus(isCloudBacked = true, isOnline = true, syncedRecords = 1),
          isBusy = false,
          onSaveDensityTest = { savedCalled++ },
          onSyncToCloud = {},
          onExportCloudBackup = {},
          onRestoreCloudBackup = {},
          onCancel = {}
        )
      }
    }

    // Attempt save with empty station and depth -> validation banner blocks submission
    composeTestRule.onNodeWithTag("data_entry_screen").performScrollToNode(hasTestTag("data_entry_save_btn"))
    composeTestRule.onNodeWithTag("data_entry_save_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, savedCalled)
    composeTestRule.onNodeWithTag("data_entry_screen").performScrollToNode(hasTestTag("data_entry_validation_banner"))
    composeTestRule.onNodeWithTag("data_entry_validation_banner").assertIsDisplayed()

    // Switch method to Nuclear Gauge and verify CameraX capture button & recent test summary list
    composeTestRule.onNodeWithTag("data_entry_screen").performScrollToNode(hasTestTag("data_entry_method_nuclear_gauge"))
    composeTestRule.onNodeWithTag("data_entry_method_nuclear_gauge").performClick()
    composeTestRule.onNodeWithTag("data_entry_screen").performScrollToNode(hasTestTag("data_entry_camera_btn"))
    composeTestRule.onNodeWithTag("data_entry_camera_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("data_entry_screen").performScrollToNode(hasTestTag("data_entry_recent_list"))
    composeTestRule.onNodeWithTag("data_entry_recent_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("data_entry_screen").performScrollToNode(hasTestTag("data_entry_recent_item_0"))
    composeTestRule.onNodeWithTag("data_entry_recent_item_0").assertIsDisplayed()
    composeTestRule.onNodeWithText("12+400 • Nuclear Gauge", substring = true).assertIsDisplayed()
  }

  @Test
  fun `master register displays inline document receiving status and entry screen uses only ASTM and BSEN with inside wet panel`() {
    val proj = FdtProject(
      id = "proj_reg_inline",
      ownerUid = "uid_1",
      memberUids = listOf("uid_1"),
      memberRoles = mapOf("uid_1" to ProjectRole.Administrator.name),
      projectName = "Corridor Phase 3",
      contractNumber = "C-303",
      defaultAcceptanceCriteria = 95.0
    )
    val rec = FdtRecord(
      id = "rec_doc_1",
      projectId = proj.id,
      ownerUid = "uid_1",
      memberUids = listOf("uid_1"),
      serialNumber = 1L,
      testingDate = "2026-12-08",
      senderRefNumber = "FDT-303-01",
      labReportNumber = "LAB-303",
      laboratoryName = "Emirates Soil Lab",
      testMethod = "ASTM",
      softCopyReceived = true,
      softCopyReceivedDate = "2026-12-08",
      originalHardCopyStatus = OriginalHardCopyStatus.PENDING.name,
      overallResult = FdtResult.PASS.name,
      status = FdtStatus.SAVED.name
    )

    composeTestRule.setContent {
      FdtProTheme {
        MasterRegisterScreen(
          project = proj,
          records = listOf(rec),
          filters = FdtFilters(),
          userId = "uid_1",
          onUpdateFilters = {},
          onNewFdt = {},
          onEditFdt = {},
          onRetestFdt = {},
          onSoftDeleteFdt = { _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("register_doc_status_summary_strip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("register_doc_receiving_panel_FDT-303-01", useUnmergedTree = true).performScrollTo()
    composeTestRule.onNodeWithTag("register_doc_receiving_panel_FDT-303-01", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Soft Copy: Received • Date: 2026-12-08", substring = true, useUnmergedTree = true).performScrollTo()
    composeTestRule.onNodeWithText("Soft Copy: Received • Date: 2026-12-08", substring = true, useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Original Report: Original Pending", substring = true, useUnmergedTree = true).performScrollTo()
    composeTestRule.onNodeWithText("Original Report: Original Pending", substring = true, useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun `fdt entry screen enforces ASTM and BSEN only and exposes separate inside wet density panel`() {
    val proj = FdtProject(
      id = "proj_entry_std",
      ownerUid = "uid_1",
      memberUids = listOf("uid_1"),
      projectName = "Standards Highway",
      contractNumber = "C-STD-1",
      defaultAcceptanceCriteria = 95.0
    )
    var currentForm = FdtEntryFormState(
      projectName = proj.projectName,
      senderRefNumber = "FDT-STD-1",
      testingStandard = FdtTestingStandard.ASTM,
      testMethod = "ASTM"
    )

    composeTestRule.setContent {
      FdtProTheme {
        FdtEntryScreen(
          project = proj,
          projects = listOf(proj),
          form = currentForm,
          onUpdateForm = { transform -> currentForm = transform(currentForm) },
          onAddSpot = {},
          onRemoveSpot = {},
          onUpdateSpot = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onAddSitePhoto = { _, _, _ -> },
          onRemoveSitePhoto = {},
          onUpdateSitePhotoCaption = { _, _ -> },
          onSave = { _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("entry_screen_list").performScrollToNode(hasTestTag("entry_standard_astm"))
    composeTestRule.onNodeWithTag("entry_standard_astm").performScrollTo()
    composeTestRule.onNodeWithTag("entry_standard_astm").assertIsDisplayed()
    composeTestRule.onNodeWithTag("entry_standard_bsen").performScrollTo()
    composeTestRule.onNodeWithTag("entry_standard_bsen").assertIsDisplayed()
    composeTestRule.onAllNodes(hasTestTag("entry_test_method_input")).assertCountEquals(0)
    composeTestRule.onNodeWithTag("entry_standard_bsen").performClick()
    assertEquals(FdtTestingStandard.BS_EN, currentForm.testingStandard)

    composeTestRule.onNodeWithTag("entry_screen_list").performScrollToNode(hasTestTag("entry_toggle_inside_wet_calc_btn"))
    composeTestRule.onNodeWithTag("entry_toggle_inside_wet_calc_btn").performScrollTo()
    composeTestRule.onNodeWithTag("entry_toggle_inside_wet_calc_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("entry_screen_list").performScrollToNode(hasTestTag("inside_wet_density_panel"))
    composeTestRule.onNodeWithTag("inside_wet_density_panel").performScrollTo()
    composeTestRule.onNodeWithTag("inside_wet_density_panel").assertIsDisplayed()
  }

  @Test
  fun `material testing request panel submits all materials and quality register filters strictly to FDT-related materials and exports`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = LocalGuestFdtRepository(context)
    repo.resetApplicationData(LocalGuestFdtRepository.GUEST_UID)
    val projId = repo.createProject(
      FdtProject(
        ownerUid = LocalGuestFdtRepository.GUEST_UID,
        memberUids = listOf(LocalGuestFdtRepository.GUEST_UID),
        memberRoles = mapOf(LocalGuestFdtRepository.GUEST_UID to ProjectRole.Administrator.name),
        projectName = "Material QA Corridor",
        contractNumber = "MTR-2026-01",
        defaultAcceptanceCriteria = 95.0
      )
    ).getOrThrow()
    val project = repo.observeProjects(LocalGuestFdtRepository.GUEST_UID).first().first { it.id == projId }

    val vm = FdtViewModel(
      repository = repo,
      aiRepository = AiAssistantRepository(),
      prefs = UserPreferences(context),
      networkMonitor = NetworkMonitor(context),
      currentUserId = LocalGuestFdtRepository.GUEST_UID,
      userDisplayName = "QA Engineer",
      userEmail = "qa@example.com",
      userPhotoUrl = null,
      isGuestMode = true
    )
    vm.selectProject(projId)

    // Submit 1 FDT-related material (BSEN) and 1 non-FDT material (AS_PER_REQUIREMENTS)
    repo.saveMaterialTestingRequest(
      project = project,
      request = MaterialTestingRequest(
        projectId = projId,
        ownerUid = project.ownerUid,
        memberUids = project.memberUids,
        serialNumber = 1L,
        requestNumber = "MTR-FDT-01",
        requestDate = "2026-12-09",
        materialName = "Subbase (Granular)",
        requestScope = MaterialGroupScope.ALL_MATERIALS.name,
        relatedToFdt = true,
        testMethodStandard = "BSEN",
        requiredTests = listOf("MDD & OMC (Proctor)", "CBR"),
        mddValue = 2.24,
        omcValue = 6.2,
        status = MaterialTestingRequestStatus.COMPLETED_PASS.name,
        createdBy = LocalGuestFdtRepository.GUEST_UID
      ),
      actorName = "QA Engineer"
    ).getOrThrow()

    repo.saveMaterialTestingRequest(
      project = project,
      request = MaterialTestingRequest(
        projectId = projId,
        ownerUid = project.ownerUid,
        memberUids = project.memberUids,
        serialNumber = 2L,
        requestNumber = "MTR-CONC-02",
        requestDate = "2026-12-09",
        materialName = "Structural Concrete",
        requestScope = MaterialGroupScope.AS_PER_REQUIREMENTS.name,
        relatedToFdt = false,
        testMethodStandard = "ASTM",
        requiredTests = listOf("Compressive Strength (7/28d)"),
        projectRequirementNotes = "C40 concrete 28-day strength",
        status = MaterialTestingRequestStatus.IN_LAB.name,
        createdBy = LocalGuestFdtRepository.GUEST_UID
      ),
      actorName = "QA Engineer"
    ).getOrThrow()

    val allRequests = repo.observeMaterialTestingRequests(projId, LocalGuestFdtRepository.GUEST_UID).first()
    val fdtOnly = allRequests.filter { !it.archived && it.relatedToFdt }
    assertEquals(2, allRequests.size)
    assertEquals(1, fdtOnly.size)
    assertEquals("MTR-FDT-01", fdtOnly.first().requestNumber)

    // Verify FDT Material Quality Register export excludes Structural Concrete
    val csv = ImportExportManager.exportMaterialQualityRegister(context, project, allRequests, "CSV").getOrThrow()
    val csvBody = csv.readText()
    assertTrue(csvBody.contains("Subbase (Granular)"))
    assertFalse(csvBody.contains("Structural Concrete"))
    val xlsx = ImportExportManager.exportMaterialQualityRegister(context, project, allRequests, "XLSX").getOrThrow()
    assertTrue(xlsx.exists() && xlsx.length() > 300)
    val pdf = ImportExportManager.exportMaterialQualityRegister(context, project, allRequests, "PDF").getOrThrow()
    assertTrue(pdf.exists() && pdf.length() > 300)

    // Verify pre-filling FDT Entry from Material Request preserves ASTM/BSEN standard & MDD/OMC
    vm.prepareNewFdtFromMaterialRequest(fdtOnly.first())
    assertEquals(FdtTestingStandard.BS_EN, vm.entryForm.value.testingStandard)
    assertEquals("BSEN", vm.entryForm.value.testMethod)
    assertEquals("2.24", vm.entryForm.value.mdd)
    assertEquals("6.2", vm.entryForm.value.omc)

    // Verify MaterialTestingScreen shows FDT-only by default and Both in All Requests tab
    composeTestRule.setContent {
      FdtProTheme {
        MaterialTestingScreen(
          project = project,
          allRequests = allRequests,
          fdtQualityRegister = fdtOnly,
          userId = LocalGuestFdtRepository.GUEST_UID,
          isBusy = false,
          onSubmitRequest = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onUpdateLabResult = { _, _, _, _, _, _, _, _, _, _, _ -> },
          onArchiveRequest = {},
          onUseInNewFdt = {},
          onExportFdtMaterialRegister = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("material_testing_screen").performScrollToNode(hasTestTag("mtr_card_MTR-FDT-01"))
    composeTestRule.onNodeWithTag("mtr_card_MTR-FDT-01").assertIsDisplayed()
    composeTestRule.onAllNodes(hasTestTag("mtr_card_MTR-CONC-02")).assertCountEquals(0)
    composeTestRule.onNodeWithTag("material_testing_screen").performScrollToNode(hasTestTag("mtr_tab_all_requests"))
    composeTestRule.onNodeWithTag("mtr_tab_all_requests").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("material_testing_screen").performScrollToNode(hasTestTag("mtr_card_MTR-CONC-02"))
    composeTestRule.onNodeWithTag("mtr_card_MTR-CONC-02").assertIsDisplayed()
  }

  @Test
  fun `field density sand cone and moisture tin form auto computes wet density moisture and raises quality request`() {
    val project = FdtProject(
      id = "p-form",
      projectName = "Sand Cone Expressway",
      contractNumber = "SC-2026",
      refPrefix = "FDT-",
      nextRefSequence = 15L,
      consultantRequestTemplateFileName = "Consultant_FDT_Format_v3.pdf",
      consultantRequestTemplateNotes = "Include chainage & layer ref"
    )
    var savedTest: FieldDensityTest? = null
    var raisedQualityForMaterial: String? = null

    composeTestRule.setContent {
      FdtProTheme {
        FieldDensityFormScreen(
          project = project,
          isBusy = false,
          existingRecords = emptyList(),
          materialRequests = emptyList(),
          onRaiseQualityReportRequest = { mat, _, _ -> raisedQualityForMaterial = mat },
          onSaveFieldDensityTest = { savedTest = it },
          onCancel = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("field_form_station_input").performScrollTo().performTextInput("2+350")
    composeTestRule.onNodeWithTag("field_form_offset_input").performScrollTo().performTextInput("CL")
    composeTestRule.onNodeWithTag("field_form_depth_input").performScrollTo().performTextInput("250 mm")
    composeTestRule.onNodeWithTag("field_form_soil_input").performScrollTo().performTextInput("Subbase")
    composeTestRule.waitForIdle()

    // Material serial badge updates to SB-001 and missing quality report prompt appears
    composeTestRule.onNodeWithTag("field_density_form_screen").performScrollToNode(hasTestTag("field_form_material_serial_badge"))
    composeTestRule.onNodeWithText("Mat Serial: SB-001").assertIsDisplayed()
    composeTestRule.onNodeWithTag("field_density_form_screen").performScrollToNode(hasTestTag("field_form_raise_quality_report_btn"))
    composeTestRule.onNodeWithTag("field_form_raise_quality_report_btn").performScrollTo().performClick()
    assertEquals("Subbase", raisedQualityForMaterial)

    // Sand cone parameters: wet soil = 2400-300 = 2100 g; sand in hole = 6200-3400-1400 = 1400 g @ 1.4 g/cc -> 1000 cc -> wet = 2.100 g/cc
    composeTestRule.onNodeWithTag("field_density_form_screen").performScrollToNode(hasTestTag("field_form_sand_wet_tray_input"))
    composeTestRule.onNodeWithTag("field_form_sand_wet_tray_input").performScrollTo().performTextInput("2400")
    composeTestRule.onNodeWithTag("field_form_sand_tray_input").performScrollTo().performTextInput("300")
    composeTestRule.onNodeWithTag("field_form_sand_before_input").performScrollTo().performTextInput("6200")
    composeTestRule.onNodeWithTag("field_form_sand_after_input").performScrollTo().performTextInput("3400")
    composeTestRule.onNodeWithTag("field_form_sand_cone_wt_input").performScrollTo().apply {
      performTextClearance()
      performTextInput("1400")
    }
    composeTestRule.onNodeWithTag("field_form_sand_bulk_density_input").performScrollTo().apply {
      performTextClearance()
      performTextInput("1.4")
    }

    // Moisture tin: (166 - 156) / (156 - 56) * 100 = 10.0%
    composeTestRule.onNodeWithTag("field_density_form_screen").performScrollToNode(hasTestTag("field_form_tin_empty_input"))
    composeTestRule.onNodeWithTag("field_form_tin_empty_input").performScrollTo().performTextInput("56")
    composeTestRule.onNodeWithTag("field_form_tin_wet_input").performScrollTo().performTextInput("166")
    composeTestRule.onNodeWithTag("field_form_tin_dry_input").performScrollTo().performTextInput("156")
    composeTestRule.onNodeWithTag("field_density_form_screen").performScrollToNode(hasTestTag("field_form_mdd_input"))
    composeTestRule.onNodeWithTag("field_form_mdd_input").performScrollTo().performTextInput("1.98")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("field_density_form_screen").performScrollToNode(hasTestTag("field_form_save_btn"))
    composeTestRule.onNodeWithTag("field_form_save_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val saved = savedTest
    assertNotNull(saved)
    saved!!
    assertEquals("2+350", saved.station)
    assertEquals(2.100, saved.wetDensity!!, 0.01)
    assertEquals(10.0, saved.moistureContent, 0.2)
    assertEquals("SB-001", saved.materialSerialLabel)
  }

  @Test
  fun `summary trends renders proctor compaction curve and separate per material graphs`() {
    val project = FdtProject(id = "p-trends", projectName = "Corridor Trends", defaultAcceptanceCriteria = 95.0)
    val records = listOf(
      FdtRecord(
        id = "r1",
        senderRefNumber = "FDT-10",
        testingDate = "2026-12-10",
        layerReference = "Embankment",
        mdd = 2.12,
        omc = 9.0,
        spots = listOf(FdtTestSpot(spotPosition = "CL", wetDensity = 2.24, moistureContentPct = 8.9, fieldDryDensity = 2.057, compactionPct = 97.0, result = FdtResult.PASS.name))
      ),
      FdtRecord(
        id = "r2",
        senderRefNumber = "FDT-11",
        testingDate = "2026-12-11",
        layerReference = "Road Base",
        mdd = 2.30,
        omc = 5.8,
        spots = listOf(FdtTestSpot(spotPosition = "LHS", wetDensity = 2.40, moistureContentPct = 5.9, fieldDryDensity = 2.266, compactionPct = 98.5, result = FdtResult.PASS.name))
      )
    )

    composeTestRule.setContent {
      FdtProTheme {
        SummaryTrendsScreen(
          project = project,
          records = records,
          onNewFdt = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("summary_trends_screen").performScrollToNode(hasTestTag("compaction_curve_canvas"))
    composeTestRule.onNodeWithTag("compaction_curve_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithTag("summary_trends_screen").performScrollToNode(hasTestTag("per_material_graphs_header"))
    composeTestRule.onNodeWithTag("per_material_graphs_header").assertIsDisplayed()
    composeTestRule.onNodeWithTag("summary_trends_screen").performScrollToNode(hasTestTag("material_trend_card_embankment"))
    composeTestRule.onNodeWithTag("material_trend_card_embankment").assertIsDisplayed()
    composeTestRule.onNodeWithTag("summary_trends_screen").performScrollToNode(hasTestTag("material_trend_card_road_base"))
    composeTestRule.onNodeWithTag("material_trend_card_road_base").assertIsDisplayed()
  }

  @Test
  fun `team chat sends message and toggles popup notifications`() {
    val project = FdtProject(
      id = "p-chat",
      ownerUid = "admin_1",
      memberUids = listOf("admin_1"),
      memberRoles = mapOf("admin_1" to ProjectRole.Administrator.name),
      projectName = "Metro Line 4",
      contractNumber = "ML4-01"
    )
    var sentMessage = ""
    var popupState = false

    composeTestRule.setContent {
      FdtProTheme {
        TeamChatScreen(
          project = project,
          records = listOf(FdtRecord(id = "r1", senderRefNumber = "FDT-201")),
          messages = listOf(
            ProjectChatMessage(
              id = "m1",
              projectId = project.id,
              senderUid = "lab_1",
              senderName = "Tariq Lab",
              senderRole = ProjectRole.Laboratory_Coordinator.name,
              activityTag = "Lab Result Ready",
              linkedFdtRef = "FDT-201",
              messageText = "Proctor MDD 2.24 uploaded for SB-002."
            )
          ),
          currentUserId = "admin_1",
          popupNotificationsEnabled = popupState,
          onTogglePopupNotifications = { popupState = it },
          onSendMessage = { _, _, text, _, _ -> sentMessage = text }
        )
      }
    }

    composeTestRule.onNodeWithTag("team_chat_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Proctor MDD 2.24 uploaded for SB-002.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("team_chat_notif_switch").performClick()
    assertTrue(popupState)
    composeTestRule.onNodeWithTag("team_chat_input").performTextInput("WIR-44 approved at CH 2+100")
    composeTestRule.onNodeWithTag("team_chat_send_btn").performClick()
    assertEquals("WIR-44 approved at CH 2+100", sentMessage)
  }

  @Test
  fun `projects admin enforces non destructive protection exposes 4 logos template and lab preset`() {
    val project = FdtProject(
      id = "p-admin",
      ownerUid = "admin_1",
      memberUids = listOf("admin_1"),
      memberRoles = mapOf("admin_1" to ProjectRole.Administrator.name),
      projectName = "Metro Line 4",
      contractNumber = "ML4-01",
      employer = "Metro Authority",
      consultant = "Dar Al-Handasah",
      contractor = "MegaBuild",
      subContractor = "GeoTest Sub"
    )

    var addedMemberRole: ProjectRole? = null
    composeTestRule.setContent {
      FdtProTheme {
        ProjectsAndAdminScreen(
          projectsState = DataUiState.Success(listOf(project)),
          activeProject = project,
          auditLogs = emptyList(),
          userId = "admin_1",
          userEmail = "admin@fdtpro.com",
          userDisplayName = "Lead Admin",
          initialTabIndex = 0,
          onSelectProject = {},
          onCreateProject = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onUpdateProject = {},
          onAddMember = { _, role -> addedMemberRole = role },
          onSignOut = {}
        )
      }
    }

    // Sub-Contractor logo slot & Consultant Sample Request template & Non-Destructive card present; zero Delete/Reset buttons
    composeTestRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
      .performScrollToNode(hasTestTag("consultant_request_template_card"))
    composeTestRule.onNodeWithTag("consultant_request_template_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Sub-Contractor").performScrollTo().assertIsDisplayed()
    composeTestRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction())
      .performScrollToNode(hasTestTag("non_destructive_protection_card"))
    composeTestRule.onNodeWithTag("non_destructive_protection_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onAllNodes(hasTestTag("delete_project_btn")).assertCountEquals(0)
    composeTestRule.onAllNodes(hasTestTag("reset_app_data_btn")).assertCountEquals(0)

    // Switch to Team & RBAC tab & pick Quick Laboratory Member Preset
    composeTestRule.onNodeWithText("Team & RBAC").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_add_lab_member_btn").performClick()
    composeTestRule.onNodeWithTag("invite_uid_input").performTextInput("lab_tech_uid_99")
    composeTestRule.onNodeWithTag("grant_project_access_btn").performClick()
    assertEquals(ProjectRole.Laboratory_Coordinator, addedMemberRole)
  }

  @Test
  fun `google drive sha256 backup archive restores intact and rejects tampered archive and sync chip reflects lab pending`(): Unit = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val project = FdtProject(
      id = "p-drive",
      projectName = "Drive Backup Highway",
      contractNumber = "DB-2026",
      subContractor = "SubGeo Testing",
      consultantRequestTemplateFileName = "Consultant_Sample.pdf"
    )
    val records = listOf(
      FdtRecord(id = "r1", senderRefNumber = "FDT-301", layerReference = "Subbase", materialSerialNumber = 1L, materialSerialLabel = "SB-001", qualityTestReportRef = "QTR-01")
    )
    val mtrs = listOf(
      MaterialTestingRequest(id = "m1", projectId = project.id, requestNumber = "QTR-01", materialName = "Subbase", status = MaterialTestingRequestStatus.IN_LAB.name)
    )
    val chats = listOf(
      ProjectChatMessage(id = "c1", projectId = project.id, senderUid = "u1", senderName = "Lab Tech", messageText = "Sample picked up")
    )

    val bundle = GoogleDriveBackupManager.createBackupArchiveFile(
      context = context,
      project = project,
      records = records,
      materialRequests = mtrs,
      wirEntries = emptyList(),
      auditLogs = emptyList(),
      chatMessages = chats
    ).getOrThrow()

    val restored = GoogleDriveBackupManager.readAndVerifyZipFromUri(context, Uri.fromFile(bundle.file)).getOrThrow()
    assertTrue(restored.checksumVerified)
    assertEquals(project.projectName, restored.project?.projectName)
    assertEquals("SubGeo Testing", restored.project?.subContractor)
    assertEquals(1, restored.records.size)
    assertEquals("QTR-01", restored.records.first().qualityTestReportRef)
    assertEquals(1, restored.materialTestingRequests.size)
    assertEquals(1, restored.chatMessages.size)

    // Create tampered copy modifying fdt_records.json without updating manifest hash -> must fail SecurityException
    val tamperedFile = File(context.cacheDir, "tampered_backup.zip")
    ZipInputStream(bundle.file.inputStream()).use { zis ->
      ZipOutputStream(FileOutputStream(tamperedFile)).use { zos ->
        var entry = zis.nextEntry
        while (entry != null) {
          val bytes = zis.readBytes()
          zos.putNextEntry(ZipEntry(entry.name))
          if (entry.name == "fdt_records.json") {
            val modified = bytes.toString(Charsets.UTF_8).replace("FDT-301", "FDT-999").toByteArray(Charsets.UTF_8)
            zos.write(modified)
          } else {
            zos.write(bytes)
          }
          zos.closeEntry()
          entry = zis.nextEntry
        }
      }
    }
    val tamperedResult = GoogleDriveBackupManager.readAndVerifyZipFromUri(context, Uri.fromFile(tamperedFile))
    assertTrue(tamperedResult.isFailure)
    assertTrue(tamperedResult.exceptionOrNull() is SecurityException)

    // SyncStatusChip shows pending lab reports and offline status accurately
    composeTestRule.setContent {
      FdtProTheme {
        SyncStatusChip(
          isOnline = true,
          pendingCount = 0,
          isGuestMode = false,
          pendingMaterialCount = 3,
          lastBackupLabel = "2026-12-17 08:40",
          onClick = {}
        )
      }
    }
    composeTestRule.onNodeWithTag("sync_status_chip").assertIsDisplayed()
    composeTestRule.onNodeWithText("Synced • 3 Lab").assertIsDisplayed()
  }
}
