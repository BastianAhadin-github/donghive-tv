package com.donghive.tv.ui

import android.view.ViewGroup
import android.widget.ImageView
import androidx.leanback.widget.ImageCardView
import androidx.leanback.widget.Presenter
import com.donghive.tv.R
import com.donghive.tv.data.Anime
import com.donghive.tv.data.Repo

class CardPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val card = ImageCardView(parent.context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setMainImageDimensions(220, 320)
        }
        return ViewHolder(card)
    }

    override fun onBindViewHolder(viewHolder: Presenter.ViewHolder, item: Any?) {
        val anime = item as? Anime ?: return
        val card = viewHolder.view as ImageCardView
        card.titleText = anime.title
        card.contentText = listOf(anime.episode, anime.source).filter { it.isNotBlank() }.joinToString(" ? ")
        card.mainImageView?.let { imageView ->
            if (anime.poster.isNotBlank()) {
                val referer = Repo.sources.firstOrNull { it.label == anime.source }?.baseUrl.orEmpty()
                ImageLoader.load(imageView, anime.poster, referer)
            } else {
                card.mainImage = null
            }
        }
    }

    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) {
        val card = viewHolder.view as ImageCardView
        card.mainImage = null
        card.mainImageView?.let { ImageLoader.clear(it) }
    }
}
