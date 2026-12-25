package io.github.htearih.scribble.bot;

import io.github.htearih.scribble.bot.model.Action;
import io.github.htearih.scribble.bot.model.ButtonPressedTrigger;
import java.util.List;

/** Handles a press of one of the bot's buttons or chat commands. See {@link ButtonPressedTrigger}. */
@FunctionalInterface
public interface ButtonPressedHandler {

    List<Action> handle(ButtonPressedTrigger trigger);
}
