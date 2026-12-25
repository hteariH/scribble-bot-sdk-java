package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Public chat messages of users who granted the bot {@link BotGrant#CHAT}, oldest first. Messages from
 * bots are not included.
 *
 * <p>Messages that mention or reply to the bot are in here <em>as well as</em> arriving as a
 * {@link ChatAddressedTrigger} with the same message ID. When order matters, as in judging guesses,
 * process them here: a {@code chat.addressed} can overtake an earlier queued message.
 *
 * <p>One of these is in flight per room at a time, and what is sent meanwhile is batched into the next.
 * If the bot cannot keep up, the oldest are dropped. One it refuses (any status but 200) is sent again,
 * up to three times, and the last few may come again after a server restart — so skip a
 * {@link Message#messageId()} already handled.
 *
 * @param type         always {@value #TYPE}
 * @param room         the room it happened in
 * @param timestamp    platform timestamp, in seconds since the Unix epoch
 * @param directUrl    the base API URL of this room's host instance
 * @param spSession    see {@link TriggerContext#spSession()}
 * @param spMemory     see {@link TriggerContext#spMemory()}
 * @param triggerId    see {@link TriggerContext#triggerId()}
 * @param attempt      see {@link TriggerContext#attempt()}
 * @param messages     the messages; never {@code null}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PlayerMessagesTrigger(
        String type,
        String room,
        long timestamp,
        String directUrl,
        Long spSession,
        JsonNode spMemory,
        String triggerId,
        Integer attempt,
        List<Message> messages)
        implements Trigger, TriggerContext {

    /** The wire discriminator for this trigger. */
    public static final String TYPE = "chat.playerMessages";

    public PlayerMessagesTrigger {
        type = type == null ? TYPE : type;
        spSession = spSession == null ? 0L : spSession;
        spMemory = Wire.orNull(spMemory);
        attempt = attempt == null ? 1 : attempt;
        messages = messages == null ? List.of() : List.copyOf(messages);
    }

    /**
     * One message of a player.
     *
     * @param messageId    the room-global ID. Compare these, not timestamps, to tell who was first: they
     *                     follow the order the server accepted the messages in
     * @param timestamp    when the server accepted it, in seconds since the Unix epoch
     * @param arrivedAt    when the user's server instance received it, in <em>milliseconds</em>, or
     *                     {@code null} if unknown. Clocks differ between instances, so it may disagree
     *                     with the order of {@link #messageId()}
     * @param text         what they said
     * @param username     the author's display name
     * @param userId       the author's stable ID
     * @param recipientKey see {@link ChatAddressedTrigger#recipientKey()}
     * @param privileged   see {@link ChatAddressedTrigger#privileged()}; never {@code null}
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Message(
            long messageId,
            long timestamp,
            Long arrivedAt,
            String text,
            String username,
            String userId,
            String recipientKey,
            Boolean privileged) {

        public Message {
            privileged = Boolean.TRUE.equals(privileged);
        }

        boolean isComplete() {
            return text != null && username != null && userId != null;
        }
    }

    /** Whether the SDK has everything it needs to hand this to a handler. */
    @Override
    public boolean isComplete() {
        return Trigger.super.isComplete() && messages.stream().allMatch(Message::isComplete);
    }
}
