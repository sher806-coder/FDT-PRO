package com.example

import com.example.data.GoogleDriveBackupManager
import com.example.data.WebCompanionHtmlExporter
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtTestSpot
import com.example.model.MaterialTestingRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WebCompanionAndSyncTest {

    @Test
    fun webCompanionHtml_includesFourPartiesConsultantNotesAndEscapesXss() {
        val project = FdtProject(
            id = "p_1",
            projectName = "Highway <script>alert(1)</script> Lot A",
            contractNumber = "CT-2026-01",
            employer = "Client Org",
            consultant = "Consultant Org",
            contractor = "Main Contractor Org",
            subContractor = "Sub Contractor Org",
            subContractorLogoDataUri = "data:image/png;base64,iVBORw0KGgo=",
            consultantRequestTemplateFileName = "QA-FDT-04.pdf",
            consultantRequestTemplateNotes = "Use 4-logo header & chainage box"
        )
        val rec = FdtRecord(
            id = "r_1",
            serialNumber = 1L,
            senderRefNumber = "FDT-001",
            testingDate = "2026-12-19",
            soilType = "Subbase",
            mdd = 2.20,
            omc = 7.5,
            overallResult = "PASS",
            spots = listOf(
                FdtTestSpot(
                    spotId = "s1",
                    spotChainage = "0+100",
                    spotPosition = "CL",
                    wetDensity = 2.28,
                    moistureContentPct = 7.2,
                    fieldDryDensity = 2.13,
                    compactionPct = 96.8,
                    result = "PASS"
                )
            )
        )
        val mtr = MaterialTestingRequest(
            id = "m_1",
            serialNumber = 1L,
            requestNumber = "MTR-001",
            materialName = "Subbase",
            testMethodStandard = "ASTM",
            status = "APPROVED",
            mddValue = 2.20,
            omcValue = 7.5
        )

        val html = WebCompanionHtmlExporter.generateHtml(project, listOf(rec), listOf(mtr))

        assertTrue(html.contains("Sub-Contractor"))
        assertTrue(html.contains("Sub Contractor Org"))
        assertTrue(html.contains("QA-FDT-04.pdf"))
        assertTrue(html.contains("Use 4-logo header"))
        assertTrue(html.contains("Export Sync JSON"))
        assertTrue(html.contains("Import Sync JSON"))
        assertTrue(html.contains("Print / PDF"))
        assertTrue(html.contains("Export CSV"))
        assertTrue(html.contains("Add / Update Material Request"))
        assertTrue(html.contains("testMethodStandard"))
        assertFalse(html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
    }

    @Test
    fun syncJsonParser_roundTripsFdtRecordsAndMaterialRequests() {
        val sampleJson = """
            {
              "schemaVersion": 2,
              "source": "FDT_PRO_WEB_COMPANION",
              "exportedAt": "2026-12-19 10:30",
              "fdtRecords": [
                {
                  "serialNumber": 5,
                  "senderRefNumber": "FDT-WEB-005",
                  "testingDate": "2026-12-19",
                  "soilType": "Road Base",
                  "mdd": 2.31,
                  "omc": 6.4,
                  "overallResult": "PASS",
                  "spots": [
                    {
                      "spotId": "web_1",
                      "spotChainage": "1+200",
                      "spotPosition": "CL",
                      "wetDensity": 2.38,
                      "moistureContentPct": 6.1,
                      "fieldDryDensity": 2.24,
                      "compactionPct": 97.0,
                      "result": "PASS"
                    }
                  ]
                }
              ],
              "materialQualityReports": [
                {
                  "serialNumber": 2,
                  "requestNumber": "MTR-WEB-002",
                  "materialName": "Road Base",
                  "testMethodStandard": "BS_EN",
                  "status": "APPROVED",
                  "mddValue": 2.31,
                  "omcValue": 6.4
                }
              ]
            }
        """.trimIndent()

        val result = GoogleDriveBackupManager.parseSyncJsonString(sampleJson)
        assertTrue(result.isSuccess)
        val data = result.getOrThrow()
        assertEquals(1, data.records.size)
        assertEquals("FDT-WEB-005", data.records.first().senderRefNumber)
        assertEquals(97.0, data.records.first().spots.first().compactionPct ?: 0.0, 0.01)
        assertEquals(1, data.materialTestingRequests.size)
        assertEquals("MTR-WEB-002", data.materialTestingRequests.first().requestNumber)
    }
}
