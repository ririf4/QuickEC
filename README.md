# QuickEC

QuickEC adds commands and a right-click shortcut for opening ender chests on Paper.

## Install

Choose one JAR for your Paper server and place it in `plugins/`. When switching builds, replace the previous QuickEC JAR and keep the `plugins/QuickEC` data folder.

| Paper version  | JAR                            | Java                                   |
|----------------|--------------------------------|----------------------------------------|
| 1.17.1–1.21.11 | `QuickEC-legacy-<version>.jar` | 17 or newer, as required by the server |
| 26.1.x–26.3    | `QuickEC-modern-<version>.jar` | 25                                     |

The legacy JAR bundles Kotlin and LangMan. The modern JAR uses Paper's library loader to download those dependencies on first start.

## Change the `/ec` inventory requirement

The server console and players with `quickec.admin` can use these commands on either build. The `quickec.admin` permission defaults to OP.

| Command | Effect |
|---------|--------|
| `/quickec require-ender-chest off` | Players with `quickec.open.self` can use `/ec` without carrying an ender chest. |
| `/quickec require-ender-chest on` | Require an ender chest in the inventory, with an exemption for players who have `quickec.open.ignore_inventory`. This is the default. |
| `/quickec require-ender-chest` | Show the current setting. |

Changes take effect immediately and are saved to `plugins/QuickEC/config.yml`.

## Change permission defaults

Use `/quickec permission <node> <value>` to set the server-wide default for any QuickEC permission. For example, `/quickec permission quickec.open.others true` lets players open other players' ender chests by default. Run `/quickec permission <node>` to see its current default.

| Permission | Controls | Built-in default |
|------------|----------|------------------|
| `quickec.open.self` | Open your own ender chest with `/ec` | `true` |
| `quickec.open.others` | Open another player's ender chest with `/uec` | `op` |
| `quickec.open.ignore_inventory` | Bypass the `/ec` inventory requirement when it is on | `op` |
| `quickec.open.click` | Open your own ender chest by right-clicking while holding one | `true` |
| `quickec.admin` | Change QuickEC settings, including permission defaults | `op` |

Values are `true` for everyone, `false` for nobody, `op` for operators, `not-op` for non-operators, and `default` to restore the built-in value. Explicit player or group permissions still take precedence. Changes are applied immediately and saved to `plugins/QuickEC/config.yml`. The server console can restore `quickec.admin` even if no players have it.

QuickEC messages follow the player's Minecraft language. Unsupported languages and the server console use English. Existing overrides in `plugins/QuickEC/lang/` take precedence over bundled translations.

## Build

With JDKs 17 and 25 installed, run `./gradlew build` (or `gradlew.bat build` on Windows). Installable JARs are written to `legacy/build/libs/` and `modern/build/libs/`. Both use the same command behavior and language files from `common`.
