package com.example.data

import android.content.Context
import com.example.domain.FdtCalculations
import com.example.firebase.FirestoreProvider
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtTestSpot
import com.example.model.FieldDensityTest
import com.example.model.FieldDensityTestSummary
import com.example.model.toFdtRecord
import com.example.model.toFieldDensityTest
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

/**
 * Repository contract defining CRUD operations and live summaries for [FieldDensityTest] records.
 */
interface FieldDensityTestCrudRepository {
    val isCloudBacked: Boolean

    fun observeAllTests(
        projectId: String,
        uid: String,
        projectName: String? = null
    ): Flow<List<FieldDensityTest>>

    fun observeRecentTests(
        projectId: String,
        uid: String,
        projectName: String? = null,
        limit: Int = 10
    ): Flow<List<FieldDensityTest>>

    fun observeComplianceSummary(
        projectId: String,
        uid: String,
        projectName: String? = null,
        recentLimit: Int = 8
    ): Flow<FieldDensityTestSummary>

    suspend fun getFieldDensityTestById(
        projectId: String,
        testId: String,
        projectName: String? = null
    ): Result<FieldDensityTest?>

    suspend fun createFieldDensityTest(
        project: FdtProject,
        test: FieldDensityTest,
        existingRecords: List<FdtRecord> = emptyList(),
        actorUid: String = project.ownerUid.ifBlank { "engineer" },
        actorName: String = "Engineer",
        layerReference: String = "Embankment"
    ): Result<String>

    suspend fun updateFieldDensityTest(
        project: FdtProject,
        test: FieldDensityTest,
        existingRecords: List<FdtRecord> = emptyList(),
        actorUid: String = project.ownerUid.ifBlank { "engineer" },
        actorName: String = "Engineer",
        layerReference: String? = null
    ): Result<Unit>

    suspend fun deleteFieldDensityTest(
        project: FdtProject,
        testId: String,
        reason: String = "Archived from Dashboard",
        actorName: String = "Engineer"
    ): Result<Unit>
}

/**
 * Firestore-backed (and offline guest fallback) repository implementing full CRUD operations
 * and compliance summarization for [FieldDensityTest] records under
 * `/projects/{projectId}/fdt_records/{fdtId}`.
 */
