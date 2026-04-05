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

    /**
     * Builds a Drive service using a raw OAuth2 access token.
     * This works with the token obtained from Identity.getAuthorizationClient,
     * unlike GoogleAccountCredential which relies on AccountManager and never
     * sees the token from the new Credential Manager / Identity API.
     */
    private fun getDriveService(accessToken: String): Drive {
        val credential = GoogleCredential().setAccessToken(accessToken)
        return Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        )
            .setApplicationName("RakkiBento POS")
            .build()
    }

    /**
     * Uploads [localFile] to a folder named [folderName] in the user's Drive.
     * Returns the Drive file ID on success, or null on failure.
     */
    suspend fun uploadFile(
        localFile: java.io.File, 
        mimeType: String,
        accessToken: String,
        folderName: String = "RakkiBento_Backups"
    ): String? = withContext(Dispatchers.IO) {
        val service = getDriveService(accessToken)

        try {
            // 1. Find or create folder
            val folderId = findFolder(service, folderName) ?: createFolder(service, folderName)

            // 2. Upload file
            val fileMetadata = File().apply {
                name = localFile.name
                parents = listOf(folderId)
            }
            val mediaContent = FileContent(mimeType, localFile)

            val googleFile = service.files()
                .create(fileMetadata, mediaContent)
                .setFields("id")
                .execute()

            Log.d("GoogleDriveHelper", "Uploaded ${localFile.name} → Drive ID: ${googleFile.id}")
            googleFile.id
        } catch (e: Exception) {
            Log.e("GoogleDriveHelper", "Upload failed for '${localFile.name}': ${e.javaClass.simpleName}: ${e.message}", e)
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
