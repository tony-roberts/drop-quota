package com.dropquota;

import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(DropQuotaConfig.GROUP)
public interface DropQuotaConfig extends Config
{
	String GROUP = "dropquota";
	String COUNT_GROUP_STORAGE = "countGroupStorage";
	String COUNT_RUNE_POUCH = "countRunePouch";
	String COUNT_HERB_SACK = "countHerbSack";

	@ConfigItem(
		keyName = "markerColor",
		name = "Marker colour",
		description = "Colour of the outlines and counts",
		position = 1
	)
	default Color markerColor()
	{
		return Color.CYAN;
	}

	@ConfigItem(
		keyName = "showCount",
		name = "Show count on loot",
		description = "Writes the item name and a count such as 312/500 under the tile",
		position = 2
	)
	default boolean showCount()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showMenuCount",
		name = "Show count on Take",
		description = "Adds the count to the Take option of loot you need",
		position = 3
	)
	default boolean showMenuCount()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showInBank",
		name = "Mark items in bank",
		description = "Outlines items below their target in your bank and group storage, with the count",
		position = 4
	)
	default boolean showInBank()
	{
		return true;
	}

	@ConfigItem(
		keyName = COUNT_GROUP_STORAGE,
		name = "Count group storage",
		description = "For group ironmen: items in group storage count towards your targets",
		position = 5
	)
	default boolean countGroupStorage()
	{
		return true;
	}

	@ConfigItem(
		keyName = COUNT_RUNE_POUCH,
		name = "Count rune pouch",
		description = "Runes in your rune pouch count towards your targets",
		position = 6
	)
	default boolean countRunePouch()
	{
		return true;
	}

	@ConfigItem(
		keyName = COUNT_HERB_SACK,
		name = "Count herb sack",
		description = "Herbs in your herb sack count towards your targets. Use Check on it once, so the plugin knows what is inside",
		position = 7
	)
	default boolean countHerbSack()
	{
		return true;
	}
}
