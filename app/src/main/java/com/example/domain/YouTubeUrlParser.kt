package com.example.domain

import java.net.URI
import java.net.URLDecoder

data class ParsedYouTubeLink(
    val normalizedUrl: String,
    val videoId: String?,
    val playlistId: String?,
    val isPlaylist: Boolean
) {
    fun buildEmbedUrl(autoplay: Boolean = true, episodeVideoId: String? = null): String {
        val auto = if (autoplay) "1" else "0"
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        return when {
            targetVideo != null ->
                "https://www.youtube-nocookie.com/embed/$targetVideo?rel=0&modestbranding=1&playsinline=1&autoplay=$auto&enablejsapi=1"
            isPlaylist && playlistId != null ->
                "https://www.youtube.com/embed/videoseries?list=$playlistId&rel=0&modestbranding=1&playsinline=1&autoplay=$auto&enablejsapi=1"
            else -> normalizedUrl
        }
    }

    /**
     * Unified in-app IFrame API theater HTML that supports seamless episode switching via
     * `window.hscLoadVideo(videoId, speed)` without tearing down the WebView or forcing
     * mismatched origin/list stalls.
     */
    fun buildTheaterPlayerHtml(
        episodeVideoId: String? = null,
        initialSpeed: Float = 1.0f
    ): String {
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        val safePlaylist = playlistId.orEmpty()
        val speedStr = initialSpeed.toString()
        val playerVarsJson = buildString {
            append("{")
            append("autoplay: 1,")
            append("playsinline: 1,")
            append("rel: 0,")
            append("modestbranding: 1,")
            append("iv_load_policy: 3,")
            append("fs: 1,")
            append("controls: 1,")
            append("enablejsapi: 1")
            if (targetVideo.isNullOrBlank() && safePlaylist.isNotBlank()) {
                append(", listType: 'playlist', list: '$safePlaylist'")
            }
            append("}")
        }
        val videoIdJs = if (targetVideo != null) "'$targetVideo'" else "undefined"

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background-color: #0B0E14;
                  overflow: hidden;
                }
                #yt-player-host {
                  position: fixed;
                  inset: 0;
                  width: 100%;
                  height: 100%;
                }
              </style>
            </head>
            <body>
              <div id="yt-player-host"></div>
              <script>
                var player = null;
                var pendingSpeed = $speedStr;
                var pendingVideoId = null;
                window.__hscPlayerReady = false;

                var tag = document.createElement('script');
                tag.src = 'https://www.youtube.com/iframe_api';
                tag.onerror = function() {
                  try {
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerError(2);
                  } catch (err) {}
                };
                var firstScriptTag = document.getElementsByTagName('script')[0];
                firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

                function applySpeedSafe(rate) {
                  try {
                    if (player && player.setPlaybackRate) {
                      player.setPlaybackRate(rate);
                    }
                  } catch (e) {}
                }

                function onYouTubeIframeAPIReady() {
                  try {
                    player = new YT.Player('yt-player-host', {
                      width: '100%',
                      height: '100%',
                      videoId: $videoIdJs,
                      playerVars: $playerVarsJson,
                      events: {
                        onReady: function(e) {
                          window.__hscPlayerReady = true;
                          try {
                            applySpeedSafe(pendingSpeed);
                            if (pendingVideoId && e.target.loadVideoById) {
                              var nextId = pendingVideoId;
                              pendingVideoId = null;
                              e.target.loadVideoById(nextId);
                              applySpeedSafe(pendingSpeed);
                            }
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                          } catch (err) {}
                        },
                        onStateChange: function(e) {
                          try {
                            if (e.data === 1) {
                              applySpeedSafe(pendingSpeed);
                            }
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(e.data);
                          } catch (err) {}
                        },
                        onError: function(e) {
                          try {
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerError(e.data);
                          } catch (err) {}
                        }
                      }
                    });
                  } catch (err) {
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerError(150);
                  }
                }

                window.hscLoadVideo = function(videoId, rate) {
                  if (typeof rate === 'number' && isFinite(rate)) {
                    pendingSpeed = rate;
                  }
                  if (!videoId) return;
                  if (window.__hscPlayerReady && player && player.loadVideoById) {
                    try {
                      player.loadVideoById(videoId);
                      applySpeedSafe(pendingSpeed);
                    } catch (e) {
                      pendingVideoId = videoId;
                    }
                  } else {
                    pendingVideoId = videoId;
                  }
                };
                window.hscPlay = function() { try { if (player && player.playVideo) player.playVideo(); } catch(e){} };
                window.hscPause = function() { try { if (player && player.pauseVideo) player.pauseVideo(); } catch(e){} };
                window.hscSeekDelta = function(sec) {
                  try {
                    if (player && player.getCurrentTime && player.seekTo) {
                      player.seekTo(Math.max(0, player.getCurrentTime() + sec), true);
                    }
                  } catch(e){}
                };
                window.hscSetSpeed = function(rate) {
                  pendingSpeed = rate;
                  applySpeedSafe(rate);
                };
                window.hscEnsureMaxVolume = function() {
                  try {
                    if (player) {
                      if (player.isMuted && player.isMuted() && player.unMute) player.unMute();
                      if (player.setVolume) player.setVolume(100);
                    }
                  } catch(e){}
                };
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}

