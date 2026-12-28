# Put a sign on BlueMap

[Plugin overview](../README.md) | [Server settings](configuration.md)

Use a regular sign or a hanging sign. Write on either side. Anyone with access to the map may see your text and location.

## Your first pin

On a server with the default settings, write these lines and finish editing the sign.

```text
[poi]
:carrot:
Community Farm
Please replant
```

Open BlueMap and look for the carrot under **Menu > Markers > Points of Interest**. The pin is named **Community Farm**. Select it to read **Please replant**. Leave out the icon line for a normal pin. Your server may use different tags.

![A carrot pin selected beside the fields in BlueMap](images/pin.jpg)

*The map screenshots use BlueMap 5.31 with fictional terrain and sample markers. The example below puts this pin on the Farm layer.*

## Choose an icon

Open **Sign icons** on BlueMap or type `/signmarkers icons` in chat. If chat shows a path, open `signmarkers/icons.html` under the server's BlueMap URL.

![The icon reference with a search field, suggested items and a sample sign](images/icons.jpg)

Browse the 60 suggestions in ten categories or search the full collection. Try `red bed` and select **Red Bed** to copy `:red_bed:`. Paste it anywhere **below** the pin tag. You don't need to hold the item.

- Use the full item ID between colons, without `minecraft:`. Letter case doesn't matter. There are no aliases.
- Only the first code selects an icon. The map hides the codes from the displayed text.
- If the item isn't available, check the spelling against the server's reference. Remove the code to restore the normal pin.

## Create a layer

If your server enables player-defined categories, replace `[poi]` with a typed tag. For example, this puts a pin on the **Farm** layer.

```text
[Pin:Farm]
:carrot:
Community Farm
Please replant
```

Choose a name after the colon. Use 1 to 32 English letters, digits, spaces or hyphens. Start with a letter or digit. Keep the whole tag on the first nonempty line. `[Farm]` by itself won't create a layer. Some names may be reserved.

Open **Menu > Markers** to show or hide a layer. `[Pin:Farm]` and `[Area:farm]` share a layer. Capitalization and repeated spaces in the category don't create another one. The layer appears with its first visible marker and disappears when empty.

![BlueMap's Markers menu showing Farm, Market and Harbor switches](images/layers.jpg)

## Draw a route or boundary

Use the same tag and **exact same name** at each point. Place the signs yourself, in order, in the same world. For a rail route, put this sign at both stations and at each bend in between.

```text
[Line:Rail]
North Loop
```

| Tag | Minimum signs | How to place them |
| --- | ---: | --- |
| `[Pin:Farm]` | 1 | Each sign gets its own pin. An unnamed pin uses the category name. |
| `[Line:Rail]` | 2 | Follow the route from one end to the other. |
| `[Area:Park]` | 3 | Walk the perimeter in order. The last point connects back to the first. |
| `[Volume:Mine]` | 3 | Follow the perimeter. Use different heights for the bottom and top. Equal heights give a one-block volume. |

For a second route in **Rail**, change `North Loop` to a different name. Another player's dynamic route stays separate even if they use the same name. Server-defined groups can connect signs across players.

Dye a member sign to color a dynamic route or boundary. The earliest placed sign with a non-black dye wins. Black counts as undyed. Item icons work on pins only.

## Change or remove a marker

Edit your sign to change its label. Remove the tag or break the sign to remove that point. Check the other side for another matching tag. If too few points remain, the route or region disappears. Creator checks on dynamic signs apply to text edits. Block protection depends on the server.

If nothing appears, check the map and layer, then check the tag. For a route or region, check that each point has the same name, including capitalization. A server can limit which locations appear on a map.
