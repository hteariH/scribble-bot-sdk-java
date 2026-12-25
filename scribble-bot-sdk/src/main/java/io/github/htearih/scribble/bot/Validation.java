package io.github.htearih.scribble.bot;

import io.github.htearih.scribble.bot.json.Json;
import io.github.htearih.scribble.bot.model.Action;
import io.github.htearih.scribble.bot.model.AddMessage;
import io.github.htearih.scribble.bot.model.Area;
import io.github.htearih.scribble.bot.model.BotGrant;
import io.github.htearih.scribble.bot.model.ChatButton;
import io.github.htearih.scribble.bot.model.ChatCommand;
import io.github.htearih.scribble.bot.model.CheckSession;
import io.github.htearih.scribble.bot.model.ClaimAreaPayload;
import io.github.htearih.scribble.bot.model.Clear;
import io.github.htearih.scribble.bot.model.LayerPosition;
import io.github.htearih.scribble.bot.model.MenuButton;
import io.github.htearih.scribble.bot.model.OutboundReplyTarget;
import io.github.htearih.scribble.bot.model.PrivacyPolicyPayload;
import io.github.htearih.scribble.bot.model.PutLayer;
import io.github.htearih.scribble.bot.model.PutMessage;
import io.github.htearih.scribble.bot.model.PutObject;
import io.github.htearih.scribble.bot.model.ReleaseGrants;
import io.github.htearih.scribble.bot.model.RemoveLayer;
import io.github.htearih.scribble.bot.model.RemoveObject;
import io.github.htearih.scribble.bot.model.SetButtons;
import io.github.htearih.scribble.bot.model.SetCommands;
import io.github.htearih.scribble.bot.model.SetMemory;
import io.github.htearih.scribble.bot.model.SetMenu;
import io.github.htearih.scribble.bot.model.SetPlayhead;
import io.github.htearih.scribble.bot.model.SetView;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;

/**
 * Checks outbound payloads against the wire contract before they leave the process.
 *
 * <p>The platform enforces all of this too, but it answers with a flat 400 and a room that got
 * nothing. Failing here instead costs no round trip and names the field.
 *
 * <p>Inbound payloads are deliberately <em>not</em> validated this strictly — see
 * {@link io.github.htearih.scribble.bot.model.Trigger} for why an unrecognised delivery is
 * acknowledged rather than rejected.
 */
public final class Validation {

    private static final Json DEFAULT_JSON = new Json();

    private static final Pattern BUTTON_ID = Pattern.compile("[A-Za-z0-9._-]{1,32}");

    /** {@code <userId>.<expiry>.<mac>}. The platform checks the rest. */
    private static final Pattern RECIPIENT_KEY =
            Pattern.compile("(?=.{1,160}$)[A-Za-z0-9]+\\.[0-9a-z]+\\.[A-Za-z0-9]+");

    private Validation() {
    }

    /** {@link #actions(List, Json)}, measuring payloads and memory with a vanilla codec. */
    public static List<ValidationError> actions(List<Action> actions) {
        return actions(actions, DEFAULT_JSON);
    }

