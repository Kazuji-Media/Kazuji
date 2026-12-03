package io.github.kazuji.core.parser

import io.github.kazuji.BuildConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaLinkResolverTest {

	@Test
	fun acceptsCustomSchemeMangaHost() {
		assertTrue(isMangaAppLinkEndpoint("kazuji", "manga", emptyList()))
	}

	@Test
	fun rejectsOtherCustomSchemeHost() {
		assertFalse(isMangaAppLinkEndpoint("kazuji", "other", listOf("manga")))
	}

	@Test
	fun acceptsHttpsMangaPath() {
		val pathSegments = BuildConfig.MANGA_WEB_PATH.split('/').filter(String::isNotEmpty)
		assertTrue(isMangaAppLinkEndpoint("https", BuildConfig.MANGA_WEB_HOST, pathSegments))
	}

	@Test
	fun rejectsOtherEndpoint() {
		assertFalse(isMangaAppLinkEndpoint("https", BuildConfig.MANGA_WEB_HOST, listOf("other")))
	}

	@Test
	fun rejectsUnconfiguredWebsiteHost() {
		assertFalse(isMangaAppLinkEndpoint("https", "old.example.com", listOf("manga")))
	}
}
