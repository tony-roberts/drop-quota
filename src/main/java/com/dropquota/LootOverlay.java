package com.dropquota;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.ItemLayer;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Outlines tiles that hold needed loot and writes the count underneath. */
class LootOverlay extends Overlay
{
	private static final Stroke BORDER = new BasicStroke(2);
	private static final int FILL_ALPHA = 40;

	private final Client client;
	private final DropQuotaPlugin plugin;
	private final DropQuotaConfig config;

	@Inject
	LootOverlay(Client client, DropQuotaPlugin plugin, DropQuotaConfig config)
	{
		super(plugin);
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (plugin.getStatuses().isEmpty())
		{
			return null;
		}

		for (GroundItemTracker.Pile<ItemLayer> pile : plugin.getGroundItems().getPiles())
		{
			List<StockStatus> needed = TargetEvaluator.needed(pile.getItemIds(), plugin.getStatuses());
			if (!needed.isEmpty())
			{
				drawMarker(graphics, pile.getLayer(), needed);
			}
		}
		return null;
	}

	private void drawMarker(Graphics2D graphics, ItemLayer layer, List<StockStatus> needed)
	{
		LocalPoint location = LocalPoint.fromWorld(layer.getWorldView(), layer.getWorldLocation());
		if (location == null)
		{
			return;
		}

		Polygon tile = Perspective.getCanvasTilePoly(client, location, layer.getHeight());
		if (tile == null)
		{
			return;
		}

		Color color = config.markerColor();
		Color fill = new Color(color.getRed(), color.getGreen(), color.getBlue(), FILL_ALPHA);
		OverlayUtil.renderPolygon(graphics, tile, color, fill, BORDER);

		if (config.showCount())
		{
			// Below the tile, because Ground Items writes its names above it
			FontMetrics font = graphics.getFontMetrics();
			Rectangle bounds = tile.getBounds();
			int y = (int) bounds.getMaxY() + font.getAscent() + 2;
			for (StockStatus status : needed)
			{
				// With several counts on one tile, say which item each one is for
				String label = needed.size() == 1 ? status.label() : status.getTarget().getName() + " " + status.label();
				int x = (int) bounds.getCenterX() - font.stringWidth(label) / 2;
				OverlayUtil.renderTextLocation(graphics, new Point(x, y), label, color);
				y += font.getHeight();
			}
		}
	}
}
