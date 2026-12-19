package com.donghive.tv.ui

import android.view.ViewGroup
import android.widget.ImageView
import androidx.leanback.widget.ImageCardView
import androidx.leanback.widget.Presenter
import com.bumptech.glide.Glide
import com.donghive.tv.R
import com.donghive.tv.data.Anime

class CardPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val card = ImageCardView(parent.context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setMainImageDimensions(220, 320)
        }
        return ViewHolder(card)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
        val anime = item as Anime
        val card = viewHolder.view as ImageCardView
        card.titleText = anime.title
        card.contentText = listOf(anime.episode, anime.source).filter { it.isNotBlank() }.joinToString(" ? ")
        if (anime.poster.isNotBlank()) {
            Glide.with(card.context)
                .load(anime.poster)
                .centerCrop()
                .into(card.mainImageView)
        } else {
            card.mainImage = null
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        val card = viewHolder.view as ImageCardView
        card.mainImage = null
        Glide.with(card.context).clear(card.mainImageView)
    }
}
