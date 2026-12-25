package io.github.htearih.scribble.bot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.htearih.scribble.bot.model.Action;
import io.github.htearih.scribble.bot.model.BotGrant;
import io.github.htearih.scribble.bot.model.ButtonPressedTrigger;
import io.github.htearih.scribble.bot.model.ChatAddressedTrigger;
import io.github.htearih.scribble.bot.model.GrantRevokedTrigger;
import io.github.htearih.scribble.bot.model.HookResponse;
import io.github.htearih.scribble.bot.model.PlayerMessagesTrigger;
import io.github.htearih.scribble.bot.model.PutMessage;
import io.github.htearih.scribble.bot.model.SpResyncTrigger;
import io.github.htearih.scribble.bot.model.Trigger;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** The triggers and trigger fields upstream added from 0.6.0 to 0.9.0. */
class TriggersTest {

    private static final String CONTEXT = """
            "room":"Main","timestamp":1779999999,"directUrl":"https://eu.scribble.pub",\
            "spSession":1784975936,"spMemory":{"votes":3},"triggerId":"t1","attempt":2""";

    private static final String BUTTON = """
            {"type":"button.pressed",%s,"username":"A","userId":"u1","recipientKey":"u1.abc.Def","privileged":true,\
            "buttonId":"vote","payload":{"for":"cats"},%s,"granted":{"grantId":"g1","grants":["view","chat","fly"]}}""";

    private final ScribblePubBot bot = ScribblePubBot.withToken("test-secret-token");

    @Test
    void readsTheContextAndTheNewFieldsOfAnAddressedMessage() {
        var seen = new AtomicReference<ChatAddressedTrigger>();
        bot.onChatAddressed(trigger -> {
            seen.set(trigger);
            return List.of();
        });

        deliver("""
                {"type":"chat.addressed",%s,"username":"A","userId":"u1","recipientKey":"u1.abc.Def",\
                "privileged":true,"messageId":42,"text":"hi","replyWithheld":true}""".formatted(CONTEXT));

        var trigger = seen.get();
        assertThat(trigger.spSession()).isEqualTo(1784975936L);
        assertThat(trigger.spMemory().get("votes").intValue()).isEqualTo(3);
        assertThat(trigger.triggerId()).isEqualTo("t1");
        assertThat(trigger.attempt()).isEqualTo(2);
        assertThat(trigger.recipientKey()).isEqualTo("u1.abc.Def");
        assertThat(trigger.privileged()).isTrue();
        assertThat(trigger.replyWithheld()).isTrue();
        // There is no replyTo to look at, but it is a reply all the same.
        assertThat(trigger.replyTo()).isNull();
        assertThat(trigger.isReply()).isTrue();
    }

    @Test
    void whatIsAbsentReadsAsItsDefaultRatherThanNull() {
        var seen = new AtomicReference<ChatAddressedTrigger>();
        bot.onChatAddressed(trigger -> {
            seen.set(trigger);
            return List.of();
        });

        deliver("""
                {"type":"chat.addressed","room":"Main","timestamp":1,"directUrl":"https://eu.scribble.pub",\
                "username":"A","userId":"u1","messageId":42,"text":"hi","spMemory":null}""");

        var trigger = seen.get();
        assertThat(trigger.spSession()).isZero();
        assertThat(trigger.spMemory()).isNull();
        assertThat(trigger.attempt()).isEqualTo(1);
        assertThat(trigger.privileged()).isFalse();
        assertThat(trigger.replyWithheld()).isFalse();
        assertThat(trigger.isReply()).isFalse();
    }

