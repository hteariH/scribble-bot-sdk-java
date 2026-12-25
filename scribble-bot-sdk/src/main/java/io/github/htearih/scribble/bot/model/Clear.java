package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * Clears the canvas, for which the bot needs the clearing permission, like a person. Nothing happens
 * unless the room is still on {@code session} and the clearing timer allows it. Applied after the
 * request's drawing, and not canceled by a {@link CheckSession}.
 *
 * @param session the {@link ScratchpadSessionMetaMessage#currentSession()} or
 *                {@link TriggerContext#spSession()} the bot read
 */
@JsonPropertyOrder({"type", "session"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record Clear(long session) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "sp.clear";

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
