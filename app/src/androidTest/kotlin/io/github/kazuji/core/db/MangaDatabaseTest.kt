package io.github.kazuji.core.db

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kazuji.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MangaDatabaseTest {

	private val instrumentation = InstrumentationRegistry.getInstrumentation()
	private val context = instrumentation.targetContext
	private val migrations = getDatabaseMigrations(context)

	@Test
	fun versions() {
		val steps = migrations.map { it.startVersion to it.endVersion }
		val (upgrades, downgrades) = steps.partition { (from, to) -> from < to }
		assertEquals((1 until DATABASE_VERSION).map { it to it + 1 }, upgrades.sortedBy { it.first })
		assertEquals(listOf(24 to 23), downgrades)
	}

	@Test
	fun migrateAll() {
		// Only the current Room schema is generated in a clean checkout. Start with the original
		// SQLite tables and let Room select the upgrade path and validate the resulting schema.
		val name = "migration-${UUID.randomUUID()}.db"
		try {
			val schema = instrumentation.context.assets.open("db/version-1.sql").bufferedReader().use { it.readText() }
			context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
				schema.split(';').filter { it.isNotBlank() }.forEach { db.execSQL(it) }
				db.version = 1
			}
			val room = Room.databaseBuilder(context, MangaDatabase::class.java, name)
				.addMigrations(*migrations)
				.build()
			try {
				val db = room.openHelper.writableDatabase
				assertEquals(DATABASE_VERSION, db.version)
				db.query(
					"SELECT chapter_id, page, source, category_id FROM history " +
						"JOIN manga USING (manga_id) JOIN favourites USING (manga_id) WHERE manga_id = 1",
				).use { row ->
					assertEquals(1, row.count)
					assertTrue(row.moveToFirst())
					assertEquals(29L, row.getLong(0))
					assertEquals(13, row.getInt(1))
					assertEquals("MANGADEX", row.getString(2))
					assertEquals(2L, row.getLong(3))
				}
			} finally {
				room.close()
			}
		} finally {
			context.deleteDatabase(name)
		}
	}

	@Test
	fun prePopulate() {
		val room = Room.inMemoryDatabaseBuilder(context, MangaDatabase::class.java)
			.addCallback(DatabasePrePopulateCallback(context.resources))
			.build()
		try {
			room.openHelper.writableDatabase.query("SELECT title FROM favourite_categories").use { rows ->
				assertEquals(1, rows.count)
				assertTrue(rows.moveToFirst())
				assertEquals(context.getString(R.string.read_later), rows.getString(0))
			}
		} finally {
			room.close()
		}
	}
}
