package io.github.htearih.scribble.bot.model;

import tools.jackson.databind.JsonNode;

/**
 * What every trigger from a room tells the bot about the canvas, so the bot needs no storage of its
 * own. Implemented by every {@link Trigger} this SDK models.
 *
 * <p><strong>Answers use optimistic concurrency</strong>, so answer as if the bot were the only one
 * acting: an answer that writes the memory ({@link SetMemory}) applies only if the memory is still
 * {@link #spMemory()}, on the same canvas. Otherwise <em>none</em> of the answer is applied, chat
 * messages included, and the trigger comes again with the memory as it is now, up to 3 attempts.
 * Answers that do not write the memory are applied as they are.
 */
public interface TriggerContext {

    /** The current canvas session: a clear or a gallery restore starts a new one. */
    Long spSession();

    /**
     * What the bot remembers about this canvas ({@link SetMemory}), or {@code null} on a fresh or
     * cleared canvas. A gallery restore brings back what there was before the clear.
     */
    JsonNode spMemory();

    /**
     * The same for every attempt of a trigger.
     *
     * <p>When deduplicating deliveries in your own storage, pair it with {@link #attempt()}:
     * deduplicating on this alone drops the optimistic-concurrency retries.
     */
    String triggerId();

    /** 1 for the first attempt; goes up when an answer writing the memory lost to another update. */
    Integer attempt();
}
