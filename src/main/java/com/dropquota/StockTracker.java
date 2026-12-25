package com.dropquota;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/**
 * Knows how many of each item the player owns. It never touches the game
 * client, so it can be tested without logging in.
 */
class StockTracker
{
	private Map<Integer, Integer> bank = Map.of();
	private Map<Integer, Integer> inventory = Map.of();
	private boolean wholeBank;
	private long bankReadAt;
	private final HerbSack herbSack = new HerbSack();
	// Put into a deposit box since the bank was last read
	private final Map<Integer, Integer> pendingDeposits = new HashMap<>();
	// How things stood at the end of the last tick, or null when there was none
	private Map<Integer, Integer> lastInventory;
	private Map<Integer, Integer> lastBank;

	/**
	 * Adds up item stacks. The canonical function turns noted ids into the
	 * normal item id, so noted and unnoted stacks are combined. Placeholders are
	 * left out, because the game can list one with a quantity of 1.
	 */
	static Map<Integer, Integer> tally(int[] itemIds, int[] quantities, IntUnaryOperator canonical, IntPredicate isPlaceholder)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (int i = 0; i < itemIds.length; i++)
		{
			// Empty slots have id -1
			if (itemIds[i] < 0 || quantities[i] <= 0 || isPlaceholder.test(itemIds[i]))
			{
				continue;
			}
			counts.merge(canonical.applyAsInt(itemIds[i]), quantities[i], Integer::sum);
		}
		return counts;
	}

	/** The whole bank, as seen while it is open. */
	void setBank(Map<Integer, Integer> counts, long readAt)
	{
		bank = counts;
		wholeBank = true;
		bankReadAt = readAt;
		// Deposits are part of the bank now, so stop counting them separately
		pendingDeposits.clear();
	}

	/** Saved counts from an earlier session. The bank part only covers tracked items. */
	void restore(StockSnapshot snapshot)
	{
		bank = new HashMap<>(snapshot.getBank());
		wholeBank = false;
		bankReadAt = snapshot.getBankReadAt();
		herbSack.restore(snapshot.getHerbSack());
		pendingDeposits.clear();
		if (snapshot.getPendingDeposits() != null)
		{
			pendingDeposits.putAll(snapshot.getPendingDeposits());
		}
	}

	StockSnapshot snapshot(Collection<StockTarget> targets)
	{
		// Sorted, so that unchanged counts always produce the same saved text
		Map<Integer, Integer> counts = new TreeMap<>();
		Map<Integer, Integer> deposits = new TreeMap<>();
		for (StockTarget target : targets)
		{
			if (isBankRead(target))
			{
				for (int itemId : target.getItemIds())
				{
					counts.put(itemId, bank.getOrDefault(itemId, 0));
				}
			}
			for (int itemId : target.getItemIds())
			{
				if (pendingDeposits.containsKey(itemId))
				{
					deposits.put(itemId, pendingDeposits.get(itemId));
				}
			}
		}
		Map<Integer, Integer> sack = herbSack.getCounts();
		return new StockSnapshot(bankReadAt, counts, sack == null ? null : new TreeMap<>(sack), deposits);
	}

	void setInventory(Map<Integer, Integer> counts)
	{
		inventory = counts;
	}

	/** Forget everything, so one character's items never count for another. */
	void clear()
	{
		bank = Map.of();
		inventory = Map.of();
		wholeBank = false;
		bankReadAt = 0;
		herbSack.restore(null);
		pendingDeposits.clear();
		lastInventory = null;
		lastBank = null;
	}

	HerbSack getHerbSack()
	{
		return herbSack;
	}

	/** The whole sack was emptied into a deposit box. */
	void depositHerbSack()
	{
		herbSack.getContents().forEach((herb, count) -> pendingDeposits.merge(herb, count, Integer::sum));
		herbSack.clear();
	}

	/**
	 * Call once per game tick, after all of that tick's changes. Notices herbs
	 * moving in or out of the sack and items going into a deposit box.
	 *
	 * @return whether any count changed
	 */
	boolean onTick(boolean depositBoxOpen)
	{
		boolean changed = false;
		if (lastInventory == null)
		{
			herbSack.onTick(Map.of());
		}
		else
		{
			boolean sackMoving = herbSack.isMoving();
			changed = herbSack.onTick(sackMoving ? gainedThisTick() : Map.of());
			// Herbs that went into the sack did not go into the deposit box
			boolean intoSack = sackMoving && changed;
			if (depositBoxOpen)
			{
				for (Map.Entry<Integer, Integer> before : lastInventory.entrySet())
				{
					int itemId = before.getKey();
					int gone = before.getValue() - inventory.getOrDefault(itemId, 0);
					if (gone > 0 && !(intoSack && HerbForms.isGrimy(itemId)))
					{
						pendingDeposits.merge(itemId, gone, Integer::sum);
						changed = true;
					}
				}
			}
		}
		lastInventory = inventory;
		lastBank = bank;
		return changed;
	}

	private Map<Integer, Integer> gainedThisTick()
	{
		Map<Integer, Integer> gained = new HashMap<>();
		inventory.forEach((itemId, count) -> gained.merge(itemId, count, Integer::sum));
		lastInventory.forEach((itemId, count) -> gained.merge(itemId, -count, Integer::sum));
		bank.forEach((itemId, count) -> gained.merge(itemId, count, Integer::sum));
		lastBank.forEach((itemId, count) -> gained.merge(itemId, -count, Integer::sum));
		return gained;
	}

	/** Whether the bank count for this target is known, now or from an earlier session. */
	boolean isBankRead(StockTarget target)
	{
		return wholeBank || bank.keySet().containsAll(target.getItemIds());
	}

	/** When the bank was last seen, in epoch milliseconds, or 0 if never. */
	long getBankReadAt()
	{
		return bankReadAt;
	}

	long owned(StockTarget target)
	{
		long inSack = 0;
		for (int itemId : target.getItemIds())
		{
			inSack += herbSack.count(itemId);
		}
		return count(bank, target) + count(inventory, target) + count(pendingDeposits, target) + inSack;
	}

	private static long count(Map<Integer, Integer> source, StockTarget target)
	{
		long total = 0;
		for (int itemId : target.getItemIds())
		{
			total += source.getOrDefault(itemId, 0);
		}
		return total;
	}
}
