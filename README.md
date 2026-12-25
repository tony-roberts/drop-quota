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
- Items put in a deposit box since you last opened your bank

Grimy and clean herbs are separate items, each with its own target. Monsters drop grimy ones, so set a target for the grimy herb to have those drops marked.

Not counted: anything you carry items in, such as a herb sack, gem bag, seed box or looting bag, and storage outside your normal bank slots, such as potion storage, the seed vault and group storage.

Each potion dose and jewellery charge is a separate item too, so a target for Prayer potion(4) does not count Prayer potion(3).

## When counts can be out of date

Counts only change while the plugin is running. Anything you do on mobile, in another client or with the plugin turned off is picked up the next time you open your bank in RuneLite.

A `?` instead of a count means the item has not been counted yet, usually because you just added it. Open your bank to count it.

## Settings

- **Marker colour:** the colour of the outline and count
- **Show count on loot:** the count under the tile, with item names when several drops on it are needed
- **Show count on Take:** the count in the right-click menu
- **Mark items in bank:** the outline and count on bank items below their target

## Privacy

The plugin makes no network requests. It only draws on the screen, and never clicks, picks up or hides anything.
