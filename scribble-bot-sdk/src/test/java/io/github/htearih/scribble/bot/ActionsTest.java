package io.github.htearih.scribble.bot;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.htearih.scribble.bot.json.Json;
import io.github.htearih.scribble.bot.model.Action;
import io.github.htearih.scribble.bot.model.AddMessage;
import io.github.htearih.scribble.bot.model.AnimationMode;
import io.github.htearih.scribble.bot.model.BotGrant;
import io.github.htearih.scribble.bot.model.ChatButton;
import io.github.htearih.scribble.bot.model.ChatCommand;
import io.github.htearih.scribble.bot.model.LayerPosition;
import io.github.htearih.scribble.bot.model.MenuButton;
import io.github.htearih.scribble.bot.model.PrivacyPolicyPayload;
import io.github.htearih.scribble.bot.model.PutLayer;
import io.github.htearih.scribble.bot.model.PutMessage;
import io.github.htearih.scribble.bot.model.ReleaseGrants;
import io.github.htearih.scribble.bot.model.SetMemory;
import io.github.htearih.scribble.bot.model.SetPlayhead;
import io.github.htearih.scribble.bot.model.SetView;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The actions upstream added from 0.6.0 to 0.9.0: what they look like on the wire, and what is refused. */
class ActionsTest {

    private final Json json = new Json();

    @Test
    void writesAMessageWithEverythingOnIt() {
        var message = new PutMessage("Vote!")
                .withLocalId(7)
                .withVisibleTo("u1.abc.Def")
                .withVisibleToPrivileged()
                .withButtons(new ChatButton("yes", "Yes").withPayload(Map.of("v", 1)).withGrants(BotGrant.CHAT));

        assertThat(json.writeAsString(message)).isEqualTo("""
                {"type":"chat.putMessage","text":"Vote!","localId":7,"visibleTo":["u1.abc.Def"],\
                "visibleToPrivileged":true,"buttons":[{"id":"yes","label":"Yes","payload":{"v":1},"grants":["chat"]}]}""");
        assertThat(errors(message)).isEmpty();
    }

    @Test
    @SuppressWarnings("deprecation")
    void theOldNameStillGoesOutAsItself() {
        assertThat(json.writeAsString(Action.addMessage("hi"))).isEqualTo("{\"type\":\"chat.addMessage\",\"text\":\"hi\"}");
        assertThat(errors(new AddMessage(null))).containsExactly("actions.0.text is required");
    }

    @Test
    void writesTheOtherActions() {
        assertThat(json.writeAsString(Action.setButtons(7))).isEqualTo("{\"type\":\"chat.setButtons\",\"localId\":7,\"buttons\":[]}");
        assertThat(json.writeAsString(Action.setCommands(ChatCommand.text("fill", "Fill", "fill ‹cells›")))).isEqualTo(
                "{\"type\":\"chat.setCommands\",\"commands\":[{\"id\":\"fill\",\"label\":\"Fill\",\"text\":\"fill ‹cells›\"}]}");
        assertThat(json.writeAsString(Action.setMenu(new MenuButton("roll", "Roll").withDesc("Roll a die")))).isEqualTo(
                "{\"type\":\"sp.setMenu\",\"buttons\":[{\"id\":\"roll\",\"label\":\"Roll\",\"desc\":\"Roll a die\"}]}");
        assertThat(json.writeAsString(Action.setMemory(Map.of("turn", 2)))).isEqualTo("{\"type\":\"sp.setMemory\",\"memory\":{\"turn\":2}}");
        assertThat(json.writeAsString(new SetMemory("x").withRev(4))).isEqualTo("{\"type\":\"sp.setMemory\",\"memory\":\"x\",\"rev\":4}");
        // Dropping the memory is an explicit null: left out, the platform would refuse the action.
        assertThat(json.writeAsString(Action.setMemory(null))).isEqualTo("{\"type\":\"sp.setMemory\",\"memory\":null}");
        assertThat(json.writeAsString(SetPlayhead.to(1, 0.5))).isEqualTo("{\"type\":\"sp.setPlayhead\",\"layerLocalId\":1,\"playhead\":0.5}");
        assertThat(json.writeAsString(new SetView(List.of("g1"), 3))).isEqualTo("{\"type\":\"sp.setView\",\"grants\":[\"g1\"],\"layerLocalId\":3}");
        assertThat(json.writeAsString(Action.releaseAllGrants())).isEqualTo("{\"type\":\"bot.releaseGrants\",\"all\":true}");
        assertThat(json.writeAsString(Action.clear(9))).isEqualTo("{\"type\":\"sp.clear\",\"session\":9}");
    }

    @Test
    void writesARestrictedLayerKeepingTheEmptyListThatLocksIt() {
        var layer = new PutLayer(1, List.of(1L))
                .withAnimationMode(AnimationMode.MANUAL)
                .at(LayerPosition.overlay())
                .withPlayhead(0)
                .withOwnAnimationGroup(2)
                .withDrawRefs(List.of())
                .withModRefs(List.of("u1"))
                .withName("");

        assertThat(json.writeAsString(layer)).isEqualTo("""
                {"type":"sp.putLayer","localId":1,"frameLocalIds":[1],"animationMode":"manual",\
                "position":{"at":"overlay"},"playhead":0.0,"animationGroupLocalId":2,"drawRefs":[],"modRefs":["u1"],\
                "name":""}""");
        assertThat(errors(layer)).isEmpty();
    }

