package com.rakkibento.pos.utils

import android.util.Log
import com.google.api.client.googleapis.auth.oauth2.GoogleCredential
import com.google.api.client.http.FileContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GoogleDriveHelper(private val context: android.content.Context) {

    private var driveService: Drive? = null
    private var lastAccessToken: String? = null
    private val transport = NetHttpTransport()
    private val jsonFactory = GsonFactory.getDefaultInstance()

    // Cache the folder ID to avoid repeated lookups
    private val folderIdCache = mutableMapOf<String, String>()

    /**
     * Builds or reuses a Drive service using a raw OAuth2 access token.
     */
    private fun getDriveService(accessToken: String): Drive {
        if (driveService != null && lastAccessToken == accessToken) {
            return driveService!!
        }
        val credential = GoogleCredential().setAccessToken(accessToken)
        driveService = Drive.Builder(transport, jsonFactory, credential)
            .setApplicationName("RakkiBento POS")
            .build()
        lastAccessToken = accessToken
        return driveService!!
    }

    /**
     * Uploads [localFile] to a folder named [folderName] in the user's Drive.
     * If a file with the same name already exists in that folder, it updates it.
     * Returns the Drive file ID on success, or null on failure.
     */
    suspend fun uploadFile(
        localFile: java.io.File, 
        mimeType: String,
        accessToken: String,
        folderName: String = "RakkiBento_Backups",
        driveFileName: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val service = getDriveService(accessToken)

        try {
            // 1. Find or create folder with caching
            val folderId = folderIdCache[folderName] ?: findFolder(service, folderName) ?: createFolder(service, folderName)
            folderIdCache[folderName] = folderId

            val targetFileName = driveFileName ?: localFile.name
            val mediaContent = FileContent(mimeType, localFile)

            // 2. Check if file already exists to avoid duplicates
            val existingFileId = findFile(service, targetFileName, folderId)

            val googleFile = if (existingFileId != null) {
                Log.d("GoogleDriveHelper", "File '$targetFileName' exists (ID: $existingFileId). Updating content...")
                service.files()
                    .update(existingFileId, null, mediaContent)
                    .setFields("id")
                    .execute()
            } else {
                val fileMetadata = File().apply {
                    name = targetFileName
                    parents = listOf(folderId)
                }
                service.files()
                    .create(fileMetadata, mediaContent)
                    .setFields("id")
                    .execute()
            }

            Log.d("GoogleDriveHelper", "Successfully processed $targetFileName → Drive ID: ${googleFile.id}")
            googleFile.id
        } catch (e: Exception) {
            Log.e("GoogleDriveHelper", "Upload/Update failed for '${localFile.name}': ${e.javaClass.simpleName}: ${e.message}", e)
            null
        }
    }

    private fun findFile(service: Drive, fileName: String, folderId: String): String? {
        return try {
            val q = "name = '$fileName' and '$folderId' in parents and trashed = false"
            val result = service.files().list()
                .setQ(q)
                .setSpaces("drive")
                .setFields("files(id, name)")
                .execute()
            result.files?.firstOrNull()?.id
        } catch (e: Exception) {
            Log.e("GoogleDriveHelper", "findFile failed for '$fileName'", e)
            null
        }
    }

    private fun findFolder(service: Drive, folderName: String): String? {
        return try {
            val result = service.files().list()
                .setQ("name = '$folderName' and mimeType = 'application/vnd.google-apps.folder' and trashed = false")
                .setSpaces("drive")
                .setFields("files(id, name)")
                .execute()
            result.files?.firstOrNull()?.id
        } catch (e: Exception) {
            Log.e("GoogleDriveHelper", "findFolder failed", e)
            null
        }
    }

    private fun createFolder(service: Drive, folderName: String): String {
        val metadata = File().apply {
            name = folderName
            mimeType = "application/vnd.google-apps.folder"
        }
        val file = service.files().create(metadata).setFields("id").execute()
        Log.d("GoogleDriveHelper", "Created Drive folder '$folderName' → ID: ${file.id}")
        return file.id
    }
}
