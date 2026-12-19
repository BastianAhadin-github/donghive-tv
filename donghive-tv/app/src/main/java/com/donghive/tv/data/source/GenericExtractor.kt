package com.donghive.tv.data.source

import com.donghive.tv.data.Net
import com.donghive.tv.data.StreamLink
import org.jsoup.Jsoup
import java.net.URLDecoder
import java.util.regex.Pattern

object GenericExtractor {

    fun extractStreams(episodeUrl: String, referer: String = ""): List<StreamLink> {
        val html = Net.get(episodeUrl, mapOf("Referer" to referer.ifBlank { episodeUrl }))
        val doc = Jsoup.parse(html, episodeUrl)
        val out = linkedMapOf<String, StreamLink>()

        fun add(url: String?, server: String = "", quality: String = "Default", isEmbed: Boolean = true) {
            val u = normalize(url ?: return) ?: return
            if (u.isBlank()) return
            val key = u
            if (!out.containsKey(key)) out[key] = StreamLink(url = u, quality = quality, server = server, headers = mapOf("Referer" to episodeUrl, "User-Agent" to Net.UA), isEmbed = isEmbed)
        }

        // 1) iframes
        for (f in doc.select("iframe[src], iframe[data-src], iframe[data-lazy-src]")) {
            val src = f.attr("abs:src").ifBlank { f.attr("abs:data-src") }.ifBlank { f.attr("data-lazy-src") }
            add(src, server = hostName(src), isEmbed = true)
        }

        // 2) common server select options (base64 or url)
        for (opt in doc.select("select.mirror option, select#mirror option, .mirror option, select option[data-index]")) {
            val v = opt.attr("value").ifBlank { opt.attr("data-src") }.ifBlank { opt.attr("data-video") }
            val label = opt.text().trim()
            val decoded = decodeMaybeBase64(v)
            val u = if (decoded.contains("<iframe", true)) {
                Jsoup.parse(decoded).selectFirst("iframe")?.attr("abs:src") ?: ""
            } else decoded
            if (u.startsWith("http") || u.startsWith("//")) add(u, server = label.ifBlank { hostName(u) }, isEmbed = true)
        }

        // 3) elements with data-video / data-src
        for (el in doc.select("[data-video], [data-src], [data-embed], .server-item, .east_player_option")) {
            val v = el.attr("data-video").ifBlank { el.attr("data-src") }.ifBlank { el.attr("data-embed") }
            val label = el.text().trim().ifBlank { el.attr("data-server") }
            val dec = decodeMaybeBase64(v)
            val u = if (dec.contains("<iframe")) Jsoup.parse(dec).selectFirst("iframe")?.attr("abs:src") ?: "" else dec
            if (u.startsWith("http") || u.startsWith("//")) add(u, server = label.ifBlank { hostName(u) }, isEmbed = true)
        }

        // 4) links to known hosts in scripts/page
        val htmlLower = html
        val urlRegex = Regex("""https?://[^\s"'<>\\]+""")
        val knownHosts = listOf("ok.ru", "dailymotion.com", "rumble.com", "mp4upload.com", "youtube.com", "youtu.be", "mega.nz", "drive.google.com", "archivd.net", "abyss", "short.icu", "desustream", "blogger.com", "play.animeku.org")
        for (m in urlRegex.findAll(htmlLower)) {
            val u = m.value.trimEnd(')', ',', '\'', '"', ';')
            if (knownHosts.any { u.contains(it, true) } && !u.contains("googleapis") && !u.contains("googletag")) {
                add(u, server = hostName(u), isEmbed = true)
            }
        }

        // 5) direct video sources
        for (s in doc.select("video source[src], source[src]")) {
            val src = s.attr("abs:src")
            val type = s.attr("type")
            if (src.contains(".m3u8") || src.contains(".mp4") || type.contains("mpegurl") || type.contains("mp4")) {
                add(src, server = "Direct", quality = s.attr("label").ifBlank { s.attr("res").ifBlank { "Direct" } }, isEmbed = false)
            }
        }
        // regex for m3u8/mp4
        val direct = Regex("""https?://[^\s"'<>\\]+\.(?:m3u8|mp4)[^\s"'<>\\]*""", RegexOption.IGNORE_CASE)
        for (m in direct.findAll(htmlLower)) {
            val u = m.value.trimEnd(')', ',', '\'', '"', ';')
            add(u, server = "Direct", quality = if (u.contains("m3u8")) "HLS" else "MP4", isEmbed = false)
        }

        // 6) resolve known embeds to direct where easy
        val resolved = mutableListOf<StreamLink>()
        for (s in out.values) {
            val r = resolveEmbed(s)
            if (r.isNotEmpty()) resolved += r else resolved += s
        }
        // dedupe preferring non-embed
        val dedup = linkedMapOf<String, StreamLink>()
        for (s in resolved.sortedBy { if (it.isEmbed) 1 else 0 }) {
            val k = s.url
            if (!dedup.containsKey(k)) dedup[k] = s
        }
        return dedup.values.toList()
    }

