# Drop Quota

A RuneLite plugin that marks loot you are running low on, and goes quiet once you have enough.

<img src="docs/loot.png" width="700" alt="Two herbs outlined on the floor, one labelled Grimy lantadyme 7/100, and a Take option that reads Grimy ranarr weed (5/250)">

Set a target for an item, such as 500 grimy dwarf weed. While you own fewer than that, drops are marked with an outlined tile and a count like `312/500`, and the item is outlined in your bank and group storage too. When you reach the target the marker disappears, and it comes back by itself if you use some up.

It is made with ironmen in mind, but works on any account.

## How to use it

1. Open your bank, so the plugin can count what you own.
2. Click the Drop Quota icon in the sidebar, then **Add item**, and search for an item in the chatbox. You can also right-click an item in your bank or group storage and choose **Set stock target**.
3. Type how many you want and press Enter. `500`, `10k` and `1.5m` all work.

The side panel lists your targets, with the ones you need most at the top. To change one, click its number, type a new one and press Enter. **X** clears it, and **Undo** brings it back for a few seconds. You can also edit or clear a target by right-clicking the item in your bank or group storage.

<img src="docs/panel.png" width="240" alt="The side panel, with the targets that need the most at the top and finished ones in green at the bottom">

Each character has its own targets, and so does each separate game mode, such as Leagues.

## What the markers mean

- `312/500` means you own 312 and want 500. It shows on loot, in your bank and on the **Take** option. Big numbers are shortened, such as `567K/1M`.
- `16 more` shows in the bank when both numbers would not fit or would look the same. It is how many you still need.
- `?/500` means the plugin does not know yet how many are in your bank. Open your bank to count them.

Your own drops, your group's drops and items that spawn in the world are marked. Other players' drops are not.

<img src="docs/bank.png" width="500" alt="Herbs below their target outlined in the bank with their counts, and the right-click options to edit or clear a target">

## What it counts

- Your bank, as of the last time you opened it
- Your inventory, including noted items
- Your rune pouch, normal or divine
- Your herb sack, normal or silklined. Use **Check** on it once, so the plugin knows what is inside
- Items put into a deposit box since you last opened your bank, including runes and herbs emptied from your rune pouch and herb sack
- Group storage, if you are a group ironman, as of the last time you opened it. You can turn this off in the settings

Not counted:

- Anything you are wearing
- Items inside these containers: looting bag, seed box, gem bag, coal bag, log basket, fish barrel, plank sack, tackle box, bolt pouch, essence pouches, forestry kit, huntsman's kit, master scroll book and Dizana's quiver
- Storage outside your normal bank slots, such as potion storage and the seed vault

Changes to group storage count once the game has saved them. What your teammates add or take shows up the next time you open it.

The game only says what is in your herb sack when you check it, so in between the plugin follows what you put in and take out. If the count is ever off, such as after losing the herbs when you die, use **Check** again.

Grimy and clean herbs are separate items, and so is each potion dose and jewellery charge. Monsters drop grimy herbs, so set a target for the grimy one to have those drops marked.

Counts only change while the plugin is running. Anything you do on mobile, in another client or with the plugin turned off is picked up the next time you open your bank, or group storage, or check your herb sack, in RuneLite. The rune pouch is always up to date.

## Settings

- **Marker colour:** the colour of the outlines, and of the counts on loot and in the bank
- **Show count on loot:** the item name and count under the tile. The outline stays either way
- **Show count on Take:** the count in the right-click menu
- **Mark items in bank:** the outline and count on items below their target in your bank and group storage
- **Count group storage:** whether items in group storage count towards your targets and are marked there
- **Count rune pouch:** whether runes in your rune pouch count towards your targets
- **Count herb sack:** whether herbs in your herb sack count towards your targets

## Privacy

The plugin makes no network requests of its own. It never picks up, hides or clicks anything for you. Your targets and last known counts are saved in your RuneLite settings.

## Building from source

You only need this to work on the plugin. You need Java 11.

- `./gradlew run` starts RuneLite in developer mode with the plugin loaded
- `./gradlew test` runs the unit tests

On Windows, use `gradlew.bat` instead of `./gradlew`. To log in with a Jagex account, follow RuneLite's [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) guide first.
