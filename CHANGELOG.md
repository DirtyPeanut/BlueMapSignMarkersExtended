# What's new in BlueMap Sign Markers Extended

Versions use four numbers for milestone, major feature, minor feature and bug fix, in that order.

## 0.9.3.0

### What's new

- **Find markers in chat.** Use `/bmsignmarkers search iron` to search published markers. Distances include height. Hover for coordinates or click to open BlueMap when the server has a public URL.
- **Check your signs and limits.** Run `/bmsignmarkers list` or filter by category with `/bmsignmarkers list Farm`. Unfinished routes and boundaries count toward your limits too.
- **Choose which pins go to JourneyMap.** Set `journey-map.categories` to the BlueMap layers you want to share. Leave it out to keep sharing all pin categories.
- **JourneyMap groups follow BlueMap layers.** Look for **G-POI** for `[poi]` signs. If your server shares the Farm layer, turn on **G-Farm** to see its pins. You can still hide individual pins.

### Other improvements

- **Added `/bmsignmarkers help`.** Lists the commands you can run and what each one does. `/bmsignmarkers` opens the icon directory when item icons are enabled.
- **Separated status access from marker limits.** `bluemapsignmarkers.status` grants access to `/bmsignmarkers status`. The new `bluemapsignmarkers.bypass.limits` permission lets players ignore marker, category and shape point limits.
- **Renamed `/bmsignmarkers web` to `/bmsignmarkers reload web`.** This command updates sign labels, tooltips and the icon directory from a staged plugin JAR without restarting Paper. Use `/bmsignmarkers reload` after editing the configuration.
- **Updated tab completion.** If you have the `bluemapsignmarkers.reload` permission, Tab now suggests `web` under `reload`.

### Bug fixes

- Invalid commands used to show everyone the full command list, including admin commands. Players now see only the commands they can use.
- Command help and tab completion no longer suggest `icons` when the server has item icons disabled.

### Upgrading from 0.9.2.0

