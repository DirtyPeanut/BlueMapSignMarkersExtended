# BlueMap Sign Markers for Paper

This standalone server plugin turns signs and hanging signs into BlueMap pins,
routes, polygons and volumes. It ports [Tom Walker's Fabric mod](https://github.com/tpwalke2/BlueMapSignMarkers)
at 07f045c under the [MIT license](LICENSE).

[Player guide and screenshots](docs/player-guide.md) | [Configuration reference](docs/configuration.md) | [Changelog](CHANGELOG.md)

## What the Paper fork adds

The [original project at 07f045c](https://github.com/tpwalke2/BlueMapSignMarkers/tree/07f045cef4990d8ae3e88d3966ff5e14558f9d41) describes itself as a "Fabric plugin for BlueMap that displays markers based on in-game signs". This comparison uses that revision as the baseline.

| Feature | Fabric baseline | Paper 0.9 |
| --- | --- | --- |
| Server | Fabric | Standalone Paper plugin |
| Fixed groups | Literal or regex prefixes, pins, lines, shapes and volumes | Same group types, including dye colors and render masks |
| Layer creation | Server-defined groups | Optional player-defined categories alongside fixed groups |
| Connecting points | Shared group and label | Fixed groups keep shared labels. Dynamic routes and regions also check the creator. |
| Pin artwork | Group icon configured by an admin | Also accepts player-selected `:item_id:` codes with automatic icon generation |
| Finding icons | Admin supplies the image path | Searchable reference with copyable codes, a map button and an in-game command |

![Example BlueMap layers and item pins on fictional terrain](docs/images/layers.jpg)

*BlueMap 5.31 with sample data. The [player guide](docs/player-guide.md) shows how to create the Farm layer and choose an icon.*

## Installation

Use Java 25, Paper 26.3 (built against 26.3.build.278-stable) and BlueMap
5.31 for Paper. Copy the plugin JAR from `build/libs` into `plugins/` alongside
BlueMap. Leave the sources JAR out. Restart Paper. No client mod is required.

The plugin discovers matching signs in loaded chunks on startup and as chunks
load. Check prefixes before exposing a public map. Any player who can edit a
sign can publish a matching marker. Use your server's protection plugin for
edit restrictions. Static groups share labels across players. Dynamic routes and regions group by creator.

Configuration lives in `plugins/BlueMapSignMarkers/BMSM-Core.json`. Use
`/bluemap reload` after edits. The private `signs/` folder holds region files
with raw text from both sides, dyes and editor IDs. Back up the entire plugin
folder with your worlds. To migrate from Fabric, stop both servers and copy
the config and the contents of the old world's marker storage directory into
the corresponding locations. Dimension keys must match. For a legacy single
file, put `signs.json` beside the config **only on a fresh installation**.
The importer takes precedence over region files and renames the source after verification.

## Configuration

See the [complete reference](docs/configuration.md) for both configuration files, all defaults and examples combining static and dynamic groups.

## Player-defined layers and icon codes

Fresh installs support item codes on the default `[poi]` signs. Put `:carrot:`
on the second line and the place name below it. Existing configs retain their
settings. Set `itemIcons` to true to enable codes on an older installation.
Player-defined categories remain opt-in. For dynamic markers only, use this BMSM-Core.json.

```json
{
  "markerGroups": [],
  "dynamicCategories": true,
  "reservedCategories": [],
  "itemIcons": true,
  "showIconButton": true,
  "shutdownAwaitSeconds": 5
}
```

Static groups can coexist and match first. Reserve category names used by other plugins
by adding them to `reservedCategories`. A reserved first-line tag on either side
also excludes that sign. Use the first nonempty line for a typed tag.

| Sign tag | Minimum signs | Effect |
| --- | ---: | --- |
| `[Pin:Farm]` | 1 | One pin per sign |
| `[Line:Rail]` | 2 | Follow placement order |
| `[Area:Park]` | 3 | Draw the perimeter in placement order |
| `[Volume:Mine]` | 3 | Extrude between the lowest and highest points |

Replace the category with 1–32 ASCII letters, digits, spaces or hyphens, starting
with a letter or digit. The entire tag has to fit on one line. Category matching
ignores case and repeated spaces. Blank or ordinary bracketed tags create no
dynamic layer. Layers appear with the first visible marker and disappear when empty.

Name each route or region on the next line. Repeat the same tag and exact name
at every point in the same world. Dye a member sign to color it. Different players
can use the same layer without connecting their routes. The creator controls text
edits on dynamic signs. This does not protect blocks from breaking. Signs discovered
without a known editor use isolated geometry until their owner edits them.

Paper stores the creator, creation time and a block identifier on the sign.
Keep world files and the private registry together when restoring backups.
Public dynamic route and region IDs omit creator UUIDs. Dirty registry snapshots
are saved asynchronously every 1,200 ticks and again during a clean shutdown.
When a region cannot be read, the plugin protects its original file from writes
and attempts a separate `.recovery` copy. Check the log, restore the affected
file while stopped and restart to resume saving that region. An incomplete
directory scan suspends registry writes until a successful restart.

```text
[Pin:Farm]
:carrot:
Community Farm
Please replant
```

On pins the first `:item_id:` after the tag selects a 32px icon. It can share a
line with other text. Tokens are omitted from the map text. Names ignore case
and use the full vanilla ID without a namespace. There are no aliases. Unknown
IDs use the default marker and warn the editor. Remove the token to reset.

### Automatic icon generation

Once BlueMap is ready, SignMarkers reads the matching `minecraft-client-<version>.jar`
in BlueMap's data folder. It uses the server version, even when several clients
are cached. It supports the standard `bluemap` directory and a literal `data` path
in BlueMap's `core.conf`. No additional downloads, Python, or icon ZIP are required.

A background Java renderer builds the icons on first use. Pins use default markers
until publication completes, then refresh automatically. Generated packs live in
`plugins/BlueMapSignMarkers/cache/` and are keyed by Minecraft version, client content
and renderer revision. Missing or damaged generated packs are rebuilt. If BlueMap's
client is unavailable, ordinary pins still work. Check the log and reload BlueMap
after the client becomes available. No client artwork ships in this plugin.

An optional `plugins/BlueMapSignMarkers/item-icons.zip` overrides generation.
Remove that file and reload BlueMap to switch back to automatic icons.
Animated and conditional models use representative frames and some entity models
are simplified. Unsupported models are logged and skipped individually. The script in `tools/` is an optional offline reference renderer.

The plugin publishes item PNGs and a searchable page at `/signmarkers/icons.html`
under BlueMap's web root. A **Sign icons** button opens the reference in a new tab.
To hide just the button, set `"showIconButton": false` in `BMSM-Core.json`, run
`/bluemap reload` and refresh the map. The default is true, including for existing
configs that omit this key. Disabling `itemIcons` also disables the button.

The page opens with 60 suggested icons grouped into ten categories. Search covers
the whole pack. Search results and All icons show up to 24 items per page. Set `reference-site-name` in
`config.yml` to customize the page header. For a clickable `/signmarkers icons` response, set
`icon-reference-url` in the plugin's separate `config.yml` to the full public
page URL. Without a URL the command shows the relative path. Published files
remain in the web root if the plugin is removed.

## Build and verify

Run `./gradlew clean build` or `gradlew.bat clean build` with JDK 25.
The tests exercise the parser, persistence and rendering, including a simulated
BlueMap lifecycle. For an in-game check, try both sides of a hanging sign,
then test a cancelled edit, a dye change, support removal, chunk unload,
`/bluemap reload` and restart. Check that a world with multiple maps
respects each map's render mask.

Paper applies edits after event handlers return. The plugin reads the final
block on the next tick and periodically checks tracked positions in loaded
chunks for indirect changes. It never requests a chunk load. Existing signs
discovered without a saved placement time use discovery order.
For edits made entirely outside player events, a newly matching untracked sign
may need a chunk reload or player edit.
