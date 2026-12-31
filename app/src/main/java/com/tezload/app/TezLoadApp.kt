package com.tezload.app

import android.app.Application
import com.tezload.app.adblock.AdBlockEngine
import com.tezload.app.data.AppSettings
import com.tezload.app.downloader.DownloadDatabase
import com.tezload.app.downloader.MediaSniffer
import com.tezload.app.downloader.MultiThreadDownloadEngine

class TezLoadApp : Application() {
    lateinit var settings: AppSettings
        private set
    lateinit var adBlockEngine: AdBlockEngine
        private set
    lateinit var downloadDatabase: DownloadDatabase
        private set
    lateinit var downloadEngine: MultiThreadDownloadEngine
        private set
    lateinit var mediaSniffer: MediaSniffer
        private set

    override fun onCreate() {
        super.onCreate()
        settings = AppSettings(this)
        adBlockEngine = AdBlockEngine(this, settings)
        downloadDatabase = DownloadDatabase(this)
        downloadEngine = MultiThreadDownloadEngine(this, settings, downloadDatabase)
        mediaSniffer = MediaSniffer()
    }
}
