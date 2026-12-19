package com.donghive.tv.data

import java.io.Serializable

data class Anime(
    val title: String,
    val url: String,
    val poster: String = "",
    val source: String = "",
    val type: String = "",
    val status: String = "",
    val episode: String = ""
) : Serializable

data class Episode(
    val title: String,
    val url: String
) : Serializable

data class AnimeDetail(
    val title: String,
    val url: String,
    val poster: String = "",
    val synopsis: String = "",
    val genres: List<String> = emptyList(),
    val status: String = "",
    val type: String = "",
    val episodes: List<Episode> = emptyList(),
    val source: String = ""
) : Serializable

data class StreamLink(
    val url: String,
    val quality: String = "Default",
    val server: String = "",
    val headers: Map<String, String> = emptyMap(),
    val isEmbed: Boolean = false
) : Serializable

enum class SourceId(val label: String, val baseUrl: String) {
    ANICHIN("Anichin (Donghua)", "https://anichin.moe"),
    ANIMEKU("Animeku", "https://animeku.org"),
    ANIMASU("Animasu", "https://animasu.cc"),
    KURONIME("Kuronime", "https://kuronime.sbs"),
    OTakudesu("Otakudesu", "https://otakudesu.blog")
}