Replace the JAR and restart Paper. Update any scripts or command menus that use `/bmsignmarkers web`. The old command has been removed. Existing signs and settings stay the same. For versions before 0.9.2.0, check the [earlier upgrade steps](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/main/docs/configuration.md#upgrading-from-09-through-0911) first.

Everyone can use `bluemapsignmarkers.search` and `bluemapsignmarkers.list` by default. Review search access if your web map requires a login. Chat search includes published sign text and coordinates.

Sign Markers moves synced pins into their new groups automatically. Keep `waypoint-visibility/` so players retain their individual settings. Groups with no previously visible waypoints stay hidden on upgrade. New groups start hidden by default. New pins follow the group setting.

Operators have status access and bypass marker limits by default. If you set `bluemapsignmarkers.admin` in your permissions manager, move its grants and denials to `bluemapsignmarkers.status` and `bluemapsignmarkers.bypass.limits` to keep the same behavior. The old permission has been removed.

[Player guide](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/main/docs/player-guide.md) · [Server settings](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/main/docs/configuration.md)

## 0.9.2.0

### What's new

- **Customize the icon directory.** Add your server name, logo, page title and brand colors. You can also supply your own stylesheet.
- **Link to your own player guide.** Add a link to your server's instructions directly on the icon directory.
- **Customize the BlueMap button.** Rename or hide the Sign icons button while keeping the directory accessible through chat and direct links.
- **Reload settings without restarting.** Use `/bmsignmarkers reload` to apply configuration changes and recheck signs in loaded chunks without reloading BlueMap.
- **Check plugin status.** Use `/bmsignmarkers status` to check BlueMap and JourneyMap connections, tracked signs, icon availability and pending chunk checks.

### Other improvements

- Compatible BlueMap addons can share generated item icons, avoiding duplicate rendering and storage.
- Better handling of long button labels on smaller screens.
- Improved error reporting when configuration changes or icon generation fail.
- Improved JourneyMap waypoint visibility storage compatibility.
- The icon directory now uses a compass as its default header icon.

### Upgrading from 0.9.1.1

Replace the JAR and restart Paper. Existing signs and marker settings require no changes.

- `/signmarkers` has been replaced by `/bmsignmarkers`.
- The new `bluemapsignmarkers.reload` permission defaults to operators.
- If you customized the icon directory, move `reference-site-name` to `web.site-name` and replace `icon-reference-url` with `web.public-url` pointing to your BlueMap root.

[Player guide](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/main/docs/player-guide.md) · [Server settings](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/main/docs/configuration.md)

## 0.9.1.1 beta

### What's new

- **Read the full pin name in BlueMap's marker list.** Put "Ancient Ruins" on one line and "of the North" on the next. The list shows "Ancient Ruins of the North". Click the pin and the message still appears on two lines.

### Bug fixes

- BlueMap's marker list now shows `&`, `<` and `>` as written on the sign.
- Pins with those characters in their names now sync to JourneyMap too.

### Upgrading from 0.9.1

Replace the Sign Markers JAR and restart Paper. Existing signs update automatically.

[Player guide](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9.1.1/docs/player-guide.md) · [Server settings](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9.1.1/docs/configuration.md)

## 0.9.1 beta

### What's new

- **See sign pins in JourneyMap.** Server owners can share BlueMap sign pins as global waypoints. Edit a sign to update the waypoint or break it to remove it.
- **Choose which pins to show.** Shared waypoints start hidden by default. Open **Global** in JourneyMap's waypoint manager and turn on the ones you want.
- **Use the same item icon on both maps.** JourneyMap uses the matching item texture when available. Change `:carrot:` to `:wheat:` and the waypoint updates. Remove the code to go back to a regular pin.

### Other improvements and bug fixes

- JourneyMap joins multiple lines of sign text into one waypoint name.
- Each player keeps their own visibility settings when a sign changes or the server restarts.
- Existing signs pick up their item icons without an edit.

### Upgrading from 0.9

Replace the Sign Markers JAR and restart Paper. If you're running an earlier 0.9.1 beta, the updated build includes the icon and multiline name fixes. Keep only one Sign Markers JAR in `plugins/`.

JourneyMap sync is off by default. If players already use the client mod, [check the world ID setting](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9.1/docs/configuration.md#keeping-existing-maps-and-waypoints) before adding JourneyMap to the server. Otherwise their existing maps and waypoints may appear to be missing.

Tested with Java 25 and BlueMap 5.31 on Paper 26.3 and 26.4.1 beta. JourneyMap sync was tested with JourneyMap 6.0.12 on Paper 26.3.

[JourneyMap setup](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9.1/docs/configuration.md#journeymap) · [Player guide](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9.1/docs/player-guide.md) · [Server settings](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9.1/docs/configuration.md)

## 0.9 beta

### What's new

- **Mark a spot on BlueMap.** This is the first Paper release of this fork of [Tom Walker's BlueMap Sign Markers for Fabric](https://github.com/tpwalke2/BlueMapSignMarkers). Put `[poi]` on the first line of a sign and the name below it. Edit the sign to update the pin or break it to remove it.
- **Pick an icon for each pin.** Put `:carrot:` below the tag on your farm sign. Click **Sign icons** on BlueMap or type `/signmarkers icons` in Minecraft to find more.
- **Create your own map layers.** If your server allows it, use `[Pin:Farm]` to create a Farm layer. Players can share a layer while keeping their routes and boundaries separate.
- **Read the sign on the map.** Click a pin to expand the message beside it. In game, marker tags and icon codes stay hidden by default. Open the sign to edit the original lines.

### Other improvements

- Server owners can choose who can create layers, add markers or edit another player's signs. Limits on signs, player-created categories and points per route or boundary are off by default.
- Keep fixed groups alongside player-created layers and reserve names for other plugins. Player-created layers sort alphabetically starting at priority 100 by default.
- Sign Markers builds the icon directory from BlueMap's cached Minecraft files. You can supply your own icon pack, change the page title or hide the map button.
- Run `/bluemap reload` to apply display, limit and icon page changes. If the core configuration fails to load, Sign Markers keeps the last working settings.
- Sign Markers tracks signs as chunks load and saves changes every 1,200 ticks. If it can't read a region file, it leaves the original alone.

### Installation

Put the Sign Markers JAR in `plugins/` alongside BlueMap and restart Paper. Tested with Java 25 and BlueMap 5.31 on Paper 26.3 and 26.4.1 beta build 93.

Moving from Fabric? [Back up your worlds and sign data together](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9/docs/configuration.md#migration-and-backups). If your configuration doesn't include `itemIcons`, add `"itemIcons": true` to use item codes. Enable `dynamicCategories` separately to let players create layers.

[Player guide](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9/docs/player-guide.md) · [Server settings](https://github.com/DirtyPeanut/BlueMapSignMarkersExtended/blob/v0.9/docs/configuration.md)
