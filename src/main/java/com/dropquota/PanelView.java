package com.dropquota;

import java.util.List;
import lombok.Value;

/** Everything the side panel shows. Never changes, so it is safe to pass between threads. */
@Value
class PanelView
{
	static final PanelView LOGGED_OUT = new PanelView(null, null, 0, false, false, List.of());

	/** Identifies the character, or null when nobody is logged in. */
	String account;
	String characterName;
	long bankReadAt;
	/** Whether group storage has to be opened before every target counts it. */
	boolean groupStorageUnread;
	/** Whether the player carries a herb sack that has to be checked before every target counts it. */
	boolean herbSackUnchecked;
	List<StockStatus> statuses;

	/** Whether any target still needs the bank to be opened before it can be counted. */
	boolean hasUnknown()
	{
		return statuses.stream().anyMatch(status -> status.getState() == StockState.UNKNOWN);
	}
}
