package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * A button under one of the bot's chat messages ({@link PutMessage#buttons()}, {@link SetButtons}). A
 * press reaches the bot as a {@link ButtonPressedTrigger}.
 *
 * @param id                  1 to 32 letters, digits, {@code -}, {@code _} or {@code .}, unique among the
 *                            message's buttons
 * @param label               the text on it: one line, at most {@link MenuButton#MAX_LABEL} characters
 * @param payload             anything that serialises to at most {@link MenuButton#MAX_PAYLOAD_BYTES} bytes
 *                            of JSON, or {@code null}. It stays on the server; a press brings back the one
 *                            the button has <em>then</em>
 * @param visibleToPrivileged whether only privileged users see and can press it; {@code null} for no
 * @param grants              the permissions a press grants the bot, or {@code null}
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatButton(
        String id, String label, Object payload, Boolean visibleToPrivileged, List<BotGrant> grants) {

    /** The most buttons a chat message can have. */
    public static final int MAX_CHAT_BUTTONS = 15;

    /** A button with nothing but an ID and a label. */
    public ChatButton(String id, String label) {
        this(id, label, null, null, null);
    }

    public ChatButton {
        grants = Wire.copy(grants);
    }

    /** The same button, carrying {@code payload}. */
    public ChatButton withPayload(Object payload) {
        return new ChatButton(id, label, payload, visibleToPrivileged, grants);
    }

    /** The same button, only for privileged users. */
    public ChatButton withVisibleToPrivileged() {
        return new ChatButton(id, label, payload, true, grants);
    }

    /** The same button, asking for {@code grants}. */
    public ChatButton withGrants(BotGrant... grants) {
        return new ChatButton(id, label, payload, visibleToPrivileged, List.of(grants));
    }
}
