package com.dropquota;

import java.util.function.IntConsumer;
import javax.inject.Inject;
import net.runelite.client.game.chatbox.ChatboxInput;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;

/** Asks the player for an item or an amount in the chatbox. */
class ChatboxPrompts
{
	private final ChatboxPanelManager chatboxPanelManager;
	private final ItemSearch itemSearch;
	private ChatboxTextInput amountInput;

	@Inject
	ChatboxPrompts(ChatboxPanelManager chatboxPanelManager, ItemSearch itemSearch)
	{
		this.chatboxPanelManager = chatboxPanelManager;
		this.itemSearch = itemSearch;
	}

	void askItem(IntConsumer onItem)
	{
		itemSearch.show(onItem);
	}

	/** Keeps asking until the player enters an amount that can be used, or closes the chatbox. */
	void askAmount(String itemName, String currentAmount, IntConsumer onAmount)
	{
		String question = "How many " + itemName + " do you want?<br>" + AmountParser.HELP;
		ChatboxTextInput input = chatboxPanelManager.openTextInput(question);
		input.addCharValidator(AmountParser::isAllowed)
			.value(currentAmount)
			.onChanged(text -> input.prompt(question))
			.onDone(text ->
			{
				String problem = AmountParser.problem(text);
				if (problem != null)
				{
					input.prompt("<col=ff0000>" + problem + "</col><br>" + AmountParser.HELP);
					return false;
				}
				onAmount.accept(AmountParser.parse(text));
				return true;
			})
			.build();
		amountInput = input;
	}

	/** Closes our own prompt if one is open, but leaves other plugins' prompts alone. */
	void close()
	{
		ChatboxInput current = chatboxPanelManager.getCurrentInput();
		if (current != null && (current == itemSearch || current == amountInput))
		{
			chatboxPanelManager.close();
		}
		amountInput = null;
		itemSearch.forgetNames();
	}
}
