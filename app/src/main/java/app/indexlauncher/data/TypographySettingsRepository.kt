package app.indexlauncher.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import app.indexlauncher.model.TypographySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-shared preview state keeps Home and Settings in sync, including in multi-window. */
class TypographySettingsRepository(context: Context) {
    private val store = synchronized(Companion) {
        sharedStore ?: Store(context.applicationContext).also { sharedStore = it }
    }
    val settings = store.state.asStateFlow()

    fun setSettings(settings: TypographySettings) = store.set(settings)
    fun flush() = store.flush()
    fun refresh() = store.refresh()

    private class Store(context: Context) {
        private val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        val state = MutableStateFlow(read())
        private val handler = Handler(Looper.getMainLooper())
        private var pending = false
        private val save = Runnable { flush() }
        // Keep a strong reference: SharedPreferences holds listeners weakly.
        private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in KEYS) refresh()
        }

        init {
            prefs.registerOnSharedPreferenceChangeListener(listener)
        }

        @Synchronized fun set(settings: TypographySettings) {
            if (state.value == settings) return
            state.value = settings
            pending = true
            handler.removeCallbacks(save)
            handler.postDelayed(save, 200)
        }

        @Synchronized fun flush() {
            handler.removeCallbacks(save)
            if (!pending) return
            pending = false
            val value = state.value
            prefs.edit()
                .putInt(WEIGHT, value.baseWeight)
                .putInt(ROUNDNESS, value.roundness)
                .putBoolean(AUTOMATIC, value.automaticOpticalSize)
                .putInt(OPTICAL_SIZE, value.opticalSize)
                .apply()
        }

        @Synchronized fun refresh() {
            // A resume/listener callback must not overwrite an unsaved slider preview.
            if (!pending) state.value = read()
        }

        private fun read(): TypographySettings {
            val defaults = TypographySettings.Default
            // Treat wrong-typed or out-of-range preferences as recoverable appearance data.
            val values = prefs.all
            fun int(key: String, fallback: Int) = values[key] as? Int ?: fallback
            return TypographySettings.fromValues(
                int(WEIGHT, defaults.baseWeight),
                int(ROUNDNESS, defaults.roundness),
                values[AUTOMATIC] as? Boolean ?: defaults.automaticOpticalSize,
                int(OPTICAL_SIZE, defaults.opticalSize),
            )
        }
    }

    companion object {
        private const val WEIGHT = "typography_weight"
        private const val ROUNDNESS = "typography_roundness"
        private const val AUTOMATIC = "typography_optical_auto"
        private const val OPTICAL_SIZE = "typography_optical_size"
        private val KEYS = setOf(WEIGHT, ROUNDNESS, AUTOMATIC, OPTICAL_SIZE)
        private var sharedStore: Store? = null
    }
}
