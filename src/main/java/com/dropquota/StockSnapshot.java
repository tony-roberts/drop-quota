package com.dropquota;

import java.util.Map;

/** The last known bank counts, saved so they survive a restart. */
class StockSnapshot
{
	static final int CURRENT_VERSION = 1;

	private final int schemaVersion;
	private final long bankReadAt;
	// Tracked items only. 0 means none owned, missing means not read yet.
	private final Map<Integer, Integer> bank;
	// Null when nothing is known about the herb sack
	private final Map<Integer, Integer> herbSack;
	private final Map<Integer, Integer> pendingDeposits;

	StockSnapshot(long bankReadAt, Map<Integer, Integer> bank, Map<Integer, Integer> herbSack,
		Map<Integer, Integer> pendingDeposits)
	{
		this.schemaVersion = CURRENT_VERSION;
		this.bankReadAt = bankReadAt;
		this.bank = bank;
		this.herbSack = herbSack;
		this.pendingDeposits = pendingDeposits;
	}

	int getSchemaVersion()
	{
		return schemaVersion;
	}

	long getBankReadAt()
	{
		return bankReadAt;
	}

	Map<Integer, Integer> getBank()
	{
		return bank;
	}

	Map<Integer, Integer> getHerbSack()
	{
		return herbSack;
	}

	Map<Integer, Integer> getPendingDeposits()
	{
		return pendingDeposits;
	}
}
