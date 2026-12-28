# Paper changelog

## 0.9 (unreleased)

First version in this fork's Paper version history. Based on [Fabric revision 07f045c](https://github.com/tpwalke2/BlueMapSignMarkers/tree/07f045cef4990d8ae3e88d3966ff5e14558f9d41).

### For players

- Create optional layers from `[Pin:Farm]`, `[Line:Rail]`, `[Area:Park]` or `[Volume:Mine]`. Players can share a category without joining each other's routes.
- Select a pin icon with a code such as `:carrot:`. Browse 60 suggestions or search all published items using **Sign icons** or `/signmarkers icons`.
- Edit your own dynamic signs. Block protection remains the server's responsibility.

### For server owners

- Run the plugin on Paper 26.3 with Java 25 and BlueMap 5.31. Existing static groups support both sign faces, literal and regex matching, geometry, dye colors and map render masks.
- Generate icons from BlueMap's matching cached Minecraft client. Pins refresh when the icons are ready. An optional custom pack takes precedence.
- Reserve names for other plugins, hide the reference button or customize the reference header and command link.
- Discover signs in loaded chunks, persist marker identity on signs and save registry changes periodically. Unreadable regions are protected against overwrites.

### Upgrading

Back up the worlds and private sign registry together. See the [migration notes](README.md#installation) before importing existing data. Dynamic categories default to off. Fresh installations enable item icons. Older configs need an explicit `"itemIcons": true`. See the [settings and examples](docs/configuration.md).
