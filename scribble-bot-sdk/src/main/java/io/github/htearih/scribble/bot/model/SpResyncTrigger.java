package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Time to resync: the canvas was replaced by another, and the bot had a menu or a memory on either of
 * them, or has chat commands.
 *
 * <p>Forget what was assumed about the canvas and, whatever the {@link #reason()}, set the menu
 * ({@link SetMenu}) from {@link #spMemory()} and the chat commands ({@link SetCommands}) again. A clear
 * drops menus and memories, a gallery restore brings back the ones the drawing was saved with, and a
 * restart can roll them — and the chat commands — back by a few minutes. Handling the clear, which is
 * common, handles the other two, which are rare and hard to test.
 *
 * @param type         always {@value #TYPE}
 * @param room         the room it happened in
 * @param timestamp    platform timestamp, in seconds since the Unix epoch
 * @param directUrl    the base API URL of this room's host instance
 * @param spSession    see {@link TriggerContext#spSession()}
 * @param spMemory     see {@link TriggerContext#spMemory()}
 * @param triggerId    see {@link TriggerContext#triggerId()}
 * @param attempt      see {@link TriggerContext#attempt()}
 * @param reason       {@value #CLEARED}, {@value #RESTORED} or {@value #RESTARTED}; more may come
 * @param grants       the grants the bot holds in the room, since they survive canvas changes; never
 *                     {@code null}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SpResyncTrigger(
        String type,
        String room,
        long timestamp,
        String directUrl,
        Long spSession,
        JsonNode spMemory,
        String triggerId,
        Integer attempt,
        String reason,
        List<Grant> grants)
        implements Trigger, TriggerContext {

    /** The wire discriminator for this trigger. */
    public static final String TYPE = "sp.resync";

    public SpResyncTrigger {
        type = type == null ? TYPE : type;
        spSession = spSession == null ? 0L : spSession;
        spMemory = Wire.orNull(spMemory);
        attempt = attempt == null ? 1 : attempt;
        grants = grants == null ? List.of() : List.copyOf(grants);
    }

    /** The {@link #reason()} of a canvas that was cleared, and is empty now. */
    public static final String CLEARED = "cleared";

    /** The {@link #reason()} of a canvas replaced by a drawing from the gallery. */
    public static final String RESTORED = "restored";

    /** The {@link #reason()} of a canvas brought back from its backup after a server restart. */
    public static final String RESTARTED = "restarted";

    /** Whether the SDK has everything it needs to hand this to a handler. */
    @Override
    public boolean isComplete() {
        return Trigger.super.isComplete() && reason != null;
    }
}
