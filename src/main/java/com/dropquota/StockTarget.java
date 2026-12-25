package com.dropquota;

import com.google.gson.annotations.SerializedName;
import lombok.Value;

/** How many of one item the player wants. Saved as JSON, so the serialized names must not change. */
@Value
class StockTarget
{
	String name;
	@SerializedName("primaryItemId")
	int itemId;
	@SerializedName("target")
	int amount;

	/** Saved data can be damaged or edited by hand, so check it before use. */
	boolean isValid()
	{
		return name != null && itemId > 0 && amount > 0;
	}
}
