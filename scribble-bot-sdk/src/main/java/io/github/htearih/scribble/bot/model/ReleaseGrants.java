package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Gives up grants the bot holds, say when a game ends, so it stops receiving those users' messages and
 * controlling their view. Takes either {@code grants} or {@code all}.
 *
 * @param grants the {@link Grant#grantId()}s to release, from 1 to {@link BotGrant#MAX_BOT_GRANTS}, or
 *               {@code null}
 * @param all    {@code true} to release every grant the bot holds in the room, or {@code null}
 */
@JsonPropertyOrder({"type", "grants", "all"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReleaseGrants(List<String> grants, Boolean all) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "bot.releaseGrants";

    public ReleaseGrants {
        grants = Wire.copy(grants);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
