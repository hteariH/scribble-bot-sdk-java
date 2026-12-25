package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Switches users who granted the bot {@link BotGrant#VIEW} to one of the bot's layers, such as the one
 * reserved for a game's current drawer.
 *
 * <p>Applied after the request's drawing, so the layer may be created in the same request, and skipped if
 * a {@link CheckSession} cancels it. Grants that are unknown, expired or not for {@code view} are skipped,
 * and a stroke in progress finishes first. The view is re-applied whenever the session reconnects, until
 * the bot moves it, the grant ends, or the canvas is replaced — so move users back once they are done.
 *
 * @param grants       the {@link Grant#grantId()}s to move, from 1 to {@link BotGrant#MAX_BOT_GRANTS}
 * @param layerLocalId the {@link PutLayer#localId()} to switch to
 * @param frameLocalId the frame within it, or {@code null} for the one it currently shows
 */
@JsonPropertyOrder({"type", "grants", "layerLocalId", "frameLocalId"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record SetView(List<String> grants, long layerLocalId, Long frameLocalId) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "sp.setView";

    /** Switches to the frame the layer currently shows. */
    public SetView(List<String> grants, long layerLocalId) {
        this(grants, layerLocalId, null);
    }

    public SetView {
        grants = Wire.copy(grants);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
