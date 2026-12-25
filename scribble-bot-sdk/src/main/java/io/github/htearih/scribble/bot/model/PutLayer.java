package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Creates the bot's own layer, or updates the one it already has under the same {@link #localId()}.
 *
 * <p>Putting a layer that already exists replaces its {@link #frameLocalIds()}, its {@link #drawRefs()}
 * and {@link #modRefs()} (<strong>given or not</strong>), and whatever else is given. It keeps its place —
 * {@link #position()} only places a new layer, and layers cannot be reordered by bots or people — and
 * sending the same thing again changes nothing, so retries are safe.
 *
 * <p>Build one with {@code new PutLayer(localId, frames)} and the {@code with…} methods.
 *
 * @param localId               the bot's own ID for this layer, unique among its layers in the room's
 *                              drawing session; from 1 to {@link Action#MAX_LOCAL_ID}
 * @param frameLocalIds         the layer's frames in the order they play, as the bot's own IDs for them —
 *                              see {@link #frameLocalIds()}
 * @param animationMode         how the layer plays, or {@code null}: a new layer is then
 *                              {@link AnimationMode#SEQUENTIAL} and an existing one keeps its mode
 * @param position              where a new layer goes, or {@code null} for on top of the ordinary ones
 * @param playhead              for a {@link AnimationMode#MANUAL} layer, the frame it shows, as in
 *                              {@link SetPlayhead#playhead()}. {@code null} for the first frame of a new
 *                              layer, or no change
 * @param animationGroup        for {@link AnimationMode#ROLL} and {@link AnimationMode#RANDOM} layers: the
 *                              global animation group to join, or 0 to start a new one. {@code null} for a
 *                              new layer's own group, or no change
 * @param animationGroupLocalId the same by the bot's own ID for a group, which groups its layers without
 *                              fetching server IDs. Not with {@code animationGroup}
 * @param drawRefs              who besides the bot may draw on it — see {@link #drawRefs()}
 * @param modRefs               who besides the bot may change its frames in the UI, by user ID, at most
 *                              {@value #MAX_REFS}; {@code null} for nobody. Every put sets it
 * @param name                  the name shown in the Layers panel, one line of at most {@value #MAX_NAME}
 *                              characters; {@code ""} clears it and {@code null} keeps it
 */
@JsonPropertyOrder({
    "type", "localId", "frameLocalIds", "animationMode", "position", "playhead", "animationGroup",
    "animationGroupLocalId", "drawRefs", "modRefs", "name"
})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record PutLayer(
        long localId,
        List<Long> frameLocalIds,
        AnimationMode animationMode,
        LayerPosition position,
        Double playhead,
        Long animationGroup,
        Long animationGroupLocalId,
        List<String> drawRefs,
        List<String> modRefs,
        String name)
        implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "sp.putLayer";

    /** The most entries a {@link #frameLocalIds()} program may hold. */
    public static final int MAX_FRAMES = 256;

    /** The most user IDs in {@link #drawRefs()} or {@link #modRefs()}. */
    public static final int MAX_REFS = 64;

    /** The longest {@link #name()}, in characters. */
    public static final int MAX_NAME = 40;

    /** A layer playing {@code frameLocalIds} with the defaults: sequential, and on top if new. */
    public PutLayer(long localId, List<Long> frameLocalIds) {
        this(localId, frameLocalIds, null, null);
    }

    /** A layer anyone may draw on, with everything not given here left at its default. */
    public PutLayer(long localId, List<Long> frameLocalIds, AnimationMode animationMode, LayerPosition position) {
        this(localId, frameLocalIds, animationMode, position, null, null, null, null, null, null);
    }

    public PutLayer {
        frameLocalIds = Wire.copy(frameLocalIds);
        drawRefs = Wire.copy(drawRefs);
        modRefs = Wire.copy(modRefs);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }

    /**
     * The layer's frames in the order they play: one entry per tick, as the bot's own IDs for them.
     *
     * <ul>
     *   <li><strong>New IDs create frames.</strong> An ID the layer has not had yet makes a new,
     *       empty frame.
     *   <li><strong>Repeated IDs repeat frames.</strong> {@code [1, 2, 1, 3]} shows frame 1 twice,
     *       like "Repeat frame" in the UI. They are not copies: what is drawn on frame 1 shows on
     *       both of its ticks.
     *   <li><strong>Missing IDs remove frames.</strong> A frame left out of a later put is removed
     *       with its objects, and its ID creates a new, empty frame if used again.
     * </ul>
     *
     * <p>Frame IDs are unique across all of the bot's layers, which is why drawing on one takes only
     * the frame ({@link PutObject#frameLocalId()}). Giving a layer an ID another of the bot's layers
     * holds makes the platform skip the whole action; {@link io.github.htearih.scribble.bot.Validation}
     * catches it within a single request. Must hold from 1 to {@value #MAX_FRAMES} entries — use
     * {@link RemoveLayer} to remove a layer.
     */
    @Override
    public List<Long> frameLocalIds() {
        return frameLocalIds;
    }

    /**
     * Who besides the bot may draw on the layer, or move lines onto it, by their {@code userId}.
     *
     * <ul>
     *   <li>{@code null} leaves the layer open to everyone.
     *   <li>An empty list keeps it to the bot.
     *   <li><strong>Every put sets it.</strong> Send it with each update of a restricted layer, or the
     *       layer becomes public.
     * </ul>
     *
     * <p>It lets nobody in: people still need to be able to draw in the room. At most {@value #MAX_REFS}.
     */
    @Override
    public List<String> drawRefs() {
        return drawRefs;
    }

    /** The same layer, playing in {@code mode}. */
    public PutLayer withAnimationMode(AnimationMode mode) {
        return new PutLayer(
                localId, frameLocalIds, mode, position, playhead, animationGroup,
                animationGroupLocalId, drawRefs, modRefs, name);
    }

    /** The same layer, placed at {@code position} if it is new. */
    public PutLayer at(LayerPosition position) {
        return new PutLayer(
                localId, frameLocalIds, animationMode, position, playhead, animationGroup,
                animationGroupLocalId, drawRefs, modRefs, name);
    }

    /** The same layer, with its playhead at {@code playhead}; for {@link AnimationMode#MANUAL} layers. */
    public PutLayer withPlayhead(double playhead) {
        return new PutLayer(
                localId, frameLocalIds, animationMode, position, playhead, animationGroup,
                animationGroupLocalId, drawRefs, modRefs, name);
    }

    /** The same layer, in the global animation group {@code animationGroup}; 0 starts a new one. */
    public PutLayer withAnimationGroup(long animationGroup) {
        return new PutLayer(
                localId, frameLocalIds, animationMode, position, playhead, animationGroup,
                null, drawRefs, modRefs, name);
    }

    /** The same layer, in the bot's own animation group {@code animationGroupLocalId}. */
    public PutLayer withOwnAnimationGroup(long animationGroupLocalId) {
        return new PutLayer(
                localId, frameLocalIds, animationMode, position, playhead, null,
                animationGroupLocalId, drawRefs, modRefs, name);
    }

    /** The same layer, on which only the bot and {@code userIds} may draw; an empty list for the bot alone. */
    public PutLayer withDrawRefs(List<String> userIds) {
        return new PutLayer(
                localId, frameLocalIds, animationMode, position, playhead, animationGroup,
                animationGroupLocalId, userIds, modRefs, name);
    }

    /** The same layer, whose frames {@code userIds} may change in the UI. */
    public PutLayer withModRefs(List<String> userIds) {
        return new PutLayer(
                localId, frameLocalIds, animationMode, position, playhead, animationGroup,
                animationGroupLocalId, drawRefs, userIds, name);
    }

    /** The same layer, shown as {@code name}; {@code ""} clears the name. */
    public PutLayer withName(String name) {
        return new PutLayer(
                localId, frameLocalIds, animationMode, position, playhead, animationGroup,
                animationGroupLocalId, drawRefs, modRefs, name);
    }
}
