package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * Shows a frame of a {@link AnimationMode#MANUAL} layer to everyone. Nothing happens if the layer or the
 * frame is not there.
 *
 * <p>Takes exactly one of {@code layerLocalId} and {@code layerId}, and exactly one of
 * {@code frameLocalId} and {@code playhead}.
 *
 * @param layerLocalId the {@link PutLayer#localId()} of the bot's layer, or {@code null}
 * @param layerId      the global ID of any layer, or {@code null}
 * @param frameLocalId the bot's ID of the frame to show, or {@code null}
 * @param playhead     where in the frame program to stand, from 0 (inclusive) to 1 (exclusive), or
 *                     {@code null}: shows {@code frames[floor(playhead * frames.size())]}, so
 *                     {@code Math.random()} shows a random frame without knowing how many there are
 */
@JsonPropertyOrder({"type", "layerLocalId", "layerId", "frameLocalId", "playhead"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record SetPlayhead(Long layerLocalId, Long layerId, Long frameLocalId, Double playhead) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "sp.setPlayhead";

    /** Shows the bot's own frame {@code frameLocalId} on its own layer {@code layerLocalId}. */
    public static SetPlayhead toFrame(long layerLocalId, long frameLocalId) {
        return new SetPlayhead(layerLocalId, null, frameLocalId, null);
    }

    /** Moves the playhead of the bot's own layer {@code layerLocalId}. */
    public static SetPlayhead to(long layerLocalId, double playhead) {
        return new SetPlayhead(layerLocalId, null, null, playhead);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
