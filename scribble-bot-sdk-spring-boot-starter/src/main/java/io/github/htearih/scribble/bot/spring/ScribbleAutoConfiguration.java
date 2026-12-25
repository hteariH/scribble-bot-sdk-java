package io.github.htearih.scribble.bot.spring;

import io.github.htearih.scribble.bot.AddressedHandler;
import io.github.htearih.scribble.bot.ButtonPressedHandler;
import io.github.htearih.scribble.bot.ChatAddressedHandler;
import io.github.htearih.scribble.bot.GrantRevokedHandler;
import io.github.htearih.scribble.bot.HookHandler;
import io.github.htearih.scribble.bot.PlayerMessagesHandler;
import io.github.htearih.scribble.bot.ScribblePubBot;
import io.github.htearih.scribble.bot.SpResyncHandler;
import io.github.htearih.scribble.bot.json.Json;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * Wires a {@link ScribblePubBot} and the webhook endpoint from {@code scribble.*}.
 *
 * <p>Everything is conditional on {@code scribble.enabled=true}, so the starter can sit on the
 * classpath of an application that only sometimes talks to scribble.pub.
 *
 * <p>Supply handler beans, at least one of:
 *
 * <ul>
 *   <li>{@link AddressedHandler} — the usual case: a message addressed to the bot in, one line of
 *       text back.
 *   <li>{@link ChatAddressedHandler} — the same trigger with everything on it, for answering in
 *       thread, quoting, or posting more than one message. Wins over an {@code AddressedHandler}
 *       when both are defined.
 *   <li>{@link ButtonPressedHandler}, {@link SpResyncHandler}, {@link PlayerMessagesHandler} and
 *       {@link GrantRevokedHandler} — one for each of the other triggers.
 *   <li>{@link HookHandler} — the catch-all, for triggers no specific handler claimed. It composes
 *       with those above rather than replacing them, so a bot can answer chat messages and still
 *       see whatever else arrives.
 * </ul>
 *
 * <p>With none of them defined, deliveries are answered with HTTP 501.
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "scribble", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(ScribbleProperties.class)
public class ScribbleAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ScribbleAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean
    public ScribbleTokenProvider scribbleTokenProvider(ScribbleProperties properties) {
        return new ScribbleTokenProvider(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public ScribblePubBot scribblePubBot(
            ScribbleProperties properties,
            ScribbleTokenProvider tokenProvider,
            ObjectProvider<ObjectMapper> objectMappers,
            ObjectProvider<HookHandler> hookHandlers,
            ObjectProvider<ChatAddressedHandler> chatAddressedHandlers,
            ObjectProvider<AddressedHandler> addressedHandlers,
            ObjectProvider<ButtonPressedHandler> buttonPressedHandlers,
            ObjectProvider<SpResyncHandler> spResyncHandlers,
            ObjectProvider<PlayerMessagesHandler> playerMessagesHandlers,
            ObjectProvider<GrantRevokedHandler> grantRevokedHandlers) {

        var builder = ScribblePubBot.builder()
                .token(tokenProvider.getToken())
                .baseUrl(properties.getBaseUrl())
                .handle(properties.getHandle())
                .maxMessageLength(properties.getMaxMessageLength())
                .replyInThread(properties.isReplyInThread());
        // Reuse the application's Jackson configuration when there is one, so a customised mapper
        // does not quietly diverge from the one reading the webhook body.
        var mapper = objectMappers.getIfAvailable();
        if (mapper != null) {
            builder.json(new Json(mapper));
        }
        var bot = builder.build();

        var hookHandler = hookHandlers.getIfAvailable();
        var chatAddressedHandler = chatAddressedHandlers.getIfAvailable();
        var addressedHandler = addressedHandlers.getIfAvailable();
        if (hookHandler != null) {
            bot.onHook(hookHandler);
        }
        if (chatAddressedHandler != null) {
            bot.onChatAddressed(chatAddressedHandler);
        } else if (addressedHandler != null) {
            bot.onAddressed(addressedHandler);
        }
        buttonPressedHandlers.ifAvailable(bot::onButtonPressed);
        spResyncHandlers.ifAvailable(bot::onSpResync);
        playerMessagesHandlers.ifAvailable(bot::onPlayerMessages);
        grantRevokedHandlers.ifAvailable(bot::onGrantRevoked);

        var noHandler = Stream.of(
                        hookHandlers,
                        chatAddressedHandlers,
                        addressedHandlers,
                        buttonPressedHandlers,
                        spResyncHandlers,
                        playerMessagesHandlers,
                        grantRevokedHandlers)
                .allMatch(provider -> provider.getIfAvailable() == null);
        if (noHandler) {
            log.warn("scribble.enabled=true but no handler bean, such as an AddressedHandler,"
                    + " is defined; deliveries will be answered with HTTP 501");
        }
        return bot;
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "scribble", name = "public-url")
    public ScribbleWebhookRegistrar scribbleWebhookRegistrar(ScribblePubBot bot, ScribbleProperties properties) {
        return new ScribbleWebhookRegistrar(bot, properties.getPublicUrl());
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "scribble.privacy-policy", name = "url")
    public ScribblePrivacyPolicyRegistrar scribblePrivacyPolicyRegistrar(
            ScribblePubBot bot, ScribbleProperties properties) {
        return new ScribblePrivacyPolicyRegistrar(bot, properties.getPrivacyPolicy().toPayload());
    }

    /**
     * The endpoint itself. Split out so the SDK still auto-configures in an application without a
     * reactive web stack — those can call {@link ScribblePubBot#handleHook} from their own layer.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.web.reactive.DispatcherHandler")
    public static class WebFluxConfiguration {

        @Bean
        @ConditionalOnMissingBean
        public ScribbleWebhookController scribbleWebhookController(
                ScribblePubBot bot, ScribbleProperties properties) {
            return new ScribbleWebhookController(bot, properties);
        }
    }
}
