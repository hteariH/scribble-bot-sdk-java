package io.github.htearih.scribble.bot;

import io.github.htearih.scribble.bot.model.Action;
import io.github.htearih.scribble.bot.model.SpResyncTrigger;
import java.util.List;

/** Handles the canvas being replaced by another: set the menu and chat commands again. See {@link SpResyncTrigger}. */
@FunctionalInterface
public interface SpResyncHandler {

    List<Action> handle(SpResyncTrigger trigger);
}
