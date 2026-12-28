package io.github.kazuji.core.parser

import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import io.github.kazuji.core.model.MangaSource
import javax.inject.Inject

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class BundledParsersDeviceTest {

	@get:Rule
	val hiltRule = HiltAndroidRule(this)

	@Inject
	lateinit var context: MangaLoaderContext

	@Test
	fun canCreateTheForkAndUpstreamParsersByTheirStoredNames() {
		hiltRule.inject()
		val names = listOf(
			"MANGALIVRE", "NEXUSMANGAS_PTBR", "MANGACLUB_PTBR", "MANGANEX_PT", "LEITORDEMANGA",
			"MANGASBRASUKAS", "MAIDSCAN", "YURIONAIR", "NOVELCOOL_PTBR", "QTOON_PTBR",
			"XCOMIC_PT", "XCOMIC_PT_BR", "MANGADEX",
		)
		for (name in names) {
			val source = checkNotNull(context.parsers.findSource(name)) { "Missing source: $name" }
			assertSame(name, source, MangaSource(name))
			assertEquals(name, source, context.newParserInstance(source).source)
		}
	}
}
