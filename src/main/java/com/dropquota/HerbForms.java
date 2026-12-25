package com.dropquota;

import java.util.Map;
import net.runelite.api.gameval.ItemID;

/** The grimy herbs that fit in a herb sack. */
final class HerbForms
{
	// The herbs a sack can hold, as the game writes them in chat
	private static final Map<String, Integer> SACK_HERBS = Map.ofEntries(
		Map.entry("guam leaf", ItemID.UNIDENTIFIED_GUAM),
		Map.entry("marrentill", ItemID.UNIDENTIFIED_MARENTILL),
		Map.entry("tarromin", ItemID.UNIDENTIFIED_TARROMIN),
		Map.entry("harralander", ItemID.UNIDENTIFIED_HARRALANDER),
		Map.entry("ranarr weed", ItemID.UNIDENTIFIED_RANARR),
		Map.entry("toadflax", ItemID.UNIDENTIFIED_TOADFLAX),
		Map.entry("irit leaf", ItemID.UNIDENTIFIED_IRIT),
		Map.entry("avantoe", ItemID.UNIDENTIFIED_AVANTOE),
		Map.entry("kwuarm", ItemID.UNIDENTIFIED_KWUARM),
		Map.entry("huasca", ItemID.UNIDENTIFIED_HUASCA),
		Map.entry("snapdragon", ItemID.UNIDENTIFIED_SNAPDRAGON),
		Map.entry("cadantine", ItemID.UNIDENTIFIED_CADANTINE),
		Map.entry("lantadyme", ItemID.UNIDENTIFIED_LANTADYME),
		Map.entry("dwarf weed", ItemID.UNIDENTIFIED_DWARF_WEED),
		Map.entry("torstol", ItemID.UNIDENTIFIED_TORSTOL)
	);

	private HerbForms()
	{
	}

	/** The grimy herb with this name, with or without "Grimy", or null. */
	static Integer grimyByName(String name)
	{
		String herb = name.trim().toLowerCase();
		return SACK_HERBS.get(herb.startsWith("grimy ") ? herb.substring("grimy ".length()) : herb);
	}

	/** Whether this is a grimy herb that fits in a herb sack. */
	static boolean isGrimy(int itemId)
	{
		return SACK_HERBS.containsValue(itemId);
	}
}
