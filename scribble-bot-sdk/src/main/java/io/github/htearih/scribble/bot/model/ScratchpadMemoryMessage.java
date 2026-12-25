package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.JsonNode;

/**
 * What the bot remembers about the canvas ({@link SetMemory}): only in the bot's own state read, and only
 * once it has written something.
 *
 * @param type   always {@value #TYPE}
 * @param memory the memory, or {@code null} if the bot dropped it
 * @param rev    goes up with every change; give it as {@link SetMemory#rev()} to write only if nothing
 *               changed since
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ScratchpadMemoryMessage(String type, JsonNode memory, long rev) implements RoomMessage {

    /** The wire discriminator for this message. */
    public static final String TYPE = "sp.memory";

    public ScratchpadMemoryMessage {
        type = type == null ? TYPE : type;
        memory = Wire.orNull(memory);
    }
}
