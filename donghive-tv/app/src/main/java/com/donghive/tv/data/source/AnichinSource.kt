package com.donghive.tv.data.source

import com.donghive.tv.data.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

class AnichinSource : AnimeSource {
    override val id = "anichin"
    override val label = "Anichin"
    override val baseUrl = "https://anichin.moe"

    override fun home(page: Int): List<Anime> {
        val url = if (page <= 1) "$baseUrl/" else "$baseUrl/page/$page/"
        return parseList(Net.get(url), url)
    }

    override fun search(query: String, page: Int): List<Anime> {
        val q = java.net.URLEncoder.encode(query, "UTF-8")
        val url = if (page <= 1) "$baseUrl/?s=$q" else "$baseUrl/page/$page/?s=$q"
        return parseList(Net.get(url), url)
    }

    private fun parseList(html: String, pageUrl: String): List<Anime> {
        val doc = Jsoup.parse(html, pageUrl)
        val items = linkedSetOf<Anime>()
        val selectors = listOf(
            ".listupd .bs", ".listupd article", ".bs", "article.bs", ".excstf article", ".list-update_items li"
        )
        for (sel in selectors) {
            val els = doc.select(sel)
            if (els.isEmpty()) continue
            for (el in els) {
                val a = el.selectFirst("a[href]") ?: continue
                val href = Net.absoluteUrl(pageUrl, a.attr("href"))
                val title = el.selectFirst(".tt, .ntitle, h2, .title")?.text()?.ifBlank { null }
                    ?: a.attr("title").ifBlank { a.text() }
                if (title.isBlank()) continue
                val img = el.selectFirst("img")
                val poster = img?.attr("abs:src")?.ifBlank { img.attr("abs:data-src") }?.ifBlank { img.attr("data-src") }.orEmpty()
                val ep = el.selectFirst(".epx, .bt .ep, .sb, .typez")?.text().orEmpty()
                val type = el.selectFirst(".typez, .eggtype, .type")?.text().orEmpty()
                items += Anime(title = title.trim(), url = href, poster = poster, source = label, episode = ep, type = type)
            }
            if (items.isNotEmpty()) break
        }
        // fallback: find anime links
        if (items.isEmpty()) {
            for (a in doc.select("a[href*=/anime/], a[href*=/series/]") ) {
                val title = a.attr("title").ifBlank { a.text() }.trim()
                val href = Net.absoluteUrl(pageUrl, a.attr("href"))
                if (title.length > 2) items += Anime(title = title, url = href, source = label)
            }
        }
        return items.toList().distinctBy { it.url }
    }

    override fun detail(url: String): AnimeDetail {
        val doc = Jsoup.parse(Net.get(url), url)
        val title = doc.selectFirst("h1.entry-title, .entry-title, h1")?.text()?.trim().orEmpty()
        val poster = doc.selectFirst(".thumb img, .thumbook img, .fotoanime img, .bigcover img, img.wp-post-image")?.let {
            it.attr("abs:src").ifBlank { it.attr("abs:data-src") }.ifBlank { it.attr("data-src") }
        }.orEmpty()
        val synopsis = doc.selectFirst(".entry-content p, .desc, .sinopc, .bixbox.synp .entry-content, .mindesc")?.text().orEmpty()
        val genres = doc.select(".genxed a, .mgen a, .info-content .genxed a, a[rel=tag]").map { it.text().trim() }.filter { it.isNotBlank() }.distinct()
        val status = doc.select(".spe span, .info-content span, .infotable tr").firstOrNull { it.text().contains("Status", true) }?.text()?.replace("Status:", "", true)?.trim().orEmpty()
        val type = doc.select(".spe span, .info-content span, .infotable tr").firstOrNull { it.text().contains("Type", true) || it.text().contains("Tipe", true) }?.text()?.replace("Type:", "", true)?.replace("Tipe:", "", true)?.trim().orEmpty()
        val eps = linkedMapOf<String, Episode>()
        for (a in doc.select(".eplister ul li a, .episodelist ul li a, .bixbox ul li a, a[href*=-episode-], a[href*=/episode/]") ) {
            val href = Net.absoluteUrl(url, a.attr("href"))
            val t = a.selectFirst(".epl-title, .epnum, .epsright")?.text()?.ifBlank { a.text() } ?: a.text()
            val name = t.trim().ifBlank { "Episode" }
            if (href.contains("episode", true) || href.contains("-ep-", true)) eps[href] = Episode(name, href)
        }
        val list = if (eps.isNotEmpty()) eps.values.toList().sortedBy { extractNumber(it.title) } else emptyList()
        return AnimeDetail(title = title, url = url, poster = poster, synopsis = synopsis, genres = genres, status = status, type = type, episodes = list, source = label)
    }

    override fun streams(episodeUrl: String): List<StreamLink> = GenericExtractor.extractStreams(episodeUrl, baseUrl)

    private fun extractNumber(s: String): Int {
        val m = Regex("(\\d+)").findAll(s).lastOrNull()?.value?.toIntOrNull()
        return m ?: Int.MAX_VALUE
    }
}
