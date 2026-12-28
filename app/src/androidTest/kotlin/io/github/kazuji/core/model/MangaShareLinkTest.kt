package io.github.kazuji.core.model

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import io.github.kazuji.SampleData
import io.github.kazuji.details.ui.DetailsActivity

@RunWith(AndroidJUnit4::class)
class MangaShareLinkTest {

	@Test
	fun sharedMangaOpensInDetailsAndPreservesQueryValues() {
		val manga = SampleData.manga.copy(
			title = "Café & Chá + #1",
			url = "/title/abc?lang=pt-br&page=2#top",
		)
		val link = manga.appUrl
		assertEquals("https://kazuji-media.github.io/manga/", link.buildUpon().clearQuery().build().toString())
		assertEquals(manga.source.name, link.getQueryParameter("source"))
		assertEquals(manga.title, link.getQueryParameter("name"))
		assertEquals(manga.url, link.getQueryParameter("url"))
		assertEquals(DetailsActivity::class.java.name, resolveActivity(link))
	}

	@Test
	fun routesSharePagesAndAppButtonToDetails() {
		val details = DetailsActivity::class.java.name
		assertEquals(details, resolveActivity("https://kazuji-media.github.io/manga".toUri()))
		assertEquals(details, resolveActivity("https://kazuji-reader.github.io/manga".toUri()))
		assertEquals(details, resolveActivity("kazuji://manga?source=TEST&name=Example".toUri()))
		assertNull(resolveActivity("https://kazuji-media.github.io/manga/other".toUri()))
	}

	private fun resolveActivity(link: Uri): String? {
		val context = InstrumentationRegistry.getInstrumentation().targetContext
		val intent = Intent(Intent.ACTION_VIEW, link)
			.addCategory(Intent.CATEGORY_BROWSABLE)
			.setPackage(context.packageName)
		return intent.resolveActivity(context.packageManager)?.className
	}
}
