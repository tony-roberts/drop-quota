package com.dropquota;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.VarbitID;

/** Reads the rune pouch. The game keeps its contents in varbits, for the normal and the divine pouch alike. */
final class RunePouch
{
	@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
	private static class Slot
	{
		private final int type;
		private final int quantity;
	}

	private static final List<Slot> SLOTS = List.of(
		new Slot(VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_QUANTITY_1),
		new Slot(VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_QUANTITY_2),
		new Slot(VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_QUANTITY_3),
		new Slot(VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_QUANTITY_4),
		new Slot(VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_QUANTITY_5),
		new Slot(VarbitID.RUNE_POUCH_TYPE_6, VarbitID.RUNE_POUCH_QUANTITY_6)
	);

	private RunePouch()
	{
	}

	/** Whether this varbit is about the contents of the pouch. */
	static boolean isPouchVarbit(int varbitId)
	{
		return SLOTS.stream().anyMatch(slot -> slot.type == varbitId || slot.quantity == varbitId);
	}

	/**
	 * @param varbits gives the value of a varbit
	 * @param runes turns the number the game uses for a rune into its item id
	 * @return rune item id to amount
	 */
	static Map<Integer, Integer> read(IntUnaryOperator varbits, IntUnaryOperator runes)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (Slot slot : SLOTS)
		{
			int type = varbits.applyAsInt(slot.type);
			int quantity = varbits.applyAsInt(slot.quantity);
			// A slot can keep its rune after the last one is used
			if (type != 0 && quantity > 0)
			{
				counts.merge(runes.applyAsInt(type), quantity, Integer::sum);
			}
		}
		return counts;
	}
}
