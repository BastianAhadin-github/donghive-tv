package com.donghive.tv.data

import com.donghive.tv.data.source.*

object Repo {
    private val allSources: List<AnimeSource> = listOf(
        AnichinSource(),     // donghua-focused (terdeteksi di APK)
        AnimekuSource(),     // sumber donghua/anime (terdeteksi di APK)
        KuronimeSource(),    // anime (terdeteksi di APK)
        OtakudesuSource(),   // anime (terdeteksi di APK)
    )

    val sources: List<AnimeSource> get() = allSources

    fun sourceById(id: String): AnimeSource = allSources.firstOrNull { it.id == id } ?: allSources.first()

    fun home(sourceId: String, page: Int = 1): List<Anime> = sourceById(sourceId).home(page)

    fun searchAll(query: String): List<Pair<AnimeSource, List<Anime>>> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        return allSources.map { src ->
            val res = try { src.search(q) } catch (_: Exception) { emptyList() }
            src to res
        }.filter { it.second.isNotEmpty() }
    }

    fun search(sourceId: String, query: String, page: Int = 1): List<Anime> = sourceById(sourceId).search(query, page)

    fun detail(sourceId: String, url: String): AnimeDetail = sourceById(sourceId).detail(url)

    fun streams(sourceId: String, episodeUrl: String): List<StreamLink> = sourceById(sourceId).streams(episodeUrl)
}
