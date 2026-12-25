package com.dropquota;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayUtil;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/** Outlines items in the open bank or group storage that are below their target, with the count underneath. */
class BankOverlay extends WidgetItemOverlay
{
	// Bank slots are 48 pixels apart. Slightly more still leaves a gap to most neighbours.
	private static final int MAX_LABEL_WIDTH = 50;

	private final DropQuotaPlugin plugin;
	private final DropQuotaConfig config;
	private final ItemManager itemManager;

	@Inject
	BankOverlay(DropQuotaPlugin plugin, DropQuotaConfig config, ItemManager itemManager)
	{
		this.plugin = plugin;
		this.config = config;
		this.itemManager = itemManager;
		showOnBank();
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem widgetItem)
	{
		if (!config.showInBank() || plugin.getStatuses().isEmpty())
		{
			return;
		}

		if (widgetItem.getWidget().getId() == InterfaceID.SharedBank.ITEMS && !config.countGroupStorage())
		{
			return;
		}

		// Turns a placeholder into the item it stands for
		int realId = itemManager.canonicalize(itemId);
		StockStatus status = plugin.getStatuses().get(realId);
		if (status == null || !status.isNeeded())
		{
			return;
		}

		Color color = config.markerColor();
		Rectangle bounds = widgetItem.getCanvasBounds();
		// A placeholder has none, but looks like a single item
		int quantity = Math.max(1, widgetItem.getQuantity());
		BufferedImage outline = itemManager.getItemOutline(realId, quantity, color);
		graphics.drawImage(outline, bounds.x, bounds.y, null);

		// At the bottom, because the game writes the quantity at the top
		graphics.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics font = graphics.getFontMetrics();
		String label = status.bankLabel(font::stringWidth, MAX_LABEL_WIDTH);
		int x = bounds.x + (bounds.width - font.stringWidth(label)) / 2;
		OverlayUtil.renderTextLocation(graphics, new Point(x, bounds.y + bounds.height), label, color);
	}
}
