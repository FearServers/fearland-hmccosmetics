# FearLand fork of HMCCosmetics

Base: upstream `remapped` (2.9.3). Version `2.9.3-fearland.4`. Paper 26.x, HibiscusCommons 0.9.3, Nexo 1.30 items via `nexo:<id>`.

## Changes
- `database-settings.type: postgresql` (HikariCP, `INSERT ... ON CONFLICT DO UPDATE`). Table `cosmeticdatabase(uuid, cosmetics, updated_at)`; the `cosmetics` text keeps the upstream serialization (slot=id[&color]), so formats are unchanged.
- Writes run on one writer thread (ordered per player; retries stay on that thread). Reads retry and fail the load instead of returning an empty user, so a failed read never overwrites stored equipment.
- Saves after equip, remove and dye (one tick later, merged), and on quit.
- Optional `category-permission` per cosmetic; when `permission` is also set both are required. Both nodes are registered as Bukkit permissions.
- Password: `postgresql.password` or the `FEARLAND_API_DB_PASSWORD` env var.

## Tests
- `test/scenarios/visual.yml` (`fl test`, real Fabric client, no LuckPerms/Nexo on that server): denied without permission, equip, menu, reconnect, immediate leave after equip, restart, crash. Report and screenshots: `docs/evidence/`.
- `test/network/network-check.js` (mineflayer through the local Velocity, lobby + smp, LuckPerms, PostgreSQL): item-only / category-only / both permissions, row in PostgreSQL, lobby<->smp transfers right after an equip, PostgreSQL stopped while changing equipment.

