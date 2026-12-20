package com.example.mediagrab

import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class SearchResult(
    val title: String,
    val uploader: String,
    val url: String,
    val thumbnail: String?,
    val durationSec: Long
)

data class MediaOption(
    val label: String,
    val streamUrl: String,
    val extension: String
)

object YoutubeRepo {

    private var ready = false

    fun init() {
        if (!ready) {
            NewPipe.init(NetDownloader())
            ready = true
        }
    }

    /** بحث في يوتيوب، وبيرجّع الفيديوهات بس */
    fun search(query: String): List<SearchResult> {
        init()
        val handler = ServiceList.YouTube.searchQHFactory
            .fromQuery(query, emptyList(), "")
        val info = SearchInfo.getInfo(ServiceList.YouTube, handler)

        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .map {
                SearchResult(
                    title = it.name ?: "",
                    uploader = it.uploaderName ?: "",
                    url = it.url,
                    thumbnail = it.thumbnails.firstOrNull()?.url,
                    durationSec = it.duration
                )
            }
    }

    /** بيجيب خيارات التحميل: صوت (m4a/webm) وفيديو */
    fun mediaOptions(videoUrl: String): Pair<String, List<MediaOption>> {
        init()
        val info = StreamInfo.getInfo(videoUrl)

        val audio = info.audioStreams
            .sortedByDescending { it.averageBitrate }
            .take(1)
            .map { MediaOption("صوت ${it.averageBitrate} kbps", it.content, extFor(it.format?.suffix)) }

        val video = info.videoStreams
            .filter { !it.isVideoOnly }
            .sortedByDescending { it.height }
            .take(2)
            .map { MediaOption("فيديو ${it.height}p", it.content, extFor(it.format?.suffix)) }

        return info.name to (audio + video)
    }

    /** تحميل الملف على الموبايل، ويرجّع الملف اللي اتحفظ */
    fun download(option: MediaOption, title: String, dir: File, onProgress: (Int) -> Unit): File {
        dir.mkdirs()
        val safe = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
        val target = File(dir, "$safe.${option.extension}")

        val connection = URL(option.streamUrl).openConnection() as HttpURLConnection
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000

        val total = connection.contentLengthLong
        connection.inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n == -1) break
                    output.write(buffer, 0, n)
                    done += n
                    if (total > 0) onProgress((done * 100 / total).toInt())
                }
            }
        }
        onProgress(100)
        return target
    }

    private fun extFor(suffix: String?): String = when (suffix) {
        "m4a", "mp4" -> "m4a"
        "webm" -> "webm"
        "3gp" -> "3gp"
        else -> "mp4"
    }
}
