-- Runs once, when the database has no achievement tables yet. After that the database is the only place for them:
-- changing this file does nothing to a network that already has the tables.
-- Every statement ends with a semicolon at the end of its line, and can run again if the first time was cut off.

CREATE TABLE IF NOT EXISTS matocore_achievement_categories (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  position INT NOT NULL DEFAULT 0 COMMENT 'Order in the menu, which has room for 7',
  icon VARCHAR(64) NOT NULL COMMENT 'An item',
  name VARCHAR(64) NOT NULL,
  description VARCHAR(255) NOT NULL DEFAULT ''
) DEFAULT CHARSET = utf8mb4;

INSERT IGNORE INTO matocore_achievement_categories (id, position, icon, name, description) VALUES
  ('kusitaisto', 1, 'water_bucket', 'Kusitaisto', 'Kusitaiston saavutukset.'),
  ('ruudukkotaisto', 2, 'iron_sword', 'Ruudukkotaisto', 'Ruudukkotaiston saavutukset.'),
  ('special', 3, 'amethyst_shard', 'Erikoiset', 'Arvoista ja erityisistä hetkistä.'),
  ('other', 4, 'grass_block', 'Muut', 'Kaikki muut saavutukset.');

CREATE TABLE IF NOT EXISTS matocore_achievements (
  id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT 'a-z, 0-9, - and _. Players keep what they have as long as it stays the same',
  category VARCHAR(64) NOT NULL,
  position INT NOT NULL DEFAULT 0 COMMENT 'Order in the category',
  icon VARCHAR(64) NOT NULL COMMENT 'An item',
  title VARCHAR(64) NOT NULL COMMENT '20 characters at most, or the pop-up wraps it',
  description VARCHAR(255) NOT NULL DEFAULT '' COMMENT 'What to do',
  rarity ENUM('task', 'goal', 'challenge') NOT NULL DEFAULT 'task' COMMENT 'goal and challenge are told to everyone on the server',
  ranks VARCHAR(255) NULL COMMENT 'For having one of these LuckPerms groups, with commas between them. Lost with the group',
  joined_before DATE NULL COMMENT 'Given for coming to the lobby the first time before this day',
  FOREIGN KEY (category) REFERENCES matocore_achievement_categories (id) ON UPDATE CASCADE
) DEFAULT CHARSET = utf8mb4;

INSERT IGNORE INTO matocore_achievements (id, category, position, icon, title, description, ranks, joined_before) VALUES
  ('staff', 'special', 1, 'mace', 'Ylläpitäjä', 'Kuulu ylläpitoon', 'siivooja,jumala', NULL),
  ('media', 'special', 2, 'jukebox', 'Media', 'Hanki Feimi-arvo', 'feimi', NULL),
  ('supporter', 'special', 3, 'heart_of_the_sea', 'Tukija', 'Hanki Mato- tai Matopylly-arvo', 'mato,matopylly', NULL),
  ('beta-tester', 'special', 4, 'brush', 'Betatestaaja', 'Liity palvelimelle ennen vuotta 2027', NULL, '2027-01-01');
