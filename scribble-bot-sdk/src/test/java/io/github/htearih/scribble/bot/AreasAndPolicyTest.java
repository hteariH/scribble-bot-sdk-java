package io.github.htearih.scribble.bot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import io.github.htearih.scribble.bot.model.Area;
import io.github.htearih.scribble.bot.model.ClaimAreaPayload;
import io.github.htearih.scribble.bot.model.PrivacyPolicyPayload;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Canvas areas and the privacy policy, against real HTTP servers on loopback. */
class AreasAndPolicyTest {

    private final List<HttpServer> servers = new ArrayList<>();
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());

    @AfterEach
    void stopServers() {
        servers.forEach(server -> server.stop(0));
    }

    @Test
    void claimsTheFirstFreeArea() throws IOException {
        var bot = bot(serve("root", 200, null, """
                {"spSession":5,"granted":{"x":6,"y":0,"w":6,"h":6},"expiresAt":1780000000,"occupied":[\
                {"x":0,"y":0,"w":6,"h":6,"expiresAt":1779999000},\
                {"x":6,"y":0,"w":6,"h":6,"mine":true,"expiresAt":1780000000}]}"""));

        var claim = bot.claimArea("my room", new ClaimAreaPayload(List.of(Area.TOP_LEFT, Area.TOP_RIGHT), 5L, 60));

        assertThat(requests).containsExactly("root POST /api/v0/room/my%20room/scratchpad/area Bearer t "
                + "{\"areas\":[{\"x\":0,\"y\":0,\"w\":6,\"h\":6},{\"x\":6,\"y\":0,\"w\":6,\"h\":6}],\"session\":5,\"ttlSeconds\":60}");
        assertThat(claim.isGranted()).isTrue();
        assertThat(claim.granted()).isEqualTo(Area.TOP_RIGHT);
        assertThat(claim.expiresAt()).isEqualTo(1780000000L);
        assertThat(claim.occupied()).extracting(area -> area.mine()).containsExactly(false, true);
        assertThat(claim.occupied().get(1).area()).isEqualTo(Area.TOP_RIGHT);
    }

    @Test
    void readsAClaimNothingWasFreeFor() throws IOException {
        var bot = bot(serve("root", 200, null, "{\"spSession\":5,\"granted\":null,\"occupied\":[]}"));

        var claim = bot.claimArea("main", List.of(Area.FULL));

        assertThat(claim.isGranted()).isFalse();
        assertThat(claim.expiresAt()).isNull();
    }

    @Test
    void followsARedirectToTheRoomsInstanceAndRemembersIt() throws IOException {
        var root = serve("root", 200, null, "{\"spSession\":5,\"areas\":[]}");
        var bot = bot(serve("replica", 307, root, ""));

        bot.releaseArea("main", 5L);
        bot.getClaimedAreas("main");

        // DELETE survives the redirect, and the next call goes straight to the root instance. The token does
        // not cross origins: the platform puts encrypted credentials into the redirect URL instead.
        assertThat(requests).containsExactly(
                "replica DELETE /api/v0/room/main/scratchpad/area?session=5 Bearer t ",
                "root DELETE /api/v0/room/main/scratchpad/area?session=5 null ",
                "root GET /api/v0/room/main/scratchpad/areas Bearer t ");
    }

    @Test
    void refusesAreasOffTheGridAndRaisesAConflict() throws IOException {
        var bot = bot(serve("root", 409, null, "{\"error\":\"another session\"}"));

        assertThatThrownBy(() -> bot.claimArea("main", List.of(new Area(8, 0, 6, 6))))
                .isInstanceOf(ScribblePubValidationError.class)
                .hasMessageContaining("areas.0.w x + w must not exceed 12");
        assertThatThrownBy(() -> bot.claimArea("main", List.of())).isInstanceOf(ScribblePubValidationError.class);
        assertThatThrownBy(() -> bot.claimArea("main", new ClaimAreaPayload(List.of(Area.FULL), null, 0)))
                .isInstanceOf(ScribblePubValidationError.class);
        assertThat(requests).isEmpty();

        assertThatThrownBy(() -> bot.claimArea("main", List.of(Area.FULL)))
                .isInstanceOfSatisfying(ScribblePubApiError.class, error -> assertThat(error.getStatus()).isEqualTo(409));
    }

    @Test
    void areasOverlapByCellsAndConvertToCanvasCoordinates() {
        assertThat(Area.CENTER.overlaps(Area.TOP_LEFT)).isTrue();
        assertThat(Area.TOP_LEFT.overlaps(Area.TOP_RIGHT)).isFalse();
        assertThat(Area.BOTTOM_RIGHT.toBounds()).isEqualTo(new Area.Bounds(500, 350, 500, 350));
        assertThat(Area.CENTER.toBounds(1200, 600)).isEqualTo(new Area.Bounds(300, 150, 600, 300));
    }

    @Test
    void setsAndRemovesThePrivacyPolicy() throws IOException {
        var bot = bot(serve("root", 200, null, "{}"));

        bot.setPrivacyPolicy(new PrivacyPolicyPayload("https://a.example/privacy", "Anthropic", null, false));
        bot.setPrivacyPolicy("");

        assertThat(requests).containsExactly(
                "root POST /api/v0/bot/privacy-policy Bearer t "
                        + "{\"url\":\"https://a.example/privacy\",\"aiProvider\":\"Anthropic\",\"trainsOnMessages\":false}",
                "root POST /api/v0/bot/privacy-policy Bearer t {\"url\":\"\"}");
        assertThatThrownBy(() -> bot.setPrivacyPolicy("ftp://a.example")).isInstanceOf(ScribblePubValidationError.class);
    }

    private static ScribblePubBot bot(String url) {
        return ScribblePubBot.builder().token("t").baseUrl(url).build();
    }

    private String serve(String name, int status, String redirectTo, String body) throws IOException {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            var received = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(name + " " + exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization") + " " + received);
            if (redirectTo != null) {
                exchange.getResponseHeaders().add("Location", redirectTo + exchange.getRequestURI());
            }
            var bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        servers.add(server);
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
