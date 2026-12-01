package com.example.watch

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "YouTubePlaylistFetcher"
private const val MAX_CONTINUATION_PAGES = 25

data class FetchedPlaylistEpisode(
    val videoId: String,
    val episodeIndex: Int,
    val title: String,
    val durationText: String = ""
)

enum class PlaylistFetchFailureReason {
    INVALID_PLAYLIST_ID,
    PRIVATE_OR_UNAVAILABLE,
    NETWORK_ERROR,
    PARSE_ERROR
}

sealed class PlaylistFetchResult {
    data class Success(
        val episodes: List<FetchedPlaylistEpisode>,
        val playlistTitle: String? = null
    ) : PlaylistFetchResult()

    data class Failure(
        val reason: PlaylistFetchFailureReason,
        val message: String
    ) : PlaylistFetchResult()
}

internal data class ParsedPlaylistPage(
    val episodes: List<FetchedPlaylistEpisode>,
    val continuationToken: String?,
    val playlistTitle: String? = null,
    val unavailableMessage: String? = null
)

object YouTubePlaylistFetcher {

    private const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val DEFAULT_INNERTUBE_CLIENT_VERSION = "2.20250101.00.00"

    private val INNERTUBE_KEY_REGEX = Regex("\"INNERTUBE_API_KEY\"\\s*:\\s*\"([^\"]+)\"")
    private val CLIENT_VERSION_REGEX = Regex("\"INNERTUBE_CLIENT_VERSION\"\\s*:\\s*\"([^\"]+)\"")

    suspend fun fetchPlaylistEpisodes(
        playlistId: String,
        fallbackFirstVideoId: String? = null
    ): List<FetchedPlaylistEpisode> {
        return when (val result = fetchPlaylistResult(playlistId, fallbackFirstVideoId)) {
            is PlaylistFetchResult.Success -> result.episodes
            is PlaylistFetchResult.Failure -> emptyList()
        }
    }

    suspend fun fetchPlaylistResult(
        playlistId: String,
        fallbackFirstVideoId: String? = null
    ): PlaylistFetchResult = withContext(Dispatchers.IO) {
        val cleanId = playlistId.trim()
        if (cleanId.isEmpty()) {
            return@withContext PlaylistFetchResult.Failure(
                reason = PlaylistFetchFailureReason.INVALID_PLAYLIST_ID,
                message = "Invalid playlist ID."
            )
        }

        var networkFailure: Throwable? = null

        // Strategy 1: Fetch initial YouTube playlist page HTML + paginate via youtubei/v1/browse
        val htmlText = runCatching {
            downloadText(
                urlStr = "https://www.youtube.com/playlist?list=$cleanId&hl=en",
                userAgent = DESKTOP_CHROME_UA
            )
        }.onFailure {
            networkFailure = it
            Log.w(TAG, "Playlist HTML download failed for $cleanId: ${it.message}")
        }.getOrNull()

        if (htmlText != null) {
            val initialJson = extractJsonFromHtml(htmlText)
            if (initialJson != null) {
                val allEpisodes = mutableListOf<FetchedPlaylistEpisode>()
                val seenVideoIds = HashSet<String>()
                val firstPage = parsePlaylistJsonPage(
                    jsonStr = initialJson,
                    seenVideoIds = seenVideoIds,
                    startIndex = 1
                )

                if (firstPage.unavailableMessage != null && firstPage.episodes.isEmpty()) {
                    return@withContext PlaylistFetchResult.Failure(
                        reason = PlaylistFetchFailureReason.PRIVATE_OR_UNAVAILABLE,
                        message = firstPage.unavailableMessage
                    )
                }

                allEpisodes.addAll(firstPage.episodes)

                val config = extractInnertubeConfig(htmlText)
                var token = firstPage.continuationToken
                val seenTokens = HashSet<String>()
                var pagesFetched = 0

                while (!token.isNullOrBlank() &&
                    config != null &&
                    seenTokens.add(token) &&
                    pagesFetched < MAX_CONTINUATION_PAGES
                ) {
                    pagesFetched++
                    val nextJson = runCatching {
                        postContinuationRequest(
                            apiKey = config.first,
                            clientVersion = config.second,
                            continuationToken = token
                        )
                    }.onFailure {
                        Log.w(TAG, "Continuation page $pagesFetched failed for $cleanId: ${it.message}")
                    }.getOrNull() ?: break

                    val nextPage = parsePlaylistJsonPage(
                        jsonStr = nextJson,
                        seenVideoIds = seenVideoIds,
                        startIndex = allEpisodes.size + 1
                    )
                    if (nextPage.episodes.isEmpty() && nextPage.continuationToken == null) {
                        break
                    }
                    allEpisodes.addAll(nextPage.episodes)
                    token = nextPage.continuationToken
                }

                if (allEpisodes.isNotEmpty()) {
                    return@withContext PlaylistFetchResult.Success(
                        episodes = allEpisodes,
                        playlistTitle = firstPage.playlistTitle
                    )
                }
            }
        }

        // Strategy 2: Fallback to YouTube Atom XML feed (returns up to 15 videos without JS)
        val rssResult = runCatching {
            val xml = downloadText(
                urlStr = "https://www.youtube.com/feeds/videos.xml?playlist_id=$cleanId",
                userAgent = DESKTOP_CHROME_UA
            )
            parseAtomFeedXml(xml)
        }.onFailure {
            if (networkFailure == null) networkFailure = it
            Log.w(TAG, "Playlist Atom feed fallback failed for $cleanId: ${it.message}")
        }.getOrDefault(emptyList())

        if (rssResult.isNotEmpty()) {
            return@withContext PlaylistFetchResult.Success(episodes = rssResult)
        }

        // Strategy 3: If caller provided an explicit fallback video ID during transient failure, keep 1 playable lecture
        if (!fallbackFirstVideoId.isNullOrBlank() && networkFailure != null) {
            return@withContext PlaylistFetchResult.Success(
                episodes = listOf(
                    FetchedPlaylistEpisode(
                        videoId = fallbackFirstVideoId,
                        episodeIndex = 1,
                        title = "Lecture 1",
                        durationText = ""
                    )
                )
            )
        }

        if (networkFailure != null) {
            PlaylistFetchResult.Failure(
                reason = PlaylistFetchFailureReason.NETWORK_ERROR,
                message = "Could not connect to YouTube to load playlist (${networkFailure?.message ?: "network error"})."
            )
        } else {
            PlaylistFetchResult.Failure(
                reason = PlaylistFetchFailureReason.PRIVATE_OR_UNAVAILABLE,
                message = "Playlist has no playable public videos or is private/unavailable."
            )
        }
    }

