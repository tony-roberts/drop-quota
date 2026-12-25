package com.dropquota;

import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("dropquota")
public interface DropQuotaConfig extends Config
{
	@ConfigItem(
		keyName = "markerColor",
		name = "Marker colour",
		description = "Colour of the outlines and counts",
		position = 1
	)
	default Color markerColor()
	{
		return new Color(255, 157, 46);
	}

	@ConfigItem(
		keyName = "showCount",
		name = "Show count on loot",
		description = "Writes a count such as 312/500 under the tile",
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
		description = "Outlines bank items that are below their target, with the count",
		position = 4
	)
	default boolean showInBank()
	{
		return true;
	}
}
