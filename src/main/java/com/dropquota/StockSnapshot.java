package com.dropquota;

import java.util.Map;
import lombok.Value;

/**
 * The last known counts, saved so they survive a restart. Saved as JSON, so
 * renaming a field would lose saved counts.
 */
@Value
class StockSnapshot
{
	long bankReadAt;
	// Tracked items only. 0 means none owned, missing means not read yet.
	Map<Integer, Integer> bank;
	Map<Integer, Integer> groupStorage;
	Map<Integer, Integer> pendingDeposits;
	// Every herb, because the game only tells when the player checks the sack. Null means not checked yet.
	Map<Integer, Integer> herbSack;
}
