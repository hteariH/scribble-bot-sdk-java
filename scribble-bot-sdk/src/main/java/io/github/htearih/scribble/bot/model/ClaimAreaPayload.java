package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Asks for the first of {@code areas} that is free.
 *
 * @param areas      candidates in order of preference, from 1 to {@value #MAX_PREFERENCES}
 * @param session    fail with 409 unless the room is still on this drawing session, or {@code null}
 * @param ttlSeconds how long the claim lasts, from {@value #MIN_TTL_SECONDS} to {@value #MAX_TTL_SECONDS},
 *                   or {@code null} for {@value #DEFAULT_TTL_SECONDS}
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ClaimAreaPayload(List<Area> areas, Long session, Integer ttlSeconds) {

    /** The most candidates one claim can list. */
    public static final int MAX_PREFERENCES = 64;

    public static final int DEFAULT_TTL_SECONDS = 30 * 60;
    public static final int MIN_TTL_SECONDS = 1;
    public static final int MAX_TTL_SECONDS = 8 * 60 * 60;

    public ClaimAreaPayload {
        areas = Wire.copy(areas);
    }
}
