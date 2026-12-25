package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Replaces the buttons of one of the bot's chat messages, leaving its text as it is — say, to remove a
 * "Join" whose game has started. A press of a button that is gone does not reach the bot.
 *
 * @param localId the {@link PutMessage#localId()} of the message
 * @param buttons at most {@link ChatButton#MAX_CHAT_BUTTONS}; an empty list removes them
 */
@JsonPropertyOrder({"type", "localId", "buttons"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record SetButtons(long localId, List<ChatButton> buttons) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "chat.setButtons";

    public SetButtons {
        buttons = Wire.copy(buttons);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