Last run 2026-11-22 (final jar, sha256 `1a7519cb…1441`, `FEARLAND_SERVER_DIR` = checkout with HibiscusCommons declared): `fl test` PASSOU; `network-check.js` 13/13 (reads the bot's exact row by UUID, confirms the bot is on the destination server).

## Staging (2026-11-23)
Installed on `lobby` and `smp` by `fl deploy hibiscuscommons hmccosmetics` (deploy run FearServers/fearland#74; fork merge `f366299`, server merge `d646294`). Config rendered with the live `FEARLAND_API_DB_*` values and copied under `plugins/HMCCosmetics/`; Pl-Hide-Pro live config got only the `cosmetic`, `cosmetics`, `hmccosmetics` labels (the file differs in other live settings, so it was not replaced). Backups: `~fearland/backups/hmc-20261122/` on the host. Both servers log `Enabling HibiscusCommons v0.9.3`, `Enabling HMCCosmetics v2.9.3-fearland.1`, `Data storage is set to postgresql`, no error. The pack published by `login` has the five Nexo items and their models/textures.
`test/network/staging-check.js` (scripted player through the staging Velocity, LuckPerms set from the Panel console): 11/11 PASS, output in `docs/evidence/staging-check-2026-11-23.txt`. Not done on staging: server restart persistence (covered by the `fl test` restart step), visual render (see Limits). Rollback: delete `plugins/HMCCosmetics/`, the two jars, and restore `Pl-Hide-Pro/config.yml` from the backup.
`network-check.js` (local) also checks the dye color in the row (`dyed_cap&16711680`) across lobby -> smp -> lobby.

## Limits
- The Fabric client cannot join the local network (it accepts only 1.21.11/26.1/26.2), and `fl test` has neither Nexo nor LuckPerms: Nexo models were not seen rendered in a screenshot; only the vanilla item and the menu were.
- Dye colors: the saved value and its persistence are tested (`network-check.js`); how the tint looks in the client was not seen.
- Staging bot tests need nLogin `show-dialogs` off (the login dialog blocks a scripted client); another session also toggles that setting, so coordinate before repeating.
- Velocity is not needed: the shared PostgreSQL table was enough for equipment to follow the player between servers, including a transfer right after an equip.

## Concurrency (fearland.2)

`cosmeticdatabase` has a `version` column (added by `ALTER TABLE ... IF NOT EXISTS`; old rows start at 1). A load remembers the row's version; a save is `UPDATE ... WHERE uuid = ? AND version = ?` (insert-if-absent when no row was loaded). A write based on an older state (late quit save, retry after another server saved) matches no row, is logged as `Discarded a stale cosmetics save` and dropped; if the row already holds the same value (answer lost, retry) it counts as done. "Unchanged, skip" is decided on the writer thread, so change-then-revert queued back to back still writes the revert. Tests: `common/src/test/.../PostgreSQLDataTest` (two instances, one UUID; needs `HMC_TEST_PG_URL`, `HMC_TEST_PG_USER`, `HMC_TEST_PG_PASSWORD`, runs in a throwaway schema, skipped without them).

A save that loses a conflict marks the player stale: later saves of that in-memory state are discarded until the player is loaded again (a queued second save, or a stale server after `dataclear`, cannot write the old snapshot over the winner or recreate a cleared row). A load never moves the remembered version backwards.

## FearLand Cosmetics (backend)

The fork is the backend of `/cosmeticos` (the GUI lives in the server branch and only uses `fearland.service.CosmeticsService`; `CosmeticsService.Holder` is set by `CosmeticsFeature`). Technical name, folder, `cosmeticdatabase` table, GPL-3.0 license and HibiscusMC credits are unchanged. Pets, mounts, emotes, sprays, emojis, step/kill sounds and teleport/respawn/victory effects, plus the old `fearland.dialog` package, were removed; old saved slots of those kinds are ignored on load. `AccessoryRule` and the Mannequin preview stay.

### Catalog
11 categories (`fearland.model.Category`): acessorios (3 slots, one equipped), baloes, auras, rastros, saltos, cores-chat, entrada, saida, tag-ultra, kill, morte. Files `plugins/HMCCosmetics/cosmetics/<categoria>.yml`; per cosmetic: `rarity` (comum, rara, epica, lendaria, divina, exclusiva), `price` (0 = not sold), `origin` (loja, vitrine, evento, gratis; default loja if price > 0 else evento), `description`, `name` (else the item name), optional `order`; `color` (a MiniMessage color/gradient tag) for cores-chat and tag-ultra, `message` for saida. A cosmetic without `rarity` or outside a category file is outside the catalog (not in the GUI, no error); an unknown rarity/origin/price is logged and defaulted.

### Store (PostgreSQL only)
Tables `fearland_cosmetics_owned(uuid, cosmetic_id, source, acquired_at)` PK `(uuid, cosmetic_id)`, `fearland_cosmetics_presets(uuid, slot, cosmetics, updated_at)`, `fearland_cosmetics_preset_slots(uuid, slot, unlocked_at)`, `fearland_cosmetics_players(uuid, name, seen_at)`; created idempotently by `PostgreSQLData` when the pool starts. Before any new write, a one-time copy `cosmeticdatabase_legacy_20261205` of `cosmeticdatabase` is made (never overwritten); `write()` fails while the migration is pending. JDBC runs off the main thread. Without PostgreSQL (or while it is down) the store is off with a warning and purchases return `FAILED` without charging; the migration is retried every 30 s.

### Ownership
Owned = a row in `fearland_cosmetics_owned` or `origin: gratis`. On player load the old permission nodes (`permission`/`category-permission`) are registered as `source='legacy'` rows (skipped for ops) and the name is stored for the ranking. Equipment loading waits for ownership (`OwnershipGate`), so bought cosmetics are not stripped by the permission check. LuckPerms nodes are never touched.

### Purchases and presets
`buy` / `unlockPreset` use `EconomyApi.find(economy.currency)` (default `cash`, NETWORK; `coins` is SCOPED and logs a warning). One purchase per player at a time (`IN_PROGRESS`), checks `ALREADY_OWNED` / `NOT_FOR_SALE` (vitrine items only while in the current selection), balance, withdraw status with `AuditContext("fearland-cosmetics", "cosmetic purchase", "cosm:<uuid>:<id>", uuid)` (`cosm-preset:<uuid>:<slot>` for slots), `INSERT ... ON CONFLICT DO NOTHING`; a failed or duplicate grant is refunded with `<reference>:refund` (SEVERE log if the refund fails). No economy: `ECONOMY_UNAVAILABLE`, nothing charged. Limit: a double charge across two servers at once is prevented by the primary key and detectable by the reference, not by a lock.
Presets: 4 slots, 1-2 free, 3-4 `presets.price.3/4`. Save = what is equipped now; apply equips what the player owns and may use (one per category), removes the rest. Not deleted when VIP is lost.
Toggle: `NOT_OWNED`, `REQUIRES_ULTRA` (`ultra-permission`, default `group.ultra`; a stored Ultra tag of a non-Ultra player is kept but ignored), `UNAVAILABLE_HERE` (category off in `fearland.yml`).

### Vitrine (`shop.yml`, next to `fearland.yml`)
`period` (24h, 90m, 1d12h, PT24H), `epoch` (ISO instant or date), `size` (4), `seed`, `pool` (ids). Selection `n = floor((now - epoch) / period)`; products are a shuffle with `seed + n` of the pool without the previous selection (when the pool allows). Pure function of the clock: identical on every server and across restarts; the next selection is never exposed.

### Ranking
Unique total desc, then the moment the total was reached (latest acquisition) asc, then uuid asc. Top 150 plus the viewer's real position (`Ranking.showViewerBar()` when rank > 10); 60 s cache, cleared on any purchase. There are no admin commands for fake data; to test, insert rows by hand: `INSERT INTO fearland_cosmetics_owned(uuid, cosmetic_id, source, acquired_at) VALUES ('<uuid>', '<id>', 'test', now());` and `INSERT INTO fearland_cosmetics_players(uuid, name, seen_at) VALUES ('<uuid>', '<name>', now());`.

### Chat
PlaceholderAPI `%fearlandcosmetics_chat_color%` (MiniMessage color/gradient tag of the equipped chat color, or empty) and `%fearlandcosmetics_ultra_color%` (the Ultra tag color, empty unless the player is Ultra); only plain color, named color, gradient/transition and rainbow tags are accepted (no click/hover). `QUIT_MESSAGE` is broadcast like the join message, with a cooldown (`quit-messages.repeat-after-minutes`). Previewing a chat category sends a formatted sample to that player only; physical categories use the Mannequin (`PreviewService`).
Combat: `CombatEffectsFeature` (kill/death effects, no sound) listens to the vanilla `PlayerDeathEvent` killer; whether the Lobby's fast PvP fires that event was not confirmed here (see the report).

### `fearland.yml` keys
`economy.currency`, `ultra-permission`, `presets.price.3/4`, per category `enabled`, `auras`, `combat`, `join-messages`, `quit-messages`, `preview`; defaults are shipped in the JAR (`fearland.yml`, `shop.yml`).

### Tests
`./gradlew test shadowJar` (`--no-configuration-cache` if the build exits silently): purchase flow with fake economy/store (success, funds, owned, double click, refund, no economy), Vitrine, ranking, presets, chat tags/placeholders, catalog reader. The PostgreSQL integration tests need `HMC_TEST_PG_URL`, `HMC_TEST_PG_USER`, `HMC_TEST_PG_PASSWORD` and are skipped without them.
