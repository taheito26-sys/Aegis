package com.taha.aegis.capture

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class CaptureItem(
    val uri: Uri,
    val name: String,
    val date: Long,
    val kind: String
)

/** Lists the videos and screenshots Aegis saved into Movies/Aegis and Pictures/Aegis. */
object CaptureStore {

    fun recent(context: Context, limit: Int = 25): List<CaptureItem> {
        val items = mutableListOf<CaptureItem>()
        val sources = listOf(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "video",
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "image"
        )
        sources.forEach { (collection, kind) ->
            runCatching {
                val projection = arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DATE_ADDED
                )
                val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    arrayOf("%Aegis%"),
                    "${MediaStore.MediaColumns.DATE_ADDED} DESC"
                )?.use { cursor ->
                    while (cursor.moveToNext() && items.size < limit) {
                        val id = cursor.getLong(0)
                        items.add(
                            CaptureItem(
                                uri = ContentUris.withAppendedId(collection, id),
                                name = cursor.getString(1).orEmpty(),
                                date = cursor.getLong(2) * 1000L,
                                kind = kind
                            )
                        )
                    }
                }
            }
        }
        return items.sortedByDescending { it.date }.take(limit)
    }
}
