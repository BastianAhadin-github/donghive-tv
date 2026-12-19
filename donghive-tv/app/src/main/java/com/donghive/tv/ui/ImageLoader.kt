package com.donghive.tv.ui

import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.donghive.tv.data.Net

object ImageLoader {
    fun load(view: ImageView, url: String, referer: String) {
        if (url.isBlank()) return
        val glideUrl = GlideUrl(url, LazyHeaders.Builder()
            .addHeader("Referer", referer.ifBlank { "https://anichin.moe/" })
            .addHeader("User-Agent", Net.UA)
            .build())
        Glide.with(view.context)
            .load(glideUrl)
            .centerCrop()
            .into(view)
    }

    fun clear(view: ImageView) = Glide.with(view.context).clear(view)
}
