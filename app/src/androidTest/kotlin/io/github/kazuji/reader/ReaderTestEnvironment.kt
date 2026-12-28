package io.github.kazuji.reader

import android.content.Context
import androidx.preference.PreferenceManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.WorkManager
import org.junit.rules.ExternalResource

/** HiltTestApplication does not implement the production application's WorkManager configuration. */
internal fun initializeReaderTestWorkManager(context: Context) {
    try {
        WorkManager.getInstance(context)
    } catch (_: IllegalStateException) {
        WorkManager.initialize(context, Configuration.Builder().build())
    }
}

/** Restore only the switches and list preferences overridden by the reader scenario. */
internal class ReaderPreferencesRule(private vararg val keys: String) : ExternalResource() {
    private val preferences by lazy {
        PreferenceManager.getDefaultSharedPreferences(InstrumentationRegistry.getInstrumentation().targetContext)
    }
    private lateinit var previous: Map<String, *>

    override fun before() {
        previous = preferences.all.filterKeys { it in keys }
    }

    override fun after() {
        val editor = preferences.edit()
        for (key in keys) {
            when (val value = previous[key]) {
                null -> editor.remove(key)
                is Boolean -> editor.putBoolean(key, value)
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                else -> error("Unexpected stored preference type for $key")
            }
        }
        check(editor.commit())
    }
}
