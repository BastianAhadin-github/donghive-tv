package com.donghive.tv.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import androidx.leanback.widget.*
import androidx.lifecycle.lifecycleScope
import com.donghive.tv.R
import com.donghive.tv.data.Anime
import com.donghive.tv.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.EditText
import android.widget.ImageButton
import android.view.inputmethod.EditorInfo
import android.widget.Toast

class SearchActivity : FragmentActivity() {
    private lateinit var input: EditText
    private lateinit var btn: ImageButton
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var fragment: SearchRowsFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)
        input = findViewById(R.id.search_input)
        btn = findViewById(R.id.search_btn)
        progress = findViewById(R.id.search_progress)
        status = findViewById(R.id.search_status)

        fragment = SearchRowsFragment()
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction().replace(R.id.search_rows, fragment).commitNow()
        }

        btn.setOnClickListener { doSearch() }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) { doSearch(); true } else false
        }
        input.requestFocus()
    }

    private fun doSearch() {
        val q = input.text?.toString()?.trim().orEmpty()
        if (q.length < 2) { Toast.makeText(this, "Ketik minimal 2 huruf", Toast.LENGTH_SHORT).show(); return }
        progress.visibility = View.VISIBLE
        status.text = "Mencari \"$q\"..."
        lifecycleScope.launch {
            val rows = withContext(Dispatchers.IO) { Repo.searchAll(q) }
            fragment.showResults(rows)
            progress.visibility = View.GONE
            status.text = if (rows.isEmpty()) "Tidak ada hasil untuk \"$q\"" else "Hasil untuk \"$q\""
        }
    }
}

class SearchRowsFragment : androidx.leanback.app.RowsSupportFragment() {
    private val rowsAdapter = ArrayObjectAdapter(ListRowPresenter())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = rowsAdapter
        onItemViewClickedListener = OnItemViewClickedListener { _, item, _, _ ->
            if (item is Anime) {
                val i = Intent(requireContext(), DetailsActivity::class.java)
                i.putExtra("anime", item)
                val srcId = Repo.sources.firstOrNull { it.label == item.source }?.id ?: Repo.sources.first().id
                i.putExtra("sourceId", srcId)
                startActivity(i)
            }
        }
    }

    fun showResults(results: List<Pair<com.donghive.tv.data.source.AnimeSource, List<Anime>>>) {
        rowsAdapter.clear()
        val cardPresenter = CardPresenter()
        for ((src, list) in results) {
            val listRowAdapter = ArrayObjectAdapter(cardPresenter)
            list.forEach { listRowAdapter.add(it) }
            rowsAdapter.add(ListRow(HeaderItem(src.label), listRowAdapter))
        }
    }
}
