package com.donghive.tv.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.*
import androidx.lifecycle.lifecycleScope
import com.donghive.tv.R
import com.donghive.tv.data.Anime
import com.donghive.tv.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainFragment : BrowseSupportFragment() {

    private val rowsAdapter = ArrayObjectAdapter(ListRowPresenter())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        title = getString(R.string.app_name)
        headersState = HEADERS_ENABLED
        isHeadersTransitionOnBackEnabled = true
        brandColor = resources.getColor(R.color.bg, null)
        searchAffordanceColor = resources.getColor(R.color.primary, null)

        adapter = rowsAdapter
        setOnSearchClickedListener {
            startActivity(Intent(requireContext(), SearchActivity::class.java))
        }

        onItemViewClickedListener = OnItemViewClickedListener { _, item, _, _ ->
            if (item is Anime) {
                val i = Intent(requireContext(), DetailsActivity::class.java)
                i.putExtra("anime", item)
                i.putExtra("sourceId", itemSourceId(item))
                startActivity(i)
            }
        }

        loadRows()
    }

    private fun itemSourceId(anime: Anime): String {
        return Repo.sources.firstOrNull { it.label == anime.source }?.id ?: Repo.sources.first().id
    }

    private fun loadRows() {
        progressBarManager.show()
        lifecycleScope.launch {
            val rows = withContext(Dispatchers.IO) {
                Repo.sources.map { src ->
                    val list = try { src.home(1) } catch (e: Exception) { emptyList() }
                    src.label to list
                }
            }
            rowsAdapter.clear()
            var hasAny = false
            for ((label, list) in rows) {
                if (list.isEmpty()) continue
                hasAny = true
                val cardPresenter = CardPresenter()
                val listRowAdapter = ArrayObjectAdapter(cardPresenter)
                list.forEach { listRowAdapter.add(it) }
                val header = HeaderItem(label)
                rowsAdapter.add(ListRow(header, listRowAdapter))
            }
            // Add a row with static "sources" info if nothing loaded
            if (!hasAny) {
                Toast.makeText(requireContext(), "Gagal memuat. Cek koneksi internet.", Toast.LENGTH_LONG).show()
            }
            progressBarManager.hide()
        }
    }
}
