package com.dropquota;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Works out what is in the herb sack. The game never lists its contents, so
 * they are pieced together from chat messages and from herbs that appear or
 * vanish while the sack is being filled or emptied.
 */
class HerbSack
{
	private static final Pattern PUT_IN = Pattern.compile("You put the (.+) herb into your herb sack\\.?");
	private static final Pattern CHECK_LINE = Pattern.compile("(\\d+) x (.+)");
	private static final String CHECK_START = "You look in your herb sack and see:";
	private static final String EMPTY = "The herb sack is empty";
	private static final String TAKE_OUT = "You rummage around to see if you can extract any herbs from your herb sack";
	private static final int MOVE_TICKS = 3;

	private Map<Integer, Integer> counts = new HashMap<>();
	private boolean known;
	// Filled while the lines of a "Check" are coming in, otherwise null
	private Map<Integer, Integer> checking;
	private int moveTicks;

	/** @param saved counts from an earlier session, or null if the sack was never seen */
	void restore(Map<Integer, Integer> saved)
	{
		counts = saved == null ? new HashMap<>() : new HashMap<>(saved);
		known = saved != null;
		checking = null;
		moveTicks = 0;
	}

	/** The counts to save, or null if nothing is known about the sack. */
	Map<Integer, Integer> getCounts()
	{
		return known ? Map.copyOf(counts) : null;
	}

	/** Everything seen going in so far, even if the sack was never checked. */
	Map<Integer, Integer> getContents()
	{
		return counts;
	}

	int count(int itemId)
	{
		return counts.getOrDefault(itemId, 0);
	}

	/** Whether the sack was checked or emptied at some point, so its count can be trusted. */
	boolean isKnown()
	{
		return known;
	}

	/** @return whether the counts changed */
	boolean onMessage(String message)
	{
		if (message.startsWith(EMPTY))
		{
			return clear();
		}
		if (message.startsWith(CHECK_START))
		{
			checking = new HashMap<>();
			return false;
		}

		if (checking != null)
		{
			Matcher line = CHECK_LINE.matcher(message);
			Integer herb = line.matches() ? HerbForms.grimyByName(line.group(2)) : null;
			if (herb != null)
			{
				checking.put(herb, Integer.parseInt(line.group(1)));
				return false;
			}
		}

		Matcher putIn = PUT_IN.matcher(message);
		if (putIn.matches())
		{
			Integer herb = HerbForms.grimyByName(putIn.group(1));
			if (herb != null)
			{
				counts.merge(herb, 1, Integer::sum);
				return true;
			}
		}
		else if (startsMove(message))
		{
			expectMove();
		}
		return false;
	}

	private static boolean startsMove(String message)
	{
		// "You add the herbs to your sack" or "You add the Grimy ranarr weed to your sack"
		return message.startsWith(TAKE_OUT)
			|| message.startsWith("You add the ") && message.contains(" to your sack");
	}

	/** Herbs are about to move between the sack and the inventory or bank. */
	void expectMove()
	{
		moveTicks = MOVE_TICKS;
	}

	boolean isMoving()
	{
		return moveTicks > 0;
	}

	/**
	 * Call once per game tick.
	 *
	 * @param gained how many of each herb the inventory and bank gained together
	 * this tick; negative for herbs that left them
	 * @return whether the counts changed
	 */
	boolean onTick(Map<Integer, Integer> gained)
	{
		boolean changed = false;
		if (checking != null)
		{
			// An empty list means the lines were not understood, so keep the old counts
			if (!checking.isEmpty())
			{
				changed = !known || !counts.equals(checking);
				counts = checking;
				known = true;
			}
			checking = null;
		}

		if (moveTicks > 0)
		{
			moveTicks--;
			for (Map.Entry<Integer, Integer> entry : gained.entrySet())
			{
				int herb = entry.getKey();
				if (entry.getValue() != 0 && HerbForms.isGrimy(herb))
				{
					// What the inventory and bank gained, the sack lost
					counts.put(herb, Math.max(0, count(herb) - entry.getValue()));
					moveTicks = 0;
					changed = true;
				}
			}
		}
		return changed;
	}

	/** @return whether the counts changed */
	boolean clear()
	{
		boolean changed = !known || counts.values().stream().anyMatch(count -> count > 0);
		counts = new HashMap<>();
		known = true;
		checking = null;
		moveTicks = 0;
		return changed;
	}
}
