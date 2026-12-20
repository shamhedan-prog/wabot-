package com.example.mediagrab

import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.net.HttpURLConnection
import java.net.URL

/**
 * طبقة الشبكة اللي NewPipeExtractor بتستخدمها عشان تكلم يوتيوب.
 * بتستخدم HttpURLConnection العادي من أندرويد.
 */
class NetDownloader : Downloader() {

    override fun execute(request: Request): Response {
        val connection = URL(request.url()).openConnection() as HttpURLConnection
        connection.requestMethod = request.httpMethod()
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", USER_AGENT)

        request.headers().forEach { (name, values) ->
            connection.setRequestProperty(name, values.joinToString(","))
        }

        val data = request.dataToSend()
        if (data != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(data) }
        }

        val code = connection.responseCode
        val stream = if (code >= 400) connection.errorStream else connection.inputStream
        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""

        return Response(
            code,
            connection.responseMessage,
            connection.headerFields.filterKeys { it != null }.mapKeys { it.key.lowercase() },
            body,
            connection.url.toString()
        )
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    }
}
