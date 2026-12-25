/*
 * Copyright (c) 2019, Ron Young <https://github.com/raiyni>
 * All rights reserved.
 *
 *  Redistribution and use in source and binary forms, with or without
 *  modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *     list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *     this list of conditions and the following disclaimer in the documentation
 *     and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.dropquota;

import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.WorldType;
import net.runelite.api.widgets.ItemQuantityMode;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetSizeMode;
import net.runelite.api.widgets.WidgetTextAlignment;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;
import net.runelite.client.ui.JagexColors;
import net.runelite.http.api.item.ItemPrice;

/**
 * Item search in the chatbox. Based on RuneLite's ChatboxItemSearch, but it
 * leaves out copies of the same item and puts the closest names first.
 */
class ItemSearch extends ChatboxTextInput
{
	private static final int ICON_HEIGHT = 32;
	private static final int ICON_WIDTH = 36;
	private static final int PADDING = 6;
	private static final int COLUMNS = 12;
	private static final int MAX_RESULTS = 24;
	private static final int FONT_SIZE = 16;
	private static final int HOVERED_OPACITY = 128;
	// How long to read item names before letting the game carry on
	private static final long SLICE_NANOS = 4_000_000;

	private final ChatboxPanelManager chatboxPanelManager;
	private final ItemManager itemManager;
	private final Client client;

	// Null until the first search
	private ItemNames names;
	private boolean namesFromMembersWorld;
	private List<ItemNames.Entry> results = List.of();
	private int index = -1;
	private IntConsumer onSelected;

	@Inject
	private ItemSearch(ChatboxPanelManager chatboxPanelManager, ClientThread clientThread,
		ItemManager itemManager, Client client)
	{
		super(chatboxPanelManager, clientThread);
		this.chatboxPanelManager = chatboxPanelManager;
		this.itemManager = itemManager;
		this.client = client;

		lines(1);
		prompt("Which item do you want to stock up on?");
		onChanged(text -> clientThread.invokeLater(() ->
		{
			search();
			update();
		}));
	}

	/** Opens the search, or keeps it open if it already is. */
	void show(IntConsumer whenSelected)
	{
		onSelected = whenSelected;
		if (chatboxPanelManager.getCurrentInput() == this)
		{
			// Opening it a second time would stop it from receiving key presses
			return;
		}

		// Free-to-play worlds say that members' items cannot be traded
		boolean members = client.getWorldType().contains(WorldType.MEMBERS);
		if (!isReady() || namesFromMembersWorld != members)
		{
			namesFromMembersWorld = members;
			loadNames();
		}
		build();
	}

	private boolean isReady()
	{
		return names != null && names.isReady();
	}

	/** Stops loading and frees the names. They are read again when the search is next opened. */
	void forgetNames()
	{
		names = null;
	}

	/** Reads all item names on the client thread, a little at a time so the game does not freeze. */
	private void loadNames()
	{
		ItemNames loading = new ItemNames(client.getItemCount());
		names = loading;
		clientThread.invokeLater(() ->
		{
			if (names != loading)
			{
				// Another load has started, or the names are no longer wanted
				return true;
			}

			long start = System.nanoTime();
			boolean ready = loading.readSlice(this::readItem, () -> System.nanoTime() - start > SLICE_NANOS);
			if (ready)
			{
				search();
				update();
			}
			return ready;
		});
	}

	private ItemNames.Entry readItem(int itemId)
	{
		// Skips notes, placeholders and worn versions
		if (itemManager.canonicalize(itemId) != itemId)
		{
			return null;
		}

		ItemComposition item = itemManager.getItemComposition(itemId);
		String name = item.getMembersName();
		// The game calls items it does not know "null"
		return name == null || name.equalsIgnoreCase("null") ? null : new ItemNames.Entry(itemId, name, item.isTradeable());
	}

	private void search()
	{
		index = -1;
		results = List.of();
		String search = getValue().trim().toLowerCase();
		if (search.isEmpty() || !isReady())
		{
			return;
		}

		// Unlike isTradeable(), this includes members' items on free-to-play worlds
		Set<Integer> onExchange = new HashSet<>();
		for (ItemPrice price : itemManager.search(search))
		{
			onExchange.add(price.getId());
		}
		results = ItemMatcher.choose(names.containing(search), search, MAX_RESULTS,
			item -> ItemMatcher.rank(item, onExchange.contains(item.getItemId())),
			itemId -> look(itemManager.getItemComposition(itemId)));
	}

	private static Object look(ItemComposition item)
	{
		return Arrays.asList(item.getInventoryModel(), item.getAmbient(), item.getContrast(),
			Arrays.toString(item.getColorToReplaceWith()), Arrays.toString(item.getTextureToReplaceWith()));
	}

