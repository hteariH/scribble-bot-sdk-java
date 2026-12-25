package io.github.htearih.scribble.bot.spring;

import io.github.htearih.scribble.bot.ScribblePubBot;
import io.github.htearih.scribble.bot.model.PrivacyPolicyPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/**
 * Tells scribble.pub about the bot's privacy policy, once the application is up. Only active when
 * {@code scribble.privacy-policy.url} is set.
 *
 * <p>A failure is logged, not thrown, as in {@link ScribbleWebhookRegistrar}. A blank URL — an environment
 * variable that was not set, say — sends nothing, because to the platform it would mean removing the
 * policy; call {@link ScribblePubBot#setPrivacyPolicy(String)} with an empty one for that.
 */
public class ScribblePrivacyPolicyRegistrar implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ScribblePrivacyPolicyRegistrar.class);

    private final ScribblePubBot bot;
    private final PrivacyPolicyPayload policy;

    public ScribblePrivacyPolicyRegistrar(ScribblePubBot bot, PrivacyPolicyPayload policy) {
        this.bot = bot;
        this.policy = policy;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (policy.url() == null || policy.url().isBlank()) {
            log.warn("scribble.privacy-policy.url is blank; leaving the bot's privacy policy as it is");
            return;
        }
        try {
            bot.setPrivacyPolicy(policy);
        } catch (RuntimeException exception) {
            log.warn("Could not set the scribble.pub privacy policy {}: {}", policy.url(), exception.getMessage());
        }
    }
}