    /**
     * Every problem with {@code actions}, in the order they were found; empty when it is sendable.
     *
     * <p>Everything but the size of the whole, which needs the JSON — see {@link #payloadSize(int)}.
     *
     * @param json the codec that will write the actions, to measure button payloads and the memory with
     */
    @SuppressWarnings("deprecation")
    public static List<ValidationError> actions(List<Action> actions, Json json) {
        var errors = new ArrayList<ValidationError>();
        if (actions == null) {
            errors.add(new ValidationError("actions", "is required"));
            return errors;
        }
        if (actions.size() > Action.MAX_ACTIONS) {
            errors.add(new ValidationError("actions", "must not hold more than " + Action.MAX_ACTIONS + " actions"));
        }
        for (var i = 0; i < actions.size(); i++) {
            var path = "actions." + i;
            var action = actions.get(i);
            if (action == null) {
                errors.add(new ValidationError(path, "is null"));
                continue;
            }
            // A plain instanceof chain rather than a pattern switch: the SDK compiles against Java 17.
            if (action instanceof PutMessage message) {
                putMessage(message, path, json, errors);
            } else if (action instanceof AddMessage message) {
                message(message.text(), message.localId(), message.replyTo(), path, errors);
            } else if (action instanceof SetButtons set) {
                drawingLocalId(set.localId(), path + ".localId", errors);
                chatButtons(set.buttons(), path + ".buttons", json, errors);
            } else if (action instanceof SetCommands set) {
                commands(set.commands(), path + ".commands", json, errors);
            } else if (action instanceof SetMenu set) {
                menu(set.buttons(), path + ".buttons", json, errors);
            } else if (action instanceof SetMemory set) {
                jsonSize(set.memory(), SetMemory.MAX_MEMORY_BYTES, path + ".memory", json, errors);
                if (set.rev() != null && set.rev() < 0) {
                    errors.add(new ValidationError(path + ".rev", "must not be negative"));
                }
            } else if (action instanceof SetPlayhead set) {
                setPlayhead(set, path, errors);
            } else if (action instanceof SetView set) {
                grantIds(set.grants(), path + ".grants", errors);
                drawingLocalId(set.layerLocalId(), path + ".layerLocalId", errors);
                if (set.frameLocalId() != null) {
                    drawingLocalId(set.frameLocalId(), path + ".frameLocalId", errors);
                }
            } else if (action instanceof ReleaseGrants release) {
                releaseGrants(release, path, errors);
            } else if (action instanceof Clear clear) {
                session(clear.session(), path, errors);
            } else if (action instanceof CheckSession check) {
                session(check.session(), path, errors);
            } else if (action instanceof PutLayer layer) {
                putLayer(layer, path, errors);
            } else if (action instanceof RemoveLayer layer) {
                drawingLocalId(layer.localId(), path + ".localId", errors);
            } else if (action instanceof PutObject object) {
                putObject(object, path, errors);
            } else if (action instanceof RemoveObject object) {
                drawingLocalId(object.localId(), path + ".localId", errors);
            }
        }
        checkFrameOwners(actions, errors);
        checkSessionFirst(actions, errors);
        return errors;
    }

    /** The problem with a request or hook response of {@code bytes} bytes of JSON, if it is too big. */
    public static List<ValidationError> payloadSize(int bytes) {
        return bytes > Action.MAX_PAYLOAD_BYTES
                ? List.of(new ValidationError(
                        "actions", "take " + bytes + " bytes of JSON, more than " + Action.MAX_PAYLOAD_BYTES))
                : List.of();
    }

    private static void putLayer(PutLayer layer, String path, List<ValidationError> errors) {
        drawingLocalId(layer.localId(), path + ".localId", errors);
        var frames = layer.frameLocalIds();
        if (frames == null || frames.isEmpty()) {
            errors.add(new ValidationError(path + ".frameLocalIds", "must not be empty; use sp.removeLayer to remove a layer"));
        } else {
            if (frames.size() > PutLayer.MAX_FRAMES) {
                errors.add(new ValidationError(path + ".frameLocalIds", "must not hold more than " + PutLayer.MAX_FRAMES + " frames"));
            }
            for (var j = 0; j < frames.size(); j++) {
                var frame = frames.get(j);
                if (frame == null) {
                    errors.add(new ValidationError(path + ".frameLocalIds." + j, "is null"));
                } else {
                    drawingLocalId(frame, path + ".frameLocalIds." + j, errors);
                }
            }
        }
        if (layer.position() != null) {
            position(layer.position(), path + ".position", errors);
        }
        playhead(layer.playhead(), path + ".playhead", errors);
        if (layer.animationGroup() != null && layer.animationGroupLocalId() != null) {
            errors.add(new ValidationError(
                    path + ".animationGroup", "animationGroup and animationGroupLocalId must not both be set"));
        }
        if (layer.animationGroup() != null && layer.animationGroup() < 0) {
            errors.add(new ValidationError(path + ".animationGroup", "must not be negative"));
        }
        if (layer.animationGroupLocalId() != null) {
            drawingLocalId(layer.animationGroupLocalId(), path + ".animationGroupLocalId", errors);
        }
        refs(layer.drawRefs(), path + ".drawRefs", errors);
        refs(layer.modRefs(), path + ".modRefs", errors);
        if (layer.name() != null) {
            oneLine(layer.name(), PutLayer.MAX_NAME, path + ".name", errors);
        }
    }

