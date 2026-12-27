package com.irisvr.player.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

/**
 * One local video, resolved from MediaStore.
 */
data class VideoEntry(
    val uri: Uri,
    val title: String,
    val folder: String,
)

/**
 * Lean MediaStore reader for local videos:
 * - [query] returns all videos, newest first
 * - [folders] returns the distinct folder (bucket) names
 */
object MediaStoreVideos {

    private val PROJECTION = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
    )

    fun query(context: Context, folder: String? = null): List<VideoEntry> {
        val videos = mutableListOf<VideoEntry>()
        val collection: Uri = @Suppress("DEPRECATION") MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val selection = if (folder == null) {
            null
        } else {
            "${MediaStore.Video.Media.BUCKET_DISPLAY_NAME} = ?"
        }
        val args = if (folder == null) null else arrayOf(folder)

        context.contentResolver.query(
            collection,
            PROJECTION,
            selection,
            args,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                videos += VideoEntry(
                    uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol)),
                    title = cursor.getString(nameCol) ?: "",
                    folder = cursor.getString(bucketCol) ?: "",
                )
            }
        }
        return videos
    }

    fun folders(context: Context): List<String> =
        query(context).map { it.folder }.distinct().filter { it.isNotBlank() }.sorted()
}
