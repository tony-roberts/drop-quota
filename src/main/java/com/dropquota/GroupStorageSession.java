package com.dropquota;

import java.util.Map;

/**
 * Follows group storage while it is open. The game shows a temporary copy, and
 * moving items only counts once that copy is saved, so this keeps what was last
 * saved apart from what is on screen.
 */
class GroupStorageSession
{
	// The save message can come a few ticks after the storage closes
	private static final int TICKS_TO_WAIT_FOR_SAVE = 5;

	// Null while group storage is not being used
	private Map<Integer, Integer> shown;
	private boolean opening;
	private boolean saveSeen;
	private int ticksClosed;

	/**
	 * Call when the contents on screen may have changed.
	 *
	 * @return whether these are the saved contents, which is only certain while it opens
	 */
	boolean show(Map<Integer, Integer> contents, boolean open)
	{
		if (shown == null)
		{
			if (!open)
			{
				return false;
			}
			opening = true;
		}
		shown = contents;
		return opening;
	}

	/** Call when the game says that it is saving. */
	void saving()
	{
		saveSeen = isActive();
	}

	/**
	 * Call once per game tick, after all of that tick's changes.
	 *
	 * @return the contents that were just saved, or null when nothing was
	 */
	Map<Integer, Integer> onTick(boolean open)
	{
		Map<Integer, Integer> saved = saveSeen ? shown : null;
		if (open || saveSeen)
		{
			ticksClosed = 0;
		}
		else if (++ticksClosed > TICKS_TO_WAIT_FOR_SAVE)
		{
			// Closed without saving, so the changes are gone
			reset();
		}
		opening = false;
		saveSeen = false;
		return saved;
	}

	boolean isActive()
	{
		return shown != null;
	}

	void reset()
	{
		shown = null;
		opening = false;
		saveSeen = false;
		ticksClosed = 0;
	}
}
