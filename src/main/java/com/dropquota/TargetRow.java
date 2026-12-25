package com.dropquota;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** One target in the side panel. */
class TargetRow extends JPanel
{
	private static final Color STOCKED = ColorScheme.PROGRESS_COMPLETE_COLOR;
	private static final Color SHORT = ColorScheme.PROGRESS_INPROGRESS_COLOR;
	private static final Color PAUSED = ColorScheme.MEDIUM_GRAY_COLOR;

	private final JLabel name = new JLabel();
	private final JLabel owned = new JLabel();
	private final JTextField amount = new JTextField();
	private final JLabel problem = new JLabel();
	private final JCheckBox enabled = new JCheckBox();
	private final ProgressLine progress = new ProgressLine();
	private final IntConsumer onAmount;
	private int target;

	TargetRow(JLabel icon, IntConsumer onAmount, Consumer<Boolean> onEnabled, Runnable onClear)
	{
		this.onAmount = onAmount;
		setLayout(new BorderLayout(6, 4));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(6, 6, 0, 6));

		icon.setPreferredSize(new Dimension(36, 32));
		add(icon, BorderLayout.WEST);

		name.setFont(FontManager.getRunescapeSmallFont());
		name.setForeground(Color.WHITE);
		owned.setFont(FontManager.getRunescapeSmallFont());

		amount.setFont(FontManager.getRunescapeSmallFont());
		amount.setForeground(Color.WHITE);
		amount.setCaretColor(Color.WHITE);
		amount.setBackground(ColorScheme.DARK_GRAY_COLOR);
		amount.setBorder(BorderFactory.createEmptyBorder(1, 3, 1, 3));
		amount.setToolTipText("Click to change the target, then press Enter. " + AmountParser.HELP);
		amount.addActionListener(e -> commit());
		amount.addKeyListener(new KeyAdapter()
		{
			@Override
			public void keyPressed(KeyEvent e)
			{
				if (e.getKeyCode() == KeyEvent.VK_ESCAPE)
				{
					showTarget();
					stopEditing();
				}
			}
		});
		amount.addFocusListener(new FocusAdapter()
		{
			@Override
			public void focusGained(FocusEvent e)
			{
				amount.selectAll();
			}

			@Override
			public void focusLost(FocusEvent e)
			{
				// Only Enter saves, so clicking away cannot change a target by accident
				showTarget();
			}
		});

		JPanel count = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		count.setOpaque(false);
		count.add(owned);
		count.add(amount);

		JPanel text = new JPanel(new BorderLayout(0, 2));
		text.setOpaque(false);
		text.add(name, BorderLayout.NORTH);
		text.add(count, BorderLayout.CENTER);
		add(text, BorderLayout.CENTER);

		enabled.setOpaque(false);
		enabled.setBorder(BorderFactory.createEmptyBorder());
		enabled.addActionListener(e -> onEnabled.accept(enabled.isSelected()));

		JButton clear = new JButton("X");
		clear.setFont(FontManager.getRunescapeSmallFont());
		clear.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		clear.setContentAreaFilled(false);
		clear.setFocusPainted(false);
		clear.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 2));
		clear.setToolTipText("Clear this target");
		clear.addActionListener(e -> onClear.run());

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 6));
		buttons.setOpaque(false);
		buttons.add(enabled);
		buttons.add(clear);
		add(buttons, BorderLayout.EAST);

		problem.setFont(FontManager.getRunescapeSmallFont());
		problem.setForeground(ColorScheme.PROGRESS_ERROR_COLOR);
		problem.setVisible(false);

		JPanel bottom = new JPanel(new BorderLayout(0, 4));
		bottom.setOpaque(false);
		bottom.add(problem, BorderLayout.CENTER);
		bottom.add(progress, BorderLayout.SOUTH);
		add(bottom, BorderLayout.SOUTH);
	}

	void update(StockStatus status)
	{
		StockTarget stockTarget = status.getTarget();
		boolean active = stockTarget.isEnabled();
		boolean stocked = status.getState() == StockState.STOCKED;
		Color color = !active ? PAUSED : stocked ? STOCKED : SHORT;

		target = stockTarget.getTarget();
		name.setText(stockTarget.getName());
		name.setToolTipText(stockTarget.getName());
		name.setForeground(active ? Color.WHITE : ColorScheme.LIGHT_GRAY_COLOR);

		String have = status.getState() == StockState.UNKNOWN ? "?" : String.format("%,d", status.getOwned());
		owned.setText(have + " / ");
		owned.setForeground(active ? color : ColorScheme.LIGHT_GRAY_COLOR);
		owned.setToolTipText(status.getState() == StockState.UNKNOWN ? "Open your bank to count this" : null);

		enabled.setSelected(active);
		enabled.setToolTipText(active ? "Pause this target" : "Resume this target");
		progress.set(status.getState() == StockState.UNKNOWN ? 0 : status.progress(), color);

		if (!isEditing())
		{
			showTarget();
		}
	}

	boolean isEditing()
	{
		return amount.isFocusOwner();
	}

	private void commit()
	{
		String text = amount.getText();
		String wrong = AmountParser.problem(text);
		if (wrong != null)
		{
			// Leave the text there to be corrected
			problem.setText(wrong);
			problem.setVisible(true);
			amount.selectAll();
			return;
		}

		int newTarget = AmountParser.parse(text);
		target = newTarget;
		problem.setVisible(false);
		onAmount.accept(newTarget);
		stopEditing();
	}

	private void stopEditing()
	{
		amount.setFocusable(false);
		amount.setFocusable(true);
	}

	private void showTarget()
	{
		amount.setText(String.format("%,d", target));
		problem.setVisible(false);
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

	private static class ProgressLine extends JComponent
	{
		private double fraction;
		private Color color = SHORT;

		ProgressLine()
		{
			setPreferredSize(new Dimension(0, 3));
		}

		void set(double newFraction, Color newColor)
		{
			fraction = Math.min(1, newFraction);
			color = newColor;
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			g.setColor(ColorScheme.DARK_GRAY_COLOR);
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setColor(color);
			g.fillRect(0, 0, (int) (getWidth() * fraction), getHeight());
		}
	}
}
