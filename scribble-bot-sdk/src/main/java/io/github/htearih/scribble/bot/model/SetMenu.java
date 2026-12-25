package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.List;

/**
 * Replaces the bot's menu: its controls for the canvas, shown to everyone with the bot's entry among the
 * people who drew. A press reaches the bot as a {@link ButtonPressedTrigger}.
 *
 * <p>Build it from the bot's memory and send it whole each time. It belongs to the drawing session: a
 * clear removes it, and a gallery restore brings it back (see {@link SpResyncTrigger}).
 *
 * @param buttons at most {@link MenuButton#MAX_MENU_BUTTONS}; an empty list removes the menu
 */
@JsonPropertyOrder({"type", "buttons"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record SetMenu(List<MenuButton> buttons) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "sp.setMenu";

    public SetMenu {
        buttons = Wire.copy(buttons);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
