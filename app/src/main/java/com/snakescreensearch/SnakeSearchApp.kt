package com.snakescreensearch

import android.app.Application
import com.snakescreensearch.search.SearchClient

class SnakeSearchApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SearchClient.init(this)
    }
}