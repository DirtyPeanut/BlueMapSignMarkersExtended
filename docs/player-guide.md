# How do I add a pin to BlueMap?

[Installation](../README.md#install) · [Server settings](configuration.md) · [What's new](../CHANGELOG.md)

Place a sign where you want the pin to show up. You can use either side of a regular sign or a hanging sign.

Let's say you have a community farm and you want people to remember to replant. Put this on your sign.

```text
[poi]
:carrot:
Community Farm
Please replant
```

Look for the carrot on the map. The tip of the pin points to your sign. Click the pin to see the text next to the carrot. Click anywhere else on the map to close it.

Using JourneyMap? If your server shares pins, turn on **G-POI** in the waypoint manager and look for the carrot next to Community Farm. New groups start hidden by default. You can turn individual pins on or off inside the group.

Edit the sign to change the name or icon for everyone. Try replacing `:carrot:` with `:wheat:`. If you remove the code or JourneyMap doesn't have that item icon, you'll see a regular waypoint in JourneyMap. Break the sign to remove the pin from both maps.

![A carrot beside Community Farm and Please replant on separate lines](images/pin.jpg)

`[poi]` puts the pin under **Points of Interest**. `:carrot:` gives it a carrot icon. If you just want a regular pin, skip the carrot and put the name on the second line.

Anyone who can see the map can see what you wrote and where you put the sign.

## Where did the first two lines go?

By default, the tag and icon code disappear when you click **Done**. On the farm sign above, you’ll just see **Community Farm** and **Please replant** in the middle. Open the sign to edit it and all four lines are there. If you only wrote a tag and an icon, the sign may look blank.

## How do I pick an icon?

Click **Sign icons** on BlueMap. You can also type `/bmsignmarkers icons` in Minecraft to find the page. Use `/bmsignmarkers help` to see which commands you can run.

![Sign icons page with a search box above the suggested icons](images/icons.jpg)

The 60 icons you see when you open the page are just suggestions. Search for any item or click **All icons** to browse everything available on your server.

Want a red bed? Search for **red bed** and click it to copy `:red_bed:`. Paste that on your sign below `[poi]`. You don't need to have a bed with you.

You can put the code on the same line as the name if you need the extra space. Leave it below the tag. Only the first code counts. If you're typing it yourself, use the whole code, including both colons and any underscores.

## Can I make my own category?

Yes, if your server allows it. Let's put the farm in its own category. You only need to change the first line.

```text
[Pin:Farm]
:carrot:
Community Farm
Please replant
```

Now anyone can use `[Pin:Farm]` to add another farm to the same layer. Open **Menu > Markers** to turn all the farm pins on or off. By default, player-created layers are listed alphabetically. In JourneyMap, look for **G-Farm**. New farm pins follow your group setting.

![Two Farm pins in the same layer, with separate switches for Market and Harbor](images/layers.jpg)

You can replace `Farm` with your own category. Keep the `Pin:` part. `[Farm]` alone won't create a category.

- Use up to 32 letters (A-Z or a-z), numbers, spaces or hyphens. Start with a letter or number and keep the whole tag on one line.
- `Farm` and `farm` go on the same layer. Extra spaces between words don't matter.
- Some servers reserve certain names. If `[poi]` works but `[Pin:Farm]` doesn't, check with your server admin.

## Draw a route or boundary

Say you want to show a rail line called **North Loop**. Put this at the first station.

```text
[Line:Rail]
North Loop
```

Put the same sign at each turn, then at the last station. Once you've placed two signs, you'll see a line between them. The map connects the signs in the order you place them.

| What you want to show | First line | Second line | Signs you need |
| --- | --- | --- | --- |
| A rail line | `[Line:Rail]` | `North Loop` | At least 2 |
| A park boundary | `[Area:Park]` | `Oak Park` | At least 3 |
| A mine with a top and bottom | `[Volume:Mine]` | `East Mine` | At least 3 |

For a park or mine, walk around the edge and place a sign at each corner. The map connects the last corner back to the first. For a mine, the lowest and highest signs set the bottom and top. If they're all at the same height, the mine shows up one block tall.

**Place the signs yourself** in the same world. Copy the second line exactly, including capital letters. If a friend adds a `North Loop` sign, it won't connect to yours. You can both use the **Rail** layer. If your admin set up a separate tag like `[trail]`, signs from different players can connect there.

**Want a different color?** Right-click one of the signs with dye. If you dye several signs, the map uses the color of the one you placed first. Dye it black to clear its color.

## How do I find a marker?

Run `/bmsignmarkers search iron farm`. Both words must appear somewhere in the marker name, description, category or type. Only markers on BlueMap appear in search. Nearby results come first. Distance includes height. Hover over a result for the coordinates and sign text. Click it to open BlueMap if your server has a public map URL.

## How many signs can I place?

Run `/bmsignmarkers list` to see your signs and how much of each limit you've used. Use `/bmsignmarkers list Farm` to narrow the list to matching categories.

Each marked sign counts, including points in unfinished routes and boundaries. Only signs registered to you appear in your list. An older sign without a recorded owner can still appear in public search. Hover over a point to check the point limit. **Unmapped** means the plugin couldn't find a published marker for that sign. Edit or break the sign in the world to change or remove it.

A route appears once in search. Your list shows each sign you placed on that route. Filtering your list by category leaves the usage totals unchanged.

Both commands show five results per page. Click **Next** or add `--page 2` to the command.

## Where are my JourneyMap pins?

If your server shares pins with JourneyMap, open **Manage Waypoints**. Look for **G-POI** for `[poi]` signs or a group such as **G-Farm** for `[Pin:Farm]`. Turn on the group to see its pins. You can hide individual pins too.

Server owners choose which categories to share. Routes and boundaries stay on BlueMap.

## Why won’t it let me add a pin?

Your server might let you add a pin to an existing layer without letting you start a new one. Look under **Menu > Markers** and use a name you see there.

If you hit your sign limit, you can still edit a sign you already have. Remove a tag you don’t need to free up a spot. Each turn in a rail line uses one sign. If you hit the point limit on that line, you can start another line with a different name.

Use one marker tag per sign. If you want a farm pin and a rail stop at the same spot, put them on separate signs.

## How do I change or remove it?

Edit your sign to rename the pin or change the icon. To take it off the map, remove the tag or break the sign. If it's still there, check the other side.

For a route or boundary, removing a sign removes that point. If you drop below the minimum number of signs, the whole route or boundary disappears.

*These screenshots use a sample map in BlueMap 5.31. Your server may have different tags. [Server owners can find the settings here.](configuration.md)*
