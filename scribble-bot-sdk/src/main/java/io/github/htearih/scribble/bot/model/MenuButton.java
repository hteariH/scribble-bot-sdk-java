package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * A button of the bot's canvas menu ({@link SetMenu}).
 *
 * @param id      1 to 32 letters, digits, {@code -}, {@code _} or {@code .}, unique in the menu
 * @param label   the text on it: one line, at most {@value #MAX_LABEL} characters
 * @param desc    a longer description shown on hover, at most {@value #MAX_DESC} characters, or
 *                {@code null}
 * @param payload anything that serialises to at most {@value #MAX_PAYLOAD_BYTES} bytes of JSON, or
 *                {@code null}. It travels sealed, so people cannot read or change it, and a press brings
 *                back the one the person <em>saw</em>
 * @param grants  the permissions a press grants the bot, or {@code null}
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record MenuButton(String id, String label, String desc, Object payload, List<BotGrant> grants) {

    /** The most buttons a menu can have. */
    public static final int MAX_MENU_BUTTONS = 20;

    /** The longest label of a button or command, in characters. */
    public static final int MAX_LABEL = 40;

    /** The longest description of a button or command, in characters. */
    public static final int MAX_DESC = 100;

    /** The largest payload of a button or command, in bytes of JSON. */
    public static final int MAX_PAYLOAD_BYTES = 1024;

    /** A button with nothing but an ID and a label. */
    public MenuButton(String id, String label) {
        this(id, label, null, null, null);
    }

    public MenuButton {
        grants = Wire.copy(grants);
    }

    /** The same button, described by {@code desc}. */
    public MenuButton withDesc(String desc) {
        return new MenuButton(id, label, desc, payload, grants);
    }

    /** The same button, carrying {@code payload}. */
    public MenuButton withPayload(Object payload) {
        return new MenuButton(id, label, desc, payload, grants);
    }

    /** The same button, asking for {@code grants}. */
    public MenuButton withGrants(BotGrant... grants) {
        return new MenuButton(id, label, desc, payload, List.of(grants));
    }
}