class FieldDensityTestRepository(
    private val fdtRepository: FdtRepository
) : FieldDensityTestCrudRepository {
    constructor(
        context: Context,
        auth: FirebaseAuth,
        networkMonitor: NetworkMonitor? = null
    ) : this(
        FirestoreFdtRepository(
            db = FirestoreProvider.getInstance(context),
            auth = auth,
            networkMonitor = networkMonitor,
            appContext = context.applicationContext
        )
    )

    override val isCloudBacked: Boolean
        get() = fdtRepository.isCloudBacked

    override fun observeAllTests(
        projectId: String,
        uid: String,
        projectName: String?
    ): Flow<List<FieldDensityTest>> =
        fdtRepository.observeFdtRecords(projectId, uid).map { records ->
            records.filter { !it.archived }
                .sortedWith(
                    compareByDescending<FdtRecord> { it.testingDate }
                        .thenByDescending { it.serialNumber }
                )
                .map { it.toFieldDensityTest(projectName) }
        }

    override fun observeRecentTests(
        projectId: String,
        uid: String,
        projectName: String?,
        limit: Int
    ): Flow<List<FieldDensityTest>> =
        observeAllTests(projectId, uid, projectName).map { allTests ->
            allTests.take(limit.coerceAtLeast(1))
        }

    override fun observeComplianceSummary(
        projectId: String,
        uid: String,
        projectName: String?,
        recentLimit: Int
    ): Flow<FieldDensityTestSummary> =
        observeAllTests(projectId, uid, projectName).map { allTests ->
            summarizeCompliance(allTests, recentLimit)
        }

    override suspend fun getFieldDensityTestById(
        projectId: String,
        testId: String,
        projectName: String?
    ): Result<FieldDensityTest?> {
        if (projectId.isBlank() || testId.isBlank()) {
            return Result.failure(IllegalArgumentException("Project ID and Test ID are required."))
        }
        return fdtRepository.getFdtReportById(projectId, testId).map { record ->
            record?.takeIf { !it.archived }?.toFieldDensityTest(projectName)
        }
    }

    override suspend fun createFieldDensityTest(
        project: FdtProject,
        test: FieldDensityTest,
        existingRecords: List<FdtRecord>,
        actorUid: String,
        actorName: String,
        layerReference: String
    ): Result<String> {
        val validated = validateTestInput(test).getOrElse { return Result.failure(it) }
        val senderRef = extractSenderRef(validated.projectReference)

        val record = validated.copy(id = "").toFdtRecord(
            project = project,
            senderRefNumber = senderRef,
            actorUid = actorUid,
            actorName = actorName,
            layerReference = layerReference
        ).copy(remarks = validated.remarks?.trim()?.ifBlank { null })

        return fdtRepository.saveFdtRecord(
            project = project,
            record = record,
            existingRecords = existingRecords,
            actorName = actorName,
            bumpSequenceTo = null
        )
    }

    override suspend fun updateFieldDensityTest(
        project: FdtProject,
        test: FieldDensityTest,
        existingRecords: List<FdtRecord>,
        actorUid: String,
        actorName: String,
        layerReference: String?
    ): Result<Unit> {
        if (test.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Test ID is required to update an existing FDT record."))
        }
        val validated = validateTestInput(test).getOrElse { return Result.failure(it) }
        val existingRecord = fdtRepository.getFdtReportById(project.id, validated.id).getOrElse { err ->
            return Result.failure(err)
        } ?: return Result.failure(NoSuchElementException("Field density test '${validated.id}' was not found."))

        val senderRef = extractSenderRef(validated.projectReference)
        val effLayer = layerReference?.takeIf { it.isNotBlank() }
            ?: existingRecord.layerReference
            ?: "Embankment"
        val threshold = existingRecord.acceptanceThreshold
            ?: FdtCalculations.resolveAcceptanceThreshold(project, effLayer)
        val effMdd = FdtCalculations.validPositiveDoubleOrNull(validated.maxDryDensity)
            ?: FdtCalculations.validPositiveDoubleOrNull(existingRecord.mdd)
        val effComp = FdtCalculations.validPositiveDoubleOrNull(validated.compactionPct)
            ?: FdtCalculations.calculateCompactionPercentage(validated.dryDensity, effMdd)
        val resolvedResult = when {
            validated.result != FdtResult.PENDING.name -> validated.resultEnum
            validated.compliant == true -> FdtResult.PASS
            validated.compliant == false -> FdtResult.FAIL
            effComp != null && threshold != null ->
                if (effComp >= threshold) FdtResult.PASS else FdtResult.FAIL
            else -> FdtResult.PENDING
        }

        val updatedSpots = if (existingRecord.spots.isEmpty()) {
            listOf(
                FdtTestSpot(
                    spotChainage = validated.station.ifBlank { validated.location },
                    spotPosition = validated.offset.ifBlank { existingRecord.side?.takeIf { it.isNotBlank() } ?: "CL" },
                    wetDensity = validated.wetDensity,
                    moistureContentPct = validated.moistureContent,
                    fieldDryDensity = validated.dryDensity,
                    compactionPct = effComp,
                    result = resolvedResult.name,
                    testNo = 1
                )
            )
        } else {
            existingRecord.spots.mapIndexed { idx, spot ->
                if (idx == 0) {
                    spot.copy(
                        spotChainage = validated.station.ifBlank { validated.location },
                        spotPosition = validated.offset.ifBlank { spot.spotPosition },
                        wetDensity = validated.wetDensity ?: spot.wetDensity,
                        moistureContentPct = validated.moistureContent,
                        fieldDryDensity = validated.dryDensity,
                        compactionPct = effComp ?: spot.compactionPct,
                        result = resolvedResult.name
                    )
                } else {
                    spot
                }
            }
        }

        val cleanDepthMm = validated.depth.trim()
            .replace("mm", "", ignoreCase = true)
            .replace("m", "", ignoreCase = true)
            .trim()
            .toDoubleOrNull()

        val updatedRecord = existingRecord.copy(
            testingDate = validated.testingDate.ifBlank { existingRecord.testingDate },
            senderRefNumber = senderRef,
            chainageFrom = validated.station.ifBlank { validated.location },
            locationDisplay = validated.location,
            side = validated.offset.ifBlank { existingRecord.side },
            layerReference = effLayer,
            soilType = validated.soilType?.takeIf { it.isNotBlank() } ?: existingRecord.soilType,
            layerThicknessMm = cleanDepthMm ?: existingRecord.layerThicknessMm,
            mdd = effMdd,
            acceptanceThreshold = threshold,
            hasConfiguredCriteria = threshold != null || existingRecord.hasConfiguredCriteria,
            overallResult = resolvedResult.name,
            remarks = validated.remarks?.trim()?.ifBlank { null } ?: existingRecord.remarks,
            spots = updatedSpots,
            totalTestsDone = updatedSpots.size.toLong(),
            modifiedBy = actorUid,
            modifiedByName = actorName
        )

        return fdtRepository.saveFdtRecord(
            project = project,
            record = updatedRecord,
            existingRecords = existingRecords,
            actorName = actorName,
            bumpSequenceTo = null
        ).map { Unit }
    }

    override suspend fun deleteFieldDensityTest(
        project: FdtProject,
        testId: String,
        reason: String,
        actorName: String
    ): Result<Unit> {
        if (testId.isBlank()) {
            return Result.failure(IllegalArgumentException("Test ID is required for deletion."))
        }
        val existingRecord = fdtRepository.getFdtReportById(project.id, testId).getOrElse { err ->
            return Result.failure(err)
        } ?: return Result.failure(NoSuchElementException("Field density test '$testId' was not found."))

        return fdtRepository.softDeleteFdtRecord(
            project = project,
            record = existingRecord,
            reason = reason.ifBlank { "Deleted from Dashboard" },
            actorName = actorName
        )
    }

    /**
     * Convenience save operation that creates a new record when [test.id] is blank,
     * or updates the existing Firestore record when [test.id] is present.
     */
    suspend fun saveFieldDensityTest(
        project: FdtProject,
        test: FieldDensityTest,
        existingRecords: List<FdtRecord> = emptyList(),
        actorUid: String = project.ownerUid.ifBlank { "engineer" },
        actorName: String = "Engineer",
        layerReference: String = "Embankment"
    ): Result<String> = if (test.id.isBlank()) {
        createFieldDensityTest(
            project = project,
            test = test,
            existingRecords = existingRecords,
            actorUid = actorUid,
            actorName = actorName,
            layerReference = layerReference
        )
    } else {
        updateFieldDensityTest(
            project = project,
            test = test,
            existingRecords = existingRecords,
            actorUid = actorUid,
            actorName = actorName,
            layerReference = layerReference
        ).map { test.id }
    }

    private fun validateTestInput(test: FieldDensityTest): Result<FieldDensityTest> {
        val cleanStation = test.station.trim()
        val cleanOffset = test.offset.trim()
        val cleanDepth = test.depth.trim()
        val synthesizedLocation = test.location.trim().ifBlank {
            listOfNotNull(
                cleanStation.takeIf { it.isNotBlank() },
                cleanOffset.takeIf { it.isNotBlank() }?.let { "Offset $it" },
                cleanDepth.takeIf { it.isNotBlank() }?.let { "Depth $it" }
            ).joinToString(" • ")
        }
        if (synthesizedLocation.length < 2) {
            return Result.failure(IllegalArgumentException("Station or Location must be at least 2 characters."))
        }
        val cleanProjRef = test.projectReference.trim()
        if (cleanProjRef.isEmpty()) {
            return Result.failure(IllegalArgumentException("Project reference is required."))
        }
        FdtCalculations.validateMoistureContent(test.moistureContent, required = true)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        FdtCalculations.validateDryDensity(test.dryDensity, required = true, wetDensity = test.wetDensity)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        return Result.success(
            test.copy(
                location = synthesizedLocation,
                station = cleanStation,
                offset = cleanOffset,
                depth = cleanDepth,
                projectReference = cleanProjRef
            )
        )
    }

    private fun extractSenderRef(cleanProjRef: String): String =
        cleanProjRef
            .substringAfter("•", cleanProjRef)
            .trim()
            .ifBlank { cleanProjRef }

    companion object {
        fun summarizeCompliance(
            tests: List<FieldDensityTest>,
            recentLimit: Int = 8
        ): FieldDensityTestSummary {
            val total = tests.size
            var compliant = 0
            var nonCompliant = 0
            var pending = 0

            tests.forEach { test ->
                when (test.resolvedCompliance()) {
                    true -> compliant++
                    false -> nonCompliant++
                    null -> {
                        if (test.resultEnum == FdtResult.PASS) compliant++
                        else if (test.resultEnum == FdtResult.FAIL) nonCompliant++
                        else pending++
                    }
                }
            }

            val evaluated = compliant + nonCompliant
            val compliancePct = if (evaluated > 0) {
                (((compliant.toDouble() / evaluated.toDouble()) * 100.0) * 10.0).roundToInt() / 10.0
            } else {
                0.0
            }

            return FieldDensityTestSummary(
                totalCount = total,
                compliantCount = compliant,
                nonCompliantCount = nonCompliant,
                pendingCount = pending,
                compliancePercentage = compliancePct,
                recentTests = tests.take(recentLimit.coerceAtLeast(1))
            )
        }
    }
}
