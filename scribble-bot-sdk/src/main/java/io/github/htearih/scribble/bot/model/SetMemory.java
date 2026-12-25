package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * Replaces what the bot remembers about this canvas, private to the bot. Every trigger from the room
 * brings it back as {@link TriggerContext#spMemory()}. It belongs to the drawing session: a clear drops it.
 *
 * <p>In an answer to a trigger it applies only if the memory is still the one the trigger brought, on the
 * same canvas; otherwise <em>none</em> of the answer is applied and the trigger comes again with the new
 * memory. Two votes cast at once are both counted, without the bot doing anything about it.
 *
 * @param memory anything that serialises to at most {@value #MAX_MEMORY_BYTES} bytes of JSON;
 *               {@code null} drops the memory
 * @param rev    for requests the bot makes on its own, not for answers: the
 *               {@link io.github.htearih.scribble.bot.state.ScratchpadState#memoryRev()} it read. If the
 *               memory has changed since, the whole request fails with 409, whose body has the current
 *               {@code spSession}, {@code spMemory} and {@code rev}. {@code null} writes regardless.
 *               Revisions start over on a new canvas, so start with a {@link CheckSession} too
 */
@JsonPropertyOrder({"type", "memory", "rev"})
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record SetMemory(@JsonInclude(JsonInclude.Include.ALWAYS) Object memory, Long rev) implements Action {

    /** The wire discriminator. */
    public static final String TYPE = "sp.setMemory";

    /** The largest {@link #memory()}, in bytes of JSON. */
    public static final int MAX_MEMORY_BYTES = 8 * 1024;

    /** Replaces the memory whatever it is now — or, in an answer to a trigger, unless it has changed. */
    public SetMemory(Object memory) {
        this(memory, null);
    }

    /** The same write, failing with 409 unless the memory is still at {@code rev}. */
    public SetMemory withRev(long rev) {
        return new SetMemory(memory, rev);
    }

    @Override
    @JsonProperty("type")
    public String type() {
        return TYPE;
    }
}
