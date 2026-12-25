package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Replaces the bot's commands in the room's chat. They belong to the chat, so clearing the canvas keeps
 * them, but send them again on {@link SpResyncTrigger}: a restart may have rolled them back. Sending the
 * same list again changes nothing.
 *
 * @param commands at most {@link ChatCommand#MAX_CHAT_COMMANDS}; an empty list removes them
 */
@JsonPropertyOrder({"type", "commands"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record SetCommands(List<ChatCommand> commands) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "chat.setCommands";

    public SetCommands {
        commands = Wire.copy(commands);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
