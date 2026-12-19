package com.donghive.tv.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.donghive.tv.R
import com.donghive.tv.data.Anime
import com.donghive.tv.data.AnimeDetail
import com.donghive.tv.data.Episode
import com.donghive.tv.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.*
import android.view.View
import android.graphics.Color

class DetailsActivity : FragmentActivity() {
    private lateinit var poster: ImageView
    private lateinit var title: TextView
    private lateinit var meta: TextView
    private lateinit var synopsis: TextView
    private lateinit var episodesContainer: LinearLayout
    private lateinit var progress: ProgressBar
    private var detail: AnimeDetail? = null
    private var sourceId: String = ""
    private var anime: Anime? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_details)

        poster = findViewById(R.id.detail_poster)
        title = findViewById(R.id.detail_title)
        meta = findViewById(R.id.detail_meta)
        synopsis = findViewById(R.id.detail_synopsis)
        episodesContainer = findViewById(R.id.episodes_container)
        progress = findViewById(R.id.detail_progress)

        anime = intent.getSerializableExtra("anime") as? Anime
        sourceId = intent.getStringExtra("sourceId") ?: Repo.sources.first().id

        val a = anime
        if (a == null) { finish(); return }
        title.text = a.title
        meta.text = listOf(a.type, a.episode, a.source).filter { it.isNotBlank() }.joinToString(" ? ")
        val refA = Repo.sources.firstOrNull { it.id == sourceId }?.baseUrl.orEmpty()
        if (a.poster.isNotBlank()) ImageLoader.load(poster, a.poster, refA)

        loadDetail(a.url)
    }

    private fun loadDetail(url: String) {
        progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val d = withContext(Dispatchers.IO) { Repo.detail(sourceId, url) }
                detail = d
                bindDetail(d)
            } catch (e: Exception) {
                Toast.makeText(this@DetailsActivity, "Gagal memuat detail: ${e.message}", Toast.LENGTH_LONG).show()
                // still allow trying to play from url as episode
                bindFallback()
            } finally {
                progress.visibility = View.GONE
            }
        }
    }

    private fun bindDetail(d: AnimeDetail) {
        title.text = d.title.ifBlank { anime?.title ?: "" }
        val metaParts = mutableListOf<String>()
        if (d.type.isNotBlank()) metaParts += d.type
        if (d.status.isNotBlank()) metaParts += d.status
        if (d.genres.isNotEmpty()) metaParts += d.genres.take(4).joinToString(", ")
        metaParts += d.source
        meta.text = metaParts.filter { it.isNotBlank() }.joinToString(" ? ")
        synopsis.text = d.synopsis.ifBlank { "Tidak ada sinopsis." }
        val refD = Repo.sources.firstOrNull { it.id == sourceId }?.baseUrl.orEmpty()
        if (d.poster.isNotBlank()) ImageLoader.load(poster, d.poster, refD)
        renderEpisodes(d.episodes)
    }

    private fun bindFallback() {
        val a = anime ?: return
        // create a single "play" entry using the anime url
        renderEpisodes(listOf(Episode("Buka / Putar", a.url)))
    }

    private fun renderEpisodes(episodes: List<Episode>) {
        episodesContainer.removeAllViews()
        if (episodes.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Episode tidak ditemukan. Coba buka dari sumber lain."
                setTextColor(Color.parseColor("#B8B8C6"))
                textSize = 16f
            }
            episodesContainer.addView(tv)
            return
        }
        for ((index, ep) in episodes.withIndex()) {
            val btn = Button(this).apply {
                text = ep.title.ifBlank { "Episode ${index + 1}" }
                isFocusable = true
                isFocusableInTouchMode = true
                setAllCaps(false)
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(28, 20, 28, 20)
                setBackgroundResource(R.drawable.focus_border)
                setOnClickListener { openEpisode(ep) }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = 12
            episodesContainer.addView(btn, lp)
        }
        // focus first episode
        episodesContainer.getChildAt(0)?.requestFocus()
    }

    private fun openEpisode(ep: Episode) {
        val i = Intent(this, PlaybackActivity::class.java)
        i.putExtra("episodeTitle", ep.title)
        i.putExtra("episodeUrl", ep.url)
        i.putExtra("sourceId", sourceId)
        i.putExtra("animeTitle", detail?.title ?: anime?.title ?: "")
        startActivity(i)
    }
}