    @Test
    void refusesALayerThePlatformWould() {
        var layer = new PutLayer(1, List.of(1L));
        assertThat(errors(layer.withPlayhead(1))).containsExactly("actions.0.playhead must be from 0 (inclusive) to 1 (exclusive)");
        assertThat(errors(layer.withPlayhead(Double.NaN))).hasSize(1);
        assertThat(errors(new PutLayer(1, List.of(1L), null, null, null, 1L, 1L, null, null, null)))
                .containsExactly("actions.0.animationGroup animationGroup and animationGroupLocalId must not both be set");
        assertThat(errors(layer.withDrawRefs(Collections.nCopies(65, "u1")))).hasSize(1);
        assertThat(errors(layer.withName("x".repeat(41)))).hasSize(1);
        assertThat(errors(layer.withName("two\nlines"))).containsExactly("actions.0.name must be a single line");
        // Counted as people see them: 40 emoji are 80 UTF-16 units.
        assertThat(errors(layer.withName("🎨".repeat(40)))).isEmpty();
    }

    @Test
    void refusesAMessageShownToAUserIdOrToNobody() {
        assertThat(errors(new PutMessage("x").withVisibleTo("u1a2b3c4d5"))).containsExactly(
                "actions.0.visibleTo.0 must be a recipient key from a trigger (recipientKey), not a user ID");
        assertThat(errors(new PutMessage("x").withVisibleTo(List.of()))).hasSize(1);
    }

    @Test
    void refusesBadButtonsMenusAndCommands() {
        assertThat(errors(Action.setButtons(1, new ChatButton("a b", " "))))
                .containsExactly(
                        "actions.0.buttons.0.id must be 1 to 32 letters, digits, '-', '_' or '.'",
                        "actions.0.buttons.0.label must not be blank");
        assertThat(errors(Action.setButtons(0))).hasSize(1);
        assertThat(errors(Action.setMenu(new MenuButton("a", "A"), new MenuButton("a", "B"))))
                .containsExactly("actions.0.buttons.1.id a is given twice");
        assertThat(errors(new PutMessage("x").withButtons(
                        IntStream.range(0, 16).mapToObj(i -> new ChatButton("b" + i, "B")).toList())))
                .containsExactly("actions.0.buttons must not hold more than 15 buttons");
        assertThat(errors(Action.setCommands(
                        ChatCommand.text("a", "A", "say").withPayload(1).withGrants(BotGrant.CHAT))))
                .extracting(error -> error.split(" ")[0])
                .containsExactly("actions.0.commands.0.grants", "actions.0.commands.0.payload");
        assertThat(errors(Action.setCommands(ChatCommand.action("a", "A").withPayload(1).withGrants(BotGrant.CHAT))))
                .isEmpty();
    }

    @Test
    void measuresPayloadsAndMemoryInBytesOfJson() {
        // Two quotes make the difference.
        assertThat(errors(Action.setMemory("x".repeat(SetMemory.MAX_MEMORY_BYTES - 2)))).isEmpty();
        assertThat(errors(Action.setMemory("x".repeat(SetMemory.MAX_MEMORY_BYTES - 1))))
                .containsExactly("actions.0.memory takes 8193 bytes of JSON, more than 8192");
        assertThat(errors(Action.setMenu(new MenuButton("a", "A").withPayload("ж".repeat(512))))).hasSize(1);
    }

    @Test
    void refusesAmbiguousPlayheadsAndReleases() {
        assertThat(errors(SetPlayhead.toFrame(1, 2))).isEmpty();
        assertThat(errors(new SetPlayhead(1L, 1L, null, null))).hasSize(2);
        assertThat(errors(Action.releaseGrants(List.of("g1")))).isEmpty();
        assertThat(errors(new ReleaseGrants(null, null))).containsExactly("actions.0 give either grants or all");
        assertThat(errors(new ReleaseGrants(List.of("g1"), true))).hasSize(1);
        assertThat(errors(new SetView(List.of(), 1))).hasSize(1);
        assertThat(errors(Action.clear(0))).hasSize(1);
    }

    @Test
    void clearingAndMovingViewsAreNotPartOfTheDrawingACheckGuards() {
        assertThat(errors(Action.clear(1), new SetView(List.of("g1"), 1), Action.checkSession(1))).isEmpty();
        assertThat(errors(Action.setMemory(1), Action.checkSession(1)))
                .containsExactly("actions.1.type sp.checkSession must come before the other sp.* actions");
    }

    @Test
    void readsActionsBack() {
        var text = json.writeAsString(Action.setMenu(new MenuButton("roll", "Roll").withGrants(BotGrant.VIEW)));
        assertThat(json.mapper().readValue(text, Action.class))
                .isEqualTo(Action.setMenu(new MenuButton("roll", "Roll").withGrants(BotGrant.VIEW)));
    }

    @Test
    void checksAPrivacyPolicy() {
        assertThat(Validation.privacyPolicy(new PrivacyPolicyPayload(""))).isEmpty();
        assertThat(Validation.privacyPolicy(new PrivacyPolicyPayload("https://a.example/p", "Anthropic", null, false))).isEmpty();
        assertThat(Validation.privacyPolicy(new PrivacyPolicyPayload("http://a.example/p"))).hasSize(1);
        assertThat(Validation.privacyPolicy(new PrivacyPolicyPayload("https:"))).hasSize(1);
        assertThat(Validation.privacyPolicy(new PrivacyPolicyPayload("https://a.example/p", "X", true, null))).hasSize(1);
    }

    private static List<String> errors(Action... actions) {
        return Validation.actions(List.of(actions)).stream().map(ValidationError::toString).toList();
    }
}