    private static void session(long session, String path, List<ValidationError> errors) {
        if (session <= 0) {
            errors.add(new ValidationError(path + ".session", "must be positive"));
        }
    }

    private static void playhead(Double playhead, String path, List<ValidationError> errors) {
        // Negated, so that NaN fails too.
        if (playhead != null && !(playhead >= 0 && playhead < 1)) {
            errors.add(new ValidationError(path, "must be from 0 (inclusive) to 1 (exclusive)"));
        }
    }

    private static void refs(List<String> refs, String path, List<ValidationError> errors) {
        if (refs == null) {
            return;
        }
        if (refs.size() > PutLayer.MAX_REFS) {
            errors.add(new ValidationError(path, "must not hold more than " + PutLayer.MAX_REFS + " user IDs"));
        }
        for (var i = 0; i < refs.size(); i++) {
            var ref = refs.get(i);
            if (ref == null || ref.isEmpty() || ref.length() > 64) {
                errors.add(new ValidationError(path + "." + i, "must be a user ID of 1 to 64 characters"));
            }
        }
    }

    private static void setPlayhead(SetPlayhead set, String path, List<ValidationError> errors) {
        if ((set.layerLocalId() == null) == (set.layerId() == null)) {
            errors.add(new ValidationError(path + ".layerLocalId", "give exactly one of layerLocalId or layerId"));
        }
        if ((set.frameLocalId() == null) == (set.playhead() == null)) {
            errors.add(new ValidationError(path + ".frameLocalId", "give exactly one of frameLocalId or playhead"));
        }
        if (set.layerLocalId() != null) {
            drawingLocalId(set.layerLocalId(), path + ".layerLocalId", errors);
        }
        if (set.layerId() != null && set.layerId() < 0) {
            errors.add(new ValidationError(path + ".layerId", "must not be negative"));
        }
        if (set.frameLocalId() != null) {
            drawingLocalId(set.frameLocalId(), path + ".frameLocalId", errors);
        }
        playhead(set.playhead(), path + ".playhead", errors);
    }

    private static void releaseGrants(ReleaseGrants release, String path, List<ValidationError> errors) {
        if (release.all() != null && !release.all()) {
            errors.add(new ValidationError(path + ".all", "must be true or left out"));
        }
        if ((release.all() == null) == (release.grants() == null)) {
            errors.add(new ValidationError(path, "give either grants or all"));
        }
        if (release.grants() != null) {
            grantIds(release.grants(), path + ".grants", errors);
        }
    }

    private static void grantIds(List<String> grants, String path, List<ValidationError> errors) {
        if (grants == null || grants.isEmpty() || grants.size() > BotGrant.MAX_BOT_GRANTS) {
            errors.add(new ValidationError(path, "must hold from 1 to " + BotGrant.MAX_BOT_GRANTS + " grant IDs"));
            return;
        }
        for (var i = 0; i < grants.size(); i++) {
            if (grants.get(i) == null || grants.get(i).isEmpty()) {
                errors.add(new ValidationError(path + "." + i, "must not be empty"));
            }
        }
    }

    // ---------------------------------------------------------------- buttons

    private static void menu(List<MenuButton> buttons, String path, Json json, List<ValidationError> errors) {
        each(buttons, MenuButton.MAX_MENU_BUTTONS, "buttons", MenuButton::id, path, errors, (button, at) -> {
            button(button.id(), button.label(), button.payload(), button.grants(), at, json, errors);
            desc(button.desc(), at, errors);
        });
    }

    private static void chatButtons(List<ChatButton> buttons, String path, Json json, List<ValidationError> errors) {
        each(buttons, ChatButton.MAX_CHAT_BUTTONS, "buttons", ChatButton::id, path, errors, (button, at) ->
                button(button.id(), button.label(), button.payload(), button.grants(), at, json, errors));
    }

