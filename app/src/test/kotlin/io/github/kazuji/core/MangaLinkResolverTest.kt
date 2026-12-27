package io.github.kazuji.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import io.github.kazuji.BuildConfig
import java.net.URI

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
	fun usesPublishedSharePageAndRecognizesItsLinks() {
		val page = URI.create(BuildConfig.MANGA_SHARE_PAGE_URL)
		assertEquals("https://kazuji-media.github.io/manga/", page.toString())
		assertTrue(isMangaAppLinkEndpoint(page.scheme, page.host, page.path.trim('/').split('/')))
	}

	@Test
	fun acceptsPreviousShareLinks() {
		assertTrue(isMangaAppLinkEndpoint("https", "kazuji-reader.github.io", listOf("manga")))
		assertTrue(isMangaAppLinkEndpoint("https", "futonapp.pages.dev", listOf("manga")))
		assertTrue(isMangaAppLinkEndpoint("http", "futon.app", listOf("manga")))
	}

	@Test
	fun rejectsOtherEndpoint() {
		assertFalse(isMangaAppLinkEndpoint("https", "example.com", listOf("manga")))
		assertFalse(isMangaAppLinkEndpoint("https", "kazuji-media.github.io", listOf("manga", "extra")))
		assertFalse(isMangaAppLinkEndpoint("ftp", "kazuji-media.github.io", listOf("manga")))
		assertFalse(isMangaAppLinkEndpoint("https", "kazuji-reader.github.io", listOf("other")))
	}
}
