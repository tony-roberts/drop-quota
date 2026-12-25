package com.dropquota;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.gameval.ItemID;

/**
 * Works out what is in the herb sack. The game never lists its contents, so
 * they are pieced together from chat messages, and from herbs that appear or
 * vanish while the sack is being filled or emptied.
 */
class HerbSack
{
	private enum Move
	{
		IN, OUT
	}

	// The silklined sack can have its own name in messages
	private static final Pattern PICKED_UP = Pattern.compile("You put the (.+) herb into your (?:silk-?lined )?herb sack\\.?");
	private static final Pattern CHECKED = Pattern.compile("You look in your (?:silk-?lined )?herb sack and see:.*");
	private static final Pattern CHECK_LINE = Pattern.compile("(\\d+) x (.+)");
	private static final Pattern EMPTY = Pattern.compile("The (?:silk-?lined )?herb sack is empty\\.?");
	// "You add the herbs to your sack" or "You add the Grimy ranarr weed to your sack"
	private static final Pattern ADDED = Pattern.compile("You add the .+ to your sack.*");
	// The herbs can take a moment to move after the click
	private static final int MOVE_TICKS = 3;

	// The grimy herbs that fit in the sack, as the game writes them in chat
	private static final Map<String, Integer> HERBS = Map.ofEntries(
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

	private Map<Integer, Integer> counts = new HashMap<>();
	private boolean known;
	// Filled while the lines of a "Check" are coming in, otherwise null
	private Map<Integer, Integer> checking;
	private Move move;
	private int moveTicks;
	// Herbs clicked for another reason during the move, such as to clean or drop them
	private final Map<Integer, Integer> otherClicks = new HashMap<>();

	/** Whether this is a herb that the sack can hold. */
	static boolean holds(int itemId)
	{
		return HERBS.containsValue(itemId);
	}

	private static Integer herbByName(String name)
	{
		String herb = name.trim().toLowerCase();
		return HERBS.get(herb.startsWith("grimy ") ? herb.substring("grimy ".length()) : herb);
	}

	/** @param saved counts from an earlier session, or null if the sack was never seen */
	void restore(Map<Integer, Integer> saved)
	{
		counts = saved == null ? new HashMap<>() : new HashMap<>(saved);
		known = saved != null;
		checking = null;
		stopMove();
	}

	/** Every herb seen going in, even if the sack was never checked. */
	Map<Integer, Integer> getCounts()
	{
		return counts;
	}

	/** Whether the sack was checked or emptied at some point, so that nothing in it is missed. */
	boolean isKnown()
	{
		return known;
	}

	/** @return whether the counts changed */
	boolean onMessage(String message)
	{
		if (EMPTY.matcher(message).matches())
		{
			clear();
			return true;
		}
		if (CHECKED.matcher(message).matches())
		{
			checking = new HashMap<>();
			return false;
		}
		if (ADDED.matcher(message).matches())
		{
			expectFill();
			return false;
		}

		Matcher line = CHECK_LINE.matcher(message);
		if (checking != null && line.matches())
		{
			Integer herb = herbByName(line.group(2));
			if (herb != null)
			{
				checking.put(herb, Integer.parseInt(line.group(1)));
			}
			return false;
		}

		Matcher pickedUp = PICKED_UP.matcher(message);
		Integer herb = pickedUp.matches() ? herbByName(pickedUp.group(1)) : null;
		if (herb != null)
		{
			counts.merge(herb, 1, Integer::sum);
			return true;
		}
		return false;
	}

	/** Herbs are about to go into the sack. */
	void expectFill()
	{
		startMove(Move.IN);
	}

	/** Herbs are about to come out of the sack, into the inventory or the open bank. */
	void expectEmpty()
	{
		startMove(Move.OUT);
	}

	private void startMove(Move direction)
	{
		move = direction;
		moveTicks = MOVE_TICKS;
		otherClicks.clear();
	}

	/** The player cleans, drops or picks up a herb, which has nothing to do with the sack. */
	void onOtherClick(int itemId)
	{
		if (isMoving() && holds(itemId))
		{
			otherClicks.merge(itemId, 1, Integer::sum);
		}
	}

	boolean isMoving()
	{
		return move != null;
	}

	/**
	 * Uses the list from a "Check". Call once per game tick, before {@link #move}.
	 *
	 * @return whether the counts changed
	 */
	boolean finishCheck()
	{
		// An empty list means the lines were not understood, so keep the old counts
		boolean understood = checking != null && !checking.isEmpty();
		boolean changed = understood && !(known && counts.equals(checking));
		if (understood)
		{
			counts = checking;
			known = true;
		}
		checking = null;
		return changed;
	}

	/**
	 * Call once per game tick while herbs are moving.
	 *
	 * @param gained how many of each item the inventory and bank gained together
	 * this tick, negative for items that left them
	 * @return how many of each herb went into the sack, negative for herbs that came out
	 */
	Map<Integer, Integer> move(Map<Integer, Integer> gained)
	{
		Map<Integer, Integer> moved = new HashMap<>();
		gained.forEach((itemId, amount) ->
		{
			// Ignore changes that go the other way, such as a herb picked up during a "Fill"
			boolean rightWay = move == Move.IN ? amount < 0 : amount > 0;
			// A full sack takes nothing, so a herb or two leaving can be from cleaning or dropping them
			boolean explained = Math.abs(amount) <= otherClicks.getOrDefault(itemId, 0);
			if (holds(itemId) && rightWay && !explained)
			{
				moved.put(itemId, -amount);
			}
		});
		// A sack that was never checked can give back more than was seen going in
		moved.forEach((herb, amount) -> counts.put(herb, Math.max(0, counts.getOrDefault(herb, 0) + amount)));

		if (!moved.isEmpty() || --moveTicks <= 0)
		{
			stopMove();
		}
		return moved;
	}

	void stopMove()
	{
		move = null;
		moveTicks = 0;
		otherClicks.clear();
	}

	/** The sack is certainly empty now. */
	void clear()
	{
		restore(Map.of());
	}
}
