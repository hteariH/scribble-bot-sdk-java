package io.github.htearih.scribble.bot;

import io.github.htearih.scribble.bot.model.Action;
import io.github.htearih.scribble.bot.model.PlayerMessagesTrigger;
import java.util.List;

/** Handles public chat messages of users who granted the bot {@code chat}. See {@link PlayerMessagesTrigger}. */
@FunctionalInterface
public interface PlayerMessagesHandler {

    List<Action> handle(PlayerMessagesTrigger trigger);
}
