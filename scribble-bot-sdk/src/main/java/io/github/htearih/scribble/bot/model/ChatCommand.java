package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * A command in the chat's bot menu ({@link SetCommands}), so people need not remember what to type.
 *
 * <ul>
 *   <li>{@linkplain #action An action} is pressed like a button: nothing appears in the chat, and the
 *       bot gets a {@link ButtonPressedTrigger} with {@link ButtonSource#isChatCommand()}.
 *   <li>{@linkplain #text(String, String, String) One with text} puts it into the input after a mention
 *       of the bot, to finish and send; it arrives as a {@link ChatAddressedTrigger}.
 * </ul>
 *
 * @param id                  1 to 32 letters, digits, {@code -}, {@code _} or {@code .}, unique among the
 *                            bot's commands
 * @param label               its name in the menu: one line, at most {@link MenuButton#MAX_LABEL} characters
 * @param desc                a longer description, at most {@link MenuButton#MAX_DESC} characters, or
 *                            {@code null}
 * @param text                what goes into the input, at most {@value #MAX_TEXT} characters, or
 *                            {@code null} for an action. It may hold placeholders such as {@code ‹cells›}
 *                            or {@code ‹cells:1-5›}, which Tab goes through
 * @param payload             an action's payload, as in {@link ChatButton#payload()}; not with text
 * @param visibleToPrivileged whether only privileged users see it; {@code null} for no. One with text is
 *                            merely hidden — anyone can type it, so check
 *                            {@link ChatAddressedTrigger#privileged()} when it arrives
 * @param grants              the permissions a press grants the bot, or {@code null}; not with text
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatCommand(
        String id,
        String label,
        String desc,
        String text,
        Object payload,
        Boolean visibleToPrivileged,
        List<BotGrant> grants) {

    /** The most commands a bot can offer in a room. */
    public static final int MAX_CHAT_COMMANDS = 20;

    /** The longest {@link #text()}, in characters. */
    public static final int MAX_TEXT = 500;

    public ChatCommand {
        grants = Wire.copy(grants);
    }

    /** A command pressed like a button. */
    public static ChatCommand action(String id, String label) {
        return new ChatCommand(id, label, null, null, null, null, null);
    }

    /** A command that puts {@code text} into the input, after a mention of the bot. */
    public static ChatCommand text(String id, String label, String text) {
        return new ChatCommand(id, label, null, text, null, null, null);
    }

    /** The same command, described by {@code desc}. */
    public ChatCommand withDesc(String desc) {
        return new ChatCommand(id, label, desc, text, payload, visibleToPrivileged, grants);
    }

    /** The same command, carrying {@code payload}; for actions only. */
    public ChatCommand withPayload(Object payload) {
        return new ChatCommand(id, label, desc, text, payload, visibleToPrivileged, grants);
    }

    /** The same command, listed only for privileged users. */
    public ChatCommand withVisibleToPrivileged() {
        return new ChatCommand(id, label, desc, text, payload, true, grants);
    }

    /** The same command, asking for {@code grants}; for actions only. */
    public ChatCommand withGrants(BotGrant... grants) {
        return new ChatCommand(id, label, desc, text, payload, visibleToPrivileged, List.of(grants));
    }
}
