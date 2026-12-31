<img align="right" width="116" height="116" src="docs/images/logo.png" alt="BlueMap Sign Markers Extended">

# BlueMap Sign Markers Extended

Players can add pins, routes and boundaries to BlueMap with signs in Minecraft. This is an independent Paper port of [Tom Walker’s BlueMap Sign Markers for Fabric](https://github.com/tpwalke2/BlueMapSignMarkers).

**[Download](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/releases/latest)** · [Installation](#install) · [Player guide](docs/player-guide.md) · [Server settings](docs/configuration.md) · [Changelog](CHANGELOG.md)

![An expanded carrot pin showing Community Farm and Please replant](docs/images/pin.jpg)

## Features

### What was ported from the original?

Place a regular or hanging sign with a configured tag on either side. Editing the sign updates the marker. Breaking the sign removes it. Server owners can define groups for pins, lines, areas and volumes with custom tags, regular expressions, group icons and dye colors.

### What does Extended add?

| Feature | How it works |
| --- | --- |
| In-game search | Find published markers with `/bmsignmarkers search farm`. Use `/bmsignmarkers list` to see your signs and limits. |
| Player-created layers | Players can share a layer such as `[Pin:Farm]` while keeping their routes and boundaries separate. |
| Item icons | Choose an icon per pin. For example, `:carrot:` marks a farm with a carrot. |
| Icon directory | Search Minecraft items in **Sign icons** on BlueMap and copy their codes. |
| Sign text | Hide tags and icon codes in game while keeping them available when editing. |
| Expandable pins | Click a pin to read the full message. |
| Server settings | Set permissions and limits, reserve layer names and arrange layers on the map. |
| JourneyMap | Choose which BlueMap layers share pins. Players can toggle a whole layer or individual pins. |

## Compatibility

| Component | Requirement | Tested versions |
| --- | --- | --- |
| Paper | Required | 26.3 build 278 and 26.4.1 beta build 93 |
| Java | Required | 25 |
| BlueMap | Required | 5.31 |
| JourneyMap | Optional. Shares sign waypoints | 6.0.12 |

Players can join with vanilla Minecraft. Only players who want JourneyMap waypoints need the client mod. The Paper plugin runs independently of the Fabric mod.

## Install

1. Install BlueMap on Paper and verify that the map opens in a browser.
2. Stop Paper. Place the [release JAR](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/releases/latest) in `plugins/`. If updating, read the [upgrade notes](CHANGELOG.md#upgrading-from-0920) and replace the old JAR.
3. Start Paper. As an operator, run `/bmsignmarkers status` to check the connection and item icons. Use `/bmsignmarkers help` to see the commands you can run.
4. Put `[poi]` on the first line of a sign and `Community Farm` on the second. Look under **Points of Interest** on BlueMap.

## Documentation

### For players

- [Find a marker](docs/player-guide.md#how-do-i-find-a-marker) or [check your sign limits](docs/player-guide.md#how-many-signs-can-i-place)
- [Place a pin](docs/player-guide.md)
- [Choose an item icon](docs/player-guide.md#how-do-i-pick-an-icon)
- [Create a shared layer](docs/player-guide.md#can-i-make-my-own-category)
- [Draw a route or boundary](docs/player-guide.md#draw-a-route-or-boundary)

### For server owners

- [Server settings](docs/configuration.md) and [commands](docs/configuration.md#commands-and-permissions)
- [Permissions](docs/configuration.md#permissions) and [limits](docs/configuration.md#limits)
- [Fixed groups and player-created layers](docs/configuration.md#combine-fixed-and-player-defined-layers)
- [Icon directory and website settings](docs/configuration.md#website-settings)
- [JourneyMap setup](docs/configuration.md#journeymap)
- [Migration and backups](docs/configuration.md#migration-and-backups)
- [Troubleshooting](docs/configuration.md#troubleshooting)

## Known limitations

Existing signs with matching tags can appear as chunks load. Anyone with map access can read published signs and see their locations. Players with `bluemapsignmarkers.search` can also read published marker details and coordinates in chat, even if the website requires a login.

Player-created layers and JourneyMap sharing are off by default. Before adding JourneyMap to an existing server, [check the world ID setting](docs/configuration.md#keeping-existing-maps-and-waypoints). A different world ID can make existing client maps and waypoints appear to be missing.

## Development

See [Contributing](CONTRIBUTING.md) for the build environment, tests and pull request workflow.

## Support and contributing

[Report a bug or request a feature](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/issues/new/choose). Include the plugin version and Paper build with bug reports. Follow the [private reporting instructions](SECURITY.md) for security issues.

## Credits and license

Based on [Tom Walker's original Fabric mod at 07f045c](https://github.com/tpwalke2/BlueMapSignMarkers/tree/07f045cef4990d8ae3e88d3966ff5e14558f9d41). Released under the [MIT license](LICENSE).

## AI disclosure

The Paper port and extended features were developed with AI assistance. The plugin icon combines the BlueMap logo with Minecraft's sign and paper icons. Screenshots show BlueMap and the plugin's icon directory.
