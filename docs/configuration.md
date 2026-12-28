# Server configuration

[Installation](../README.md#installation) | [Player guide](player-guide.md) | [Version history](../CHANGELOG.md)

Both files belong in `plugins/BlueMapSignMarkers/`. The plugin creates `BMSM-Core.json`. Create `config.yml` only if you want to change the reference header or provide a public URL.

## BMSM-Core.json

Back up the file, edit it as JSON and run `/bluemap reload`. Refresh the map in your browser after changing the button. Use JSON booleans such as `true`, without quotes.

### Fresh installation

This short configuration is equivalent to the fresh defaults. It supports `[poi]` and item icons without enabling player-defined categories.

```json
{
  "markerGroups": [
    {"prefix": "[poi]", "name": "Points of Interest"}
  ],
  "dynamicCategories": false,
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
| `reservedCategories` | `[]` | Names without brackets to exclude while dynamic categories are enabled. See the example below. |
| `itemIcons` | `true` | Parse item codes on pins and publish icons and the searchable reference. **Omitting this key in an existing JSON file means false.** |
| `showIconButton` | `true` | Add **Sign icons** to BlueMap when icons are published. Omitted keys also default to true. Set false to hide the button while keeping the page. |
| `shutdownAwaitSeconds` | `5` | Positive integer seconds to wait for marker work when BlueMap disables. Invalid values fall back to 5. |

### Combine fixed and player-defined layers

To upgrade without losing existing groups, keep your current `markerGroups` and set `dynamicCategories` and `itemIcons` to `true`. This example keeps a fixed public layer and leaves a sign tag for another plugin.

```json
{
  "markerGroups": [
    {"prefix": "[info]", "name": "Visitor information"}
  ],
  "dynamicCategories": true,
  "reservedCategories": ["Gate"],
  "itemIcons": true,
  "showIconButton": true,
  "shutdownAwaitSeconds": 5
}
```

- `[info]` creates a fixed pin. `[Pin:Farm]` creates a pin in **Farm**. For dynamic layers only, set `markerGroups` to `[]`.
- `[Pin:Gate]` cannot create a dynamic category. A plain `[Gate]` on the **first physical line of either side** excludes the whole sign, even if the opposite side would match `[info]`. Reservation ignores case and repeated spaces. List each spelling you need to reserve.
- Other signs use the first matching static group on the first nonempty line of a side. If none matches, the parser tries a complete typed tag. A broad static regex can capture typed tags.

All four [dynamic types](player-guide.md#draw-a-route-or-boundary) share one layer per normalized category. The plugin uses a 3-pixel stroke (`#2DACEAFF`) and fill `#2DACEA44` where applicable. Players can dye dynamic geometry. Static group settings apply only to their own groups.

## Static groups

Each entry in `markerGroups` describes one layer. Use distinct names. The plugin ignores fields that don't apply to the selected type and can log warnings.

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

Text after a literal prefix can supply the label. Otherwise the first nonempty text below the tag becomes the label. For a regex put the name below the matching line. Static geometry connects points with the same group and label in the same world, even across players. Use at least two points for a line or three for a region. Place them in drawing order.

### Static examples

The following configuration demonstrates every static type. It enables item codes explicitly. Supply `assets/store.png` in the BlueMap web root if using the Stores group.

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

## config.yml

These optional Paper settings are separate from the JSON file. Restart Paper after editing them. Replace the example hostname and include any path prefix used by your map.

```yaml
reference-site-name: "Willow Creek"
icon-reference-url: "https://map.example.org/signmarkers/icons.html"
```

| Key | Default | Effect |
| --- | --- | --- |
| `reference-site-name` | `BlueMap Sign Markers` | Header on the generated page. A blank value keeps the default. |
| `icon-reference-url` | Empty | Full HTTP or HTTPS URL sent as a clickable link by `/signmarkers icons`. Without it the command gives a relative path. This does not move the page or change the map button's destination. |

## Troubleshooting

- **Pins appear with a default icon.** Wait for first-run rendering. Check the log for a missing client or an unsupported item. See [automatic icon generation](../README.md#automatic-icon-generation) for cache and override behavior.
- **The button is missing.** Check both icon flags and confirm `signmarkers/icons.html` exists under the BlueMap web root. Reload BlueMap and refresh the browser.
- **A layer is missing.** Check the active map, layer visibility, distance limits and that map's `render-mask` in `plugins/BlueMap/maps/<id>.conf`. Check point counts and matching labels. Dynamic geometry also requires a common creator.
- **A changed prefix stops matching.** Check the first nonempty line against the new prefix. Reload BlueMap. Re-edit old signs if the registry lacks their original text. Check the log for duplicate prefixes and invalid regexes.

See the [configuration loader](../src/main/java/com/tpwalke2/bluemapsignmarkers/config/ConfigProvider.java) and [dynamic category rules](../src/main/java/com/tpwalke2/bluemapsignmarkers/core/signs/DynamicCategories.java) for implementation details.
