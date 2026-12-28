package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import com.example.domain.FdtCalculations
import com.example.model.AuditLogEntry
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtTestSpot
import com.example.model.MaterialTestingRequest
import com.example.model.ProjectChatMessage
import com.example.model.ProjectDocumentAttachment
import com.example.model.SitePhotoAttachment
import com.example.model.WirEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupArchiveBundle(
    val file: File,
    val createdAtDisplay: String,
    val checksumSha256: String,
    val recordCount: Int,
    val materialReportCount: Int,
    val wirCount: Int,
    val chatMessageCount: Int
)

data class RestoredBackupData(
    val project: FdtProject?,
    val records: List<FdtRecord>,
    val materialTestingRequests: List<MaterialTestingRequest>,
    val wirEntries: List<WirEntry>,
    val chatMessages: List<ProjectChatMessage>,
    val manifestChecksum: String,
    val computedChecksum: String,
    val checksumVerified: Boolean,
    val createdAtDisplay: String
)

/**
 * Creates & verifies SHA-256 checksummed ZIP backups containing the active project,
 * FDT records, material quality test reports, WIR entries, audit logs, and site chat.
 * Integrates with Google Drive via Android SAF (CreateDocument / OpenDocument / Share).
 */
object GoogleDriveBackupManager {

    private const val ENTRY_MANIFEST = "backup_manifest.json"
    private const val ENTRY_PROJECT = "project.json"
    private const val ENTRY_RECORDS = "fdt_records.json"
    private const val ENTRY_MATERIAL_REPORTS = "material_quality_reports.json"
    private const val ENTRY_WIR = "wir_entries.json"
    private const val ENTRY_AUDITS = "audit_logs.json"
    private const val ENTRY_CHAT = "chat_messages.json"

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun createBackupArchiveFile(
        context: Context,
        project: FdtProject,
        records: List<FdtRecord>,
        materialRequests: List<MaterialTestingRequest>,
        wirEntries: List<WirEntry>,
        auditLogs: List<AuditLogEntry>,
        chatMessages: List<ProjectChatMessage>
    ): Result<BackupArchiveBundle> = withContext(Dispatchers.IO) {
        try {
            val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
            val stampFile = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val stampDisplay = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            val safeProj = project.contractNumber.ifBlank { project.projectName }
                .replace("[^A-Za-z0-9_-]".toRegex(), "_")
                .take(36)
                .ifBlank { "FDT_Project" }
            val outFile = File(backupDir, "FDTPro_Backup_${safeProj}_$stampFile.zip")

            val projectJson = serializeProject(project).toString(2).toByteArray(Charsets.UTF_8)
            val recordsJson = serializeRecords(records).toString(2).toByteArray(Charsets.UTF_8)
            val mtrJson = serializeMaterialRequests(materialRequests).toString(2).toByteArray(Charsets.UTF_8)
            val wirJson = serializeWirEntries(wirEntries).toString(2).toByteArray(Charsets.UTF_8)
            val auditJson = serializeAuditLogs(auditLogs).toString(2).toByteArray(Charsets.UTF_8)
            val chatJson = serializeChatMessages(chatMessages).toString(2).toByteArray(Charsets.UTF_8)

            val payloadHash = sha256Hex(
                projectJson + recordsJson + mtrJson + wirJson + auditJson + chatJson
            )
            val manifestJson = JSONObject().apply {
                put("schemaVersion", 2)
                put("appName", "FDT Pro QA/QC")
                put("createdAtDisplay", stampDisplay)
                put("projectId", project.id)
                put("projectName", project.projectName)
                put("contractNumber", project.contractNumber)
                put("payloadSha256", payloadHash)
                put("fdtRecordCount", records.size)
                put("materialReportCount", materialRequests.size)
                put("wirCount", wirEntries.size)
                put("auditLogCount", auditLogs.size)
                put("chatMessageCount", chatMessages.size)
            }.toString(2).toByteArray(Charsets.UTF_8)

            ZipOutputStream(FileOutputStream(outFile)).use { zos ->
                fun put(name: String, data: ByteArray) {
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(data)
                    zos.closeEntry()
                }
                put(ENTRY_MANIFEST, manifestJson)
                put(ENTRY_PROJECT, projectJson)
                put(ENTRY_RECORDS, recordsJson)
                put(ENTRY_MATERIAL_REPORTS, mtrJson)
                put(ENTRY_WIR, wirJson)
                put(ENTRY_AUDITS, auditJson)
                put(ENTRY_CHAT, chatJson)
            }

            Result.success(
                BackupArchiveBundle(
                    file = outFile,
                    createdAtDisplay = stampDisplay,
                    checksumSha256 = payloadHash,
                    recordCount = records.size,
                    materialReportCount = materialRequests.size,
                    wirCount = wirEntries.size,
                    chatMessageCount = chatMessages.size
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeZipToSafUri(
        context: Context,
        bundle: BackupArchiveBundle,
        targetUri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                bundle.file.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Unable to open destination Google Drive / Storage location.")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Resolves a human-friendly name for a persisted SAF / Google Drive backup folder URI.
     */
    fun resolveFolderDisplayName(context: Context, treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull()
            ?: treeUri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
            ?: "Selected Drive Folder"
    }

    /**
     * Writes the SHA-256 verified ZIP archive directly inside a previously selected
     * Google Drive / SAF folder without prompting the user again.
     */
    suspend fun writeZipToFolderTreeUri(
        context: Context,
        bundle: BackupArchiveBundle,
        treeUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/zip",
                bundle.file.name
            ) ?: error("Could not create backup file in selected folder. Please pick the folder again.")
            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                bundle.file.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Unable to write backup ZIP to selected Drive folder.")
            Result.success(bundle.file.name)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareBackupToDrive(context: Context, bundle: BackupArchiveBundle, projectName: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", bundle.file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "FDT Pro Verified Backup — $projectName (${bundle.createdAtDisplay})")
            putExtra(
                Intent.EXTRA_TEXT,
                "SHA-256 Verified FDT Pro QA/QC Backup (${bundle.recordCount} FDT records, ${bundle.materialReportCount} quality reports). Checksum: ${bundle.checksumSha256.take(16)}…"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Save / Share Backup to Google Drive")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Opens Gmail (or default mail client) pre-addressed to the signed-in QA/QC Engineer's
     * Google Mail with the SHA-256 verified project backup ZIP attached.
     */
    fun shareBackupToGoogleMail(
        context: Context,
        bundle: BackupArchiveBundle,
        projectName: String,
        recipientEmail: String
    ) {
        val cleanEmail = recipientEmail.trim().lowercase()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", bundle.file)
        val subject = "FDT Pro Backup — $projectName (${bundle.createdAtDisplay})"
        val body = buildString {
            appendLine("QA/QC Engineer Verified Backup Archive")
            appendLine("Project: $projectName")
            appendLine("Created: ${bundle.createdAtDisplay}")
            appendLine("Records: ${bundle.recordCount} FDT • ${bundle.materialReportCount} Lab Quality Reports • ${bundle.wirCount} WIR • ${bundle.chatMessageCount} Team Messages")
            appendLine("SHA-256 Checksum: ${bundle.checksumSha256}")
            appendLine()
            appendLine("Keep this email backup in your Google Mail or Drive to restore anytime via FDT Pro → Verify & Restore.")
        }

        val gmailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            setPackage("com.google.android.gm")
            if (cleanEmail.contains("@")) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanEmail))
            }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val canLaunchGmail = gmailIntent.resolveActivity(context.packageManager) != null
        if (canLaunchGmail) {
            runCatching {
                context.startActivity(gmailIntent)
                return
            }
        }

        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            if (cleanEmail.contains("@")) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanEmail))
            }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(fallback, "Backup to Google Mail ($cleanEmail)")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Opens Gmail pre-addressed to all collaborating QA/QC Engineers with a structured
     * daily field density, retest, lab report, and team activity digest.
     */
    fun shareDailyDigestToGoogleMail(
        context: Context,
        projectName: String,
        contractNumber: String,
        dateLabel: String,
        recipientEmails: List<String>,
        digestBody: String
    ) {
        val cleanRecipients = recipientEmails
            .map { it.trim().lowercase() }
            .filter { it.contains("@") }
            .distinct()
            .toTypedArray()
        val subject = "FDT Pro Daily QA/QC Digest — $projectName ($dateLabel)"
        val gmailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.google.android.gm")
            if (cleanRecipients.isNotEmpty()) {
                putExtra(Intent.EXTRA_EMAIL, cleanRecipients)
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, digestBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (gmailIntent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.startActivity(gmailIntent)
                return
            }
        }
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (cleanRecipients.isNotEmpty()) {
                putExtra(Intent.EXTRA_EMAIL, cleanRecipients)
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, digestBody)
        }
        val chooser = Intent.createChooser(fallback, "Send Daily QA/QC Digest")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Opens Gmail (with chooser fallback) with the generated PDF/Excel/Word report attached
     * and a formal consultant submission cover message pre-filled.
     */
    fun shareReportToConsultantMail(
        context: Context,
        file: File,
        mimeType: String,
        projectName: String,
        contractNumber: String,
        consultantName: String?,
        senderName: String,
        senderEmail: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val subject = "FDT QA/QC Submission — $projectName ($contractNumber) — $today"
        val body = buildString {
            appendLine("Dear ${consultantName?.takeIf { it.isNotBlank() } ?: "Resident Engineer / Consultant"},")
            appendLine()
            appendLine("Please find attached the Field Density Test (FDT) QA/QC report for $projectName (Contract: $contractNumber).")
            appendLine("File: ${file.name}")
            appendLine("Date: $today")
            appendLine()
            appendLine("Kindly review and confirm receipt at your convenience.")
            appendLine()
            appendLine("Best regards,")
            appendLine("$senderName (QA/QC Engineer)")
            if (senderEmail.contains("@")) appendLine(senderEmail)
        }
        val gmailIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "application/pdf" }
            setPackage("com.google.android.gm")
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (gmailIntent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.startActivity(gmailIntent)
                return
            }
        }
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "application/pdf" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(fallback, "Email Report to Consultant")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Opens Gmail (or mail/share chooser) to send collaboration instructions to a newly added
     * QA/QC Engineer teammate.
     */
    fun shareTeamInviteToGoogleMail(
        context: Context,
        projectName: String,
        contractNumber: String,
        recipientEmail: String,
        inviterName: String,
        inviterEmail: String
    ) {
        val cleanEmail = recipientEmail.trim().lowercase()
        val subject = "FDT Pro Team Invite — $projectName ($contractNumber)"
        val body = buildString {
            appendLine("Hi,")
            appendLine()
            appendLine("$inviterName ($inviterEmail) has added you as a QA/QC Engineer collaborator on FDT Pro:")
            appendLine("Project: $projectName")
            appendLine("Contract: $contractNumber")
            appendLine()
            appendLine("Open FDT Pro and sign in with your Google Mail ($cleanEmail) to automatically join this project and start collaborating on Field Density Tests, lab reports, WIRs, and team chat.")
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            if (cleanEmail.contains("@")) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanEmail))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            setPackage("com.google.android.gm")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            runCatching {
                context.startActivity(intent)
                return
            }
        }
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            if (cleanEmail.contains("@")) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanEmail))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(fallback, "Send Team Invite to $cleanEmail")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    suspend fun readAndVerifyZipFromUri(
        context: Context,
        sourceUri: Uri
    ): Result<RestoredBackupData> = withContext(Dispatchers.IO) {
        try {
            val entries = mutableMapOf<String, ByteArray>()
            context.contentResolver.openInputStream(sourceUri)?.use { raw ->
                ZipInputStream(raw).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val buf = ByteArrayOutputStream()
                            zis.copyTo(buf)
                            entries[entry.name] = buf.toByteArray()
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("Unable to read backup archive.")

            val manifestBytes = entries[ENTRY_MANIFEST]
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid backup ZIP: missing $ENTRY_MANIFEST."))
            val projectBytes = entries[ENTRY_PROJECT] ?: ByteArray(0)
            val recordsBytes = entries[ENTRY_RECORDS] ?: "[]".toByteArray(Charsets.UTF_8)
            val mtrBytes = entries[ENTRY_MATERIAL_REPORTS] ?: "[]".toByteArray(Charsets.UTF_8)
            val wirBytes = entries[ENTRY_WIR] ?: "[]".toByteArray(Charsets.UTF_8)
            val auditBytes = entries[ENTRY_AUDITS] ?: "[]".toByteArray(Charsets.UTF_8)
            val chatBytes = entries[ENTRY_CHAT] ?: "[]".toByteArray(Charsets.UTF_8)

            val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
            val expectedHash = manifest.optString("payloadSha256", "")
            val computedHash = sha256Hex(
                projectBytes + recordsBytes + mtrBytes + wirBytes + auditBytes + chatBytes
            )
            val verified = expectedHash.isNotBlank() && expectedHash.equals(computedHash, ignoreCase = true)
            if (!verified) {
                return@withContext Result.failure(
                    SecurityException("Backup integrity check failed (SHA-256 mismatch). Archive may be corrupted or tampered.")
                )
            }

            val project = if (projectBytes.isNotEmpty()) parseProject(JSONObject(projectBytes.toString(Charsets.UTF_8))) else null
            val records = parseRecords(JSONArray(recordsBytes.toString(Charsets.UTF_8)))
            val mtrs = parseMaterialRequests(JSONArray(mtrBytes.toString(Charsets.UTF_8)))
            val wirs = parseWirEntries(JSONArray(wirBytes.toString(Charsets.UTF_8)))
            val chats = parseChatMessages(JSONArray(chatBytes.toString(Charsets.UTF_8)))

            Result.success(
                RestoredBackupData(
                    project = project,
                    records = records,
                    materialTestingRequests = mtrs,
                    wirEntries = wirs,
                    chatMessages = chats,
                    manifestChecksum = expectedHash,
                    computedChecksum = computedHash,
                    checksumVerified = verified,
                    createdAtDisplay = manifest.optString("createdAtDisplay", "")
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readSyncJsonFromUri(
        context: Context,
        sourceUri: Uri
    ): Result<RestoredBackupData> = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("Unable to read sync JSON file.")
            parseSyncJsonString(raw)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseSyncJsonString(rawJson: String): Result<RestoredBackupData> = runCatching {
        val root = JSONObject(rawJson)
        val recordsArr = root.optJSONArray("fdtRecords")
            ?: root.optJSONArray("records")
            ?: JSONArray()
        val mtrsArr = root.optJSONArray("materialQualityReports")
            ?: root.optJSONArray("materialRequests")
            ?: root.optJSONArray("mtrs")
            ?: JSONArray()
        val records = parseRecords(recordsArr)
        val mtrs = parseMaterialRequests(mtrsArr)
        val created = root.optString("exportedAt", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
        val hash = sha256Hex(rawJson.toByteArray(Charsets.UTF_8))
        RestoredBackupData(
            project = null,
            records = records,
            materialTestingRequests = mtrs,
            wirEntries = emptyList(),
            chatMessages = emptyList(),
            manifestChecksum = hash,
            computedChecksum = hash,
            checksumVerified = true,
            createdAtDisplay = created
        )
    }

    private fun serializeProject(p: FdtProject): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("ownerUid", p.ownerUid)
        put("memberUids", JSONArray(p.memberUids))
        put("memberRoles", JSONObject(p.memberRoles))
        put("projectName", p.projectName)
        put("contractNumber", p.contractNumber)
        put("employer", p.employer ?: "")
        put("consultant", p.consultant ?: "")
        put("contractor", p.contractor ?: "")
        put("subContractor", p.subContractor ?: "")
        put("location", p.location ?: "")
        put("startDate", p.startDate ?: "")
        put("completionDate", p.completionDate ?: "")
        put("description", p.description ?: "")
        put("active", p.active)
        put("logoDataUri", p.logoDataUri ?: "")
        put("employerLogoDataUri", p.employerLogoDataUri ?: "")
        put("consultantLogoDataUri", p.consultantLogoDataUri ?: "")
        put("contractorLogoDataUri", p.contractorLogoDataUri ?: "")
        put("subContractorLogoDataUri", p.subContractorLogoDataUri ?: "")
        put("consultantRequestTemplateFileName", p.consultantRequestTemplateFileName ?: "")
        put("consultantRequestTemplateMimeType", p.consultantRequestTemplateMimeType ?: "")
        put("consultantRequestTemplateDataUri", p.consultantRequestTemplateDataUri ?: "")
        put("consultantRequestTemplateNotes", p.consultantRequestTemplateNotes ?: "")
        put("refPrefix", p.refPrefix)
        put("nextRefSequence", p.nextRefSequence)
        put("materialSerialCounters", JSONObject(p.materialSerialCounters))
        if (p.defaultAcceptanceCriteria != null) put("defaultAcceptanceCriteria", p.defaultAcceptanceCriteria)
        put("layerAcceptanceCriteria", JSONObject(p.layerAcceptanceCriteria))
        put("packageOptions", JSONArray(p.packageOptions))
        put("roadOptions", JSONArray(p.roadOptions))
        put("layerOptions", JSONArray(p.layerOptions))
        put("sideOptions", JSONArray(p.sideOptions))
        put("spotPositionOptions", JSONArray(p.spotPositionOptions))
        put("projectDocuments", JSONArray().apply {
            p.projectDocuments.forEach { d ->
                put(JSONObject().apply {
                    put("docId", d.docId)
                    put("title", d.title)
                    put("category", d.category)
                    put("fileName", d.fileName)
                    put("mimeType", d.mimeType)
                    put("summaryNotes", d.summaryNotes)
                    put("uploadedByName", d.uploadedByName)
                    put("uploadedAtDisplay", d.uploadedAtDisplay)
                })
            }
        })
    }

    private fun parseProject(o: JSONObject): FdtProject {
        val rolesObj = o.optJSONObject("memberRoles") ?: JSONObject()
        val criteriaObj = o.optJSONObject("layerAcceptanceCriteria") ?: JSONObject()
        val matObj = o.optJSONObject("materialSerialCounters") ?: JSONObject()
        fun strList(key: String, def: List<String>): List<String> {
            val arr = o.optJSONArray(key) ?: return def
            return (0 until arr.length()).map { arr.getString(it) }
        }
        val docsArr = o.optJSONArray("projectDocuments") ?: JSONArray()
        val docs = (0 until docsArr.length()).map { idx ->
            val d = docsArr.getJSONObject(idx)
            ProjectDocumentAttachment(
                docId = d.optString("docId"),
                title = d.optString("title"),
                category = d.optString("category", "Specification"),
                fileName = d.optString("fileName"),
                mimeType = d.optString("mimeType"),
                summaryNotes = d.optString("summaryNotes"),
                uploadedByName = d.optString("uploadedByName"),
                uploadedAtDisplay = d.optString("uploadedAtDisplay")
            )
        }
        return FdtProject(
            id = o.optString("id"),
            ownerUid = o.optString("ownerUid"),
            memberUids = strList("memberUids", emptyList()),
            memberRoles = rolesObj.keys().asSequence().associateWith { rolesObj.getString(it) },
            projectName = o.optString("projectName"),
            contractNumber = o.optString("contractNumber"),
            employer = o.optString("employer").ifBlank { null },
            consultant = o.optString("consultant").ifBlank { null },
            contractor = o.optString("contractor").ifBlank { null },
            subContractor = o.optString("subContractor").ifBlank { null },
            location = o.optString("location").ifBlank { null },
            startDate = o.optString("startDate").ifBlank { null },
            completionDate = o.optString("completionDate").ifBlank { null },
            description = o.optString("description").ifBlank { null },
            active = o.optBoolean("active", true),
            logoDataUri = o.optString("logoDataUri").ifBlank { null },
            employerLogoDataUri = o.optString("employerLogoDataUri").ifBlank { null },
            consultantLogoDataUri = o.optString("consultantLogoDataUri").ifBlank { null },
            contractorLogoDataUri = o.optString("contractorLogoDataUri").ifBlank { null },
            subContractorLogoDataUri = o.optString("subContractorLogoDataUri").ifBlank { null },
            consultantRequestTemplateFileName = o.optString("consultantRequestTemplateFileName").ifBlank { null },
            consultantRequestTemplateMimeType = o.optString("consultantRequestTemplateMimeType").ifBlank { null },
            consultantRequestTemplateDataUri = o.optString("consultantRequestTemplateDataUri").ifBlank { null },
            consultantRequestTemplateNotes = o.optString("consultantRequestTemplateNotes").ifBlank { null },
            projectDocuments = docs,
            refPrefix = o.optString("refPrefix", "FDT-"),
            nextRefSequence = o.optLong("nextRefSequence", 1L),
            materialSerialCounters = matObj.keys().asSequence().associateWith { matObj.optLong(it, 0L) },
            defaultAcceptanceCriteria = if (o.has("defaultAcceptanceCriteria")) o.getDouble("defaultAcceptanceCriteria") else null,
            layerAcceptanceCriteria = criteriaObj.keys().asSequence().associateWith { criteriaObj.getDouble(it) },
            packageOptions = strList("packageOptions", listOf("Pkg-1", "Pkg-2")),
            roadOptions = strList("roadOptions", listOf("Main Carriageway")),
            layerOptions = strList("layerOptions", listOf("Embankment", "Formation", "Subgrade", "Backfilling")),
            sideOptions = strList("sideOptions", listOf("LHS", "RHS", "LHS & RHS", "N/A")),
            spotPositionOptions = strList("spotPositionOptions", listOf("L", "C", "R"))
        )
    }

    internal fun serializeRecords(records: List<FdtRecord>): JSONArray = JSONArray().apply {
        records.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("serialNumber", r.serialNumber)
                put("materialSerialNumber", r.materialSerialNumber)
                put("materialSerialLabel", r.materialSerialLabel ?: "")
                put("qualityTestReportRef", r.qualityTestReportRef ?: "")
                put("testingDate", r.testingDate)
                put("wirNumber", r.wirNumber ?: "")
                put("senderRefNumber", r.senderRefNumber)
                put("packageName", r.packageName ?: "")
                put("roadStructure", r.roadStructure ?: "")
                put("chainageFrom", r.chainageFrom ?: "")
                put("chainageTo", r.chainageTo ?: "")
                put("locationDisplay", r.locationDisplay ?: "")
                put("side", r.side ?: "")
                put("requiredTests", r.requiredTests)
                put("layerRefNo", r.layerRefNo ?: "")
                put("layerReference", r.layerReference ?: "")
                put("soilType", r.soilType ?: "")
                if (r.layerThicknessMm != null) put("layerThicknessMm", r.layerThicknessMm)
                if (r.mdd != null) put("mdd", r.mdd)
                if (r.omc != null) put("omc", r.omc)
                if (r.acceptanceThreshold != null) put("acceptanceThreshold", r.acceptanceThreshold)
                put("overallResult", r.overallResult)
                put("testCategory", r.testCategory)
                put("status", r.status)
                put("remarks", r.remarks ?: "")
                put("testMethod", r.testMethod ?: "")
                put("laboratoryName", r.laboratoryName ?: "")
                put("labReportNumber", r.labReportNumber ?: "")
                put("spots", JSONArray().apply {
                    r.spots.forEach { s ->
                        put(JSONObject().apply {
                            put("spotId", s.spotId)
                            put("spotChainage", s.spotChainage)
                            put("spotPosition", s.spotPosition)
                            if (s.wetDensity != null) put("wetDensity", s.wetDensity)
                            if (s.moistureContentPct != null) put("moistureContentPct", s.moistureContentPct)
                            if (s.fieldDryDensity != null) put("fieldDryDensity", s.fieldDryDensity)
                            if (s.compactionPct != null) put("compactionPct", s.compactionPct)
                            put("result", s.result)
                            put("remarks", s.remarks)
                            if (s.testNo != null) put("testNo", s.testNo)
                        })
                    }
                })
            })
        }
    }

    internal fun parseRecords(arr: JSONArray): List<FdtRecord> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val spotsArr = o.optJSONArray("spots") ?: JSONArray()
        val spots = (0 until spotsArr.length()).map { j ->
            val s = spotsArr.getJSONObject(j)
            FdtTestSpot(
                spotId = s.optString("spotId", "s_${j + 1}"),
                spotChainage = s.optString("spotChainage"),
                spotPosition = s.optString("spotPosition", "L"),
                wetDensity = if (s.has("wetDensity") && !s.isNull("wetDensity")) FdtCalculations.validPositiveDoubleOrNull(s.getDouble("wetDensity")) else null,
                moistureContentPct = if (s.has("moistureContentPct") && !s.isNull("moistureContentPct")) s.getDouble("moistureContentPct") else null,
                fieldDryDensity = if (s.has("fieldDryDensity") && !s.isNull("fieldDryDensity")) FdtCalculations.validPositiveDoubleOrNull(s.getDouble("fieldDryDensity")) else null,
                compactionPct = if (s.has("compactionPct") && !s.isNull("compactionPct")) FdtCalculations.validPositiveDoubleOrNull(s.getDouble("compactionPct")) else null,
                result = s.optString("result", "PENDING"),
                remarks = s.optString("remarks"),
                testNo = if (s.has("testNo") && !s.isNull("testNo")) s.getInt("testNo") else null
            )
        }
        FdtRecord(
            serialNumber = o.optLong("serialNumber", (i + 1).toLong()),
            materialSerialNumber = o.optLong("materialSerialNumber", 0L),
            materialSerialLabel = o.optString("materialSerialLabel").ifBlank { null },
            qualityTestReportRef = o.optString("qualityTestReportRef").ifBlank { null },
            testingDate = o.optString("testingDate", "1970-01-01"),
            wirNumber = o.optString("wirNumber").ifBlank { null },
            senderRefNumber = o.optString("senderRefNumber", "FDT-${i + 1}"),
            packageName = o.optString("packageName").ifBlank { null },
            roadStructure = o.optString("roadStructure").ifBlank { null },
            chainageFrom = o.optString("chainageFrom").ifBlank { null },
            chainageTo = o.optString("chainageTo").ifBlank { null },
            locationDisplay = o.optString("locationDisplay").ifBlank { null },
            side = o.optString("side").ifBlank { null },
            requiredTests = o.optLong("requiredTests", spots.size.toLong().coerceAtLeast(1L)),
            totalTestsDone = spots.size.toLong(),
            layerRefNo = o.optString("layerRefNo").ifBlank { null },
            layerReference = o.optString("layerReference").ifBlank { null },
            soilType = o.optString("soilType").ifBlank { null },
            layerThicknessMm = if (o.has("layerThicknessMm")) o.getDouble("layerThicknessMm") else null,
            mdd = if (o.has("mdd")) o.getDouble("mdd") else null,
            omc = if (o.has("omc")) o.getDouble("omc") else null,
            acceptanceThreshold = if (o.has("acceptanceThreshold")) o.getDouble("acceptanceThreshold") else null,
            hasConfiguredCriteria = o.has("acceptanceThreshold"),
            overallResult = o.optString("overallResult", "PENDING"),
            testCategory = o.optString("testCategory", "REGULAR"),
            status = o.optString("status", "SAVED"),
            remarks = o.optString("remarks").ifBlank { null },
            testMethod = o.optString("testMethod").ifBlank { null },
            laboratoryName = o.optString("laboratoryName").ifBlank { null },
            labReportNumber = o.optString("labReportNumber").ifBlank { null },
            spots = spots
        )
    }

    internal fun serializeMaterialRequests(list: List<MaterialTestingRequest>): JSONArray = JSONArray().apply {
        list.forEach { m ->
            put(JSONObject().apply {
                put("serialNumber", m.serialNumber)
                put("requestNumber", m.requestNumber)
                put("requestDate", m.requestDate)
                put("materialName", m.materialName)
                put("materialSource", m.materialSource ?: "")
                put("layerOrStructure", m.layerOrStructure ?: "")
                put("requestScope", m.requestScope)
                put("relatedToFdt", m.relatedToFdt)
                put("testMethodStandard", m.testMethodStandard)
                put("requiredTests", JSONArray(m.requiredTests))
                put("projectRequirementNotes", m.projectRequirementNotes ?: "")
                put("laboratoryName", m.laboratoryName ?: "")
                put("labReportNumber", m.labReportNumber ?: "")
                if (m.mddValue != null) put("mddValue", m.mddValue)
                if (m.omcValue != null) put("omcValue", m.omcValue)
                if (m.cbrValue != null) put("cbrValue", m.cbrValue)
                put("status", m.status)
                put("softCopyReceived", m.softCopyReceived)
                put("originalReceived", m.originalReceived)
                put("linkedFdtRef", m.linkedFdtRef ?: "")
                put("remarks", m.remarks ?: "")
            })
        }
    }

    internal fun parseMaterialRequests(arr: JSONArray): List<MaterialTestingRequest> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val reqArr = o.optJSONArray("requiredTests") ?: JSONArray()
        MaterialTestingRequest(
            serialNumber = o.optLong("serialNumber", (i + 1).toLong()),
            requestNumber = o.optString("requestNumber"),
            requestDate = o.optString("requestDate", "1970-01-01"),
            materialName = o.optString("materialName"),
            materialSource = o.optString("materialSource").ifBlank { null },
            layerOrStructure = o.optString("layerOrStructure").ifBlank { null },
            requestScope = o.optString("requestScope", "ALL_MATERIALS"),
            relatedToFdt = o.optBoolean("relatedToFdt", true),
            testMethodStandard = o.optString("testMethodStandard", "ASTM"),
            requiredTests = (0 until reqArr.length()).map { reqArr.getString(it) },
            projectRequirementNotes = o.optString("projectRequirementNotes").ifBlank { null },
            laboratoryName = o.optString("laboratoryName").ifBlank { null },
            labReportNumber = o.optString("labReportNumber").ifBlank { null },
            mddValue = if (o.has("mddValue")) o.getDouble("mddValue") else null,
            omcValue = if (o.has("omcValue")) o.getDouble("omcValue") else null,
            cbrValue = if (o.has("cbrValue")) o.getDouble("cbrValue") else null,
            status = o.optString("status", "REQUESTED"),
            softCopyReceived = o.optBoolean("softCopyReceived", false),
            originalReceived = o.optBoolean("originalReceived", false),
            linkedFdtRef = o.optString("linkedFdtRef").ifBlank { null },
            remarks = o.optString("remarks").ifBlank { null }
        )
    }

    private fun serializeWirEntries(list: List<WirEntry>): JSONArray = JSONArray().apply {
        list.forEach { w ->
            put(JSONObject().apply {
                put("wirNumber", w.wirNumber)
                put("packageName", w.packageName ?: "")
                put("roadStructure", w.roadStructure ?: "")
                put("location", w.location ?: "")
                put("materialCategory", w.materialCategory)
                put("fdtRequired", w.fdtRequired)
                put("linkedFdtRef", w.linkedFdtRef ?: "")
                put("status", w.status)
                put("notes", w.notes ?: "")
            })
        }
    }

    private fun parseWirEntries(arr: JSONArray): List<WirEntry> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        WirEntry(
            wirNumber = o.optString("wirNumber"),
            packageName = o.optString("packageName").ifBlank { null },
            roadStructure = o.optString("roadStructure").ifBlank { null },
            location = o.optString("location").ifBlank { null },
            materialCategory = o.optString("materialCategory", "Embankment"),
            fdtRequired = o.optBoolean("fdtRequired", true),
            linkedFdtRef = o.optString("linkedFdtRef").ifBlank { null },
            status = o.optString("status", "PENDING_FDT"),
            notes = o.optString("notes").ifBlank { null }
        )
    }

    private fun serializeAuditLogs(list: List<AuditLogEntry>): JSONArray = JSONArray().apply {
        list.takeLast(300).forEach { a ->
            put(JSONObject().apply {
                put("entityType", a.entityType)
                put("entityRef", a.entityRef ?: "")
                put("action", a.action)
                put("actorName", a.actorName ?: "")
                put("actorRole", a.actorRole ?: "")
                put("newSummary", a.newSummary ?: "")
                put("notes", a.notes ?: "")
            })
        }
    }

    private fun serializeChatMessages(list: List<ProjectChatMessage>): JSONArray = JSONArray().apply {
        list.takeLast(200).forEach { c ->
            put(JSONObject().apply {
                put("senderUid", c.senderUid)
                put("senderName", c.senderName)
                put("senderRole", c.senderRole)
                put("activityTag", c.activityTag)
                put("linkedFdtRef", c.linkedFdtRef ?: "")
                put("messageText", c.messageText)
                put("photoCaption", c.photoCaption ?: "")
                put("clientTimestampMs", c.clientTimestampMs)
            })
        }
    }

    private fun parseChatMessages(arr: JSONArray): List<ProjectChatMessage> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        ProjectChatMessage(
            senderUid = o.optString("senderUid"),
            senderName = o.optString("senderName", "Team Member"),
            senderRole = o.optString("senderRole", "Laboratory_Coordinator"),
            activityTag = o.optString("activityTag", "Site Update"),
            linkedFdtRef = o.optString("linkedFdtRef").ifBlank { null },
            messageText = o.optString("messageText"),
            photoCaption = o.optString("photoCaption").ifBlank { null },
            clientTimestampMs = o.optLong("clientTimestampMs", System.currentTimeMillis())
        )
    }
}
