package io.github.kazuji.core.parser

import org.koitharu.kotatsu.parsers.DirectParsersAccess
import org.koitharu.kotatsu.parsers.ParsersBundle
import org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
import org.koitharu.kotatsu.parsers.model.ContentType
import org.koitharu.kotatsu.parsers.model.ParserMangaSource

/** Kazuji ships its parser bundle with the APK. Use the same sources for stored names and network requests. */
@OptIn(DirectParsersAccess::class)
internal val bundledParsers: ParsersBundle = ParsersBundleImpl

/** Text-only parsers return HTML pages, which the image reader cannot display. */
internal fun ParsersBundle.imageSources(): Set<ParserMangaSource> = buildSet {
	sources.filterTo(this) {
		!it.isBroken && it.contentType != ContentType.NOVEL && it.contentType != ContentType.BOOK
	}
}
