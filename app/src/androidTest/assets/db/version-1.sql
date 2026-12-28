-- Room version 1 from commit 1a93cc228d, before the first foreign-key migration.
CREATE TABLE manga (
    manga_id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL, alt_title TEXT,
    url TEXT NOT NULL, rating REAL NOT NULL, cover_url TEXT NOT NULL,
    large_cover_url TEXT, state TEXT, author TEXT, source TEXT NOT NULL
);
CREATE TABLE tags (
    tag_id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL, key TEXT NOT NULL, source TEXT NOT NULL
);
CREATE TABLE manga_tags (
    manga_id INTEGER NOT NULL, tag_id INTEGER NOT NULL, PRIMARY KEY (manga_id, tag_id)
);
CREATE TABLE history (
    manga_id INTEGER NOT NULL PRIMARY KEY, created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL, chapter_id INTEGER NOT NULL, page INTEGER NOT NULL
);
CREATE TABLE favourite_categories (
    category_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, created_at INTEGER NOT NULL, title TEXT NOT NULL
);
CREATE TABLE favourites (
    manga_id INTEGER NOT NULL, category_id INTEGER NOT NULL, created_at INTEGER NOT NULL,
    PRIMARY KEY (manga_id, category_id)
);
CREATE TABLE preferences (manga_id INTEGER NOT NULL PRIMARY KEY, mode INTEGER NOT NULL);

INSERT INTO manga (manga_id, title, url, rating, cover_url, source)
VALUES (1, 'Migration test', '/title/1', -1, '/cover/1', 'MANGADEX');
INSERT INTO history VALUES (1, 100, 200, 29, 13);
INSERT INTO favourite_categories VALUES (2, 100, 'My favourites');
INSERT INTO favourites VALUES (1, 2, 100);
