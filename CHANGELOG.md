# What's new in BlueMap Sign Markers Extended

Versions use four numbers for milestone, major feature, minor feature and bug fix, in that order.

## 0.9.1.1 beta

BlueMap's marker list now shows the full name on multiline signs. A sign with "Ancient Ruins" on one line and "of the North" on the next appears as "Ancient Ruins of the North" in the list. Click the pin and the message still appears on two lines.

The updated 0.9.1.1 build also shows angle brackets and ampersands as written in the marker list. Pins with those characters now sync to JourneyMap too.

If you already installed 0.9.1.1, replace the previous JAR and restart Paper. Refresh BlueMap to load the fix. Existing signs update automatically.

## 0.9.1 beta

JourneyMap now uses the item icon on your sign when it has a matching texture. Change `:carrot:` to `:wheat:` and the same waypoint updates. Remove the code to go back to a regular pin. Existing signs work without an edit.

You can now [share sign pins as JourneyMap global waypoints](docs/configuration.md#journeymap). It's off by default. Edit the sign to rename the waypoint or break it to remove it.

The updated 0.9.1 build joins multiline sign names with spaces. Synced waypoints start hidden individually. Players can turn them on under **Global** and keep their choices after a restart. If you installed an earlier 0.9.1 beta, replace the JAR and restart Paper.

## 0.9 beta

This is the first Paper version in this fork. It runs on Paper 26.3 with Java 25 and BlueMap 5.31. See [what changed from the original Fabric mod](README.md#what-does-extended-add).

### For players

- Signs hide marker tags and icon codes by default. Open the sign to edit the original lines.

- **Pick your own icon.** Put `:carrot:` below the tag on your farm sign. Click **Sign icons** on BlueMap or type `/signmarkers icons` in Minecraft to find more.
- **Make your own map layers** if your server allows it. You can share a layer with other players without connecting their routes to yours.
- **Click a pin to read the sign.** The bubble expands beside the icon. Each line stays on one line and the tip still points to the sign.

The [player guide](docs/player-guide.md) has signs you can copy.

### For server owners

- Choose who can start a layer, add a marker or edit someone else’s sign. [See the permissions and limits](docs/configuration.md#permissions).
- Set a sign limit per player or a point limit for each route or boundary. You can also limit player-created categories. All limits are off by default.
- Run `/bluemap reload` to pick up changes to the sign display, limits and icon page settings. If the core file fails to load, the plugin keeps the last working settings.
- Tested on Paper 26.4.1 beta build 93 with BlueMap 5.31 in addition to Paper 26.3.

- Player-created layers now sort alphabetically starting at 100. [Change the starting number or turn off alphabetical sorting](docs/configuration.md#layer-order) in `BMSM-Core.json`.

- Keep your fixed groups or let players create categories alongside them. You can reserve names that another plugin uses.
- The plugin generates icons from the Minecraft client BlueMap already has. You can supply your own pack, change the page title or hide the map button.
- The plugin tracks signs as chunks load and saves changes every 1,200 ticks. If it can't read a region file, it leaves the original alone.

**Before upgrading**, [back up your worlds and sign data together](docs/configuration.md#migration-and-backups). If your existing configuration doesn't include `itemIcons`, add `"itemIcons": true` to use item codes. Turn on `dynamicCategories` separately if you want players to create layers.
