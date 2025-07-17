package co.keos.sdk.push.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.AsyncTask
import android.util.Log // <--- IMPORTANT: Import Log for proper logging
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class DownloadImageTask(private val callback: Callback) : AsyncTask<String, Void, Bitmap?>() {

    interface Callback {
        fun onImageDownloaded(bitmap: Bitmap?)
    }

    private val TAG = "DownloadImageTask" // <--- Add a TAG for logging

    override fun doInBackground(vararg urls: String?): Bitmap? {
        // --- 1. Validate Input URL ---
        val imageUrl = urls.firstOrNull() // Get the first URL, or null if params is empty
        if (imageUrl.isNullOrBlank()) {
            Log.e(TAG, "Image URL provided to DownloadImageTask is null or blank.")
            return null
        }

        var connection: HttpURLConnection? = null
        var inputStream: InputStream? = null
        var bitmap: Bitmap? = null

        try {
            val url = URL(imageUrl)
            // --- 2. Use HttpURLConnection for better control ---
            connection = url.openConnection() as HttpURLConnection
            connection.apply {
                doInput = true // Allow input from the connection
                connectTimeout = 15000 // 15 seconds connection timeout
                readTimeout = 10000 // 10 seconds read timeout
                // Add a User-Agent to mimic a browser, some servers might block requests without one
                setRequestProperty("User-Agent", "Android/KeosPushSDK")
                connect() // Establish the connection
            }

            // Check for successful HTTP status code (200 OK)
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                inputStream = connection.inputStream
                // --- 3. Decode Bitmap from Stream ---
                bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap == null) {
                    Log.e(TAG, "BitmapFactory.decodeStream returned null for URL: $imageUrl. Might not be a valid image or corrupted.")
                } else {
                    Log.d(TAG, "Image downloaded successfully from: $imageUrl")
                }
            } else {
                Log.e(TAG, "HTTP error downloading image from $imageUrl. Response code: ${connection.responseCode} - ${connection.responseMessage}")
            }

        } catch (e: Exception) {
            // --- 4. Log specific exceptions ---
            Log.e(TAG, "Error downloading image from $imageUrl: ${e.message}", e)
            // It's useful to know the specific exception type, e.g., UnknownHostException, MalformedURLException, SocketTimeoutException, etc.
        } finally {
            // --- 5. Ensure resources are closed ---
            try {
                inputStream?.close()
                connection?.disconnect()
                Log.d(TAG, "Connection and stream closed for $imageUrl.")
            } catch (e: Exception) {
                Log.e(TAG, "Error closing stream/connection for $imageUrl: ${e.message}", e)
            }
        }
        return bitmap
    }

    override fun onPostExecute(result: Bitmap?) {
        // --- 6. Always call the callback, even if null ---
        // The callback should handle the null case.
        callback.onImageDownloaded(result)
    }
}