    private static void commands(List<ChatCommand> commands, String path, Json json, List<ValidationError> errors) {
        each(commands, ChatCommand.MAX_CHAT_COMMANDS, "commands", ChatCommand::id, path, errors, (command, at) -> {
            button(command.id(), command.label(), command.payload(), command.grants(), at, json, errors);
            desc(command.desc(), at, errors);
            var text = command.text();
            if (text == null) {
                return;
            }
            if (text.isBlank()) {
                errors.add(new ValidationError(at + ".text", "must not be blank"));
            }
            if (text.length() > ChatCommand.MAX_TEXT) {
                errors.add(new ValidationError(at + ".text", "must not exceed " + ChatCommand.MAX_TEXT + " characters"));
            }
            if (command.grants() != null && !command.grants().isEmpty()) {
                errors.add(new ValidationError(
                        at + ".grants", "a command with text goes into the input, so it grants nothing"));
            }
            if (command.payload() != null) {
                errors.add(new ValidationError(
                        at + ".payload", "a command with text goes into the input, so it has no payload"));
            }
        });
    }

    /** What every list of buttons has in common: a limit, no {@code null}s, and IDs given once. */
    private static <T> void each(
            List<T> items,
            int max,
            String what,
            Function<T, String> id,
            String path,
            List<ValidationError> errors,
            BiConsumer<T, String> check) {
        if (items == null) {
            errors.add(new ValidationError(path, "is required"));
            return;
        }
        if (items.size() > max) {
            errors.add(new ValidationError(path, "must not hold more than " + max + " " + what));
        }
        var seen = new HashSet<String>();
        for (var i = 0; i < items.size(); i++) {
            var item = items.get(i);
            var at = path + "." + i;
            if (item == null) {
                errors.add(new ValidationError(at, "is null"));
                continue;
            }
            check.accept(item, at);
            if (id.apply(item) != null && !seen.add(id.apply(item))) {
                errors.add(new ValidationError(at + ".id", id.apply(item) + " is given twice"));
            }
        }
    }

    private static void button(
            String id,
            String label,
            Object payload,
            List<BotGrant> grants,
            String path,
            Json json,
            List<ValidationError> errors) {
        if (id == null || !BUTTON_ID.matcher(id).matches()) {
            errors.add(new ValidationError(path + ".id", "must be 1 to 32 letters, digits, '-', '_' or '.'"));
        }
        if (label == null || label.isBlank()) {
            errors.add(new ValidationError(path + ".label", "must not be blank"));
        } else {
            oneLine(label, MenuButton.MAX_LABEL, path + ".label", errors);
        }
        jsonSize(payload, MenuButton.MAX_PAYLOAD_BYTES, path + ".payload", json, errors);
        if (grants != null && grants.stream().anyMatch(Objects::isNull)) {
            errors.add(new ValidationError(path + ".grants", "must not hold null"));
        }
    }

    private static void desc(String desc, String path, List<ValidationError> errors) {
        if (desc != null) {
            oneLine(desc, MenuButton.MAX_DESC, path + ".desc", errors);
        }
    }

    /** One line of text, counted in characters as people see them rather than in UTF-16 units. */
    private static void oneLine(String text, int max, String path, List<ValidationError> errors) {
        if (text.codePointCount(0, text.length()) > max) {
            errors.add(new ValidationError(path, "must not exceed " + max + " characters"));
        }
        if (text.codePoints().anyMatch(Character::isISOControl)) {
            errors.add(new ValidationError(path, "must be a single line"));
        }
    }

    private static void jsonSize(Object value, int max, String path, Json json, List<ValidationError> errors) {
        if (value == null) {
            return;
        }
        try {
            var bytes = json.write(value).length;
            if (bytes > max) {
                errors.add(new ValidationError(path, "takes " + bytes + " bytes of JSON, more than " + max));
            }
        } catch (JacksonException exception) {
            errors.add(new ValidationError(path, "cannot be written as JSON: " + exception.getOriginalMessage()));
        }
    }

