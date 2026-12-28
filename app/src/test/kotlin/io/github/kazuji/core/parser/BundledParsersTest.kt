package io.github.kazuji.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.parsers.ParsersApi
import org.koitharu.kotatsu.parsers.model.ContentType
import io.github.kazuji.core.model.AnonymousMangaSource
import io.github.kazuji.core.model.LocalMangaSource
import io.github.kazuji.core.model.MangaSource
import io.github.kazuji.core.model.UnknownMangaSource

class BundledParsersTest {

	@Test
	fun storedNamesAndShareLinksResolveToTheBundledSources() {
		val sources = bundledParsers.sources
		assertEquals(ParsersApi.VERSION, bundledParsers.apiVersion)
		assertEquals(sources.size, sources.map { it.name }.toSet().size)
		for (source in sources) {
			assertSame(source.name, source, MangaSource(source.name))
		}
	}

	@Test
	fun mangaCatalogueKeepsBrazilianSourcesAndSkipsTextOnlyAndBrokenParsers() {
		val sources = bundledParsers.imageSources()
		assertTrue(sources.any { it.name == "NEXUSMANGAS_PTBR" })
		assertTrue(sources.any { it.name == "MANGADEX" })
		assertTrue(sources.none { it.isBroken || it.contentType == ContentType.NOVEL || it.contentType == ContentType.BOOK })
	}

	@Test
	fun nonParserSourcesKeepTheirOwnRegistration() {
		assertSame(LocalMangaSource, MangaSource("LOCAL"))
		assertSame(UnknownMangaSource, MangaSource("REMOVED_KAZUJI_TEST_SOURCE"))
		assertTrue(MangaSource("mihon:example") is AnonymousMangaSource)
	}
}
