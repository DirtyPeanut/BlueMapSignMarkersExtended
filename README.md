<img align="right" width="116" height="116" src="docs/images/logo.png" alt="BlueMap Sign Markers Extended">

# BlueMap Sign Markers Extended

An independent Paper port of [Tom Walker's BlueMap Sign Markers for Fabric](https://github.com/tpwalke2/BlueMapSignMarkers), with extended features for non-admin players and optional JourneyMap integration.

Server owners can let players create their own map layers and choose an icon for each pin.

**[Latest published release on GitHub](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/releases/latest)** · [Hangar](https://hangar.papermc.io/DirtyPeanut/BlueMapSignMarkersExtended) · [Player guide](docs/player-guide.md) · [Server settings](docs/configuration.md) · [What's new](CHANGELOG.md)

## What was ported from the original?

Put `[poi]` on either side of a regular or hanging sign to mark a spot on BlueMap. Edit the sign and the marker updates. Break the sign and the marker goes away.

Server owners can set up marker groups for pins, lines, areas and volumes. The Paper port also supports custom tags, regular expressions, group icons and dye colors.

## What does Extended add?

- **Player-created layers.** A sign with `[Pin:Farm]` automatically creates a **Farm** layer. Players can share a map layer while keeping their individual routes and boundaries separate.
- **Item icons.** Put `:carrot:` on a farm sign to mark it with a carrot.
- **Searchable icon directory.** Built automatically from BlueMap's Minecraft files. Players can browse items and copy their codes from **Sign icons** on BlueMap.
- **Hidden sign tags and icon codes.** Players see the message in game. The tags and icon codes are still there when they edit the sign.
- **Expandable map pins.** Click a pin to read the full sign.
- **Server controls.** Set permissions and limits, reserve layer names and choose the order of layers on the map.
- **Optional JourneyMap integration.** Share pins and their item icons as global waypoints. New waypoints are hidden by default. Each player can show or hide them individually.

Player-created layers and JourneyMap sync are off by default. Server owners can enable either one independently.

## On BlueMap

![Two farm pins on BlueMap with separate layers for Farm, Market and Harbor](docs/images/layers.jpg)

![An expanded carrot pin showing Community Farm and Please replant](docs/images/pin.jpg)

![The searchable sign icon directory with suggested Minecraft items grouped by category](docs/images/icons.jpg)

## Install

Requires Paper, BlueMap and Java 25. Players can join with vanilla Minecraft. Only players who want to see waypoints in JourneyMap need the client mod.

Tested with Java 25 and BlueMap 5.31 on Paper 26.3 build 278 and Paper 26.4.1 beta build 93. Server-side waypoint sync was tested with JourneyMap 6.0.12 for each Minecraft version.

1. Install BlueMap for Paper and make sure the map works.
2. Download the plugin JAR from GitHub or Hangar and put it in the server's `plugins/` folder. Remove the previous Sign Markers JAR if you're updating.
3. Restart Paper. With the default settings, a sign with `[poi]` on the first line and a name on the second shows up under **Points of Interest** on BlueMap.

Existing signs with matching tags can show up as chunks load. Anyone with access to the map can read those signs and see their locations.

### Upgrading from 0.9 through 0.9.1.1

Keep the existing `plugins/BlueMapSignMarkers/` folder, including your signs, icon overrides and JourneyMap settings. Back it up before replacing the JAR. Update any links or command menus from `/signmarkers icons` to `/bmsignmarkers icons`. If you customized the website, move `reference-site-name` to `web.site-name` and replace `icon-reference-url` with `web.public-url`. Use the BlueMap root, including any path prefix. Leave these settings unset if you used the defaults. BlueMap TradeDirectory is optional.

## Commands and permissions

Edit `plugins/BlueMapSignMarkers/config.yml`. Run `/bmsignmarkers reload` and refresh the browser. Use `/bmsignmarkers status` to check the connection and item icons. Restart Paper if the Java code or `web.directory` changes. JourneyMap sharing is opt-in. Set `web.show-button: false` to hide the map button while keeping the page and command.

| Command | Permission | Default |
| --- | --- | --- |
| `/bmsignmarkers` or `/bmsignmarkers icons` | `bluemapsignmarkers.icons` | Everyone |
| `/bmsignmarkers status` | `bluemapsignmarkers.admin` | Operators |
| `/bmsignmarkers reload` | `bluemapsignmarkers.reload` | Operators |
| `/bmsignmarkers web` | `bluemapsignmarkers.reload` | Operators |

### Publish a web-only update

Use this for changes to the website alone. For a version upgrade, replace the JAR and restart Paper.

1. Build the JAR with only the existing templates in `src/main/resources/reference/` changed. Keep the same Java code, version and build tools.
2. Upload the finished JAR to Paper's update folder (normally `plugins/update/`) under the exact filename of the installed JAR. Keep the running file in place.
3. Run `/bmsignmarkers web`. Refresh `icons.html` and hard-refresh any open BlueMap tabs to see map script and style changes.
4. Leave the staged file in place. The running plugin keeps the templates across configuration reloads. Paper installs the JAR at the next normal restart.

The command compares both archives and reads only supported web templates. It keeps the configured branding and generated data. A failed check leaves the page unchanged. Paper can still install a rejected JAR on restart, so move any unwanted update out of the update folder. To roll back before restart, stage a copy of the original JAR and run the same command again.

## Guides

- [Player guide](docs/player-guide.md) covers sign examples, item icons, routes and boundaries.
- [Server configuration](docs/configuration.md) covers fixed and player-created layers, permissions, limits and migration from Fabric.
- [JourneyMap setup](docs/configuration.md#journeymap) covers global waypoints and icon sync. If players already use the client mod, [check the world ID setting](docs/configuration.md#keeping-existing-maps-and-waypoints) before adding JourneyMap to the server. Otherwise their existing maps and waypoints may look like they're missing.

## Build and verify

Use the Gradle wrapper with JDK 25. Run `gradlew.bat clean build` on Windows or `sh gradlew clean build` on Linux and macOS. Install the JAR in `build/libs/` without the `-sources` suffix. See the [changelog](CHANGELOG.md) for the four-part version scheme.

Run `node --test src/test/js/labels.test.cjs` to verify the BlueMap sidebar labels.

To check the build in game, try both sides of a hanging sign. Cancel an edit, dye the sign and remove its support. Check the map after unloading the chunk, running `/bluemap reload` and restarting Paper. If you have multiple maps of the same world, check each map's render mask.

## Credits and license

Based on [Tom Walker's original Fabric mod at 07f045c](https://github.com/tpwalke2/BlueMapSignMarkers/tree/07f045cef4990d8ae3e88d3966ff5e14558f9d41). Released under the [MIT license](LICENSE).

The Paper port and extended features were developed with AI assistance. The plugin icon combines the BlueMap logo with Minecraft's sign and paper icons. Screenshots show BlueMap and the plugin's icon directory.
