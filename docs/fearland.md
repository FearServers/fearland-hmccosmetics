# FearLand fork of HMCCosmetics

Base: upstream `remapped` (2.9.3). Version `2.9.3-fearland.2`. Paper 26.x, HibiscusCommons 0.9.3, Nexo 1.30 items via `nexo:<id>`.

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

## Entity cosmetics (pets, emotes, sprays, emojis, mounts)

Code: `common/.../fearland/{entity,pet,emote,spray,mount}`; one entry `EntityFeatures` in `FearlandCosmetics.FEATURES`. Copy-ready catalog: `common/src/main/resources/cosmetics/fearland-entidades.example.yml` (10 emotes, 2 pets, spray, emoji, 4 mounts); server limits: sections `emotes`, `sprays`, `emojis`, `mounts` of `fearland.yml`.

- Every spawned entity is non-persistent, tagged `hmccosmetics:fearland_entity`, invulnerable, silent, without gravity/AI, not collidable, never picks items up, cannot be interacted with; leftovers are purged on enable and disable. One shared task per feature.
- Commands `/emote <id|parar>`, `/emoji <id>`, `/spray`, `/montaria` (permission = the cosmetic's own, checked on use; short ids work: `/emote acenar` finds `emote_acenar`). API for the dialog: `EmoteService.play/stop`, `EmojiService.show`, `MountService.summon/dismiss/isMounted`; sprays: equip then `/spray` or sneak + swap-hand.
- Emotes use only what the vanilla protocol shows others (arm swing, sneak, fixed SLEEPING/SWIMMING pose, invisible seat, hops, particles, sounds). `deitar` uses SLEEPING: without a bed position the renderer lies the model face up using the body yaw; SWIMMING renders the prone swimming model, which looks like floating outside water.
- Mounts: invisible marker ArmorStand (MODEL: model on a second stand on the ground; DISPLAY: BlockDisplays as passengers) or a mob without AI; `Player#getCurrentInput` drives `MountPhysics` (clamped to sprint speed, gravity, 1-block step, no flight); `RETAIN_PASSENGERS` is deprecated in the 26.3 API and kept (harmless).
- Emotes: the player goes back to the start position only when the emote ends by itself (timer, sneak, `/emote parar`, another emote); an external teleport or dismount (`/spawn`, warps, activities) keeps its destination.
- Mounts: `jump` is capped at 0.6; an idle grounded mount skips the collision scan; if `addPassenger` is refused (another plugin cancelled `EntityMountEvent`) the mount is removed with the notice `mount-refused`; all mount entities carry the PDC key `hmccosmetics:fearland_entity` before the rider boards.
- Pets follow `PlayerGate` (hidden, spectator, invisible hide them); the spray cooldown of a player is cleared on quit; a `fearland.yml` that fails to reload keeps the previous settings (SEVERE log).
- Not proven in game yet: seat heights (`ride-offset`, `seat-height`), the pose/seat look for other players, mount smoothness with the rider, ModelEngine R4.2.0 against the R4.0.6 API, glyph anchor (`height`) and spray orientation on floors and ceilings.
## `/cosmeticos` GUI (package `fearland.gui`)

`/cosmeticos [colecao|loja|presets|top]` (permission `hmccosmetics.cmd.dialog`, default true) opens the native Minecraft dialog: one drawn body (420 x 234 px) of glyphs of the font `fearland:cosmetics_gui`, with the header FEARLAND COSMETICS, the subtitle of the tab, the balance (coin) and four tabs. The GUI talks only to `fearland.service.CosmeticsService` and `fearland.model.*`; every click asks the backend, shows its answer in the header and redraws from fresh data (futures return to the main thread with the scheduler).

- Art: the font and its pieces come from the testkit (`testkit/textures`, kit `cosmetics`; `--nexo` writes the font and tooltip sprites into `fearland-server-assets/nexo/assets`, `--charmap` writes `fearland/cosmetics-gui-charmap.json`). Refresh the charmap when the kit changes. Samples: `fearland/cosmetics-samples-charmap.json` (font `fearland:cosmetics_samples`; `sample_<id>` 120x90, `card_<id>` 56x42, fallback `sample_base`/`card_base`).
- Coleção: 11 categories in 4 groups (only the active group open), 4 cards per page, filter "Só adquiridos", right panel with sample, name, rarity, description and EQUIPAR / REMOVER / COMPRAR; chat categories show the formatted example (`CosmeticsService.chatSample`) instead of a drawing. Loja: VITRINE ATUAL banner, selection number, time left, progress bar (64 segments), AGORA / A SEGUIR / EM BREVE (next selections are secret), 2 x 2 product cards, one right panel. Presets: 4 cards (2 free, 2 bought), counter, EQUIPAR + GUARDAR ATUAL or DESBLOQUEAR. Top: podium 2 | 1 | 3, list up to #150 in a window (arrows and page jumps), the viewer's row highlighted, the "A tua posição" bar only past #10 (clickable inside the Top, "fora do Top 150" outside it), honest empty states.
- How a click works: the client gives it to the first piece of the 9-px line band under the mouse, so drawings and texts carry no click; each click area is an invisible `r_alvo_<n>` piece on every line it covers (`Sheet.hotspot`/`hit`). Line 0 holds the backgrounds only. Tooltips are `show_item` hovers of a paper with `tooltip_style` `fearland:cosm_<rarity>` (`ItemTips`).
- Contract addition: `CosmeticsService.chatSample(player, id)` (default: empty).
- Tests: `GuiLayoutTest` with a fake service (every line fits, no overlapping pieces or click areas, every piece in the charmap, 4 tabs / 4 groups / 11 categories, Top bar absent at #8 and present at #18/#75/#140 with the right window, list up to #150, empty states). Not covered: how it looks in the client (needs the pack and a screenshot): the tooltip nine-slice, the player-head object advance and the real alignment are unverified in game.
