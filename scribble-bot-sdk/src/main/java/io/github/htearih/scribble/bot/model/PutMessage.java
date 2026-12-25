package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.Arrays;
import java.util.List;

/**
 * Posts a message into the room as the bot or, under a {@link #localId()} already used, changes that
 * message.
 *
 * <p>Build one with {@code new PutMessage("text")} and the {@code with…} methods.
 *
 * @param text                what to post
 * @param localId             the bot's own ID for the message, or {@code null} — see {@link #localId()}
 * @param replyTo             the message this one replies to, or {@code null}
 * @param visibleTo           who can see it, or {@code null} for everyone — see {@link #visibleTo()}
 * @param visibleToPrivileged whether privileged users see it, in addition to {@code visibleTo}; either
 *                            restricts it from everyone else. {@code null} for no
 * @param buttons             buttons under the message, at most {@link ChatButton#MAX_CHAT_BUTTONS}, or
 *                            {@code null}
 */
@JsonPropertyOrder({"type", "text", "localId", "replyTo", "visibleTo", "visibleToPrivileged", "buttons"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record PutMessage(
        String text,
        Long localId,
        OutboundReplyTarget replyTo,
        List<String> visibleTo,
        Boolean visibleToPrivileged,
        List<ChatButton> buttons)
        implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "chat.putMessage";

    /** The most recipient keys a {@link #visibleTo()} may hold. */
    public static final int MAX_RECIPIENTS = 64;

    /** How long a recipient key from a trigger stays valid, in seconds. */
    public static final int RECIPIENT_KEY_TTL_SECONDS = 8 * 60 * 60;

    /** A plain message for everyone. */
    public PutMessage(String text) {
        this(text, null, null);
    }

    /** A message for everyone, with no buttons. */
    public PutMessage(String text, Long localId, OutboundReplyTarget replyTo) {
        this(text, localId, replyTo, null, null, null);
    }

    public PutMessage {
        // 0 is the wire's "no local ID", so it is kept off the wire and out of `localId()` entirely.
        localId = localId != null && localId == 0L ? null : localId;
        visibleTo = Wire.copy(visibleTo);
        buttons = Wire.copy(buttons);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }

    /**
     * This bot's own ID for the message, unique among its messages in this room's chat.
     *
     * <p>The platform hands it back as {@link RepliedMessage#localId()} when somebody replies, and as
     * {@link ButtonSource.ChatMessage#localId()} when somebody presses a button under it.
     *
     * <p><strong>Putting one again edits the message</strong> instead of posting another, as long as it
     * exists (chat messages expire after about two days): its text and buttons become what is sent now —
     * leaving {@link #buttons()} out removes them — while its visibility and reply target stay as the
     * first put made them. If nothing changed nothing happens, so retries are safe. A message a
     * moderator deleted stays deleted, and its ID stays taken until it would have expired.
     *
     * <p>{@code null} means no local ID: such a message is always posted as new. A persistent counter is
     * the sound choice; a single-instance, memory-only bot can get away with epoch milliseconds.
     */
    @Override
    public Long localId() {
        return localId;
    }

    /**
     * Who can see the message, by the {@code recipientKey} of their triggers — <em>not</em> by user ID.
     * They see a badge saying so. {@code null} shows it to everyone, and an empty list is not accepted.
     *
     * <p>An expired key (after {@value #RECIPIENT_KEY_TTL_SECONDS} seconds) is ignored without an error;
     * if it was the only one, nobody sees the message. A key that is not the bot's own for this room
     * rejects the whole request.
     */
    @Override
    public List<String> visibleTo() {
        return visibleTo;
    }

    /** The same message, posted as a reply to {@code messageId}. */
    public PutMessage replyingTo(long messageId) {
        return withReplyTo(OutboundReplyTarget.to(messageId));
    }

    /** The same message, aimed at {@code target}. */
    public PutMessage withReplyTo(OutboundReplyTarget target) {
        return new PutMessage(text, localId, target, visibleTo, visibleToPrivileged, buttons);
    }

    /** The same message under {@code localId}, so it can be recognised and edited later. */
    public PutMessage withLocalId(long localId) {
        return new PutMessage(text, localId, replyTo, visibleTo, visibleToPrivileged, buttons);
    }

    /** The same message, visible only to the holders of {@code recipientKeys}. */
    public PutMessage withVisibleTo(String... recipientKeys) {
        return withVisibleTo(Arrays.asList(recipientKeys));
    }

    /** The same message, visible only to the holders of {@code recipientKeys}. */
    public PutMessage withVisibleTo(List<String> recipientKeys) {
        return new PutMessage(text, localId, replyTo, recipientKeys, visibleToPrivileged, buttons);
    }

    /** The same message, shown to privileged users and whoever {@link #visibleTo()} lists. */
    public PutMessage withVisibleToPrivileged() {
        return new PutMessage(text, localId, replyTo, visibleTo, true, buttons);
    }

    /** The same message with {@code buttons} under it. */
    public PutMessage withButtons(ChatButton... buttons) {
        return withButtons(Arrays.asList(buttons));
    }

    /** The same message with {@code buttons} under it. */
    public PutMessage withButtons(List<ChatButton> buttons) {
        return new PutMessage(text, localId, replyTo, visibleTo, visibleToPrivileged, buttons);
    }
}
