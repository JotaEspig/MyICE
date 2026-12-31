package com.myice

import android.app.Application
import com.myice.data.AppsRepo
import com.myice.data.SettingsRepo
import com.myice.embed.EmbedClient
import kotlinx.coroutines.MainScope
import org.osmdroid.config.Configuration

class MyIceApp : Application() {
    val scope = MainScope()
    lateinit var settings: SettingsRepo
        private set
    lateinit var apps: AppsRepo
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        settings = SettingsRepo(this, scope)
        apps = AppsRepo(this, scope)
        EmbedClient.init(this)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = filesDir
            osmdroidTileCache = cacheDir.resolve("osm")
        }
    }

    companion object {
        lateinit var instance: MyIceApp
            private set
    }
}
