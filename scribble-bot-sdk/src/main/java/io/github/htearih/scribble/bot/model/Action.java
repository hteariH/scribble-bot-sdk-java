package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;

/**
 * Something the bot asks the platform to do in a room. A flat discriminated union on {@code type}:
 * the discriminator sits next to the payload fields rather than wrapping them.
 *
 * <ul>
 *   <li><strong>Chat:</strong> {@link PutMessage}, {@link SetButtons}, {@link SetCommands}.
 *   <li><strong>Drawing:</strong> {@link CheckSession}, {@link PutLayer}, {@link RemoveLayer},
 *       {@link PutObject}, {@link RemoveObject}, {@link SetPlayhead}, and with it the bot's {@link SetMenu}
 *       and {@link SetMemory}. They identify everything by the bot's own local IDs, so drawing is fully
 *       fire-and-forget. A request's drawing applies together, in order, with nothing else in between; a
 *       missing target is skipped and the rest still applies.
 *   <li><strong>After the drawing:</strong> {@link Clear}, {@link SetView}.
 *   <li><strong>Grants:</strong> {@link ReleaseGrants}.
 * </ul>
 *
 * <p>The unprefixed {@code addMessage} spelling that upstream deprecated in 0.3.0 was removed in
 * 0.4.0 and is not accepted; this port never emitted it.
 */
@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.EXISTING_PROPERTY,
        property = "type",
        visible = true)
@SuppressWarnings("deprecation")
@JsonSubTypes({
    @JsonSubTypes.Type(value = PutMessage.class, name = PutMessage.TYPE),
    @JsonSubTypes.Type(value = AddMessage.class, name = AddMessage.TYPE),
    @JsonSubTypes.Type(value = SetButtons.class, name = SetButtons.TYPE),
    @JsonSubTypes.Type(value = SetCommands.class, name = SetCommands.TYPE),
    @JsonSubTypes.Type(value = CheckSession.class, name = CheckSession.TYPE),
    @JsonSubTypes.Type(value = Clear.class, name = Clear.TYPE),
    @JsonSubTypes.Type(value = SetView.class, name = SetView.TYPE),
    @JsonSubTypes.Type(value = ReleaseGrants.class, name = ReleaseGrants.TYPE),
    @JsonSubTypes.Type(value = PutLayer.class, name = PutLayer.TYPE),
    @JsonSubTypes.Type(value = RemoveLayer.class, name = RemoveLayer.TYPE),
    @JsonSubTypes.Type(value = PutObject.class, name = PutObject.TYPE),
    @JsonSubTypes.Type(value = RemoveObject.class, name = RemoveObject.TYPE),
    @JsonSubTypes.Type(value = SetPlayhead.class, name = SetPlayhead.TYPE),
    @JsonSubTypes.Type(value = SetMenu.class, name = SetMenu.TYPE),
    @JsonSubTypes.Type(value = SetMemory.class, name = SetMemory.TYPE)
})
public sealed interface Action
        permits PutMessage,
                AddMessage,
                SetButtons,
                SetCommands,
                CheckSession,
                Clear,
                SetView,
                ReleaseGrants,
                PutLayer,
                RemoveLayer,
                PutObject,
                RemoveObject,
                SetPlayhead,
                SetMenu,
                SetMemory {

    /** The most actions one request or hook response may carry. */
    int MAX_ACTIONS = 5000;

    /** The largest a request or hook response may be, in bytes of JSON. */
    int MAX_PAYLOAD_BYTES = 4 * 1024 * 1024;

    /**
     * The largest local ID any action may carry: 2^53-1, the platform's cap for JavaScript
     * interoperability. A larger one is rejected rather than silently rounded.
     */
    long MAX_LOCAL_ID = 9007199254740991L;

    /** The wire discriminator. */
    String type();

    /** Post {@code text} into the room as the bot. */
    static PutMessage putMessage(String text) {
        return new PutMessage(text);
    }

    /**
     * Post {@code text} into the room as the bot.
     *
     * @deprecated use {@link #putMessage(String)}
     */
    @Deprecated(since = "0.9.0")
    static AddMessage addMessage(String text) {
        return new AddMessage(text);
    }

    /** Cancel the request's drawing unless the room is still on drawing session {@code session}. */
    static CheckSession checkSession(long session) {
        return new CheckSession(session);
    }

    /** Clear the canvas, if the room is still on drawing session {@code session}. */
    static Clear clear(long session) {
        return new Clear(session);
    }

    /** Replace what the bot remembers about this canvas; {@code null} drops it. */
    static SetMemory setMemory(Object memory) {
        return new SetMemory(memory);
    }

    /** Replace the bot's canvas menu; no buttons remove it. */
    static SetMenu setMenu(MenuButton... buttons) {
        return new SetMenu(List.of(buttons));
    }

    /** Replace the bot's chat commands; none remove them. */
    static SetCommands setCommands(ChatCommand... commands) {
        return new SetCommands(List.of(commands));
    }

    /** Replace the buttons of the bot's chat message {@code localId}; none remove them. */
    static SetButtons setButtons(long localId, ChatButton... buttons) {
        return new SetButtons(localId, List.of(buttons));
    }

    /** Give up the grants {@code grantIds}. */
    static ReleaseGrants releaseGrants(List<String> grantIds) {
        return new ReleaseGrants(grantIds, null);
    }

    /** Give up every grant the bot holds in the room. */
    static ReleaseGrants releaseAllGrants() {
        return new ReleaseGrants(null, true);
    }

    /** Remove the bot's own layer {@code localId}. */
    static RemoveLayer removeLayer(long localId) {
        return new RemoveLayer(localId);
    }

    /** Remove the bot's own object {@code localId}. */
    static RemoveObject removeObject(long localId) {
        return new RemoveObject(localId);
    }

    /**
     * Whether this action is part of the request's drawing, which applies atomically and which
     * {@link CheckSession} cancels: every {@code sp.*} action but {@link Clear} and {@link SetView}, which
     * come after it.
     */
    @JsonIgnore
    default boolean isDrawing() {
        return type().startsWith("sp.") && !(this instanceof Clear) && !(this instanceof SetView);
    }
}
