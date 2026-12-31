# Server configuration

[Installation](../README.md#install) | [Player guide](player-guide.md) | [What's new](../CHANGELOG.md)

Look in `plugins/BlueMapSignMarkers/` after you start Paper for the first time.

| What do you want to do? | Where to start |
| --- | --- |
| Let players create layers and keep your existing tags | [Combine fixed and player-defined layers](#combine-fixed-and-player-defined-layers) |
| Choose who can make markers | [Permissions](#permissions) |
| Limit the number of signs, categories or points | [Limits](#limits) |
| Set up your own tags and icons | [Static groups](#static-groups) |
| Change the icon page title or link it in chat | [Website settings](#website-settings) |
| Share sign pins as global waypoints | [JourneyMap](#journeymap) |
| Update from 0.9.2.0 | [Upgrade notes](../CHANGELOG.md#upgrading-from-0920) |
| Update from 0.9 through 0.9.1.1 | [Earlier upgrade steps](#upgrading-from-09-through-0911) |
| Move from Fabric or restore sign data | [Migration and backups](#migration-and-backups) |
| Find a missing pin or icon | [Troubleshooting](#troubleshooting) |

## BMSM-Core.json

The plugin creates this file for you. Make a backup before editing it. Write `true` and `false` without quotes. When you're done, run `/bmsignmarkers reload` and refresh the map in your browser.

### Fresh installation

Here's what you get on a new server. The generated file may list more settings. We've left out the ones that already use their defaults.

```json
{
  "markerGroups": [
    {"prefix": "[poi]", "name": "Points of Interest"}
  ],
  "dynamicCategories": false,
  "maxMarkersPerPlayer": 0,
  "maxDynamicCategories": 0,
  "maxDynamicCategoriesPerPlayer": 0,
  "maxPointsPerShape": 0,
  "hideMarkerMetadata": true,
  "centerVisibleText": true,
  "displayOnlyTags": [],
  "dynamicCategorySorting": 100,
  "sortDynamicCategoriesAlphabetically": true,
  "reservedCategories": [],
  "itemIcons": true,
  "showIconButton": true,
  "shutdownAwaitSeconds": 5
}
```

| Setting | Fresh default | Effect |
| --- | --- | --- |
| `markerGroups` | One `[poi]` group | Ordered list of [static groups](#static-groups). An empty array disables static matches. |
| `dynamicCategories` | `false` | Accept player-defined tags after checking static groups. |
| `hideMarkerMetadata` | `true` | Hide recognized tags and known pin icon codes on signs in the world. |
| `centerVisibleText` | `true` | Center the remaining lines vertically when hiding tags. Set to false to leave the text on its original lines. |
| `displayOnlyTags` | `[]` | Extra first lines to hide, such as `["[Base]"]`. Matches the whole line, ignoring case. This creates no map markers. |
| `dynamicCategorySorting` | `100` | Integer priority for the first player-created layer. Lower numbers appear first. |
| `sortDynamicCategoriesAlphabetically` | `true` | Sort player-created layers A to Z on each map. Set to `false` to give them all the same priority. |
| `reservedCategories` | `[]` | Names without brackets to exclude while dynamic categories are enabled. See the example below. |
| `itemIcons` | `true` | Parse item codes on pins and publish icons and the searchable reference. **Omitting this key in an existing JSON file means false.** |
| `showIconButton` | `true` | Add **Sign icons** to BlueMap when icons are published and `web.show-button` is enabled. Omitted keys also default to true. Set false to hide the button while keeping the page. |
| `shutdownAwaitSeconds` | `5` | Positive integer seconds to wait for marker work when BlueMap disables. Invalid values fall back to 5. |

### Combine fixed and player-defined layers

To upgrade without losing existing groups, keep your current `markerGroups` and set `dynamicCategories` and `itemIcons` to `true`. This example keeps a fixed public layer and leaves a sign tag for another plugin.

```json
{
  "markerGroups": [
    {"prefix": "[info]", "name": "Visitor information"}
  ],
  "dynamicCategories": true,
  "dynamicCategorySorting": 100,
  "sortDynamicCategoriesAlphabetically": true,
  "reservedCategories": ["Gate"],
  "itemIcons": true,
  "showIconButton": true,
  "shutdownAwaitSeconds": 5
}
```

- `[info]` creates a fixed pin. `[Pin:Farm]` creates a pin in **Farm**. For dynamic layers only, set `markerGroups` to `[]`.
- `[Pin:Gate]` cannot create a dynamic category. A plain `[Gate]` on the **first physical line of either side** excludes the whole sign, even if the opposite side would match `[info]`. Reservation ignores case and repeated spaces. List each spelling you need to reserve.
- Other signs use the first matching static group on the first nonempty line of a side. If none matches, the parser tries a complete typed tag. A broad static regex can capture typed tags.

If a player uses `[Pin:Farm]` and `[Area:farm]`, both show up under **Farm**. See [how players draw routes and boundaries](player-guide.md#draw-a-route-or-boundary). The plugin uses a 3-pixel stroke (`#2DACEAFF`) and fill `#2DACEA44` where applicable. Players can dye dynamic geometry. Static group settings apply only to their own groups.

## Permissions

Want everyone to add farm pins but only your builders to start new layers? Turn on `dynamicCategories`, give your builders `bluemapsignmarkers.create.category` and set that permission to false for everyone else. Once a builder places the first `[Pin:Farm]` sign, anyone with pin access can use the Farm layer. If you want a category to stay available after the last sign is gone, [set up a fixed group](#static-groups).

These are ordinary Paper permissions. Use your permissions plugin if you want to change them. Players need both `create` and the permission for the kind of marker they’re making.

| Permission | Who starts with it? | What does it do? |
| --- | --- | --- |
| `bluemapsignmarkers.create` | Everyone | Make or change a map marker |
| `bluemapsignmarkers.create.pin` | Everyone | Place pins, including fixed POI tags |
| `bluemapsignmarkers.create.line` | Everyone | Draw a route |
| `bluemapsignmarkers.create.area` | Everyone | Outline an area |
| `bluemapsignmarkers.create.volume` | Everyone | Mark a volume |
| `bluemapsignmarkers.create.category` | Everyone | Start a new player-defined layer |
| `bluemapsignmarkers.search` | Everyone | Search markers published on BlueMap |
| `bluemapsignmarkers.list` | Everyone | List your own signs and check limits |
| `bluemapsignmarkers.icons` | Everyone | Use item codes on pins and run `/bmsignmarkers icons` |
| `bluemapsignmarkers.edit.others` | Operators | Edit another player’s marked sign without taking ownership |
| `bluemapsignmarkers.status` | Operators | Check plugin status |
| `bluemapsignmarkers.bypass.limits` | Operators | Ignore all four limits below |
| `bluemapsignmarkers.reload` | Operators | Reload settings or update web files |

Manage grants and denials in your server’s permissions manager. Status, reload and limit exemptions are independent. Players who bypass limits still need permission to create markers or edit other players’ signs.

**Upgrading from 0.9.2.0** Replace any `bluemapsignmarkers.admin` grants or denials with `bluemapsignmarkers.status` for status checks and `bluemapsignmarkers.bypass.limits` for limit exemptions. The old node has no effect.

You can remove your own tag even if you’ve lost permission to make new pins. Giving someone permission to edit other players’ signs still leaves the marker type and icon checks in place. The icon reference on the web stays public.

These checks apply to player edits and signs placed with text. They don’t stop someone from breaking a block. Use your land protection plugin for that. Existing signs, imported worlds and changes made directly by other plugins can show up when the server scans a chunk. Review the map before you make it public.

## Limits

Each limit starts at `0`, which means unlimited. Use whole numbers. You can change one without setting the others.

| Setting | What counts? |
| --- | --- |
| `maxMarkersPerPlayer` | Each marked sign counts once across all worlds. A rail line with six signs uses six slots. |
| `maxDynamicCategories` | Distinct player-created layers across the server. Farm and farm count as one, even if you use both pins and areas. |
| `maxDynamicCategoriesPerPlayer` | Distinct player-created layers where that player has signs. Joining someone else’s layer counts too. |
| `maxPointsPerShape` | Signs on one route, area or volume in one world. Fixed groups share points by tag and name. Player-created groups count each builder’s points separately. |

Say you set `maxMarkersPerPlayer` to `20`. A player with 20 signs can still fix a typo. To put up another one, they can erase a tag or break one of their signs. Lowering the limit won’t delete anyone’s markers. If you allow areas or volumes, give players at least three points to finish one.

The counts include tracked signs in unloaded chunks. A route starts counting with its first sign, even before it shows up on the map. Categories become available again when the last sign using them goes away.

## Commands and permissions

Players with `bluemapsignmarkers.search` can find published markers in chat, including markers on layers that start hidden. A password on the website does not restrict chat search. Deny this permission in your permissions manager if you want to restrict access. The separate `bluemapsignmarkers.list` permission shows players their own signs and usage.

Run `/bmsignmarkers help` to see the commands available to you. If item icons are disabled, the list omits `icons`.

Edit `plugins/BlueMapSignMarkers/config.yml`. Run `/bmsignmarkers reload` and refresh the browser. Use `/bmsignmarkers status` to check the connection and item icons. Restart Paper if you change `web.directory`. JourneyMap sharing is opt-in. Set `web.show-button: false` to hide the map button while keeping the page and command.

| Command | Permission | Default |
| --- | --- | --- |
| `/bmsignmarkers help` | None | Everyone |
| `/bmsignmarkers` or `/bmsignmarkers icons` | `bluemapsignmarkers.icons` | Everyone |
| `/bmsignmarkers search <term>` | `bluemapsignmarkers.search` | Everyone |
| `/bmsignmarkers list [category]` | `bluemapsignmarkers.list` | Players |
| `/bmsignmarkers status` | `bluemapsignmarkers.status` | Operators |
| `/bmsignmarkers reload` | `bluemapsignmarkers.reload` | Operators |
| `/bmsignmarkers reload web` | `bluemapsignmarkers.reload` | Operators |

## Reloading settings

Save your changes and run `/bmsignmarkers reload`. Sign Markers reads the limits and display settings again and checks loaded chunks in batches. Give it a moment, then refresh BlueMap. You can also change the icon link and page title in `config.yml` this way. Restart Paper when you replace the plugin JAR.

If a limit is negative, fractional or written as a string, check the server log. A failed reload keeps the last working core settings. On a fresh start, fix a rejected file and restart Paper before using the plugin.

## In-game sign text

By default, new and existing signs hide marker tags and known icon codes, including on servers whose BMSM-Core.json omits `hideMarkerMetadata`. To keep those lines visible, set `hideMarkerMetadata` to `false` and run `/bmsignmarkers reload`. Paper sends a copy of each marked side to players and shows the saved text when they edit it. This works with regular and hanging signs. No client mod is required.

With centering on, one line goes on line 2, two go on lines 2 and 3, and three go on lines 1 through 3. Blank lines between words stay in place. A sign with just a tag and a valid icon looks blank. Unknown item codes stay visible. Codes may briefly show while a chunk or the icon list loads.

Use `displayOnlyTags` for signs managed by another plugin. Only the matching first line is hidden. The other plugin still reads the original sign. This is cosmetic. Other plugins and map layers can still show the saved text.

## Layer order

Open **Menu > Markers** on BlueMap. With the defaults, a fixed group at priority 0 appears before the player-created layers. If players create **Park** first and **Farm** later, Farm gets 100 and Park moves to 101. A pin and an area named Farm share one spot. If the last Farm marker disappears, Park moves back to 100.

To put the first player layer at 50, set `dynamicCategorySorting` to `50`. Leave room for new categories before the next fixed group. Each fixed group keeps its own `sorting` value. This plugin leaves other plugins' priorities alone.

If you set `sortDynamicCategoriesAlphabetically` to `false`, every player layer gets the starting number. BlueMap decides the order of ties. Use signed 32-bit integers. Priorities stop at 2147483647. Missing or invalid settings fall back to the defaults above, including on older servers.

Run `/bmsignmarkers reload` after editing, then refresh your map.

## Static groups

A static group is a layer you set up yourself. Give each group a different name and prefix. You only need the fields that apply to that group. For example, the plugin ignores `fillColor` on a pin and may log a warning.

| Field | Default | Meaning |
| --- | --- | --- |
| `prefix` | Required | Unique, nonempty string. A regex and a literal cannot reuse identical prefix text. |
| `matchType` | `STARTS_WITH` | Case-sensitive literal prefix, or `REGEX` for a full-line Java regular expression. Escape backslashes in JSON. |
| `name` | Prefix | Layer name. Set a readable name explicitly, especially for regex groups. |
| `type` | `POI` | `POI` for one pin, `LINE` for a path, `SHAPE` for a polygon or `EXTRUDE` for a volume. |
| `defaultHidden` | `false` | Start with the layer hidden. |
| `toggleable` | `true` | Let viewers switch this layer on and off. |
| `sorting` | `0` | Integer menu order. Lower values come first. |
| `minDistance` | `0.0` | Minimum camera distance for display. |
| `maxDistance` | `10000000.0` | Maximum camera distance for display. |
| `icon` | BlueMap default | POI image path relative to the web root. Supply the file for a custom path. A valid item code overrides it. |
| `offsetX` | `0` | Horizontal POI icon anchor in pixels. |
| `offsetY` | `0` | Vertical POI icon anchor in pixels. Item icons use a centered (16, 16) anchor. |
| `cssClasses` | `[]` | CSS class names for POI elements, for use with BlueMap's `custom.css`. |
| `lineWidth` | `2` | Positive integer stroke width in pixels for lines and region borders. |
| `lineColor` | `#FF0000FF` | Stroke color in `#RRGGBBAA`. The final pair controls opacity. |
| `fillColor` | `#FF000033` | Interior color for `SHAPE` and `EXTRUDE`. |
| `depthTest` | `true` | Allow terrain to obscure lines and regions. Use `false` to show underground paths through terrain. |
| `allowPlayerColors` | `false` | For lines and regions, the earliest placed member with non-black dye sets the color. Configured opacity remains. Black counts as undyed. |

Text after a literal prefix can supply the label. Otherwise the first nonempty text below the tag becomes the label. For a regex put the name below the matching line. If two players use the same static group and label in the same world, their signs connect. Use at least two points for a line or three for a region. Place them in drawing order.

### Static examples

Copy the groups you want into `markerGroups`. If you use **Stores**, put your own image at `assets/store.png` under BlueMap's web root.

```json
{
  "itemIcons": true,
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

The village regex accepts `[Village]` and `[VILLAGE]`. To draw a path, put `[trail]` above `North Loop` on each sign. The regions and buildings examples use the same naming rule. A volume spans the lowest to highest sign, with a minimum height of one block.

## Website settings

Use the same `web` keys in each plugin's `config.yml`. Set a different `directory` for each plugin. Keep `public-url` pointed at the BlueMap root, including any reverse proxy prefix. The plugin adds its directory and page name. Without a URL, the command prints a relative path.

```yaml
web:
  public-url: 'https://map.example.org/map/'
  directory: signmarkers
  site-name: 'Willow Creek'
  page-title: ''
  show-button: true
  button-label: ''
  logo-url: ''
  guide-url: ''
  guide-label: ''
  accent-color: '#6cc349'
  link-color: '#a0e080'
```

Set `web.show-button` to false to hide the map button. The directory remains accessible by command and URL. Use absolute HTTP or HTTPS URLs for the logo and guide. Empty fields keep the built-in heading, button and icon, or omit the guide. Quote six-digit hex colors. For more styling, put `custom.css` beside `config.yml`. The plugin appends it to the generated stylesheet. Only use trusted files. Changes made directly to generated files will be overwritten.

Use a single lowercase directory name with letters, digits, underscores or hyphens. Restart after changing directories. Move the old generated folder outside the web root after verifying the new one. Treat anything on the map as public.

Use `/bmsignmarkers` or `/bmsignmarkers icons` to open the reference page. Run `/bmsignmarkers reload` for web branding changes. When upgrading, replace `reference-site-name` with `web.site-name` and replace `icon-reference-url` with the BlueMap root in `web.public-url`. No old command aliases are registered.

## JourneyMap

Sharing sign pins is off by default. Players need the JourneyMap client mod to see waypoints in game.

### Keeping existing maps and waypoints

If you already run JourneyMap on the server, leave `useWorldId` as it is. On a new world, the default keeps each world's map separate.

**Adding JourneyMap to a server where players already use the client mod?** Their maps and personal waypoints are saved on their computers under the server name. Once the server sends a world ID, JourneyMap looks in a different folder. The old map can look empty even though the files are still there.

To keep using the original folders, install [JourneyMap for Paper](https://hangar.papermc.io/mysticdrew/JourneyMap) alongside BlueMap. Start Paper once to generate the config. Before players join, change `"useWorldId": "true"` to `"useWorldId": "false"` in `journeymap/server/6.0/journeymap.server.global.config` and restart Paper. Global waypoints still work.

Ask players to back up their server folder under `.minecraft/journeymap/data/mp/` before they join. If they've already joined with world IDs on, keep both folders. Switching back won't merge any waypoints or terrain saved in the newer folder.

If JourneyMap manages personal waypoints on the server, it can move them to the server on login and archive the local copy. Include JourneyMap's world data in your server backups. Personal waypoints stay separate from the shared pins below.

### Sharing sign pins

**Everyone with JourneyMap can find these pins in the waypoint manager.** That includes pins on layers that start hidden and places on a password-protected web map. Check your map before you turn this on.

Add this to `plugins/BlueMapSignMarkers/config.yml`, or change the existing setting.

```yaml
journey-map:
  enabled: true
  visible-by-default: false
```

To share only selected categories, add `categories: [Farm, Points of Interest]` under `journey-map`. Use the full BlueMap layer names, without `G-`. Capitalization doesn't matter. Omit `categories` to share all pin categories or set `categories: []` to share none. After a reload, the plugin removes its waypoints for excluded categories. The pins stay on BlueMap.

Run `/bmsignmarkers reload`. In JourneyMap's waypoint manager, turn on **G-POI** to see the `[poi]` example. With `dynamicCategories` enabled, a `[Pin:Farm]` sign goes in **G-Farm**. Rename the sign and the waypoint should show the new name within a few seconds. Lines of sign text join with spaces in the waypoint name.

**How do I get the same icon on both maps?** Put `:carrot:` on the sign. That's it. Existing pins update too. Changing the icon keeps the same waypoint and each player's visibility choice.

JourneyMap uses item textures from the player's game. BlueMap can also draw icons from models, so its list is longer. If the sign has no icon or the cached Minecraft client has no matching item texture, JourneyMap uses its regular pin. For example, `:stone:` still shows a block on BlueMap. A custom `item-icons.zip` only changes the artwork on the web map.

Sign Markers creates a **G-** group for each selected BlueMap layer with published pins. It removes groups it created when they are empty. A group with the same name created by another plugin or a player stays separate. If you exclude a category and later add it back, JourneyMap receives a new group and new waypoints. Previous visibility choices for the removed group and pins may be lost.

New groups start hidden for each player. Set `visible-by-default: true` to show new groups instead. Pins added later follow the group setting. Players can also hide individual pins.

On upgrade, existing pins move out of **Global** with their waypoint IDs and individual visibility settings intact. Individually hidden waypoints stay hidden even when the group is on. A group starts hidden if the player hid **Global** or had every previous waypoint in that group turned off. Otherwise, the group starts visible. Back up `waypoint-visibility/` with the plugin’s data. It records which groups each player has seen. JourneyMap stores their choices.

Only pins this plugin publishes on at least one BlueMap map get a waypoint. A sign on two maps still gets one. Routes, areas and volumes stay on BlueMap. Signs outside every map's render mask are skipped.

To remove these waypoints, set `enabled: false` and run `/bmsignmarkers reload` **before** removing either plugin. Leave JourneyMap installed until the console reports that sign waypoints are disabled. Your own global waypoints and players' personal waypoints stay where they are.

Server-side sync was tested with JourneyMap 6.0.12 for Paper 26.3 and 26.4.1. Use the JourneyMap build that matches your server. If JourneyMap is missing or incompatible, check the console. BlueMap pins still work.

## Where do the icons come from?

The plugin looks in BlueMap's usual `bluemap` folder or the literal `data` path in BlueMap's `core.conf`. If you have several cached clients, it picks the one that matches the server version.

The Java renderer runs in the background. It saves the results under `item-icon-cache/` in the BlueMap data folder and rebuilds them when the client content, Minecraft version or renderer changes. It also rebuilds missing or damaged packs. The plugin doesn't ship Minecraft artwork or download a separate client.

Compatible add-ons can reuse this generated archive. Each add-on works independently and publishes its own web files. Removing either add-on leaves the other working. Keep the shared cache while either uses it. If the shared archive is missing, the first add-on to start generates it from BlueMap’s cached client. Custom packs stay separate.

If you'd like to use your own pack, put `item-icons.zip` in `plugins/BlueMapSignMarkers/`. Remove it and run `/bmsignmarkers reload` to go back to automatic generation. The offline renderer in `tools/` is optional.

Animated items use a single frame. Some models are simplified. The plugin logs items it can't render and skips them. The reference shows 60 suggestions in ten categories, with up to 24 items per page in search results and **All icons**. If you remove the plugin, the published files stay in the web root.

## Migration and backups

**Back up your worlds and the entire `plugins/BlueMapSignMarkers/` folder together.** Paper stores the creator, creation time and a block ID on each sign. Keep `signs/` private. Its region files contain text from both sides, dye colors and editor IDs.

### Upgrading from 0.9 through 0.9.1.1

Keep the existing `plugins/BlueMapSignMarkers/` folder, including your signs, icon overrides and JourneyMap settings. Back it up before replacing the JAR. Update any links or command menus from `/signmarkers icons` to `/bmsignmarkers icons`. If you customized the website, move `reference-site-name` to `web.site-name` and replace `icon-reference-url` with `web.public-url`. Use the BlueMap root, including any path prefix. Leave these settings unset if you used the defaults. BlueMap Trade Directory is optional.

### Moving from Fabric

1. Stop both servers and make backups. Check that the dimension keys match.
2. Copy `BMSM-Core.json` into `plugins/BlueMapSignMarkers/`. Copy the contents of the old world's marker storage directory into `plugins/BlueMapSignMarkers/signs/`.
3. If your old data is a single `signs.json` file, put it beside `BMSM-Core.json` **only on a fresh installation**. This importer takes priority over existing region files. It renames the old file after verification.
4. Start Paper. Check a known marker in each world before sharing the map.

### When does a sign update?

Paper checks the block on the tick after a player edits it. The plugin also checks tracked signs in loaded chunks. It won't load a chunk just to check a sign. If another tool changes an untracked sign, edit the sign in game or reload that chunk.

When a sign has no saved placement time, the plugin uses the order it found the signs in. If it doesn't know who placed a sign, it keeps that point separate from other players' routes until someone claims it by editing it.

By default, the creator and server operators can edit a marked sign. Use your server's protection plugin to control who can break blocks. Public route and region IDs for player-defined layers omit creator UUIDs.

### What if a save fails?

The plugin saves registry changes in the background every 1,200 ticks and again on a clean shutdown.

If the log reports an unreadable region, the plugin leaves the original file alone and tries to write a separate `.recovery` copy. Stop the server, keep both copies and restore the affected file from a known good backup. Restart to resume saving. If the plugin couldn't scan the entire directory, it pauses all registry writes until a successful restart.

## Troubleshooting

- **Pins appear with a default icon.** Wait for first-run rendering. Check the log for a missing client or an unsupported item. See [Where do the icons come from?](#where-do-the-icons-come-from) for cache and override behavior.
- **The button is missing.** Check both icon flags and confirm `signmarkers/icons.html` exists under the BlueMap web root. Reload BlueMap and refresh the browser.
- **A layer is missing.** Check the active map, layer visibility, distance limits and that map's `render-mask` in `plugins/BlueMap/maps/<id>.conf`. Check point counts and matching labels. For player-defined routes and boundaries, the same player needs to place all the signs.
- **A changed prefix stops matching.** Check the first nonempty line against the new prefix. Reload BlueMap. Re-edit old signs if the registry lacks their original text. Check the log for duplicate prefixes and invalid regexes.

See the [configuration loader](../src/main/java/com/tpwalke2/bluemapsignmarkers/config/ConfigProvider.java) and [dynamic category rules](../src/main/java/com/tpwalke2/bluemapsignmarkers/core/signs/DynamicCategories.java) for implementation details.
