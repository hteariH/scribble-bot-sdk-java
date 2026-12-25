package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * The areas bots hold in a room.
 *
 * @param spSession the room's current drawing session
 * @param areas     every active claim in it; never {@code null}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ListAreasResponse(long spSession, List<ClaimedArea> areas) {

    public ListAreasResponse {
        areas = areas == null ? List.of() : List.copyOf(areas);
    }
}
