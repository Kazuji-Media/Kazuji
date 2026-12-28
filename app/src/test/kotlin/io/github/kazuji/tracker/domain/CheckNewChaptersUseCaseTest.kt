package io.github.kazuji.tracker.domain

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import io.github.kazuji.core.model.MangaHistory
import io.github.kazuji.core.model.TestMangaSource
import io.github.kazuji.core.parser.MangaRepository
import io.github.kazuji.history.data.HistoryRepository
import io.github.kazuji.local.data.LocalMangaRepository
import io.github.kazuji.tracker.domain.model.MangaTracking
import io.github.kazuji.tracker.domain.model.MangaUpdates
import java.time.Instant

class CheckNewChaptersUseCaseTest {

	private val repository = mock(TrackingRepository::class.java)
	private val history = mock(HistoryRepository::class.java)
	private val check = CheckNewChaptersUseCase(
		repository, history, mock(MangaRepository.Factory::class.java), mock(LocalMangaRepository::class.java),
	)

	@Test
	fun backdatedReleaseAfterKnownChapterIsStillNew() = runTest {
		val updates = checkUpdates(lastId = 2, readId = 1, dates = listOf(1L, 2L, 3L))
		assertTrue(updates.isAnchoredOnTrack)
		assertEquals(listOf(3L), updates.newChapters.map { it.id })
	}

	@Test
	fun openingAChapterBetweenChecksDoesNotHideLaterReleases() = runTest {
		val updates = checkUpdates(lastId = 1, readId = 3, dates = listOf(0L, 0L, 0L, 0L))
		assertEquals(listOf(4L), updates.newChapters.map { it.id })
	}

	@Test
	fun changedIdsUseUploadDateAndSkipAlreadyReadChapters() = runTest {
		val now = System.currentTimeMillis()
		val updates = checkUpdates(
			lastId = 999, readId = 2, dates = listOf(1L, now, 0L, now), lastDate = Instant.ofEpochMilli(100L),
		)
		assertEquals(listOf(4L), updates.newChapters.map { it.id })
	}

	@Test
	fun restoringWithoutAnyBaselineDoesNotReportTheWholeCatalogue() = runTest {
		val updates = checkUpdates(lastId = 0, readId = null, dates = listOf(0L, 0L))
		assertFalse(updates.isValid)
		assertTrue(updates.newChapters.isEmpty())
	}

	@Test
	fun restoredHistoryWithoutATrackSkipsOldBacklog() = runTest {
		val updates = checkUpdates(lastId = 0, readId = 1, dates = listOf(1L, 2L, System.currentTimeMillis()))
		assertEquals(listOf(3L), updates.newChapters.map { it.id })
	}

	private suspend fun checkUpdates(
		lastId: Long,
		readId: Long?,
		dates: List<Long>,
		lastDate: Instant? = null,
	): MangaUpdates.Success {
		val chapters = dates.mapIndexed { index, date ->
			val id = index + 1L
			MangaChapter(
				id = id, title = "Chapter $id", number = id.toFloat(), volume = 0, url = "/$id",
				scanlator = null, uploadDate = date, branch = null, source = TestMangaSource,
			)
		}
		val manga = Manga(
			id = 42, title = "Example", altTitles = emptySet(), url = "/example", publicUrl = "",
			rating = 0f, contentRating = null, coverUrl = "", tags = emptySet(), state = null,
			authors = emptySet(), chapters = chapters, source = TestMangaSource,
		)
		if (readId != null) {
			`when`(history.getOne(manga)).thenReturn(
				MangaHistory(Instant.EPOCH, Instant.EPOCH, readId, 0, 0, 0f, dates.size),
			)
		}
		val updates = check(MangaTracking(manga, lastId, null, lastDate, 0))
		verify(repository).saveUpdates(updates)
		return updates as MangaUpdates.Success
	}
}
