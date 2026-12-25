package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.JsonNode;

/**
 * Someone pressed a button of the bot: one of its canvas menu ({@link SetMenu}), one under its chat
 * message ({@link ChatButton}), or one of its chat commands ({@link ChatCommand}).
 * {@link #source()} tells which.
 *
 * <p>A menu button sends back the {@link MenuButton#payload()} it had when the person saw it, even if
 * the bot has replaced it since. Compare it with {@link #spMemory()} to tell what the press means now,
 * e.g. to ignore an "End turn" whose payload names a turn that is over.
 *
 * @param type         always {@value #TYPE}
 * @param room         the room it happened in
 * @param timestamp    platform timestamp, in seconds since the Unix epoch
 * @param directUrl    the base API URL of this room's host instance
 * @param spSession    see {@link TriggerContext#spSession()}
 * @param spMemory     see {@link TriggerContext#spMemory()}
 * @param triggerId    see {@link TriggerContext#triggerId()}
 * @param attempt      see {@link TriggerContext#attempt()}
 * @param username     the display name of whoever pressed it
 * @param userId       the stable ID of whoever pressed it
 * @param recipientKey lets a message be shown to this user only — see
 *                     {@link ChatAddressedTrigger#recipientKey()}
 * @param privileged   see {@link ChatAddressedTrigger#privileged()}; never {@code null}
 * @param buttonId     the ID of the button or command
 * @param payload      the button's payload — a menu button's as the person saw it, another's as it is
 *                     now — or {@code null} if it has none
 * @param source       where the button was
 * @param granted      the grants the bot now holds from the presser's session, or {@code null} if the
 *                     button asked for none, or if the bot already holds grants from
 *                     {@value BotGrant#MAX_BOT_GRANTS} sessions in the room
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ButtonPressedTrigger(
        String type,
        String room,
        long timestamp,
        String directUrl,
        Long spSession,
        JsonNode spMemory,
        String triggerId,
        Integer attempt,
        String username,
        String userId,
        String recipientKey,
        Boolean privileged,
        String buttonId,
        JsonNode payload,
        ButtonSource source,
        Grant granted)
        implements Trigger, TriggerContext {

    /** The wire discriminator for this trigger. */
    public static final String TYPE = "button.pressed";

    public ButtonPressedTrigger {
        type = type == null ? TYPE : type;
        spSession = spSession == null ? 0L : spSession;
        spMemory = Wire.orNull(spMemory);
        attempt = attempt == null ? 1 : attempt;
        privileged = Boolean.TRUE.equals(privileged);
        payload = Wire.orNull(payload);
    }

    /** Whether the SDK has everything it needs to hand this to a handler. */
    @Override
    public boolean isComplete() {
        return Trigger.super.isComplete() && username != null && userId != null && buttonId != null && source != null;
    }
}
