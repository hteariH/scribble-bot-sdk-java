package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * A permission a user can grant the bot, for their browser session in the room, by pressing a button
 * that asks for it. The UI shows what is requested before the press.
 */
public enum BotGrant {

    /** Switch the layer and frame the user draws on ({@link SetView}). */
    VIEW("view"),

    /** Receive the user's public chat messages ({@link PlayerMessagesTrigger}). */
    CHAT("chat");

    /** The most browser sessions a bot can hold grants from in a room at once. */
    public static final int MAX_BOT_GRANTS = 100;

    /** How long a session's grants last after the last press that granted one, in seconds. */
    public static final int TTL_SECONDS = 8 * 60 * 60;

    private final String wire;

    BotGrant(String wire) {
        this.wire = wire;
    }

    /** The wire spelling, e.g. {@code "view"}. */
    @JsonValue
    public String wire() {
        return wire;
    }

    /** The grant spelled {@code wire}, or {@code null} for one this SDK version does not know. */
    @JsonCreator
    public static BotGrant fromWire(String wire) {
        for (var grant : values()) {
            if (grant.wire.equals(wire)) {
                return grant;
            }
        }
        return null;
    }
}
