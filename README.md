# Drop Quota

A RuneLite plugin that marks loot you are running low on, and goes quiet once you have enough.

Set a target for an item, such as 500 grimy dwarf weed. While you own fewer than that, drops are outlined with a count like `312/500`, and so is the item in your bank. When you reach the target the marker disappears, and it comes back by itself if you use some up. It is made with ironmen in mind, but works on any account.

## How to use it

1. Open your bank once, so the plugin can count what you own.
2. Click **Add item** in the side panel, or right-click an item in your bank and choose **Set stock target**.
3. Type how many you want. `500`, `10k` and `1.5m` all work, up to 2,147,483,647.

In the side panel you can change a target by clicking its number, pause it with the tick box, or clear it with **X**. Each character has its own targets.

## What it counts

- Your bank, as of the last time you opened it
- Your inventory, including noted items
- Your herb sack, as grimy herbs. Use **Check** on it once so the plugin knows what is inside
- Items put in a deposit box since you last opened your bank

Grimy and clean herbs are separate items, each with its own target. Monsters drop grimy ones, so set a target for the grimy herb to have those drops marked.

Other storage, such as the looting bag, gem bag, seed vault and group storage, is not counted. Items gained or used on mobile are counted the next time you open your bank in RuneLite.

## Settings

- **Marker colour:** the colour of the outline and count
- **Show count on loot:** the count under the tile
- **Show count on Take:** the count in the right-click menu
- **Mark items in bank:** the outline and count on bank items below their target

## Privacy

The plugin makes no network requests. It only draws on the screen, and never clicks, picks up or hides anything.
