package co.keos.sdk.push.utils

import android.webkit.MimeTypeMap
import android.net.Uri
import android.util.Log

object UrlUtils {

    private const val TAG = "UrlUtils"

    /**
     * Extracts the file name and attempts to determine the MIME type from a given URL.
     *
     * @param urlString The full URL of the attachment.
     * @return A Pair where first is the file name (e.g., "image.jpg") and second is the MIME type (e.g., "image/jpeg").
     * Returns null for either if it cannot be determined.
     */
    fun getFileNameAndMimeTypeFromUrl(urlString: String?): Pair<String?, String?> {
        if (urlString.isNullOrBlank()) {
            Log.w(TAG, "URL string is null or blank, cannot extract file name or mime type.")
            return Pair(null, null)
        }

        val uri = Uri.parse(urlString)

        // 1. Extract File Name
        // The last path segment often contains the filename.
        // We need to be careful with query parameters or fragments in the URL.
        var fileName: String? = null
        try {
            val path = uri.path // e.g., /wp-content/uploads/2025/07/IMG_4757.jpeg
            if (!path.isNullOrBlank()) {
                // Get the last segment, which should be the file name
                fileName = path.substringAfterLast('/')

                // Remove any query parameters or fragments if they exist in the filename part
                fileName = fileName?.substringBefore('?')
                fileName = fileName?.substringBefore('#')
            }
            Log.d(TAG, "Extracted file name: $fileName from URL: $urlString")
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting file name from URL: $urlString", e)
            fileName = null
        }

        // 2. Determine MIME Type
        var mimeType: String? = null
        try {
            val extension = MimeTypeMap.getFileExtensionFromUrl(urlString)
            if (!extension.isNullOrBlank()) {
                mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.toLowerCase())
            }
            Log.d(TAG, "Determined MIME type: $mimeType for URL: $urlString (extension: $extension)")
        } catch (e: Exception) {
            Log.e(TAG, "Error determining MIME type from URL: $urlString", e)
            mimeType = null
        }

        // Fallback for common image types if mimeType is still null and we have a filename extension
        if (mimeType.isNullOrBlank() && !fileName.isNullOrBlank()) {
            val fileExtension = fileName.substringAfterLast('.', "").toLowerCase()
            when (fileExtension) {
                "jpg", "jpeg" -> mimeType = "image/jpeg"
                "png" -> mimeType = "image/png"
                "gif" -> mimeType = "image/gif"
                "webp" -> mimeType = "image/webp"
                // Add more common types if needed
                else -> { /* Do nothing, leave as null or default */ }
            }
            if (!mimeType.isNullOrBlank()) {
                Log.d(TAG, "Fallback MIME type applied: $mimeType for extension: $fileExtension")
            }
        }

        // Provide a very generic fallback if still nothing
        if (mimeType.isNullOrBlank()) {
            mimeType = "application/octet-stream" // Generic binary data
            Log.d(TAG, "Using default MIME type: $mimeType as a last resort for URL: $urlString")
        }

        return Pair(fileName, mimeType)
    }
}