    private fun downloadText(urlStr: String, userAgent: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 14_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Cookie", "CONSENT=YES+cb; SOCS=CAI")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun postContinuationRequest(
        apiKey: String,
        clientVersion: String,
        continuationToken: String
    ): String {
        val url = URL("https://www.youtube.com/youtubei/v1/browse?key=$apiKey&prettyPrint=false")
        val bodyJson = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB")
                        .put("clientVersion", clientVersion)
                        .put("hl", "en")
                        .put("gl", "US")
                )
            )
            .put("continuation", continuationToken)
            .toString()

        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 14_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", DESKTOP_CHROME_UA)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Cookie", "CONSENT=YES+cb; SOCS=CAI")
        }
        return try {
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Continuation HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    internal fun extractInnertubeConfig(html: String): Pair<String, String>? {
        val apiKey = INNERTUBE_KEY_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return null
        val clientVersion = CLIENT_VERSION_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: DEFAULT_INNERTUBE_CLIENT_VERSION
        return apiKey to clientVersion
    }

    internal fun extractJsonFromHtml(html: String): String? {
        val markers = listOf(
            "var ytInitialData = ",
            "window[\"ytInitialData\"] = ",
            "ytInitialData = "
        )
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx >= 0) {
                val jsonStart = html.indexOf('{', startIndex = idx + marker.length)
                if (jsonStart >= 0) {
                    val extracted = extractBalancedObject(html, jsonStart)
                    if (extracted != null) return extracted
                }
            }
        }
        return null
    }

    private fun extractBalancedObject(source: String, startIndex: Int): String? {
        var depth = 0
        var inString = false
        var escape = false
        for (i in startIndex until source.length) {
            val c = source[i]
            if (escape) {
                escape = false
                continue
            }
            if (c == '\\' && inString) {
                escape = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') {
                    depth++
                } else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return source.substring(startIndex, i + 1)
                    }
                }
            }
        }
        return null
    }

    fun parseYtInitialDataJson(jsonStr: String): List<FetchedPlaylistEpisode> {
        val seenVideoIds = HashSet<String>()
        return parsePlaylistJsonPage(jsonStr, seenVideoIds, startIndex = 1).episodes
    }

    internal fun parsePlaylistJsonPage(
        jsonStr: String,
        seenVideoIds: MutableSet<String> = HashSet(),
        startIndex: Int = 1
    ): ParsedPlaylistPage {
        val results = mutableListOf<FetchedPlaylistEpisode>()
        var nextToken: String? = null
        var playlistTitle: String? = null
        var unavailableMsg: String? = null

        try {
            val root = JSONObject(jsonStr)
            playlistTitle = root.optJSONObject("metadata")
                ?.optJSONObject("playlistMetadataRenderer")
                ?.optString("title")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            unavailableMsg = extractUnavailableAlert(root)
            nextToken = collectPlaylistRenderersAndContinuation(
                node = root,
                out = results,
                seenIds = seenVideoIds,
                startIndex = startIndex
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse playlist JSON: ${e.message}")
        }

        return ParsedPlaylistPage(
            episodes = results,
            continuationToken = nextToken,
            playlistTitle = playlistTitle,
            unavailableMessage = unavailableMsg
        )
    }

    private fun extractUnavailableAlert(root: JSONObject): String? {
        val alerts = root.optJSONArray("alerts") ?: return null
        for (i in 0 until alerts.length()) {
            val alertObj = alerts.optJSONObject(i)
                ?.optJSONObject("alertWithButtonRenderer")
                ?: alerts.optJSONObject(i)?.optJSONObject("alertRenderer")
                ?: continue
            val text = extractYouTubeText(alertObj.optJSONObject("text"))
            if (text.contains("exist", ignoreCase = true) ||
                text.contains("private", ignoreCase = true) ||
                text.contains("unavailable", ignoreCase = true)
            ) {
                return text
            }
        }
        return null
    }

    private fun collectPlaylistRenderersAndContinuation(
        node: Any?,
        out: MutableList<FetchedPlaylistEpisode>,
        seenIds: MutableSet<String>,
        startIndex: Int
    ): String? {
        var foundContinuation: String? = null
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("playlistVideoRenderer")
                if (renderer != null) {
                    val videoId = renderer.optString("videoId").trim()
                    if (videoId.isNotEmpty() && seenIds.add(videoId)) {
                        val nextEpIdx = startIndex + out.size
                        val title = extractYouTubeText(renderer.optJSONObject("title"))
                            .ifBlank { "Lecture $nextEpIdx" }
                        val duration = extractYouTubeText(renderer.optJSONObject("lengthText"))
                        out.add(
                            FetchedPlaylistEpisode(
                                videoId = videoId,
                                episodeIndex = nextEpIdx,
                                title = title,
                                durationText = duration
                            )
                        )
                    }
                    return null
                }

                val contRenderer = node.optJSONObject("continuationItemRenderer")
                if (contRenderer != null) {
                    val token = contRenderer.optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token")
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                    if (token != null) {
                        return token
                    }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val childToken = collectPlaylistRenderersAndContinuation(
                        node = node.opt(key),
                        out = out,
                        seenIds = seenIds,
                        startIndex = startIndex
                    )
                    if (foundContinuation == null && childToken != null) {
                        foundContinuation = childToken
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val childToken = collectPlaylistRenderersAndContinuation(
                        node = node.opt(i),
                        out = out,
                        seenIds = seenIds,
                        startIndex = startIndex
                    )
                    if (foundContinuation == null && childToken != null) {
                        foundContinuation = childToken
                    }
                }
            }
        }
        return foundContinuation
    }

    private fun extractYouTubeText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotEmpty()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val text = runs.optJSONObject(i)?.optString("text").orEmpty()
            sb.append(text)
        }
        return sb.toString().trim()
    }

    fun parseAtomFeedXml(xml: String): List<FetchedPlaylistEpisode> {
        val results = mutableListOf<FetchedPlaylistEpisode>()
        val seenIds = HashSet<String>()
        try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inEntry = false
            var currentTag = ""
            var entryVideoId = ""
            var entryTitle = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.orEmpty()
                        currentTag = name
                        if (name == "entry") {
                            inEntry = true
                            entryVideoId = ""
                            entryTitle = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inEntry) {
                            val text = parser.text.orEmpty().trim()
                            if (text.isNotEmpty()) {
                                when (currentTag) {
                                    "yt:videoId", "videoId" -> entryVideoId = text
                                    "title" -> if (entryTitle.isEmpty()) entryTitle = text
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.orEmpty()
                        if (name == "entry" && inEntry) {
                            if (entryVideoId.isNotEmpty() && seenIds.add(entryVideoId)) {
                                results.add(
                                    FetchedPlaylistEpisode(
                                        videoId = entryVideoId,
                                        episodeIndex = results.size + 1,
                                        title = entryTitle.ifBlank { "Lecture ${results.size + 1}" },
                                        durationText = ""
                                    )
                                )
                            }
                            inEntry = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse playlist Atom XML: ${e.message}")
        }
        return results
    }
}
