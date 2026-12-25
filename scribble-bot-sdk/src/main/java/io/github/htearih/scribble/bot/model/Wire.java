package io.github.htearih.scribble.bot.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.JsonNode;

/** Small normalisations shared by the wire records. */
final class Wire {

    private Wire() {
    }

    /** An explicit JSON {@code null} means the same as an absent value everywhere this API uses one. */
    static JsonNode orNull(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? null : node;
    }

    /**
     * An unmodifiable copy that keeps {@code null} — the list itself or an element — for validation to
     * name, rather than throwing here. Copied because a caller's list must not change after validation.
     */
    static <T> List<T> copy(List<T> list) {
        return list == null ? null : Collections.unmodifiableList(new ArrayList<>(list));
    }

    /** The grants this SDK version knows; one it does not is dropped rather than left as a {@code null}. */
    static List<BotGrant> knownGrants(List<BotGrant> grants) {
        return grants == null ? List.of() : grants.stream().filter(Objects::nonNull).toList();
    }
}