    @Test
    void anAddressedMessageCanBeWhisperedBackTo() {
        var seen = new AtomicReference<Addressed>();
        bot.onAddressed(addressed -> {
            seen.set(addressed);
            return null;
        });

        deliver("""
                {"type":"chat.addressed",%s,"username":"A","userId":"u1","recipientKey":"u1.abc.Def",\
                "messageId":42,"text":"hi"}""".formatted(CONTEXT));

        assertThat(seen.get().whisper("psst")).isEqualTo(new PutMessage("psst").withVisibleTo("u1.abc.Def"));

        var keyless = new Addressed("main", "A", "u1", 1, "hi", "hi", 1, null, null);
        // Falling back to a public message would publish what was meant for one person.
        assertThatThrownBy(() -> keyless.whisper("psst")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void handsAButtonPressToItsHandler() {
        var seen = new AtomicReference<ButtonPressedTrigger>();
        bot.onButtonPressed(trigger -> {
            seen.set(trigger);
            return List.of(Action.putMessage("counted"));
        });

        var result = deliver(BUTTON.formatted(CONTEXT, "\"source\":{\"chatMsg\":{\"messageId\":9,\"localId\":7}}"));

        assertThat(((HookResponse) result.body()).actions()).containsExactly(new PutMessage("counted"));
        var trigger = seen.get();
        assertThat(trigger.buttonId()).isEqualTo("vote");
        assertThat(trigger.payload().get("for").stringValue()).isEqualTo("cats");
        assertThat(trigger.source().isChatMessage()).isTrue();
        assertThat(trigger.source().isMenu()).isFalse();
        assertThat(trigger.source().chatMsg().localId()).isEqualTo(7L);
        assertThat(trigger.granted().grantId()).isEqualTo("g1");
        // A grant this version has never heard of is dropped, not a null in the list.
        assertThat(trigger.granted().grants()).containsExactly(BotGrant.VIEW, BotGrant.CHAT);
    }

    @Test
    void tellsAMenuFromAChatCommandByTheirEmptyObjects() {
        var seen = new AtomicReference<ButtonPressedTrigger>();
        bot.onButtonPressed(trigger -> {
            seen.set(trigger);
            return List.of();
        });

        deliver(BUTTON.formatted(CONTEXT, "\"source\":{\"participantMenu\":{}}"));
        assertThat(seen.get().source().isMenu()).isTrue();
        assertThat(seen.get().source().isChatCommand()).isFalse();

        deliver(BUTTON.formatted(CONTEXT, "\"source\":{\"chatCommands\":{}}"));
        assertThat(seen.get().source().isChatCommand()).isTrue();
        assertThat(seen.get().source().isMenu()).isFalse();
    }

    @Test
    void handsAResyncToItsHandlerWithTheGrantsThatSurvivedIt() {
        var seen = new AtomicReference<SpResyncTrigger>();
        bot.onSpResync(trigger -> {
            seen.set(trigger);
            return List.of();
        });

        deliver("""
                {"type":"sp.resync",%s,"reason":"cleared",\
                "grants":[{"grantId":"g1","userId":"u1","grants":["chat"]}]}""".formatted(CONTEXT));

        assertThat(seen.get().reason()).isEqualTo(SpResyncTrigger.CLEARED);
        assertThat(seen.get().grants()).singleElement().satisfies(grant -> {
            assertThat(grant.userId()).isEqualTo("u1");
            assertThat(grant.has(BotGrant.CHAT)).isTrue();
        });
    }

    @Test
    void handsPlayerMessagesToTheirHandler() {
        var seen = new AtomicReference<PlayerMessagesTrigger>();
        bot.onPlayerMessages(trigger -> {
            seen.set(trigger);
            return List.of();
        });

        deliver("""
                {"type":"chat.playerMessages",%s,"messages":[\
                {"messageId":5,"timestamp":10,"arrivedAt":10500,"text":"cat?","username":"A","userId":"u1",\
                "recipientKey":"u1.abc.Def"},\
                {"messageId":6,"timestamp":10,"text":"dog?","username":"B","userId":"g2",\
                "recipientKey":"g2.abc.Def","privileged":true}]}""".formatted(CONTEXT));

        assertThat(seen.get().messages()).extracting(PlayerMessagesTrigger.Message::text).containsExactly("cat?", "dog?");
        assertThat(seen.get().messages().get(0).arrivedAt()).isEqualTo(10500L);
        assertThat(seen.get().messages().get(1).arrivedAt()).isNull();
        assertThat(seen.get().messages()).extracting(PlayerMessagesTrigger.Message::privileged).containsExactly(false, true);
    }

    @Test
    void handsARevokedGrantToItsHandler() {
        var seen = new AtomicReference<GrantRevokedTrigger>();
        bot.onGrantRevoked(trigger -> {
            seen.set(trigger);
            return List.of();
        });

        deliver("""
                {"type":"control.revoked",%s,"grantId":"g1","userId":"u1","reason":"expired"}""".formatted(CONTEXT));

        assertThat(seen.get().grantId()).isEqualTo("g1");
        assertThat(seen.get().reason()).isEqualTo(GrantRevokedTrigger.EXPIRED);
    }

    @Test
    void anUnclaimedTriggerGoesToTheCatchAllAndNotToUnsupported() {
        var hook = new AtomicReference<Trigger>();
        var unsupported = new AtomicReference<Trigger>();
        bot.onChatAddressed(trigger -> List.of());
        bot.onUnsupported(trigger -> {
            unsupported.set(trigger);
            return List.of();
        });
        var resync = "{\"type\":\"sp.resync\"," + CONTEXT + ",\"reason\":\"cleared\"}";

        // Nobody claimed it yet: acknowledged, and not mistaken for one the SDK does not know.
        assertThat(deliver(resync).status()).isEqualTo(200);
        assertThat(unsupported.get()).isNull();

        bot.onHook(trigger -> {
            hook.set(trigger);
            return List.of();
        });
        deliver(resync);
        assertThat(hook.get()).isInstanceOf(SpResyncTrigger.class);
    }

    @Test
    void aTriggerMissingWhatItsHandlerNeedsIsRejected() {
        bot.onHook(trigger -> List.of());

        assertThat(deliver("{\"type\":\"button.pressed\"," + CONTEXT + ",\"username\":\"A\",\"userId\":\"u1\"}").status())
                .isEqualTo(400);
        assertThat(deliver("{\"type\":\"control.revoked\"," + CONTEXT + "}").status()).isEqualTo(400);
    }

    @Test
    void theTypeOfADeliveryCanBeReadWithoutHandlingIt() {
        assertThat(bot.triggerType(("{\"trigger\":{\"type\":\"sp.resync\"," + CONTEXT + "}}").getBytes(StandardCharsets.UTF_8)))
                .isEqualTo("sp.resync");
        assertThat(bot.triggerType("nope".getBytes(StandardCharsets.UTF_8))).isNull();
        assertThat(bot.triggerType(null)).isNull();
    }

    private HookResult deliver(String trigger) {
        var body = ("{\"trigger\":" + trigger + "}").getBytes(StandardCharsets.UTF_8);
        return bot.handleHook(body, bot.signature().sign(body));
    }
}
