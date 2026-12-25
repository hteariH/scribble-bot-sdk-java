package io.github.htearih.scribble.bot;

import io.github.htearih.scribble.bot.model.Action;
import io.github.htearih.scribble.bot.model.GrantRevokedTrigger;
import java.util.List;

/** Handles a grant that was revoked or expired. See {@link GrantRevokedTrigger}. */
@FunctionalInterface
public interface GrantRevokedHandler {

    List<Action> handle(GrantRevokedTrigger trigger);
}
