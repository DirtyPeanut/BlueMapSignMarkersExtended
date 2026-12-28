<img align="right" width="116" height="116" src="docs/images/logo.png" alt="BlueMap Sign Markers Extended">

# BlueMap Sign Markers Extended

Put a sign in Minecraft and it'll show up on BlueMap. You can mark a farm with a carrot, draw a rail line between stations or outline a park. Players can join with the vanilla game.

**[How to use signs](docs/player-guide.md)** · [Server settings](docs/configuration.md) · [What's new in 0.9.1](CHANGELOG.md)

![BlueMap with two Farm pins and separate layers for Market and Harbor](docs/images/layers.jpg)

*BlueMap 5.31 with a sample map. Turn off Farm and both farm pins disappear. The market and ferry stay on the map.*

By default, signs hide marker tags and icon codes in game. Players see the full text when editing. [Change how signs look](docs/configuration.md#in-game-sign-text).

## Installation

You'll need **Paper 26.3 or 26.4.1**, **BlueMap 5.31 for Paper** and **Java 25**. We build with Paper 26.3 build 278. We also tested the same plugin on Paper 26.4.1 beta build 93 with BlueMap 5.31 and Java 25.

1. Remove the previous Sign Markers JAR if you're updating. Put the [Hangar download](https://hangar.papermc.io/DirtyPeanut/BlueMapSignMarkersExtended/versions/0.9.1) or the CurseForge download in `plugins/` alongside BlueMap. The filenames differ. Install only one. If you're [building it yourself](#build-and-verify), use the JAR in `build/libs/` and leave out the sources JAR.
2. Restart Paper.
3. Place a sign with `[poi]` on the first line and a name on the second. Look under **Menu > Markers > Points of Interest** on BlueMap.

The plugin checks signs in loaded chunks at startup and as more chunks load. Existing signs can show up too. Before you share your map, check who can edit signs and which tags you've enabled.

## JourneyMap

Already have players using JourneyMap? [Check the world ID setting](docs/configuration.md#keeping-existing-maps-and-waypoints) before they join with the server plugin installed. Otherwise their map may look empty.

Want the same farm on your in-game map? Server owners can [turn on global waypoints](docs/configuration.md#journeymap). Put `:carrot:` on the sign and you'll see a carrot on both maps. Change it to `:wheat:` and the waypoint changes too. If JourneyMap doesn't have a matching item icon, you'll see a regular pin. Break the sign and the waypoint disappears.

## Player-defined layers and icon codes

Want players to make their own categories? Open `plugins/BlueMapSignMarkers/BMSM-Core.json` and set `dynamicCategories` to `true`. Keep your existing `markerGroups` if you still want tags like `[poi]` to work.

If you **only** want player-defined layers, use this instead.

```json
{
  "markerGroups": [],
  "dynamicCategories": true,
  "dynamicCategorySorting": 100,
  "sortDynamicCategoriesAlphabetically": true,
  "reservedCategories": [],
  "itemIcons": true,
  "showIconButton": true,
  "shutdownAwaitSeconds": 5
}
```

Run `/bluemap reload`. Players can now put a sign like this at their farm.

```text
[Pin:Farm]
:carrot:
Community Farm
Please replant
```

The first player to use `[Pin:Farm]` creates the **Farm** layer. Other players can add their own pins to it. When the last visible marker is gone, the layer goes away too.

BlueMap lists player-created layers alphabetically starting at priority 100. You can [change the order](docs/configuration.md#layer-order) without changing the signs.

See the [player guide](docs/player-guide.md) for routes and boundaries. The [configuration reference](docs/configuration.md) shows how to keep fixed groups and reserve names for other plugins.

## Who can put a sign on the map?

Everyone can use the tags you enable. You can let players add pins to Farm without letting them start new categories. You can also limit how many signs each player gets. All four limits start at zero, which means unlimited.

See [permissions](docs/configuration.md#permissions) and [what counts toward each limit](docs/configuration.md#limits). Run `/bluemap reload` after changing the settings. Existing signs stay in place.

## Automatic icon generation

You don't need to make an icon pack. Once BlueMap is ready, the plugin uses the matching `minecraft-client-<version>.jar` from BlueMap's data folder. While it builds the icons, players see regular pins. The pins update automatically when the icons are ready.

Click **Sign icons** on BlueMap to browse the available items. The button opens `signmarkers/icons.html` under your map's web address. To give players a clickable link in chat, [set the public URL](docs/configuration.md#configyml).

**Upgrading?** New installs have item icons turned on. If your existing JSON file doesn't have `itemIcons`, add `"itemIcons": true`. Player-defined categories are off by default in both cases.

## What the Paper fork adds

This is an independent Paper port of [Tom Walker's Fabric mod at 07f045c](https://github.com/tpwalke2/BlueMapSignMarkers/tree/07f045cef4990d8ae3e88d3966ff5e14558f9d41), under the [MIT license](LICENSE).

| Feature | Original Fabric mod at 07f045c | Paper 0.9.1 |
| --- | --- | --- |
| Server | Fabric | Paper |
| Fixed groups | Pins, lines, areas and volumes with literal or regex tags | Same options, including dye colors and map render masks |
| Who creates layers? | Server admins | Admins can also let players create their own |
| Who can connect signs on a route? | Anyone using the same group and name | Same for fixed groups. Each player's own routes stay separate on player-defined layers. |
| Who picks the pin icon? | Admins set an image for the group | Players can also put an item code on a sign |
| Where do icons come from? | Admins supply images | The plugin builds a searchable collection from BlueMap's cached client and adds a **Sign icons** button |

## Configuration

See [server settings](docs/configuration.md) for defaults and examples, [migration and backups](docs/configuration.md#migration-and-backups) if you're moving from Fabric, or [troubleshooting](docs/configuration.md#troubleshooting) if a marker doesn't show up.

## Build and verify

Run `./gradlew clean build` or `gradlew.bat clean build` with JDK 25. The tests cover sign parsing, saving and rendering, including a simulated BlueMap lifecycle.

For an in-game check, try both sides of a hanging sign. Cancel an edit, dye a sign and remove its support. Check the map after unloading the chunk, running `/bluemap reload` and restarting Paper. If you have multiple maps of the same world, check each map's render mask.
