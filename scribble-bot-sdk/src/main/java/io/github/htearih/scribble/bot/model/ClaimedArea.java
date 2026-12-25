package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * An area some bot holds in the room's current drawing session.
 *
 * @param x         the left column of the {@link Area}
 * @param y         the top row
 * @param w         the width in cells
 * @param h         the height in cells
 * @param mine      whether it is this bot's own; never {@code null}
 * @param expiresAt when the claim ends, in seconds since the Unix epoch
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClaimedArea(int x, int y, int w, int h, Boolean mine, long expiresAt) {

    public ClaimedArea {
        mine = Boolean.TRUE.equals(mine);
    }

    /** The rectangle itself. */
    public Area area() {
        return new Area(x, y, w, h);
    }
}
