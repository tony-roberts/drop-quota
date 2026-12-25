# Drop Quota

A RuneLite plugin that marks loot you are running low on, and goes quiet once you have enough.

Set a target for an item, such as 500 grimy dwarf weed. While you own fewer than that, drops are marked with an outlined tile and a count like `312/500`, and the item is outlined in your bank and group storage too. When you reach the target the marker disappears, and it comes back by itself if you use some up.

It is made with ironmen in mind, but works on any account.

## How to use it

1. Open your bank, so the plugin can count what you own.
2. Click **Add item** in the side panel and search for an item, or right-click one in your bank and choose **Set stock target**.
3. Type how many you want and press Enter. `500`, `10k` and `1.5m` all work, up to 2,147,483,647.

To change a target, click its number in the side panel, type a new one and press Enter. **X** clears it. You can also right-click the item in your bank to edit or clear its target.

Each character has its own targets, and so does each separate game mode, such as Leagues.

## What the markers mean

- `312/500` means you own 312 and want 500. Big numbers are shortened, such as `567K/1M`.
- `16 more` appears in the bank when both numbers would not fit or would look the same. It is how many you still need.
- `?/500` means the plugin does not know yet how many are in your bank. Open your bank to count them.

Only your own drops, your group's drops and items that spawn in the world are marked, not other players' drops.

## What it counts

- Your bank, as of the last time you opened it
- Your inventory, including noted items
- Items put from your inventory into a deposit box since you last opened your bank
- Group storage, if you are a group ironman, as of the last time you opened it. You can turn this off in the settings

Not counted: anything you are wearing, anything inside something you carry, such as a rune pouch, herb sack or looting bag, and storage outside your normal bank slots, such as potion storage and the seed vault.

Moving items in or out of group storage changes your count once the game has saved it. What your teammates add or take shows up the next time you open it.

Grimy and clean herbs are separate items, and so is each potion dose and jewellery charge. Monsters drop grimy herbs, so set a target for the grimy one to have those drops marked.

Counts only change while the plugin is running. Anything you do on mobile, in another client or with the plugin turned off is picked up the next time you open your bank in RuneLite.

## Settings

- **Marker colour:** the colour of the outlines, and of the counts on loot and in the bank
- **Show count on loot:** the count under the tile, with item names when several drops on it are needed. The outline stays either way
- **Show count on Take:** the count in the right-click menu
- **Mark items in bank:** the outline and count on items below their target in your bank and group storage
- **Count group storage:** whether items in group storage count towards your targets

## Privacy

The plugin makes no network requests of its own. It never picks up, hides or clicks anything for you. Your targets and last known counts are saved in your RuneLite settings.
