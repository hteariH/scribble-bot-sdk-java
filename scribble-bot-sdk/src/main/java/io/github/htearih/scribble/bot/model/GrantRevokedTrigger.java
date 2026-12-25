package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.JsonNode;

/**
 * A grant ended without the bot releasing it, so the bot can forget it.
 *
 * @param type         always {@value #TYPE}
 * @param room         the room it happened in
 * @param timestamp    platform timestamp, in seconds since the Unix epoch
 * @param directUrl    the base API URL of this room's host instance
 * @param spSession    see {@link TriggerContext#spSession()}
 * @param spMemory     see {@link TriggerContext#spMemory()}
 * @param triggerId    see {@link TriggerContext#triggerId()}
 * @param attempt      see {@link TriggerContext#attempt()}
 * @param grantId      the {@link Grant#grantId()} that ended
 * @param userId       the stable ID of the user it was from
 * @param reason       {@value #REVOKED} or {@value #EXPIRED}; more may come
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GrantRevokedTrigger(
        String type,
        String room,
        long timestamp,
        String directUrl,
        Long spSession,
        JsonNode spMemory,
        String triggerId,
        Integer attempt,
        String grantId,
        String userId,
        String reason)
        implements Trigger, TriggerContext {

    /** The wire discriminator for this trigger. */
    public static final String TYPE = "control.revoked";

    public GrantRevokedTrigger {
        type = type == null ? TYPE : type;
        spSession = spSession == null ? 0L : spSession;
        spMemory = Wire.orNull(spMemory);
        attempt = attempt == null ? 1 : attempt;
    }

    /** The {@link #reason()} when the user revoked the grant. */
    public static final String REVOKED = "revoked";

    /** The {@link #reason()} when the grant timed out. */
    public static final String EXPIRED = "expired";

    /** Whether the SDK has everything it needs to hand this to a handler. */
    @Override
    public boolean isComplete() {
        return Trigger.super.isComplete() && grantId != null && userId != null && reason != null;
    }
}
