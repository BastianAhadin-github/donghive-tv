package com.donghive.tv.data.source

import com.donghive.tv.data.Anime
import com.donghive.tv.data.AnimeDetail
import com.donghive.tv.data.StreamLink

interface AnimeSource {
    val id: String
    val label: String
    val baseUrl: String

    fun home(page: Int = 1): List<Anime>
    fun search(query: String, page: Int = 1): List<Anime>
    fun detail(url: String): AnimeDetail
    fun streams(episodeUrl: String): List<StreamLink>
}
