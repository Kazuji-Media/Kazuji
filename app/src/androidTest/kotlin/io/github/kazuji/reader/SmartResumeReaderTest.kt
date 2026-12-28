package io.github.kazuji.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.lifecycle.ViewModelProvider
import androidx.preference.PreferenceManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.viewpager2.widget.ViewPager2
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import io.github.kazuji.R
import io.github.kazuji.SampleData
import io.github.kazuji.core.MangaDatabaseModule
import io.github.kazuji.core.cache.MemoryContentCache
import io.github.kazuji.core.cache.SafeDeferred
import io.github.kazuji.core.db.MangaDatabase
import io.github.kazuji.core.model.LocalMangaSource
import io.github.kazuji.core.model.TestMangaSource
import io.github.kazuji.core.nav.ReaderIntent
import io.github.kazuji.core.parser.MangaDataRepository
import io.github.kazuji.core.prefs.AppSettings
import io.github.kazuji.core.prefs.ReaderMode
import io.github.kazuji.core.util.ext.findCurrentViewHolder
import io.github.kazuji.history.data.HistoryRepository
import io.github.kazuji.reader.ui.ReaderActivity
import io.github.kazuji.reader.ui.ReaderState
import io.github.kazuji.reader.ui.ReaderViewModel
import io.github.kazuji.reader.ui.pager.BasePageHolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.koitharu.kotatsu.parsers.model.ContentRating
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaPage
import java.io.File
import javax.inject.Inject