    // ---------------------------------------------------------------- drawing

    private static void position(LayerPosition position, String path, List<ValidationError> errors) {
        if (position.at() == null) {
            errors.add(new ValidationError(path + ".at", "is required"));
            return;
        }
        var layers = (position.layerId() != null ? 1 : 0) + (position.layerLocalId() != null ? 1 : 0);
        if (!position.at().isRelative()) {
            if (layers > 0) {
                errors.add(new ValidationError(path + ".at", "position at " + position.at().wire() + " takes no layer"));
            }
        } else if (layers != 1) {
            errors.add(new ValidationError(
                    path + ".layerId",
                    "position " + position.at().wire() + " takes exactly one of layerId or layerLocalId"));
        }
        if (position.layerId() != null && position.layerId() < 0) {
            errors.add(new ValidationError(path + ".layerId", "must not be negative"));
        }
        if (position.layerLocalId() != null) {
            drawingLocalId(position.layerLocalId(), path + ".layerLocalId", errors);
        }
    }

    private static void putObject(PutObject object, String path, List<ValidationError> errors) {
        drawingLocalId(object.localId(), path + ".localId", errors);
        if ((object.frameId() == null) == (object.frameLocalId() == null)) {
            errors.add(new ValidationError(path + ".frameId", "give exactly one of frameId or frameLocalId"));
        }
        if (object.frameId() != null && object.frameId() < 0) {
            errors.add(new ValidationError(path + ".frameId", "must not be negative"));
        }
        if (object.frameLocalId() != null) {
            drawingLocalId(object.frameLocalId(), path + ".frameLocalId", errors);
        }
        // Every int is a valid packed colour, so rgba needs no check: it is sent unsigned.
        if (!(object.lineWidth() >= 0 && object.lineWidth() <= PutObject.MAX_LINE_WIDTH)) {
            errors.add(new ValidationError(path + ".lineWidth", "must be between 0 and " + (int) PutObject.MAX_LINE_WIDTH));
        }
        var points = object.points();
        if (points == null) {
            errors.add(new ValidationError(path + ".points", "is required"));
            return;
        }
        if (points.size() < 2 || points.size() > 2 * PutObject.MAX_POINTS) {
            errors.add(new ValidationError(path + ".points", "must hold from 1 to " + PutObject.MAX_POINTS + " [x, y] pairs"));
        } else if (points.size() % 2 != 0) {
            errors.add(new ValidationError(path + ".points", "points must hold [x, y] pairs"));
        }
        for (var j = 0; j < points.size(); j++) {
            var point = points.get(j);
            if (point == null || !Double.isFinite(point)) {
                errors.add(new ValidationError(path + ".points." + j, "must be a finite number"));
            }
        }
    }

    /**
     * A frame local ID belongs to a single layer of the bot. Within a request, giving it to another
     * layer is caught here; against the layers of earlier requests only the platform can tell, and it
     * skips such an action.
     */
    private static void checkFrameOwners(List<Action> actions, List<ValidationError> errors) {
        var owners = new HashMap<Long, Long>();
        for (var i = 0; i < actions.size(); i++) {
            var action = actions.get(i);
            if (action instanceof RemoveLayer remove) {
                free(owners, remove.localId());
            }
            if (!(action instanceof PutLayer layer) || layer.frameLocalIds() == null) {
                continue;
            }
            Long clash = null;
            for (var frame : layer.frameLocalIds()) {
                var owner = frame == null ? null : owners.get(frame);
                if (owner != null && owner != layer.localId()) {
                    clash = frame;
                    break;
                }
            }
            if (clash != null) {
                errors.add(new ValidationError(
                        "actions." + i + ".frameLocalIds",
                        "frame " + clash + " belongs to layer " + owners.get(clash)
                                + ": a frame local ID can't be in two layers"));
                continue;
            }
            free(owners, layer.localId());
            for (var frame : layer.frameLocalIds()) {
                if (frame != null) {
                    owners.put(frame, layer.localId());
                }
            }
        }
    }

