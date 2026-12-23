package com.ivankovalskyi.tarai.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.ivankovalskyi.tarai.data.AppState
import com.ivankovalskyi.tarai.data.HistoryDatabase
import com.ivankovalskyi.tarai.data.PreferencesStore
import com.ivankovalskyi.tarai.domain.Deck
import com.ivankovalskyi.tarai.service.DemoInterpretationService
import com.ivankovalskyi.tarai.service.InterpretationService
import com.ivankovalskyi.tarai.service.PurchaseService
import com.ivankovalskyi.tarai.service.RemoteInterpretationService
import com.ivankovalskyi.tarai.service.SoundService
import com.ivankovalskyi.tarai.ui.CardImages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TaroshiApp : Application() {
    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        // Only when a screen appears: the reminder also starts this process, silently.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = container.sounds.setForeground(true)
            override fun onStop(owner: LifecycleOwner) = container.sounds.setForeground(false)
        })
    }
}

/** Everything that lives as long as the app. Created piece by piece, on first use. */
class AppContainer(context: Context) {
    val config = AppConfig.fromBuild()

    /** For work that must outlive a screen, like saving a finished reading. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val appState by lazy {
        AppState(PreferencesStore(context.getSharedPreferences("app_state", Context.MODE_PRIVATE)))
    }

    /** Missing content is a build error, so crashing loudly is right. */
    val deck by lazy {
        fun read(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
        Deck.parse(read("deck.json"), read("spreads.json"))
    }

    val images by lazy { CardImages(context.assets) }
    val sounds by lazy { SoundService(context, scope).also { it.setMusic(appState.musicEnabled) } }
    val history by lazy { HistoryDatabase.open(context).readings() }

    val purchases by lazy {
        PurchaseService(context, config, appState).also { scope.launch { it.refresh() } }
    }

    val interpreter: InterpretationService by lazy {
        val url = config.readingFunctionURL
        val key = config.supabaseAnonKey
        if (url != null && key != null) RemoteInterpretationService(url, key) else DemoInterpretationService()
    }
}

val Context.container: AppContainer get() = (applicationContext as TaroshiApp).container
