package io.github.htearih.scribble.bot.spring;

import io.github.htearih.scribble.bot.ScribblePubBot;
import io.github.htearih.scribble.bot.security.WebhookSignature;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

class ScribbleWebhookControllerTest {

    private static final String TOKEN = "test-secret-token";
    private static final String PATH = "/webhook";
    private static final String ADDRESSED = """
            {"trigger":{"type":"chat.addressed","text":"@mary hello","room":"main",\
            "timestamp":1779999999,"username":"TheBestArtist","userId":"u1a2b3c4d5",\
            "messageId":42,"directUrl":"https://eu.scribble.pub"}}""";

    private ScribblePubBot bot;
    private ScribbleProperties properties;
    private WebTestClient client;

    @BeforeEach
    void setUp() {
        properties = new ScribbleProperties();
        properties.setHandle("mary");
        properties.setReplyTimeout(Duration.ofSeconds(2));
        bot = ScribblePubBot.builder().token(TOKEN).handle("mary").build();
        client = WebTestClient.bindToController(new ScribbleWebhookController(bot, properties))
                .configureClient()
                .baseUrl("http://localhost")
                .build();
    }

    @Test
    void answersAnAddressedMessageWithASingleChatPutMessageAction() {
        bot.onAddressed(addressed -> "hi there");

        post(ADDRESSED)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.actions.length()").isEqualTo(1)
                .jsonPath("$.actions[0].type").isEqualTo("chat.putMessage")
                .jsonPath("$.actions[0].text").isEqualTo("hi there");
    }

    @Test
    void rejectsAnInvalidSignature() {
        bot.onAddressed(addressed -> "hi there");

        client.post().uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .header(WebhookSignature.HEADER, "sha256=invalid-signature-here")
                .bodyValue(ADDRESSED)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error").isEqualTo("invalid signature");
    }

    @Test
    void rejectsAMissingSignature() {
        client.post().uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(ADDRESSED)
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void rejectsMalformedJson() {
        bot.onAddressed(addressed -> "hi there");

        post("{not valid json")
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.error").isEqualTo("invalid JSON");
    }

    @Test
    void rejectsAStructurallyBrokenPayload() {
        bot.onAddressed(addressed -> "hi there");

        post("{\"event\":\"message\"}")
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.error").isEqualTo("invalid payload");
    }

    @Test
    void stillAnswersWhenTheHandlerOverrunsTheTimeout() {
        bot.onAddressed(addressed -> {
            sleep(Duration.ofSeconds(5));
            return "too late";
        });

        post(ADDRESSED)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.actions[0].type").isEqualTo("chat.putMessage")
                .jsonPath("$.actions[0].text").isEqualTo(properties.getMessages().getTimeout());
    }

    @Test
    void answersAFailedHandlerWithAnApologyRatherThanA500() {
        bot.onAddressed(addressed -> {
            throw new IllegalStateException("all models failed");
        });

        post(ADDRESSED)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.actions[0].text").isEqualTo(properties.getMessages().getError());
    }

    @Test
    void surfacesTheFailureWhenAlwaysAnswerIsOff() {
        properties.setAlwaysAnswer(false);
        bot.onAddressed(addressed -> {
            throw new IllegalStateException("all models failed");
        });

        post(ADDRESSED).expectStatus().is5xxServerError();
    }

    @Test
    void doesNotApologiseToARoomWhereNobodyIsWaiting() {
        bot.onPlayerMessages(trigger -> {
            throw new IllegalStateException("database is down");
        });
        bot.onSpResync(trigger -> {
            sleep(Duration.ofSeconds(5));
            return List.of();
        });

        // A 500 is also what makes the platform send the messages again.
        post(trigger("chat.playerMessages", "\"messages\":[]")).expectStatus().is5xxServerError();
        post(trigger("sp.resync", "\"reason\":\"cleared\""))
                .expectStatus().is5xxServerError()
                .expectBody().jsonPath("$.error").isEqualTo("handler timed out");
    }

    private static String trigger(String type, String fields) {
        return """
                {"trigger":{"type":"%s","room":"main","timestamp":1779999999,"directUrl":"https://eu.scribble.pub",\
                "spSession":1,"triggerId":"t1","attempt":1,%s}}""".formatted(type, fields);
    }

    private WebTestClient.ResponseSpec post(String body) {
        return client.post().uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .header(WebhookSignature.HEADER, bot.signature().sign(body.getBytes(StandardCharsets.UTF_8)))
                .bodyValue(body)
                .exchange();
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