/** Exercise the actual Activity/ViewModel/history path with cached metadata and local test images. */
@HiltAndroidTest
@UninstallModules(MangaDatabaseModule::class)
@RunWith(AndroidJUnit4::class)
class SmartResumeReaderTest {
    @BindValue @JvmField val database: MangaDatabase = createReaderTestDatabase()
    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1) val preferences: TestRule = ReaderPreferencesRule(
        AppSettings.KEY_SMART_RESUME, AppSettings.KEY_SMART_RESUME_MODE,
        AppSettings.KEY_SMART_RESUME_PERCENTAGE, AppSettings.KEY_SMART_RESUME_WAIT,
    )
    @Inject lateinit var cache: MemoryContentCache
    @Inject lateinit var data: MangaDataRepository
    @Inject lateinit var history: HistoryRepository
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @After
    fun closeDatabase() = database.close()

    @Before
    fun setUp() {
        initializeReaderTestWorkManager(context)
        hiltRule.inject()
        cache.clear(TestMangaSource)
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(AppSettings.KEY_SMART_RESUME, true)
            .putString(AppSettings.KEY_SMART_RESUME_MODE, "PERCENTAGE")
            .putString(AppSettings.KEY_SMART_RESUME_PERCENTAGE, "90")
            .putBoolean(AppSettings.KEY_SMART_RESUME_WAIT, false)
            .commit()
    }

    @Test
    fun cachedResumeInStandardAndWebtoonReaders() = runBlocking {
        for (mode in listOf(ReaderMode.STANDARD, ReaderMode.WEBTOON)) {
            val fixture = fixture(mode, cachedSuccessor = true)
            launch(fixture).use { scenario ->
                val model = model(scenario)
                awaitChapter(model, 30)
                if (mode == ReaderMode.STANDARD) assertEquals(0, model.readingState.value?.page)
                assertEquals(mode, model.readerMode.value)
                assertEquals(30L, history.getOne(fixture.updated)?.chapterId)
                delay(1000)
                screenshot("smart-resume-${mode.name.lowercase()}")
            }
        }
    }

    @Test
    fun cachedModeDoesNotJumpWhenDetailsArriveLater() = runBlocking {
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = false, deferUpdate = true)
        launch(fixture).use { scenario ->
            val model = model(scenario)
            awaitChapter(model, 29)
            fixture.update.complete(Result.success(fixture.updated))
            withTimeout(30_000) { model.mangaDetails.first { it?.isLoaded == true } }
            assertEquals(29L, model.readingState.value?.chapterId)
        }
    }

    @Test
    fun waitingDefersContentAndHistoryUntilUpdate() = runBlocking {
        setWaiting()
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = false, deferUpdate = true)
        launch(fixture).use { scenario ->
            val model = model(scenario)
            withTimeout(30_000) { model.readerMode.first { it != null } }
            assertNull(model.readingState.value)
            assertTrue(model.content.value.pages.isEmpty())
            assertEquals(29, history.getOne(fixture.saved)?.chaptersCount)
            fixture.update.complete(Result.success(fixture.updated))
            awaitChapter(model, 30)
            assertEquals(30L, history.getOne(fixture.updated)?.chapterId)
        }
    }

    @Test
    fun renumberedChapterWithoutASuccessorKeepsItsPageAndHistory() = runBlocking {
        setWaiting()
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = false, deferUpdate = true)
        val refreshed = fixture.saved.copy(
            chapters = checkNotNull(fixture.saved.chapters).map { it.copy(id = it.id + 100) },
        )
        launch(fixture).use { scenario ->
            val model = model(scenario)
            withTimeout(30_000) { model.readerMode.first { it != null } }
            fixture.update.complete(Result.success(refreshed))
            awaitChapter(model, 129)
            assertEquals(13, model.readingState.value?.page)
            val saved = checkNotNull(history.getOne(refreshed))
            assertEquals(129L, saved.chapterId)
            assertEquals(13, saved.page)
            assertTrue(saved.percent in 0.99f..1f)
        }
    }

    @Test
    fun timeoutResumesSavedChapterAndIgnoresLateSuccessor() = runBlocking {
        setWaiting()
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = false, deferUpdate = true)
        launch(fixture).use { scenario ->
            val model = model(scenario)
            awaitChapter(model, 29)
            assertEquals(13, model.readingState.value?.page)
            fixture.update.complete(Result.success(fixture.updated))
            withTimeout(30_000) { model.mangaDetails.first { it?.isLoaded == true } }
            assertEquals(29L, model.readingState.value?.chapterId)
        }
    }

    @Test
    fun timeoutUsesChapterListStoredMeanwhile() = runBlocking {
        setWaiting()
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = false, deferUpdate = true)
        launch(fixture).use { scenario ->
            val model = model(scenario)
            withTimeout(30_000) { model.readerMode.first { it != null } }
            data.storeManga(fixture.updated, replaceExisting = true)
            awaitChapter(model, 30)
        }
    }

    @Test
    fun failedUpdateReleasesSavedChapter() = runBlocking {
        setWaiting()
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = false, deferUpdate = true)
        launch(fixture).use { scenario ->
            val model = model(scenario)
            withTimeout(30_000) { model.readerMode.first { it != null } }
            fixture.update.complete(Result.failure(IllegalStateException("Test update failed")))
            awaitChapter(model, 29)
            assertEquals(13, model.readingState.value?.page)
        }
    }

    @Test
    fun explicitPositionAndActivityRecreationStayExact() = runBlocking {
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = true)
        val requested = ReaderState(29, 13, 0)
        launch(fixture, requested).use { scenario ->
            awaitChapter(model(scenario), 29)
            scenario.recreate()
            assertPagerPosition(scenario, requested)
            if (InstrumentationRegistry.getArguments().getString("captureReader") == "1") {
                delay(1500)
                assertPagerPosition(scenario, requested)
                screenshot("smart-resume-recreated")
            }
        }
    }

    @Test
    fun prependingAPreviousChapterKeepsTheVisiblePageAcrossRecreation() = runBlocking {
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = true)
        val requested = ReaderState(29, 0, 0)
        launch(fixture, requested).use { scenario ->
            withTimeout(30_000) {
                model(scenario).content.first { it.pages.firstOrNull()?.chapterId == 28L }
            }
            assertPagerPosition(scenario, requested)
            scenario.recreate()
            assertPagerPosition(scenario, requested)
        }
    }

    @Test
    fun incognitoResumeDoesNotWriteHistory() = runBlocking {
        val fixture = fixture(ReaderMode.STANDARD, cachedSuccessor = true)
        launch(fixture, incognito = true).use { scenario ->
            awaitChapter(model(scenario), 30)
            assertEquals(29L, history.getOne(fixture.updated)?.chapterId)
        }
    }

    private fun setWaiting() {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(AppSettings.KEY_SMART_RESUME_WAIT, true).commit()
    }

    private suspend fun fixture(mode: ReaderMode, cachedSuccessor: Boolean, deferUpdate: Boolean = false): Fixture {
        val id = -System.nanoTime()
        val chapters = (1L..30L).map { chapterId ->
            MangaChapter(
                id = chapterId, title = "Chapter $chapterId", number = chapterId.toFloat(), volume = 0,
                url = "https://example.invalid/$id/$chapterId", uploadDate = 0,
                scanlator = null, branch = null, source = TestMangaSource,
            )
        }
        // Include the previous chapter for normal backward metadata loading near the boundary.
        for (chapter in chapters.takeLast(3)) {
            val pages = (1..15).map { pageNumber ->
                val image = File(context.cacheDir, "reader-test-${chapter.id}-$pageNumber.png")
                val bitmap = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(if (chapter.id == 30L) Color.rgb(205, 235, 220) else Color.rgb(220, 225, 245))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 38f }
                canvas.drawText("Chapter ${chapter.id} / Page $pageNumber", 30f, 100f, paint)
                image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
                MangaPage(chapter.id * 100 + pageNumber, image.toURI().toString(), null, LocalMangaSource)
            }
            cache.putPages(TestMangaSource, chapter.url, SafeDeferred(CompletableDeferred(Result.success(pages))))
        }
        val updated = SampleData.mangaDetails.copy(
            id = id, title = "Reader resume test", source = TestMangaSource,
            url = "https://example.invalid/$id", publicUrl = "https://example.invalid/$id",
            chapters = chapters, tags = emptySet(), contentRating = ContentRating.SAFE,
            description = null, coverUrl = "", largeCoverUrl = null,
        )
        val saved = updated.copy(chapters = chapters.take(29))
        history.addOrUpdate(saved, 29, 13, 0, 1f, force = true)
        data.saveReaderMode(saved, mode)
        if (cachedSuccessor) data.storeManga(updated, replaceExisting = true)
        val update = CompletableDeferred<Result<Manga>>()
        if (!deferUpdate) update.complete(Result.success(updated))
        cache.putDetails(TestMangaSource, updated.url, SafeDeferred(update))
        return Fixture(saved, updated, update)
    }

    private fun launch(fixture: Fixture, state: ReaderState? = null, incognito: Boolean = false): ActivityScenario<ReaderActivity> {
        val builder = ReaderIntent.Builder(context).mangaId(fixture.saved.id)
        if (state != null) builder.state(state)
        if (incognito) builder.incognito()
        return ActivityScenario.launch(builder.build().intent)
    }

    private fun model(scenario: ActivityScenario<ReaderActivity>): ReaderViewModel {
        lateinit var model: ReaderViewModel
        scenario.onActivity { model = ViewModelProvider(it)[ReaderViewModel::class.java] }
        return model
    }

    private suspend fun awaitChapter(model: ReaderViewModel, id: Long) {
        withTimeout(30_000) {
            combine(model.content, model.readingState) { content, state ->
                state?.chapterId == id && content.pages.any { it.chapterId == id }
            }.first { it }
        }
    }

    private suspend fun assertPagerPosition(scenario: ActivityScenario<ReaderActivity>, expected: ReaderState) {
        val model = model(scenario)
        var visible: ReaderState? = null
        withTimeoutOrNull(10_000) {
            do {
                delay(50)
                scenario.onActivity { activity ->
                    val pager = activity.findViewById<ViewPager2>(R.id.pager)
                    visible = if (pager != null && pager.isLaidOut && !pager.isLayoutRequested &&
                        pager.scrollState == ViewPager2.SCROLL_STATE_IDLE &&
                        pager.adapter?.itemCount == model.content.value.pages.size
                    ) {
                        val page = (pager.findCurrentViewHolder() as? BasePageHolder<*>)?.boundData
                        page?.let { ReaderState(it.chapterId, it.index, 0) }
                    } else null
                }
            } while (visible != expected || model.readingState.value != expected)
        }
        assertEquals("Visible pager selection", expected, visible)
        assertEquals("Saved reader selection", expected, model.readingState.value)
    }

    private fun screenshot(name: String) {
        val image = instrumentation.uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir(null), "$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }

    private data class Fixture(val saved: Manga, val updated: Manga, val update: CompletableDeferred<Result<Manga>>)
}