    private static void free(Map<Long, Long> owners, long layerLocalId) {
        owners.values().removeIf(owner -> owner == layerLocalId);
    }

    /** Drawing is applied all at once, so a check anywhere but first would only let the actions before it through. */
    private static void checkSessionFirst(List<Action> actions, List<ValidationError> errors) {
        var drawing = false;
        for (var i = 0; i < actions.size(); i++) {
            var action = actions.get(i);
            if (action == null || !action.isDrawing()) {
                continue;
            }
            if (drawing && action instanceof CheckSession) {
                errors.add(new ValidationError(
                        "actions." + i + ".type", "sp.checkSession must come before the other sp.* actions"));
            }
            drawing = true;
        }
    }

    /** Unlike in chat, a drawing is identified by its local ID, so it is required and can't be 0. */
    private static void drawingLocalId(long localId, String path, List<ValidationError> errors) {
        if (localId < 1) {
            errors.add(new ValidationError(path, "must be at least 1"));
        } else if (localId > Action.MAX_LOCAL_ID) {
            errors.add(new ValidationError(path, "must not exceed " + Action.MAX_LOCAL_ID));
        }
    }

    private static void putMessage(PutMessage message, String path, Json json, List<ValidationError> errors) {
        message(message.text(), message.localId(), message.replyTo(), path, errors);
        if (message.buttons() != null) {
            chatButtons(message.buttons(), path + ".buttons", json, errors);
        }
        var keys = message.visibleTo();
        if (keys == null) {
            return;
        }
        if (keys.isEmpty() || keys.size() > PutMessage.MAX_RECIPIENTS) {
            errors.add(new ValidationError(
                    path + ".visibleTo", "must hold from 1 to " + PutMessage.MAX_RECIPIENTS + " recipient keys"));
        }
        for (var i = 0; i < keys.size(); i++) {
            if (keys.get(i) == null || !RECIPIENT_KEY.matcher(keys.get(i)).matches()) {
                errors.add(new ValidationError(
                        path + ".visibleTo." + i,
                        "must be a recipient key from a trigger (recipientKey), not a user ID"));
            }
        }
    }

    private static void message(
            String text, Long localId, OutboundReplyTarget replyTo, String path, List<ValidationError> errors) {
        if (text == null) {
            errors.add(new ValidationError(path + ".text", "is required"));
        }
        localId(localId, path + ".localId", errors);
        if (replyTo != null) {
            replyTo(replyTo, path + ".replyTo", errors);
        }
    }

    private static void replyTo(OutboundReplyTarget target, String path, List<ValidationError> errors) {
        var hasMessageId = target.messageId() != null;
        var hasLocalId = target.localId() != null;
        if (hasMessageId && hasLocalId) {
            errors.add(new ValidationError(path + ".messageId", "give either messageId or localId, not both"));
        } else if (!hasMessageId && !hasLocalId) {
            errors.add(new ValidationError(path + ".messageId", "one of messageId or localId is required"));
        }
        localId(target.localId(), path + ".localId", errors);

        // The platform truncates an out-of-range quote rather than failing, but it cannot make sense
        // of half a pair: an offset without a length says where to start and never where to stop.
        if ((target.quoteStart() == null) != (target.quoteLength() == null)) {
            var missing = target.quoteStart() == null ? ".quoteStart" : ".quoteLength";
            errors.add(new ValidationError(path + missing, "quoteStart and quoteLength must be given together"));
        }
        if (target.quoteStart() != null && target.quoteStart() < 0) {
            errors.add(new ValidationError(path + ".quoteStart", "must not be negative"));
        }
        if (target.quoteLength() != null && target.quoteLength() <= 0) {
            errors.add(new ValidationError(path + ".quoteLength", "must be positive"));
        }
    }

    private static void localId(Long localId, String path, List<ValidationError> errors) {
        if (localId == null) {
            return;
        }
        if (localId < 0) {
            errors.add(new ValidationError(path, "must not be negative"));
        } else if (localId > Action.MAX_LOCAL_ID) {
            errors.add(new ValidationError(path, "must not exceed " + Action.MAX_LOCAL_ID));
        }
    }

