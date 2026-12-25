package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * The permissions one browser session in a room has granted the bot.
 *
 * <p>Grants are not tied to the canvas, so they survive clears and restores. One lasts
 * {@value BotGrant#TTL_SECONDS} seconds after the last press that granted something, or until the
 * user revokes it or the bot releases it ({@link ReleaseGrants}).
 *
 * <p>A user connected on two devices has two grants: identify users by {@code userId}, not by this.
 *
 * @param grantId an opaque ID; later presses from the same session keep it
 * @param grants  what is granted, without any this SDK version does not know; never {@code null}
 * @param userId  who granted it — present in {@link SpResyncTrigger#grants()}, and {@code null} in
 *                {@link ButtonPressedTrigger#granted()}, where the presser is on the trigger itself
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Grant(String grantId, List<BotGrant> grants, String userId) {

    public Grant {
        grants = Wire.knownGrants(grants);
    }

    /** Whether {@code grant} is among the {@link #grants()}. */
    public boolean has(BotGrant grant) {
        return grants.contains(grant);
    }
}
