package com.donghive.tv.data.source

import com.donghive.tv.data.*
import org.jsoup.Jsoup

class KuronimeSource : AnimeSource {
    override val id = "kuronime"
    override val label = "Kuronime"
    override val baseUrl = "https://kuronime.sbs"

    override fun home(page: Int): List<Anime> {
        val url = if (page <= 1) "$baseUrl/" else "$baseUrl/page/$page/"
        return parseList(url)
    }

    override fun search(query: String, page: Int): List<Anime> {
        val q = java.net.URLEncoder.encode(query, "UTF-8")
        val url = if (page <= 1) "$baseUrl/?s=$q&post_type=anime" else "$baseUrl/page/$page/?s=$q&post_type=anime"
        return parseList(url)
    }

    private fun parseList(url: String): List<Anime> {
        val doc = Jsoup.parse(Net.get(url), url)
        val items = linkedSetOf<Anime>()
        for (el in doc.select(".listupd .bs, article.bs, .bs")) {
            val a = el.selectFirst("a[href]") ?: continue
            val href = Net.absoluteUrl(url, a.attr("href"))
            val title = el.selectFirst(".tt, .ntitle, h2")?.text()?.ifBlank { a.attr("title") } ?: a.attr("title")
            if (title.isBlank()) continue
            val img = el.selectFirst("img")
            val poster = img?.attr("abs:src")?.ifBlank { img.attr("abs:data-src") }.orEmpty()
            val ep = el.selectFirst(".epx, .bt .ep")?.text().orEmpty()
            items += Anime(title.trim(), href, poster, label, episode = ep)
        }
        return items.toList().distinctBy { it.url }
    }

    override fun detail(url: String): AnimeDetail {
        val doc = Jsoup.parse(Net.get(url), url)
        val title = doc.selectFirst("h1.entry-title, h1")?.text()?.trim().orEmpty()
        val poster = doc.selectFirst(".infomanga img, .thumb img, img.wp-post-image")?.let { it.attr("abs:src").ifBlank { it.attr("abs:data-src") } }.orEmpty()
        val synopsis = doc.selectFirst(".entry-content p, .bixbox.synp .entry-content, .desc")?.text().orEmpty()
        val genres = doc.select(".genxed a, .mgen a, a[rel=tag]").map { it.text().trim() }.filter { it.isNotBlank() }
        val eps = mutableListOf<Episode>()
        for (a in doc.select(".eplister ul li a, .bixbox ul li a[href*=/episode/], a[href*=-episode-]")) {
            val href = Net.absoluteUrl(url, a.attr("href"))
            val name = a.selectFirst(".epl-num, .epl-title, .epnum")?.text()?.ifBlank { a.text() } ?: a.text()
            if (href.contains("episode", true)) eps += Episode(name.trim(), href)
        }
        return AnimeDetail(title, url, poster, synopsis, genres, "", "", eps.distinctBy { it.url }.sortedBy { Regex("(\\d+)").findAll(it.title).lastOrNull()?.value?.toIntOrNull() ?: 99999 }, label)
    }

    override fun streams(episodeUrl: String): List<StreamLink> = GenericExtractor.extractStreams(episodeUrl, baseUrl)
}