object YouTubeUrlParser {
    private val ALLOWED_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,20}$")
    private val PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9_-]{8,80}$")
    private val URL_IN_SHARE_TEXT_REGEX = Regex("(https?://[^\\s]+|(?:www\\.|m\\.|music\\.)?(?:youtube\\.com|youtu\\.be|youtube-nocookie\\.com)/[^\\s]+)", RegexOption.IGNORE_CASE)

    fun parse(rawInput: String): ParsedYouTubeLink? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val lowerWhole = trimmed.lowercase()
        if (lowerWhole.startsWith("javascript:") ||
            lowerWhole.startsWith("file:") ||
            lowerWhole.startsWith("data:") ||
            lowerWhole.startsWith("intent:")
        ) {
            return null
        }

        val candidate = if (trimmed.contains(' ') || trimmed.contains('\n')) {
            URL_IN_SHARE_TEXT_REGEX.find(trimmed)?.value?.trimEnd('.', ',', ';', ')', ']') ?: return null
        } else {
            trimmed
        }

        val lower = candidate.lowercase()
        val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) {
            candidate
        } else {
            "https://$candidate"
        }

        val uri = try {
            URI(withScheme)
        } catch (_: Exception) {
            return null
        }

        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null

        val host = uri.host?.lowercase() ?: return null
        if (host !in ALLOWED_HOSTS) return null

        val queryParams = parseQueryParams(uri.rawQuery)
        val pathSegments = uri.path
            .orEmpty()
            .split('/')
            .filter { it.isNotBlank() }

        var videoId: String? = null
        val playlistId: String? = queryParams["list"]?.takeIf { PLAYLIST_ID_REGEX.matches(it) }

        if (host == "youtu.be" || host == "www.youtu.be") {
            videoId = pathSegments.firstOrNull()?.takeIf { VIDEO_ID_REGEX.matches(it) }
        } else {
            val first = pathSegments.firstOrNull()?.lowercase()
            when (first) {
                "watch" -> {
                    videoId = queryParams["v"]?.takeIf { VIDEO_ID_REGEX.matches(it) }
                }
                "embed", "live", "shorts", "v" -> {
                    val second = pathSegments.getOrNull(1)
                    if (!second.equals("videoseries", ignoreCase = true)) {
                        videoId = second?.takeIf { VIDEO_ID_REGEX.matches(it) }
                    }
                }
                "playlist" -> {
                    // playlistId already captured from query
                }
            }
        }

        if (videoId == null && playlistId == null) {
            return null
        }

        val isPlaylist = playlistId != null && (videoId == null || pathSegments.firstOrNull()?.equals("playlist", ignoreCase = true) == true || queryParams.containsKey("list"))
        val normalizedUrl = when {
            isPlaylist && videoId != null ->
                "https://www.youtube.com/watch?v=$videoId&list=$playlistId"
            isPlaylist ->
                "https://www.youtube.com/playlist?list=$playlistId"
            videoId != null ->
                "https://www.youtube.com/watch?v=$videoId"
            else -> return null
        }

        return ParsedYouTubeLink(
            normalizedUrl = normalizedUrl,
            videoId = videoId,
            playlistId = playlistId,
            isPlaylist = isPlaylist
        )
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        rawQuery.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val value = if (idx >= 0) pair.substring(idx + 1) else ""
            val decodedKey = urlDecode(key)
            val decodedVal = urlDecode(value)
            if (decodedKey.isNotEmpty()) {
                result[decodedKey] = decodedVal
            }
        }
        return result
    }

    private fun urlDecode(value: String): String {
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
