package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.JsonNode;

/**
 * Where a pressed button was: exactly one of the components is set.
 *
 * @param participantMenu set for a button of the bot's canvas menu ({@link SetMenu})
 * @param chatMsg         set for a button under one of the bot's chat messages ({@link ChatButton})
 * @param chatCommands    set for one of the bot's chat commands ({@link SetCommands})
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ButtonSource(JsonNode participantMenu, ChatMessage chatMsg, JsonNode chatCommands) {

    public ButtonSource {
        participantMenu = Wire.orNull(participantMenu);
        chatCommands = Wire.orNull(chatCommands);
    }

    /** Whether the button was in the bot's canvas menu. */
    public boolean isMenu() {
        return participantMenu != null;
    }

    /** Whether the button was under one of the bot's chat messages. */
    public boolean isChatMessage() {
        return chatMsg != null;
    }

    /** Whether the button was one of the bot's chat commands. */
    public boolean isChatCommand() {
        return chatCommands != null;
    }

    /**
     * The bot's chat message a pressed button was under.
     *
     * @param messageId the room-global ID of the message
     * @param localId   the {@link PutMessage#localId()} the bot gave it, or {@code null}
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChatMessage(long messageId, Long localId) {
    }
}