	@Override
	protected void update()
	{
		if (chatboxPanelManager.getCurrentInput() != this)
		{
			// Closed in the meantime, so the chatbox belongs to something else now
			return;
		}

		Widget container = chatboxPanelManager.getContainerWidget();
		container.deleteAllChildren();

		Widget prompt = container.createChild(-1, WidgetType.TEXT);
		prompt.setText(isReady() ? getPrompt() : "Loading items...");
		prompt.setTextColor(0x800000);
		prompt.setFontId(getFontID());
		prompt.setOriginalX(0);
		prompt.setOriginalY(5);
		prompt.setXPositionMode(WidgetPositionMode.ABSOLUTE_CENTER);
		prompt.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
		prompt.setOriginalHeight(FONT_SIZE);
		prompt.setXTextAlignment(WidgetTextAlignment.CENTER);
		prompt.setYTextAlignment(WidgetTextAlignment.CENTER);
		prompt.setWidthMode(WidgetSizeMode.MINUS);
		prompt.revalidate();

		buildEdit(0, 5 + FONT_SIZE, container.getWidth(), FONT_SIZE);

		Widget separator = container.createChild(-1, WidgetType.LINE);
		separator.setOriginalX(0);
		separator.setOriginalY(8 + FONT_SIZE * 2);
		separator.setXPositionMode(WidgetPositionMode.ABSOLUTE_CENTER);
		separator.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
		separator.setOriginalHeight(0);
		separator.setOriginalWidth(16);
		separator.setWidthMode(WidgetSizeMode.MINUS);
		separator.setTextColor(0x666666);
		separator.revalidate();

		for (int i = 0; i < results.size(); i++)
		{
			addIcon(container, results.get(i).getItemId(), i);
		}
	}

	private void addIcon(Widget container, int itemId, int position)
	{
		Widget icon = container.createChild(-1, WidgetType.GRAPHIC);
		icon.setXPositionMode(WidgetPositionMode.ABSOLUTE_LEFT);
		icon.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
		icon.setOriginalX(PADDING + position % COLUMNS * (ICON_WIDTH + PADDING));
		icon.setOriginalY(PADDING * 3 + FONT_SIZE * 2 + position / COLUMNS * (ICON_HEIGHT + PADDING));
		icon.setOriginalHeight(ICON_HEIGHT);
		icon.setOriginalWidth(ICON_WIDTH);
		icon.setName(JagexColors.MENU_TARGET_TAG + itemManager.getItemComposition(itemId).getMembersName());
		icon.setItemId(itemId);
		icon.setItemQuantity(10000);
		icon.setItemQuantityMode(ItemQuantityMode.NEVER);
		icon.setBorderType(1);
		icon.setAction(0, "Set stock target");
		icon.setHasListener(true);

		if (position == index)
		{
			icon.setOpacity(HOVERED_OPACITY);
		}
		else
		{
			icon.setOnMouseOverListener((JavaScriptCallback) ev -> icon.setOpacity(HOVERED_OPACITY));
			icon.setOnMouseLeaveListener((JavaScriptCallback) ev -> icon.setOpacity(0));
		}
		icon.setOnOpListener((JavaScriptCallback) ev -> select(itemId));
		icon.revalidate();
	}

	private void select(int itemId)
	{
		onSelected.accept(itemId);
		chatboxPanelManager.close();
	}

	@Override
	public void keyPressed(KeyEvent event)
	{
		if (!chatboxPanelManager.shouldTakeInput())
		{
			return;
		}

		switch (event.getKeyCode())
		{
			case KeyEvent.VK_ENTER:
				event.consume();
				if (!results.isEmpty())
				{
					// Nothing picked with the arrow keys means the best match
					select(results.get(Math.max(0, index)).getItemId());
				}
				break;
			case KeyEvent.VK_TAB:
			case KeyEvent.VK_RIGHT:
				event.consume();
				move(1);
				break;
			case KeyEvent.VK_LEFT:
				event.consume();
				move(-1);
				break;
			case KeyEvent.VK_DOWN:
				event.consume();
				move(COLUMNS);
				break;
			case KeyEvent.VK_UP:
				event.consume();
				move(-COLUMNS);
				break;
			default:
				super.keyPressed(event);
		}
	}

	private void move(int steps)
	{
		if (results.isEmpty())
		{
			return;
		}

		if (index < 0)
		{
			index = 0;
		}
		else if (Math.abs(steps) == 1)
		{
			index = Math.floorMod(index + steps, results.size());
		}
		else if (index + steps >= 0 && index + steps < results.size())
		{
			index += steps;
		}
		clientThread.invokeLater(this::update);
	}

	@Override
	protected void close()
	{
		value("");
		results = List.of();
		index = -1;
		super.close();
	}
}
