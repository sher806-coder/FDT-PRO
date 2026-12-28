package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.AiAssistantRepository
import com.example.data.AiCorrectiveActionAdvice
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtTestSpot
import com.example.model.ProjectRole
import com.example.ui.CorrectiveActionAiUiState
import com.example.ui.screens.FailedRetestScreen
import com.example.ui.theme.FdtProTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiCorrectiveActionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val repo = AiAssistantRepository()

    @Test
    fun `diagnostics compute compaction shortfall and moisture delta classifications`() {
        val project = FdtProject(
            id = "p-diag",
            projectName = "Ring Road Section B",
            contractNumber = "RR-2026",
            layerAcceptanceCriteria = mapOf("Subgrade" to 98.0)
        )
        val record = FdtRecord(
            id = "rec-1",
            senderRefNumber = "FDT-501",
            testingDate = "2026-12-20",
            layerReference = "Subgrade",
            locationDisplay = "Ch 1+000 to 1+200",
            omc = 10.0,
            overallResult = FdtResult.FAIL.name,
            spots = listOf(
                FdtTestSpot(
                    spotChainage = "1+050",
                    spotPosition = "L",
                    compactionPct = 94.5,
                    moistureContentPct = 6.8,
                    result = FdtResult.FAIL.name
                ),
                FdtTestSpot(
                    spotChainage = "1+100",
                    spotPosition = "C",
                    compactionPct = 96.2,
                    moistureContentPct = 13.0,
                    result = FdtResult.FAIL.name
                ),
                FdtTestSpot(
                    spotChainage = "1+150",
                    spotPosition = "R",
                    compactionPct = 97.1,
                    moistureContentPct = 10.8,
                    result = FdtResult.FAIL.name
                ),
                FdtTestSpot(
                    spotChainage = "1+180",
                    spotPosition = "CL",
                    compactionPct = 98.4,
                    moistureContentPct = 10.1,
                    result = FdtResult.PASS.name
                )
            )
        )

        val ctx = repo.buildCorrectiveActionDiagnostics(
            project = project,
            record = record,
            allRecords = listOf(record),
            specSummary = "Lift Thickness: Max 200mm compacted\nMoisture Tolerance: +/- 2.0% of OMC"
        )

        // Only failing spots should be diagnosed
        assertEquals(3, ctx.failingSpotDiagnostics.size)
        assertEquals(98.0, ctx.requiredPct!!, 0.001)

        val drySpot = ctx.failingSpotDiagnostics[0]
        assertEquals(-3.5, drySpot.compactionShortfall!!, 0.001)
        assertEquals(-3.2, drySpot.moistureDeltaVsOmc!!, 0.001)
        assertTrue(drySpot.moistureStatus.startsWith("DRY of OMC"))

        val wetSpot = ctx.failingSpotDiagnostics[1]
        assertEquals(-1.8, wetSpot.compactionShortfall!!, 0.001)
        assertEquals(3.0, wetSpot.moistureDeltaVsOmc!!, 0.001)
        assertTrue(wetSpot.moistureStatus.startsWith("WET of OMC"))

        val nearSpot = ctx.failingSpotDiagnostics[2]
        assertEquals(-0.9, nearSpot.compactionShortfall!!, 0.001)
        assertEquals(0.8, nearSpot.moistureDeltaVsOmc!!, 0.001)
        assertTrue(nearSpot.moistureStatus.startsWith("Near OMC"))

        // Scanned spec summary included in prompt
        assertTrue(ctx.promptSummary.contains("Lift Thickness: Max 200mm compacted"))
        assertTrue(ctx.promptSummary.contains("Moisture Tolerance: +/- 2.0% of OMC"))
    }

    @Test
    fun `diagnostics handle missing omc or moisture gracefully`() {
        val record = FdtRecord(
            id = "rec-miss",
            senderRefNumber = "FDT-502",
            layerReference = "Embankment",
            locationDisplay = "Ch 2+000",
            omc = null,
            acceptanceThreshold = 95.0,
            overallResult = FdtResult.FAIL.name,
            spots = listOf(
                FdtTestSpot(
                    spotChainage = "2+010",
                    spotPosition = "C",
                    compactionPct = 93.0,
                    moistureContentPct = null,
                    result = FdtResult.FAIL.name
                )
            )
        )

        val ctx = repo.buildCorrectiveActionDiagnostics(null, record, listOf(record), null)
        assertEquals(1, ctx.failingSpotDiagnostics.size)
        assertNull(ctx.failingSpotDiagnostics[0].moistureDeltaVsOmc)
        assertEquals("Moisture / OMC unavailable", ctx.failingSpotDiagnostics[0].moistureStatus)
        assertEquals(-2.0, ctx.failingSpotDiagnostics[0].compactionShortfall!!, 0.001)
    }

    @Test
    fun `diagnostics match repeated sibling failures on same layer or location excluding self`() {
        val target = FdtRecord(
            id = "r-target",
            senderRefNumber = "FDT-600",
            layerReference = "Subbase",
            locationDisplay = "Ch 3+100 to 3+300",
            overallResult = FdtResult.FAIL.name
        )
        val sameLayerFail = FdtRecord(
            id = "r-layer",
            senderRefNumber = "FDT-580",
            layerReference = "subbase",
            locationDisplay = "Ch 5+000 to 5+200",
            overallResult = FdtResult.FAIL.name
        )
        val sameLocationFail = FdtRecord(
            id = "r-loc",
            senderRefNumber = "FDT-590",
            layerReference = "Embankment",
            locationDisplay = "ch 3+100 to 3+300",
            overallResult = FdtResult.FAIL.name
        )
        val sameLayerPass = FdtRecord(
            id = "r-pass",
            senderRefNumber = "FDT-595",
            layerReference = "Subbase",
            locationDisplay = "Ch 3+100 to 3+300",
            overallResult = FdtResult.PASS.name
        )
        val unrelatedFail = FdtRecord(
            id = "r-other",
            senderRefNumber = "FDT-599",
            layerReference = "Capping",
            locationDisplay = "Ch 9+000",
            overallResult = FdtResult.FAIL.name
        )

        val ctx = repo.buildCorrectiveActionDiagnostics(
            project = null,
            record = target,
            allRecords = listOf(target, sameLayerFail, sameLocationFail, sameLayerPass, unrelatedFail)
        )

        assertEquals(listOf("FDT-580", "FDT-590"), ctx.repeatedSiblingFailureRefs)
        assertFalse(ctx.repeatedSiblingFailureRefs.contains("FDT-600"))
        assertFalse(ctx.repeatedSiblingFailureRefs.contains("FDT-595"))
        assertFalse(ctx.repeatedSiblingFailureRefs.contains("FDT-599"))
        assertTrue(ctx.promptSummary.contains("FDT-580, FDT-590"))
    }

    @Test
    fun `json parser normalizes ncr risk levels cleanly`() {
        assertEquals("LOW", repo.normalizeNcrRiskLevel(" low "))
        assertEquals("MEDIUM", repo.normalizeNcrRiskLevel("Medium"))
        assertEquals("HIGH", repo.normalizeNcrRiskLevel("HIGH"))
        assertEquals("MEDIUM", repo.normalizeNcrRiskLevel("CRITICAL_UNKNOWN"))
        assertEquals("MEDIUM", repo.normalizeNcrRiskLevel(null))

        val rawJson = """
            {
              "likelyRootCause": "Soil compacted 3.1% dry of OMC with insufficient roller passes.",
              "moistureDiagnosis": "DRY of OMC (-3.10%)",
              "ncrRiskLevel": "high",
              "recommendedAction": "Scarify top 200mm, condition moisture near OMC, and re-compact.",
              "retestPlan": "Retest 3 spots across Ch 1+050 to 1+150 after rework.",
              "suggestedRemarks": "Repeat Subgrade failure; rework instructed.",
              "confidenceNote": "Verified against project MDD/OMC and spec threshold."
            }
        """.trimIndent()

        val advice = repo.parseCorrectiveActionAdviceJson(rawJson)
        assertEquals("HIGH", advice.ncrRiskLevel)
        assertEquals("DRY of OMC (-3.10%)", advice.moistureDiagnosis)
        assertTrue(advice.likelyRootCause.contains("dry of OMC"))
        assertTrue(advice.recommendedAction.contains("Scarify"))
        assertTrue(advice.retestPlan.contains("3 spots"))
    }

    @Test
    fun `failed retest screen shows ai draft button preview card and applies draft before save`() {
        val project = FdtProject(
            id = "p-ui",
            ownerUid = "eng-1",
            memberUids = listOf("eng-1"),
            memberRoles = mapOf("eng-1" to ProjectRole.QA_QC_Engineer.name),
            projectName = "Expressway Lot 3",
            contractNumber = "EXP-03"
        )
        val failedRecord = FdtRecord(
            id = "f-1",
            senderRefNumber = "FDT-701",
            testingDate = "2026-12-22",
            layerReference = "Subgrade",
            locationDisplay = "Ch 4+100",
            overallResult = FdtResult.FAIL.name,
            spots = listOf(
                FdtTestSpot(
                    spotChainage = "4+100",
                    spotPosition = "C",
                    compactionPct = 94.2,
                    result = FdtResult.FAIL.name
                )
            )
        )
        val advice = AiCorrectiveActionAdvice(
            likelyRootCause = "Insufficient water conditioning dry of OMC",
            moistureDiagnosis = "DRY of OMC (-2.80%)",
            ncrRiskLevel = "HIGH",
            recommendedAction = "Scarify 200mm, add water, and re-compact with 12T roller.",
            retestPlan = "Perform 3 verification spots along Ch 4+050 to 4+150.",
            suggestedRemarks = "Dry of OMC; rework requested.",
            confidenceNote = "Lift thickness missing; confirm field depth."
        )

        var requestedRef: String? = null
        var savedAction: String? = null
        var savedRemarks: String? = null
        var cleared = false

        composeTestRule.setContent {
            FdtProTheme {
                FailedRetestScreen(
                    project = project,
                    records = listOf(failedRecord),
                    userId = "eng-1",
                    onCreateRetest = {},
                    onNewDeepTest = {},
                    onSaveCorrectiveAction = { _, action, remarks ->
                        savedAction = action
                        savedRemarks = remarks
                    },
                    correctiveActionAiState = CorrectiveActionAiUiState.Success("f-1", advice),
                    onRequestCorrectiveActionAdvice = { rec -> requestedRef = rec.senderRefNumber },
                    onClearCorrectiveActionAdvice = { cleared = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("ai_draft_action_FDT-701").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("FDT-701", requestedRef)

        composeTestRule.onNodeWithTag("ai_diagnosis_preview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_ncr_risk_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("NCR: HIGH").assertIsDisplayed()
        composeTestRule.onNodeWithTag("apply_ai_draft_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("corrective_action_input")
            .performScrollTo()
            .assertTextContains("Scarify 200mm", substring = true)
        composeTestRule.onNodeWithTag("corrective_remarks_input")
            .performScrollTo()
            .assertTextContains("NCR Risk: HIGH", substring = true)

        composeTestRule.onNodeWithTag("save_corrective_action_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(savedAction.orEmpty().contains("Scarify 200mm"))
        assertTrue(savedAction.orEmpty().contains("Retest Plan:"))
        assertTrue(savedRemarks.orEmpty().contains("Dry of OMC"))
        assertTrue(cleared)
    }
}
