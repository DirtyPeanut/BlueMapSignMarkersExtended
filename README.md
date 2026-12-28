# BlueMap Sign Markers for Paper

This standalone server plugin turns signs and hanging signs into BlueMap pins,
routes, polygons and volumes. It ports [Tom Walker's Fabric mod](https://github.com/tpwalke2/BlueMapSignMarkers)
at 07f045c under the [MIT license](LICENSE).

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
Sign widths vary and some long IDs will not fit.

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

# Usage
Place a sign or hanging sign with the following text on either the front or back:
```
[poi]
<short description>
```
A marker will be displayed on the map at the location of the sign with the text `<short description>`. The marker will
be removed from the map when the sign is broken.

Note that the prefixes can be configured in the configuration file.

# Configuration
The plugin will create a `BMSM-Core.json` file in the `plugins/BlueMapSignMarkers` folder. This file contains the following
options:
- `markerGroups` - a list of marker groups (described in detail below); default is a list with a single marker group
configured for the `[poi]` prefix.
- `shutdownAwaitSeconds` - how long (in seconds) the plugin waits for in-flight BlueMap marker updates to finish when
BlueMap disables (or the server stops), before forcing them to stop; optional; default is `5`; must be a positive
number, otherwise it falls back to the default with a warning.

## Marker Groups
A marker group is a collection of markers that can be toggled on and off in the BlueMap UI. Each marker group
configuration contains the following options:
- `prefix` - prefix that the sign must contain to be included in the marker group; required;
- `matchType` - the type of match to use when checking the first non-empty sign text line; optional; default is `STARTS_WITH` (case-sensitive exact match);
  - `STARTS_WITH` - line must start with the prefix;
  - `REGEX` - line must match the regular expression (uses [Java regex engine](https://docs.oracle.com/javase/8/docs/api/java/util/regex/Pattern.html));
- `name` - the name of the marker group; required;
- `type` - the type of marker to display; optional; default is `POI`
  - `POI` - a single point marker per sign;
  - `LINE` - signs sharing this group's prefix and the same first-line label become ordered points of one line marker (points ordered by placement time); requires at least 2 signs to appear;
  - `SHAPE` - signs sharing this group's prefix and the same first-line label become ordered points of one filled polygon marker (points ordered by placement time, height taken from the tallest member); requires at least 3 signs to appear;
  - `EXTRUDE` - shares `SHAPE`'s exact membership model (same prefix/label grouping, 3+ signs, points ordered by placement time), but renders the polygon extruded as a solid volume: the floor is taken from the lowest member's Y, the ceiling from the tallest member's Y (if all members share the same Y, the ceiling is bumped up by 1 block to avoid a zero-height volume);
- `icon` - the icon path or URL to display for the marker; optional; default is `null` (BlueMap default POI icon); `POI` only
- `offsetX` - the x offset of the marker; optional; default is `0` (corresponds with `anchor.x` in BlueMap base configuration); `POI` only
- `offsetY` - the y offset of the marker; optional; default is `0` (corresponds with `anchor.y` in BlueMap base configuration); `POI` only
- `defaultHidden` - If this is true, the marker-set will be hidden by default and can be enabled by the user; optional; default is `false`
- `minDistance` - the minimum distance from the camera at which the marker will be displayed; optional; default is `0.0` (floating point, double precision)
- `maxDistance` - the maximum distance from the camera at which the marker will be displayed; optional; default is `10000000.0` (floating point, double precision)
- `lineWidth` - the width in pixels of the line/shape/extrude border; optional; default is `2`; `LINE`/`SHAPE`/`EXTRUDE` only
- `lineColor` - the hex color (with alpha) of the line/shape/extrude border, e.g. `#FF0000FF`; optional; default is `#FF0000FF`; `LINE`/`SHAPE`/`EXTRUDE` only
- `fillColor` - the hex color (with alpha) of a shape's or extrude volume's interior, e.g. `#FF000033`; optional; default is `#FF000033` (translucent red); `SHAPE`/`EXTRUDE` only
- `sorting` - the marker-set's order in the map's layer menu (lower sorts first); optional; default is `0`
- `toggleable` - whether the marker-set can be hidden/shown by a player at all; optional; default is `true`
- `depthTest` - whether terrain can occlude the marker (set `false` to keep an underground trail/region visible through terrain); optional; default is `true`; `LINE`/`SHAPE`/`EXTRUDE` only
- `cssClasses` - a list of CSS classes added to the marker element, for styling via BlueMap's `custom.css`; optional; default is an empty list; `POI` only
- `allowPlayerColors` - lets a player set the marker's colour by dyeing one of its member signs (right-clicking it with a dye item), instead of an admin editing `lineColor`/`fillColor`; among the marker's current members, the earliest-placed member with a non-dyed (non-black) colour wins, re-evaluated on every membership/dye change; only the hue comes from the dye, the alpha is still taken from `lineColor`/`fillColor`; optional; default is `false`; `LINE`/`SHAPE`/`EXTRUDE` only. **Note:** an undyed sign and a sign dyed black look identical to Minecraft, so a black dye can never win - dyeing a member black has no visible effect and the group falls back to `lineColor`/`fillColor` as if nothing were dyed.

Setting a field on a group type it doesn't apply to (e.g. `icon` on a `LINE`/`SHAPE`/`EXTRUDE` group, `fillColor` on a
`POI`/`LINE` group, `depthTest` on a `POI` group, `allowPlayerColors` on a `POI` group, or `cssClasses` on a
`LINE`/`SHAPE`/`EXTRUDE` group) is not an error; the plugin logs a warning and ignores the field.

## Examples

```json
{
  "markerGroups": [
    {
      "prefix": "[poi]",
      "name": "Points of Interest"
    },
    {
      "prefix": "[store]",
      "name": "Stores",
      "icon": "assets/store.png"
    },
    {
      "prefix": "\\[[vV][iI][lL][lL][aA][gG][eE]\\]",
      "matchType": "REGEX",
      "name": "Villages"
    },
    {
      "prefix": "[trail]",
      "name": "Trails",
      "type": "LINE",
      "lineWidth": 3,
      "lineColor": "#00A2FFFF",
      "allowPlayerColors": true
    },
    {
      "prefix": "[region]",
      "name": "Regions",
      "type": "SHAPE",
      "lineWidth": 2,
      "lineColor": "#FFA500FF",
      "fillColor": "#FFA50040",
      "allowPlayerColors": true
    },
    {
      "prefix": "[building]",
      "name": "Buildings",
      "type": "EXTRUDE",
      "lineWidth": 2,
      "lineColor": "#4682B4FF",
      "fillColor": "#4682B440",
      "allowPlayerColors": true
    }
  ]
}
```

This example configuration creates 6 marker groups: one for `[poi]` signs, one for `[store]` signs, one for signs
where the prefix is a regex match for villages (e.g. `[Village]` or `[VILLAGE]`), one for `[trail]` signs, one for
`[region]` signs, and one for `[building]` signs.

## Troubleshooting

- **Editing a marker group's prefix (especially a `REGEX` prefix) orphans existing signs.** On servers running a
  version before this fix, changing a group's prefix text can make already-placed signs vanish from the map after
  `/bluemap reload`, and they won't come back on their own. Re-edit the sign's text (even re-typing the same text)
  or restart the server to fix it. Signs created or re-edited on a version that ships this fix self-heal
  automatically on `/bluemap reload` - no manual fix needed going forward.
- **Markers are hidden on maps whose `render-mask` excludes them.** A sign's marker only shows up on a given
  BlueMap map if the sign's position is inside that map's own `render-mask` (configured in
  `plugins/BlueMap/maps/<id>.conf`) - e.g. a nether-roof map with `min-y: 127` won't show markers for signs placed
  below y=127. A map with no `render-mask` is unaffected. **After upgrading to a version with this fix, run
  `/bluemap reload` once** to sweep away any markers that were already showing on a map outside its render bounds -
  a plain server restart alone does not trigger this sweep.

The `[poi]` and `Villages` marker groups use the default POI icon, while the `[store]` marker group uses a custom icon
located at `assets/store.png`.

Signs with the `[poi]` prefix will be displayed in the "Points of Interest" marker group. Signs with the `[store]`
prefix will be displayed in the "Stores" marker group. Signs that match the villages regex will be displayed in the
'Villages' marker group. Signs with the `[trail]` prefix, sharing the same description line, will be connected in
placement order into a line in the "Trails" marker group once 2 or more such signs exist. Signs with the `[region]`
prefix, sharing the same description line, will be connected in placement order into a filled polygon in the
"Regions" marker group once 3 or more such signs exist. Signs with the `[building]` prefix, sharing the same
description line, will be connected in placement order into a solid volume in the "Buildings" marker group once 3
or more such signs exist, spanning from the lowest sign's height up to the tallest sign's height (or 1 block tall if
all members share the same height).
