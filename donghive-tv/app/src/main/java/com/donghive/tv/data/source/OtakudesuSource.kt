package com.donghive.tv.data.source

import com.donghive.tv.data.*
import org.jsoup.Jsoup

class OtakudesuSource : AnimeSource {
    override val id = "otakudesu"
    override val label = "Otakudesu"
    override val baseUrl = "https://otakudesu.cloud"

    override fun home(page: Int): List<Anime> {
        val url = if (page <= 1) "$baseUrl/ongoing-anime/" else "$baseUrl/ongoing-anime/page/$page/"
        return parseList(url)
    }

    override fun search(query: String, page: Int): List<Anime> {
        val q = java.net.URLEncoder.encode(query, "UTF-8")
        val url = "$baseUrl/?s=$q&post_type=anime"
        return parseList(url)
    }

    private fun parseList(url: String): List<Anime> {
        val doc = Jsoup.parse(Net.get(url), url)
        val out = mutableListOf<Anime>()
        // ongoing list
        for (el in doc.select(".venz ul li, .detpost, .animepost, .rseries .rapi .venz li")) {
            val a = el.selectFirst(".thumb a, a.tip, h2 a, a[href]") ?: continue
            val href = Net.absoluteUrl(url, a.attr("href"))
            val title = (el.selectFirst("h2")?.text() ?: a.attr("title").ifBlank { a.text() }).trim()
            if (title.isBlank()) continue
            val img = el.selectFirst("img")
            val poster = img?.attr("abs:src")?.ifBlank { img.attr("abs:data-src") }.orEmpty()
            val ep = el.selectFirst(".epz, .newnime")?.text().orEmpty()
            out += Anime(title, href, poster, label, episode = ep)
        }
        // search cards
        if (out.isEmpty()) {
            for (el in doc.select(".chivsrc li, .page .animepost")) {
                val a = el.selectFirst("h2 a, a[href]") ?: continue
                val href = Net.absoluteUrl(url, a.attr("href"))
                val title = el.selectFirst("h2")?.text()?.trim() ?: a.text().trim()
                val img = el.selectFirst("img")
                val poster = img?.attr("abs:src").orEmpty()
                if (title.isNotBlank()) out += Anime(title, href, poster, label)
            }
        }
        return out.distinctBy { it.url }
    }

    override fun detail(url: String): AnimeDetail {
        val doc = Jsoup.parse(Net.get(url), url)
        val title = doc.selectFirst(".jdlrx h1, .subheading h1, h1")?.text()?.trim().orEmpty()
        val poster = doc.selectFirst(".fotoanime img, .foto img, img.wp-post-image")?.let { it.attr("abs:src").ifBlank { it.attr("abs:data-src") } }.orEmpty()
        val synopsis = doc.selectFirst(".sinopc p, .sinopc, .desc")?.text().orEmpty()
        val genres = doc.select(".infozingle p:contains(Genre) a, .genxed a, a[rel=tag]").map { it.text().trim() }.filter { it.isNotBlank() }
        val status = doc.selectFirst(".infozingle p:contains(Status)")?.text()?.replace("Status:", "", true)?.trim().orEmpty()
        val eps = mutableListOf<Episode>()
        for (a in doc.select(".episodelist ul li a[href], .lstepsiode ul li a[href]")) {
            val href = Net.absoluteUrl(url, a.attr("href"))
            val name = a.text().trim()
            if (href.contains("episode", true)) eps += Episode(name, href)
        }
        return AnimeDetail(title, url, poster, synopsis, genres, status, "", eps.distinctBy { it.url }.sortedBy { Regex("(\\d+)").findAll(it.title).lastOrNull()?.value?.toIntOrNull() ?: 99999 }, label)
    }

    override fun streams(episodeUrl: String): List<StreamLink> = GenericExtractor.extractStreams(episodeUrl, baseUrl)
}
