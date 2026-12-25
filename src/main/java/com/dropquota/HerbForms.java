package com.dropquota;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.ItemID;

/** Links each grimy herb to its clean form, so one target counts both. */
final class HerbForms
{
	private static final Map<Integer, Integer> GRIMY_TO_CLEAN = Map.ofEntries(
		Map.entry(ItemID.UNIDENTIFIED_GUAM, ItemID.GUAM_LEAF),
		Map.entry(ItemID.UNIDENTIFIED_MARENTILL, ItemID.MARENTILL),
		Map.entry(ItemID.UNIDENTIFIED_TARROMIN, ItemID.TARROMIN),
		Map.entry(ItemID.UNIDENTIFIED_HARRALANDER, ItemID.HARRALANDER),
		Map.entry(ItemID.UNIDENTIFIED_RANARR, ItemID.RANARR_WEED),
		Map.entry(ItemID.UNIDENTIFIED_TOADFLAX, ItemID.TOADFLAX),
		Map.entry(ItemID.UNIDENTIFIED_IRIT, ItemID.IRIT_LEAF),
		Map.entry(ItemID.UNIDENTIFIED_AVANTOE, ItemID.AVANTOE),
		Map.entry(ItemID.UNIDENTIFIED_KWUARM, ItemID.KWUARM),
		Map.entry(ItemID.UNIDENTIFIED_HUASCA, ItemID.HUASCA),
		Map.entry(ItemID.UNIDENTIFIED_SNAPDRAGON, ItemID.SNAPDRAGON),
		Map.entry(ItemID.UNIDENTIFIED_CADANTINE, ItemID.CADANTINE),
		Map.entry(ItemID.UNIDENTIFIED_LANTADYME, ItemID.LANTADYME),
		Map.entry(ItemID.UNIDENTIFIED_DWARF_WEED, ItemID.DWARF_WEED),
		Map.entry(ItemID.UNIDENTIFIED_TORSTOL, ItemID.TORSTOL),
		Map.entry(ItemID.UNIDENTIFIED_SNAKE_WEED, ItemID.SNAKE_WEED),
		Map.entry(ItemID.UNIDENTIFIED_ARDRIGAL, ItemID.ARDRIGAL),
		Map.entry(ItemID.UNIDENTIFIED_SITO_FOIL, ItemID.SITO_FOIL),
		Map.entry(ItemID.UNIDENTIFIED_VOLENCIA_MOSS, ItemID.VOLENCIA_MOSS),
		Map.entry(ItemID.UNIDENTIFIED_ROGUES_PURSE, ItemID.ROGUES_PURSE)
	);
	private static final Map<Integer, Integer> CLEAN_TO_GRIMY = new HashMap<>();

	static
	{
		GRIMY_TO_CLEAN.forEach((grimy, clean) -> CLEAN_TO_GRIMY.put(clean, grimy));
	}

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

	/** The clean herb for a grimy one. Any other item is returned unchanged. */
	static int primary(int itemId)
	{
		return GRIMY_TO_CLEAN.getOrDefault(itemId, itemId);
	}

	/** Every form that counts towards a target for this item. */
	static Set<Integer> allForms(int itemId)
	{
		int primary = primary(itemId);
		Integer grimy = CLEAN_TO_GRIMY.get(primary);
		return grimy == null ? Set.of(primary) : Set.of(primary, grimy);
	}
}