    fun resolveEmbed(link: StreamLink): List<StreamLink> {
        val u = link.url
        return try {
            when {
                u.contains("ok.ru/videoembed/") || (u.contains("ok.ru") && u.contains("/video")) -> resolveOkRu(u, link)
                u.contains("mp4upload.com", true) -> resolveMp4Upload(u, link)
                u.contains("dailymotion.com", true) -> resolveDailymotion(u, link)
                u.contains("rumble.com/embed", true) -> resolveRumble(u, link)
                u.contains("youtube.com/embed", true) || u.contains("youtu.be/") || u.contains("youtube.com/watch", true) -> resolveYoutube(u, link)
                u.contains("archivd.net", true) || u.contains("archive.org", true) -> resolveArchive(u, link)
                u.contains("drive.google.com", true) -> resolveGDrive(u, link)
                u.endsWith(".m3u8", true) || u.endsWith(".mp4", true) || u.contains(".m3u8?") || u.contains(".mp4?") -> listOf(link.copy(isEmbed = false, server = link.server.ifBlank { "Direct" }))
                else -> emptyList()
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun resolveOkRu(url: String, link: StreamLink): List<StreamLink> {
        val html = Net.get(url, mapOf("Referer" to "https://ok.ru/"))
        val out = mutableListOf<StreamLink>()
        // ok.ru stores json in data-options or "videos"
        val jsonMatch = Regex("""data-options="([^"]+)"""").find(html)?.groupValues?.get(1)
        val payload = jsonMatch?.let { unescapeHtml(it) } ?: html
        val md = Regex(""""metadata"\s*:\s*"([^"]+)"""").find(payload)?.groupValues?.get(1)
        val meta = md?.replace("\\u0026", "&")?.replace("\\\"", "\"")?.replace("\\/", "/") ?: payload
        val videos = Regex(""""name"\s*:\s*"([^"]+)"\s*,\s*"url"\s*:\s*"([^"]+)"""").findAll(meta)
        for (v in videos) {
            val q = v.groupValues[1]
            val vurl = v.groupValues[2].replace("\\u0026", "&").replace("\\/", "/")
            if (vurl.startsWith("http")) out += link.copy(url = vurl, quality = q, server = "ok.ru", isEmbed = false, headers = mapOf("Referer" to "https://ok.ru/"))
        }
        // fallback: direct links
        if (out.isEmpty()) {
            val m = Regex(""""url"\s*:\s*"(https:[^"]+mp4[^"]*)"""").findAll(meta)
            for (x in m) out += link.copy(url = x.groupValues[1].replace("\\u0026", "&").replace("\\/", "/"), server = "ok.ru", isEmbed = false, headers = mapOf("Referer" to "https://ok.ru/"))
        }
        return out
    }

    private fun resolveMp4Upload(url: String, link: StreamLink): List<StreamLink> {
        val html = Net.get(url, mapOf("Referer" to url))
        // packed or direct src
        val direct = Regex("""src\s*:\s*"(https?://[^"]+\.mp4[^"]*)"""").find(html)?.groupValues?.get(1)
        if (direct != null) return listOf(link.copy(url = direct, server = "mp4upload", isEmbed = false, headers = mapOf("Referer" to url)))
        val packed = unpackEval(html)
        val src = Regex("""src\s*:\s*"(https?://[^"]+\.mp4[^"]*)"""").find(packed)?.groupValues?.get(1)
            ?: Regex("""player\.src\("(https?://[^"]+)"""").find(packed)?.groupValues?.get(1)
        if (src != null) return listOf(link.copy(url = src, server = "mp4upload", isEmbed = false, headers = mapOf("Referer" to url)))
        return emptyList()
    }

    private fun resolveDailymotion(url: String, link: StreamLink): List<StreamLink> {
        val id = Regex("""dailymotion\.com/(?:video|embed/video)/([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1)
            ?: Regex("""dai\.ly/([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1) ?: return emptyList()
        val metaUrl = "https://www.dailymotion.com/player/metadata/video/$id"
        val json = Net.get(metaUrl, mapOf("Referer" to "https://www.dailymotion.com/"))
        val out = mutableListOf<StreamLink>()
        val qualities = Regex(""""([0-9]{3,4})"\s*:\s*\[\s*\{[^\]]*"url"\s*:\s*"([^"]+)"""").findAll(json)
        for (q in qualities) {
            val vurl = q.groupValues[2].replace("\\/", "/")
            out += link.copy(url = vurl, quality = q.groupValues[1] + "p", server = "dailymotion", isEmbed = vurl.contains(".m3u8").not() && vurl.contains(".mp4").not(), headers = mapOf("Referer" to "https://www.dailymotion.com/"))
        }
        // m3u8 master
        val m3u8 = Regex(""""url"\s*:\s*"(https:[^"]+\.m3u8[^"]*)"""").find(json)?.groupValues?.get(1)?.replace("\\/", "/")
        if (m3u8 != null) out.add(0, link.copy(url = m3u8, quality = "auto", server = "dailymotion", isEmbed = false, headers = mapOf("Referer" to "https://www.dailymotion.com/")))
        return out
    }

    private fun resolveRumble(url: String, link: StreamLink): List<StreamLink> {
        val html = Net.get(url, mapOf("Referer" to "https://rumble.com/"))
        val out = mutableListOf<StreamLink>()
        val mp4 = Regex(""""url"\s*:\s*"(https:[^"]+\.mp4[^"]*)"\s*,\s*"meta"\s*:\s*\{[^}]*"quality"\s*:\s*"([^"]+)"""").findAll(html)
        for (m in mp4) out += link.copy(url = m.groupValues[1].replace("\\/", "/"), quality = m.groupValues[2], server = "rumble", isEmbed = false)
        val m3u8 = Regex(""""hls"\s*:\s*\{[^}]*"url"\s*:\s*"(https:[^"]+)"""").find(html)?.groupValues?.get(1)?.replace("\\/", "/")
        if (m3u8 != null) out.add(0, link.copy(url = m3u8, quality = "hls", server = "rumble", isEmbed = false))
        return out
    }

    private fun resolveYoutube(url: String, link: StreamLink): List<StreamLink> {
        // Direct extraction is not reliable without API; return as embed for WebView playback
        val id = when {
            url.contains("embed/") -> url.substringAfter("embed/").substringBefore("?").substringBefore("/")
            url.contains("youtu.be/") -> url.substringAfter("youtu.be/").substringBefore("?")
            url.contains("watch?v=") -> url.substringAfter("watch?v=").substringBefore("&")
            else -> null
        }
        val embed = if (id != null) "https://www.youtube.com/embed/$id" else url
        return listOf(link.copy(url = embed, server = "YouTube (embed)", isEmbed = true))
    }

    private fun resolveArchive(url: String, link: StreamLink): List<StreamLink> {
        val html = Net.get(url, mapOf("Referer" to url))
        val out = mutableListOf<StreamLink>()
        val m = Regex("""https?://[^\s"'<>]+\.mp4[^\s"'<>]*""").findAll(html)
        for (x in m) out += link.copy(url = x.value, server = "archive", isEmbed = false)
        val hls = Regex("""https?://[^\s"'<>]+\.m3u8[^\s"'<>]*""").findAll(html)
        for (x in hls) out += link.copy(url = x.value, server = "archive", isEmbed = false, quality = "HLS")
        return out
    }

    private fun resolveGDrive(url: String, link: StreamLink): List<StreamLink> {
        val id = Regex("""/file/d/([^/]+)""").find(url)?.groupValues?.get(1)
            ?: Regex("""[?&]id=([^&]+)""").find(url)?.groupValues?.get(1) ?: return emptyList()
        val direct = "https://drive.google.com/uc?export=download&id=$id"
        return listOf(link.copy(url = direct, server = "gdrive", isEmbed = false))
    }

    private fun decodeMaybeBase64(v: String): String {
        val s = v.trim()
        if (s.startsWith("http") || s.startsWith("//") || s.startsWith("<")) return s
        return try {
            val dec = String(android.util.Base64.decode(s, android.util.Base64.DEFAULT))
            if (dec.startsWith("http") || dec.startsWith("//") || dec.contains("<iframe")) dec else s
        } catch (_: Exception) { s }
    }

    private fun unescapeHtml(s: String): String = s.replace("&quot;", "\"").replace("&amp;", "&").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")

    private fun hostName(url: String): String = try { java.net.URI(url).host?.removePrefix("www.") ?: "server" } catch (_: Exception) { "server" }

    private fun normalize(url: String?): String? {
        if (url.isNullOrBlank()) return null
        var u = url.trim()
        if (u.startsWith("//")) u = "https:$u"
        if (!u.startsWith("http")) return null
        return u
    }

    private fun unpackEval(html: String): String {
        // minimal p.a.c.k.e.r unpacker
        return try {
            val m = Regex("""eval\(function\(p,a,c,k,e,d\)\{.*?\}\('(.*?[^\\])'\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*'(.*?)'\.split\('\|'\)""", RegexOption.DOT_MATCHES_ALL).find(html) ?: return html
            var p = m.groupValues[1]
            val a = m.groupValues[2].toInt()
            val c = m.groupValues[3].toInt()
            val k = m.groupValues[4].split("|")
            fun baseN(num: Int, radix: Int): String {
                val chars = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
                if (num == 0) return "0"
                var n = num; var res = ""
                while (n > 0) { res = chars[n % radix] + res; n /= radix }
                return res
            }
            for (i in c - 1 downTo 0) {
                val word = k.getOrNull(i).orEmpty()
                if (word.isNotEmpty()) {
                    val token = baseN(i, a)
                    p = p.replace(Regex("\\b" + Regex.escape(token) + "\\b"), word)
                }
            }
            p.replace("\\", "")
        } catch (_: Exception) { html }
    }
}
