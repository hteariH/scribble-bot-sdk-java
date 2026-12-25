package io.github.htearih.scribble.bot.state;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.htearih.scribble.bot.json.Json;
import io.github.htearih.scribble.bot.model.ScratchpadStateResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** What upstream added to the state from 0.6.0 to 0.8.0. */
class ScratchpadMemoryAndPlayheadTest {

    private static final String META =
            "{\"type\":\"sp.sessionMeta\",\"currentSession\":3,\"eventId\":1,\"seqId\":1,\"canvasWidth\":1000,\"canvasHeight\":700}";

    @Test
    void keepsTheMemoryAndItsRevisionUntilTheNextSession() {
        var state = state(META, "{\"type\":\"sp.memory\",\"memory\":{\"turn\":2},\"rev\":4}");
        assertThat(state.memory().get("turn").intValue()).isEqualTo(2);
        assertThat(state.memoryRev()).isEqualTo(4);

        // Dropped: no memory, but the revision still counts.
        apply(state, "{\"type\":\"sp.memory\",\"rev\":5}");
        assertThat(state.memory()).isNull();
        assertThat(state.memoryRev()).isEqualTo(5);

        apply(state, META);
        assertThat(state.memoryRev()).isZero();
    }

    @Test
    void aManualLayerShowsTheFrameItsPlayheadStandsOn() {
        var state = state(META, layer(1, "\"animationMode\":\"manual\",\"playhead\":0.5"), layer(2, "\"animationMode\":\"manual\""));

        assertThat(state.visibleFrameId(1)).isEqualTo(12L);
        assertThat(state.visibleFrameId(2)).isEqualTo(20L);
    }

    @Test
    void aRollLayerPrefersItsOwnPlayheadToTheRoomsRoll() {
        var state = state(
                META,
                layer(1, "\"animationMode\":\"roll\",\"playhead\":0.9,\"animationGroup\":7"),
                layer(2, "\"animationMode\":\"roll\""),
                "{\"type\":\"sp.roll\",\"roll\":0.3,\"lastEventId\":-1}");

        assertThat(state.visibleFrameId(1)).isEqualTo(13L);
        assertThat(state.visibleFrameId(2)).isEqualTo(21L);
    }

    @Test
    void keepsWhatALayerSaysAboutItself() {
        var state = state(META, layer(1, "\"animationMode\":\"random\",\"animationGroup\":7,\"animationGroupLocalId\":2,"
                + "\"overlay\":true,\"name\":\"HUD\""));

        var layer = state.layers().get(1L);
        assertThat(layer.animationGroup()).isEqualTo(7L);
        assertThat(layer.animationGroupLocalId()).isEqualTo(2L);
        assertThat(layer.overlay()).isTrue();
        assertThat(layer.name()).isEqualTo("HUD");

        // Every message is the whole layer, so what it leaves out is gone.
        apply(state, layer(1, "\"animationMode\":\"random\""));
        assertThat(state.layers().get(1L).name()).isNull();
        assertThat(state.layers().get(1L).overlay()).isFalse();
    }

    private static String layer(int id, String rest) {
        return "{\"type\":\"sp.layer\",\"layerId\":%d,\"frames\":[%d0,%d1,%d2,%d3],\"lastEventId\":2,%s}"
                .formatted(id, id, id, id, id, rest);
    }

    private static ScratchpadState state(String... messages) {
        var state = new ScratchpadState();
        apply(state, messages);
        return state;
    }

    private static void apply(ScratchpadState state, String... messages) {
        var body = "{\"messages\":[" + String.join(",", messages) + "]}";
        state.applyMessages(new Json()
                .read(body.getBytes(StandardCharsets.UTF_8), ScratchpadStateResponse.class)
                .messages());
    }
}