    /** Every problem with a webhook URL; empty when it is registrable. */
    public static List<ValidationError> webhookUrl(String url) {
        var errors = new ArrayList<ValidationError>();
        if (url == null || url.isBlank()) {
            errors.add(new ValidationError("url", "is required"));
            return errors;
        }
        String scheme;
        try {
            scheme = URI.create(url).getScheme();
        } catch (IllegalArgumentException exception) {
            errors.add(new ValidationError("url", "is not a valid URL"));
            return errors;
        }
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            errors.add(new ValidationError("url", "must be an absolute http or https URL"));
        }
        return errors;
    }

    /** Every problem with a privacy policy declaration; empty when it can be sent. */
    public static List<ValidationError> privacyPolicy(PrivacyPolicyPayload policy) {
        var errors = new ArrayList<ValidationError>();
        if (policy == null || policy.url() == null) {
            errors.add(new ValidationError("url", "is required; an empty one removes the policy"));
            return errors;
        }
        if (!policy.url().isEmpty() && !isHttps(policy.url())) {
            errors.add(new ValidationError("url", "must be empty or an absolute https URL"));
        }
        if (policy.aiProvider() != null) {
            oneLine(policy.aiProvider(), PrivacyPolicyPayload.MAX_AI_PROVIDER, "aiProvider", errors);
            if (Boolean.TRUE.equals(policy.ownModel())) {
                errors.add(new ValidationError("ownModel", "give either aiProvider or ownModel, not both"));
            }
        }
        return errors;
    }

    private static boolean isHttps(String url) {
        try {
            var uri = URI.create(url);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** Every problem with an area claim; empty when it can be sent. */
    public static List<ValidationError> claimArea(ClaimAreaPayload claim) {
        var errors = new ArrayList<ValidationError>();
        var areas = claim.areas();
        if (areas == null || areas.isEmpty() || areas.size() > ClaimAreaPayload.MAX_PREFERENCES) {
            errors.add(new ValidationError(
                    "areas", "must hold from 1 to " + ClaimAreaPayload.MAX_PREFERENCES + " areas"));
        }
        for (var i = 0; areas != null && i < areas.size(); i++) {
            var area = areas.get(i);
            if (area == null) {
                errors.add(new ValidationError("areas." + i, "is null"));
                continue;
            }
            span(area.x(), area.w(), "x", "w", "areas." + i, errors);
            span(area.y(), area.h(), "y", "h", "areas." + i, errors);
        }
        if (claim.session() != null && claim.session() < 0) {
            errors.add(new ValidationError("session", "must not be negative"));
        }
        var ttl = claim.ttlSeconds();
        if (ttl != null && (ttl < ClaimAreaPayload.MIN_TTL_SECONDS || ttl > ClaimAreaPayload.MAX_TTL_SECONDS)) {
            errors.add(new ValidationError(
                    "ttlSeconds",
                    "must be from " + ClaimAreaPayload.MIN_TTL_SECONDS + " to " + ClaimAreaPayload.MAX_TTL_SECONDS));
        }
        return errors;
    }

    private static void span(
            int start, int size, String startName, String sizeName, String path, List<ValidationError> errors) {
        if (start < 0 || start >= Area.GRID_SIZE) {
            errors.add(new ValidationError(path + "." + startName, "must be from 0 to " + (Area.GRID_SIZE - 1)));
        } else if (size < 1 || size > Area.GRID_SIZE) {
            errors.add(new ValidationError(path + "." + sizeName, "must be from 1 to " + Area.GRID_SIZE));
        } else if (start + size > Area.GRID_SIZE) {
            errors.add(new ValidationError(
                    path + "." + sizeName, startName + " + " + sizeName + " must not exceed " + Area.GRID_SIZE));
        }
    }

    /** Throws {@link ScribblePubValidationError} when {@code errors} is not empty. */
    public static void require(String what, List<ValidationError> errors) {
        if (!errors.isEmpty()) {
            throw new ScribblePubValidationError("invalid " + what + ": " + errors.get(0), errors);
        }
    }
}
