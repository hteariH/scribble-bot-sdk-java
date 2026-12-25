package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * What came of an area claim.
 *
 * @param spSession the room's current drawing session
 * @param granted   the first candidate that was free, or {@code null} if all of them were taken
 * @param expiresAt when the granted claim ends, in seconds since the Unix epoch, or {@code null}
 * @param occupied  every area now held in this session, the granted one included; never {@code null}
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClaimAreaResponse(long spSession, Area granted, Long expiresAt, List<ClaimedArea> occupied) {

    public ClaimAreaResponse {
        occupied = occupied == null ? List.of() : List.copyOf(occupied);
    }

    /** Whether any of the candidates was free. */
    public boolean isGranted() {
        return granted != null;
    }
}
