package com.donghive.tv.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.*
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.donghive.tv.R
import com.donghive.tv.data.Net
import com.donghive.tv.data.Repo
import com.donghive.tv.data.StreamLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlaybackActivity : FragmentActivity() {

    private lateinit var playerView: PlayerView
    private lateinit var loading: ProgressBar
    private lateinit var statusText: TextView
    private lateinit var titleText: TextView
    private lateinit var serverSpinner: Spinner

    private var player: ExoPlayer? = null
    private var streams: List<StreamLink> = emptyList()
    private var currentIndex = 0

    private var sourceId = ""
    private var episodeUrl = ""
    private var episodeTitle = ""
    private var animeTitle = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_playback)

        playerView = findViewById(R.id.player_view)
        loading = findViewById(R.id.playback_loading)
        statusText = findViewById(R.id.playback_status)
        titleText = findViewById(R.id.playback_title)
        serverSpinner = findViewById(R.id.server_spinner)

        sourceId = intent.getStringExtra("sourceId") ?: ""
        episodeUrl = intent.getStringExtra("episodeUrl") ?: ""
        episodeTitle = intent.getStringExtra("episodeTitle") ?: ""
        animeTitle = intent.getStringExtra("animeTitle") ?: ""

        titleText.text = listOf(animeTitle, episodeTitle).filter { it.isNotBlank() }.joinToString(" - ")

        serverSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position != currentIndex && position in streams.indices) {
                    currentIndex = position
                    playStream(streams[position])
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        loadStreams()
    }

    private fun loadStreams() {
        loading.visibility = View.VISIBLE
        statusText.text = "Mencari sumber video..."
        lifecycleScope.launch {
            try {
                val found = withContext(Dispatchers.IO) { Repo.streams(sourceId, episodeUrl) }
                streams = found
                if (streams.isEmpty()) {
                    statusText.text = "Tidak ada sumber video ditemukan."
                    Toast.makeText(this@PlaybackActivity, "Tidak ada sumber video ditemukan", Toast.LENGTH_LONG).show()
                    return@launch
                }
                val labels = streams.map { s ->
                    val host = try { java.net.URI(s.url).host?.removePrefix("www.") ?: s.server } catch (_: Exception) { s.server }
                    listOf(s.server.ifBlank { host }, s.quality).filter { it.isNotBlank() }.joinToString(" - ")
                }
                val adapter = ArrayAdapter(this@PlaybackActivity, android.R.layout.simple_spinner_item, labels)
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                serverSpinner.adapter = adapter
                serverSpinner.visibility = View.VISIBLE

                // prefer direct (non-embed) first
                val directIdx = streams.indexOfFirst { !it.isEmbed }
                if (directIdx >= 0) {
                    currentIndex = directIdx
                    serverSpinner.setSelection(directIdx)
                    playStream(streams[directIdx])
                } else {
                    // open embed in web player
                    currentIndex = 0
                    playStream(streams[0])
                }
            } catch (e: Exception) {
                statusText.text = "Gagal memuat stream: ${e.message}"
                Toast.makeText(this@PlaybackActivity, "Gagal: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                loading.visibility = View.GONE
            }
        }
    }

    private fun playStream(link: StreamLink) {
        if (link.isEmbed) {
            statusText.text = "Membuka pemutar embed (${link.server})..."
            openWebPlayer(link.url)
            return
        }
        statusText.text = "Memutar: ${link.server} ${link.quality}"
        releasePlayer()
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(Net.UA)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(link.headers.ifEmpty { mapOf("Referer" to episodeUrl) })

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(link.url))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(titleText.text.toString()).build())
            .build()

        val mediaSource = if (link.url.contains(".m3u8", true)) {
            HlsMediaSource.Factory(httpFactory).createMediaSource(mediaItem)
        } else {
            ProgressiveMediaSource.Factory(httpFactory).createMediaSource(mediaItem)
        }

        val exo = ExoPlayer.Builder(this).build()
        playerView.player = exo
        exo.setMediaSource(mediaSource)
        exo.prepare()
        exo.playWhenReady = true
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                statusText.text = "Gagal putar: ${error.errorCodeName}. Coba server lain."
                // try next
                val next = (currentIndex + 1)
                if (next < streams.size) {
                    Toast.makeText(this@PlaybackActivity, "Coba server lain...", Toast.LENGTH_SHORT).show()
                    currentIndex = next
                    serverSpinner.setSelection(next)
                    playStream(streams[next])
                } else {
                    // fallback to webview for the original embed if any
                    val embed = streams.firstOrNull { it.isEmbed }
                    if (embed != null) openWebPlayer(embed.url)
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    statusText.text = "Memutar"
                    loading.visibility = View.GONE
                } else if (playbackState == Player.STATE_BUFFERING) {
                    loading.visibility = View.VISIBLE
                }
            }
        })
        player = exo
    }

    private fun openWebPlayer(url: String) {
        val i = Intent(this, WebPlayerActivity::class.java)
        i.putExtra("url", url)
        i.putExtra("title", titleText.text.toString())
        i.putExtra("referer", episodeUrl)
        startActivity(i)
    }

    override fun onDispatchKeyEvent(event: KeyEvent): Boolean {
        // Let D-pad center/media play-pause work naturally; map menu to toggle server spinner
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_MENU) {
            if (serverSpinner.visibility == View.VISIBLE) {
                serverSpinner.performClick()
                return true
            }
        }
        return super.onDispatchKeyEvent(event)
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        releasePlayer()
    }
}
