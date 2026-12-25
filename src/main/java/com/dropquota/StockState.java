package com.dropquota;

enum StockState
{
	/** Below the target, so drops are marked. */
	SHORT,
	/** At or above the target, so drops are left alone. */
	STOCKED,
	/** The bank has not been read yet, so drops are marked just in case. */
	UNKNOWN
}
