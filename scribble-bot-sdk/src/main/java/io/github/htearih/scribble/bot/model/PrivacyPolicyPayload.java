package io.github.htearih.scribble.bot.model;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The bot's privacy policy link and, for an AI bot, what people are told before agreeing to it. Each call
 * of {@link io.github.htearih.scribble.bot.ScribblePubBot#setPrivacyPolicy} replaces all of it.
 *
 * @param url              the absolute {@code https} URL of the policy, or {@code ""} to remove it
 * @param aiProvider       the AI provider's name as people should read it — one line, at most
 *                         {@value #MAX_AI_PROVIDER} characters — or {@code null}
 * @param ownModel         {@code true} if you run the model yourself, so no other company's AI gets the
 *                         messages, or {@code null}. Not with {@code aiProvider}
 * @param trainsOnMessages whether messages may be used to train AI, by you or your provider. People are
 *                         asked again when it changes, and with {@code null} are told you have not said
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PrivacyPolicyPayload(String url, String aiProvider, Boolean ownModel, Boolean trainsOnMessages) {

    /** The longest {@link #aiProvider()}, in characters. */
    public static final int MAX_AI_PROVIDER = 60;

    /** The policy of a bot that uses no AI. */
    public PrivacyPolicyPayload(String url) {
        this(url, null, null, null);
    }
}
