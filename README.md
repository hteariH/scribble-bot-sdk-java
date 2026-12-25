# scribble-bot-sdk-java

A Java SDK for the [scribble.pub](https://scribble.pub) Bot API — the counterpart of the official
TypeScript [`scribble-pub/bot-sdk`](https://github.com/scribble-pub/bot-sdk), which stays the
normative spec for the wire format.

```java
var bot = ScribblePubBot.builder()
        .token(System.getenv("SCRIBBLE_BOT_TOKEN"))
        .handle("mary")
        .build()
        .onAddressed(msg -> "Hi " + msg.username() + "! You said: " + msg.text());
```

> **Coming from 0.5.0?** `AddMessage` is now `PutMessage`, and sending a `localId` again edits the
> message instead of being dropped. See [Upgrading to 0.9.0](#upgrading-to-090).

Two artifacts:

| Artifact | What it is | Depends on |
| --- | --- | --- |
| `scribble-bot-sdk` | The SDK: payload types, HMAC signature verification, hook dispatch, webhook registration, scratchpad reads, rune-safe quoting, plain-text flattening. No framework. | Jackson 3, SLF4J |
| `scribble-bot-sdk-spring-boot-starter` | Auto-configuration: a `scribble.*`-configured bot, a WebFlux endpoint, token resolution, startup webhook registration. | the above + Spring Boot 4 |

Java 17+.

## Install

Gradle (Kotlin DSL):

```kotlin
implementation("io.github.htearih.scribble:scribble-bot-sdk-spring-boot-starter:0.5.0")
// or, without Spring:
implementation("io.github.htearih.scribble:scribble-bot-sdk:0.5.0")
```

Maven:

```xml
<dependency>
    <groupId>io.github.htearih.scribble</groupId>
    <artifactId>scribble-bot-sdk-spring-boot-starter</artifactId>
    <version>0.5.0</version>
</dependency>
```

`0.5.0` is the current release. `main` is at `0.9.0-SNAPSHOT`, matching upstream's `0.9.0`, and this
README describes it: [memory](#memory), [menus, buttons and commands](#menus-buttons-and-commands),
[grants](#grants), [canvas areas](#canvas-areas) and the [privacy policy](#privacy-policy) are new since
`0.5.0`.

## What the Bot API is

One inbound webhook, plus a few reads. scribble.pub POSTs a trigger when something happens in a room,
signed with HMAC-SHA256 in `X-Scribble-Pub-Signature`, and **your reply is the HTTP response**: a list
of actions — `chat.putMessage` to talk, and the `sp.*` actions to [draw](#drawing).

| Trigger | Handler | When |
| --- | --- | --- |
| `chat.addressed` | `onAddressed`, `onChatAddressed` | Someone opened a message with your bot's tag, or replied to one of its messages. |
| `button.pressed` | `onButtonPressed` | Someone pressed a [button or command](#menus-buttons-and-commands) of your bot. |
| `sp.resync` | `onSpResync` | The canvas was replaced: set the menu and commands again. |
| `chat.playerMessages` | `onPlayerMessages` | People who [granted](#grants) `chat` said something. |
| `control.revoked` | `onGrantRevoked` | A grant was revoked or expired. |

`onHook` catches whichever of them has no handler of its own.

Who counts as addressing your bot is the platform's decision, and it is worth knowing:

- **Only an opening tag addresses a bot.** Naming one mid-sentence is ordinary text.
- **Tags win over replies.** A reply reaches your bot only when the message opens with no bot tag,
  so replying to you while opening with `@OtherBot` reaches that bot alone.
- **Bots never trigger bots**, and never themselves.
- **AI bots can be muted per user.** The platform marks some bots as AI bots (`[AI]` after their
  name in a drawing's participant list; chat keeps the plain name). Talking to them is a room
  permission everyone has by default, and a user who lost it to a "No AI Bots" ban sends them no
  `chat.addressed` at all.
- **AI bots need consent.** The platform asks people to agree before anything of theirs reaches an AI
  bot, and until then there is no trigger for them. A reply to a message whose author has not agreed
  arrives with `replyWithheld()` instead of `replyTo()`. The bot does nothing for this but declare its
  [privacy policy](#privacy-policy).

Four consequences the SDK is shaped around:

- **The hook reply is on a deadline.** The platform hangs up roughly ten seconds after the delivery
  (measured: `status:0` at 10.000s in an edge access log). A slower answer in the *hook response* is
  *lost*, not delayed — which is why the starter defaults `scribble.reply-timeout` to 9s and posts a
  fallback line rather than nothing.
- **A late or follow-up answer goes through `sendActions`.** There is still no way to start a
  conversation cold in a room the bot has never heard from, but once a mention has arrived —
  or for the platform's own default rooms — `bot.sendActions(room, actions)` can post into it after
  the fact, for work that ran past the hook deadline or was never triggered by one.
- **Signatures cover the raw bytes.** Read the body as `byte[]`. Re-serialising a parsed object
  changes its whitespace, and every HMAC then fails.
- **Unknown triggers are acknowledged, not rejected.** The platform will grow events this SDK has
  never heard of; those answer `200` with no actions rather than `400`, so an un-upgraded bot keeps
  looking healthy. `onUnsupported` lets you see them.

## Spring Boot

Add the starter, declare one handler bean, and set the token:

```java
@Component
class MyBot implements AddressedHandler {

    @Override
    public String reply(Addressed msg) {
        return "Hi " + msg.username() + "! You said: " + msg.text();
    }
}
```

```yaml
scribble:
  enabled: true
  token: ${SCRIBBLE_BOT_TOKEN}
  handle: mary
  webhook-path: /webhook
```

That is the whole integration. The starter verifies the signature, strips `@mary` from the text,
runs your handler off the event loop under `scribble.reply-timeout`, flattens the answer to plain
text, truncates it and returns the `chat.putMessage` action.

Return `null` or a blank string to post nothing at all.

### Properties

| Property | Default | |
| --- | --- | --- |
| `scribble.enabled` | `false` | Serve the webhook. Everything in the starter is conditional on it. |
| `scribble.token` | | Bot token from `support@scribble.pub`; also the HMAC key. |
| `scribble.token-file` | | Read the token from this file when `scribble.token` is empty. |
| `scribble.handle` | | The bot's handle without `@`; stripped from the text before your handler sees it. |
| `scribble.webhook-path` | `/webhook` | Must match the URL registered with the platform. |
| `scribble.base-url` | `https://scribble.pub` | API origin. |
| `scribble.public-url` | | When set, registered with the platform at startup. |
| `scribble.reply-timeout` | `9s` | Keep it under the platform's ~10s hangup. |
| `scribble.max-message-length` | `2000` | Longer answers are truncated on a word boundary. |
| `scribble.reply-in-thread` | `false` | Answer as a reply to the message that addressed the bot, keeping the exchange in one thread. |
| `scribble.always-answer` | `true` | Answer a failed `chat.addressed` with HTTP 200 + an apology instead of a 500. Other triggers have nobody waiting, so they always fail with a 500. |
| `scribble.messages.timeout` | *"Sorry, that took too long…"* | Posted when the handler overruns. |
| `scribble.messages.error` | *"Sorry, I couldn't answer that right now."* | Posted when the handler failed. |
| `scribble.privacy-policy.url` | | The bot's [privacy policy](#privacy-policy), `https` only. When set, declared to the platform at startup. |
| `scribble.privacy-policy.ai-provider` | | For an AI bot: the provider's name, as people should read it. |
| `scribble.privacy-policy.own-model` | | For an AI bot: `true` if you run the model yourself. Not with `ai-provider`. |
| `scribble.privacy-policy.trains-on-messages` | | For an AI bot: whether messages may be used to train AI. |

Need more than one message, or want to quote what was said? Declare a `ChatAddressedHandler` bean
instead — same trigger, everything on it, actions returned by you. It wins over an
`AddressedHandler`. The other triggers have `ButtonPressedHandler`, `SpResyncHandler`,
`PlayerMessagesHandler` and `GrantRevokedHandler`. A `HookHandler` bean is the catch-all for triggers
none of them claimed; it composes with them rather than replacing them.

## Without Spring

`ScribblePubBot.handleHook` takes the raw body and the signature header, and hands back a status and
a body to serialise. Wire it into whatever server you run:

```java
var bot = ScribblePubBot.withToken(token)
        .onChatAddressed(t -> List.of(Action.putMessage("You wrote: " + t.text())));

var result = bot.handleHook(rawBody, request.getHeader(WebhookSignature.HEADER));
response.setStatus(result.status());
response.getOutputStream().write(bot.toJson(result.body()));
```

It never throws. Statuses match the reference SDK:

| | |
| --- | --- |
| `200` | the actions your handler returned |
| `401` | invalid or missing signature |
| `400` | unreadable JSON, or a structurally broken payload |
| `501` | no handler registered |
| `500` | the handler threw, or returned an action the platform would reject |

A trigger type this SDK does not model is **not** an error: it answers `200` with no actions.

## Registering your webhook URL

```java
bot.registerWebhook("https://bots.example.com/webhook");
```

POSTs `{"url": …}` to `/api/v0/bot/webhook/register` as `Authorization: Bearer <token>`, and throws
`ScribblePubApiError` (carrying `status` and `body`) on a non-2xx answer. Under Spring, setting
`scribble.public-url` does this once at startup and only logs a failure — a bot whose registration
call failed still serves the URL it already had.

## Sending actions after the deadline

```java
bot.sendActions("main", List.of(Action.putMessage("(sorry, that took a while) " + answer)));
```

POSTs `{"actions": […]}` to `/api/v0/room/{room}/actions` as `Authorization: Bearer <token>` — the
way to answer once `handleHook`'s ~10s reply window has already closed, or to post into a room from
work that was never triggered by a hook at all. Routed to the instance that actually hosts the room —
learned from a prior `handleHook` delivery, the platform's own default instances, or a redirect this
call itself just followed, so the next call to the same room skips the extra hop. Throws
`ScribblePubValidationError` (an `IllegalArgumentException`, carrying the offending field paths) when
`room` is blank or the actions are ones the platform would reject, and `ScribblePubApiError` on a
non-2xx answer.

## Replying and quoting

A bot is addressed by a reply as well as by a tag, and it can reply back — into the same thread, and
quoting a fragment if it wants to:

```java
bot.onChatAddressed(t -> {
    if (t.replyTo() != null) {
        // Someone replied to a message — yours, or a third party's they tagged you about.
        var quoted = t.replyTo().quoteText();   // null when they quoted nothing
    }
    return List.of(new PutMessage("Answering that").replyingTo(t.messageId()));
});
```

Set `scribble.reply-in-thread: true` (or `Builder.replyInThread(true)`) to have the one-line
`AddressedHandler` do the same automatically.

Three things about replies are easy to get wrong, so the SDK handles them:

- **`replyTo` is absent when the parent is gone.** Deleted, hidden or expired leaves
  `replyToMessageId` on its own. Its *presence* therefore tells you the parent is still readable —
  so there is never a half-populated `replyTo` to defend against.
- **Quote offsets count runes, not `char`s.** They are Unicode code points, as in Go. Java indexes
  UTF-16, so `indexOf` drifts one position right per emoji earlier in the message, and a quote built
  from it lands on the wrong text. Use `Runes.quoteRange` / `Runes.slice`, or
  `OutboundReplyTarget.quoting(messageId, sourceText, "the bit to quote")`, which does it for you.
- **`localId` is how you recognise your own.** Post with one and it comes back as
  `replyTo.localId()` when somebody replies, so you can look the message up without ever storing a
  room-global ID. **Putting it again edits the message**: its text and buttons become what you send
  now, and if nothing changed nothing happens, so retries are safe.

```java
bot.sendActions("main", List.of(new PutMessage("Take one").withLocalId(counter.incrementAndGet())));
```

## Private messages and privileged users

Every trigger of a person carries a `recipientKey()`, which lets a message be shown to them alone:

```java
bot.onButtonPressed(t -> List.of(new PutMessage("Your word is: cat").withVisibleTo(t.recipientKey())));
```

A key works for 8 hours in its room, and it is not an ID — compare people by `userId()`. An expired key
is ignored, so a message with no other recipient is seen by nobody.

`privileged()` on the same triggers says whether the person has the "Bots: privileged user" permission
in the room. What that lets them do is your bot's decision. `withVisibleToPrivileged()` shows a message,
a button or a command to them.

## Menus, buttons and commands

People can press instead of typing. All three reach the bot as `button.pressed`, and `source()` tells
which it was:

```java
bot.sendActions("main", List.of(
        // on the canvas, with your bot's entry among the people who drew
        Action.setMenu(new MenuButton("roll", "Roll").withDesc("Roll a die").withPayload(Map.of("turn", 3))),
        // under a chat message
        new PutMessage("A game is starting").withLocalId(7).withButtons(new ChatButton("join", "Join")),
        // in the chat's bot menu: one pressed, and one typed for them to finish
        Action.setCommands(
                ChatCommand.action("score", "Show the score"),
                ChatCommand.text("fill", "Fill cells", "fill ‹cells:1-5›"))));

bot.onButtonPressed(t -> switch (t.buttonId()) {
    case "join" -> List.of(Action.setButtons(7));      // no buttons left under message 7
    default -> List.of();
});
```

- **Each replaces the whole list**, and an empty one removes it.
- **Payloads** are anything that serialises to at most 1 KB of JSON, and people cannot read or change
  them. A menu button brings back the payload the person *saw*, so a stale press can be told from the
  current `spMemory()`; the others bring back the one they have now.
- **Handle `sp.resync`.** The menu belongs to the drawing, so a canvas clear removes it, and a server
  restart can roll the commands back. Setting both again on every resync covers all of it.

## Memory

The bot can keep up to 8 KB of JSON with the canvas instead of running a database:

```java
bot.onButtonPressed(t -> {
    var votes = t.spMemory() == null ? 0 : t.spMemory().get("votes").intValue();
    return List.of(Action.setMemory(Map.of("votes", votes + 1)));
});
```

Every trigger brings it back as `spMemory()` (a Jackson `JsonNode`, or `null`). Two votes cast at once
are both counted: an answer that writes the memory applies only if the memory is still the one the
trigger brought. Otherwise **none** of the answer is applied and the trigger comes again with the new
memory, up to three times — so if you deduplicate deliveries, key on `triggerId()` *and* `attempt()`.

A request of the bot's own gets the same check from the revision it read. It fails with a
`ScribblePubApiError` of status 409, applying nothing, if the memory has changed since:

```java
var state = bot.getScratchpadState("main");
bot.sendActions("main", List.of(
        Action.checkSession(state.sessionMeta().currentSession()),   // revisions start over with a canvas
        new SetMemory(next(state.memory())).withRev(state.memoryRev())));
```

## Grants

A button can ask for permissions over the presser's session in the room, which the UI shows before the
press: `BotGrant.VIEW` lets the bot switch the layer they draw on, and `BotGrant.CHAT` delivers their
public messages without a tag.

```java
new ChatButton("join", "Join").withGrants(BotGrant.VIEW, BotGrant.CHAT)

bot.onButtonPressed(t -> t.granted() == null
        ? List.of(Action.putMessage("The game is full"))
        : List.of(new SetView(List.of(t.granted().grantId()), 1)));     // move them to my layer 1
bot.onPlayerMessages(t -> judge(t.messages()));
bot.onGrantRevoked(t -> dropPlayer(t.grantId()));
```

Grants last 8 hours after the last press, survive canvas clears, and are listed in
`SpResyncTrigger.grants()`. Give them back with `Action.releaseGrants(…)` or `releaseAllGrants()` when a
game ends. Judge "who was first" in `chat.playerMessages` by `messageId`, not by timestamps, and skip
the IDs already handled: a delivery the bot refuses is sent again.

## Reading the scratchpad

A room's drawing surface can be read back, as the events that rebuild it or as a reduced state:

```java
var state = bot.getScratchpadState("main");
for (var layerId : state.layerOrder()) {                       // bottom to top
    var frameId = state.visibleFrameId(layerId);               // the frame viewers see now
    for (var object : state.frames().get(frameId).objects()) {
        draw(object);                                          // already in render order
    }
}
```

Layers are animated: `frames()` is a layer's whole frame program, one entry per tick (a repeated
frame appears several times), and the state holds the objects of every frame. Which one shows depends
on the layer's `animationMode()` — `SEQUENTIAL` on a clock shared by all viewers, `ROLL` by the room's
last dice roll for its animation group, `MANUAL` where the bot put its playhead, `RANDOM` differently for
every viewer — and `visibleFrameId` picks it
the way viewers' apps do, at the session's `animationTickMs`.

`getScratchpadStateMessages` returns the raw `sp.*` messages instead, if you would rather reduce them
yourself. Colours arrive packed as `R << 24 | G << 16 | B << 8 | A` — **alpha is the lowest byte**,
which is not what Java imaging expects, so `Rgba.toHex`, `Rgba.toComponents` and `Rgba.toArgb` exist.
A `lineWidth` of `0` means a filled polygon, not a hairline, and fewer than four coordinates means a
dot.

There are two images too, both conditional so an unchanged one costs no download:

```java
var preview = bot.getScratchpadPreviewImage("main", lastModified);  // null when unchanged (304)
var logo = bot.getLogoImage(LogoTheme.DARK, etag);                  // null when unchanged (304)
```

These are the per-app endpoints upstream introduced in 0.4.0 —
`/api/v0/room/{room}/scratchpad/state` and `/scratchpad/preview`. The room-wide `/state` and
`/preview` they replaced are deprecated upstream and were never shipped by this port.

## Drawing

A bot can draw lines on any layer, create layers of its own, animate them with frames, and replace or
remove what it has drawn. Everything is named by the bot's **own local IDs** (from 1 to
`Action.MAX_LOCAL_ID`, scoped by the bot and the drawing session), so drawing is fire-and-forget —
there are no server IDs to wait for:

```java
var state = bot.getScratchpadState("main");
bot.sendActions("main", List.of(
        Action.checkSession(state.sessionMeta().currentSession()),        // nothing, if cleared since
        new PutLayer(1, List.of(1L, 2L))                                  // my layer 1, frames 1 and 2
                .at(LayerPosition.below(DefaultLayers.FOREGROUND_LAYER_ID)),
        PutObject.onOwnFrame(1, 1, 0xff0000ff, 2, List.of(10.0, 10.0, 90.0, 90.0)),
        PutObject.onFrame(2, DefaultLayers.FOREGROUND_FRAME_ID, 0x0000ffff, 0, triangle)));
```

| Action | Does |
| --- | --- |
| `PutObject` | Draws a line on top of a frame — `onFrame` by its global ID (any layer's, as people can), `onOwnFrame` by the bot's own frame ID — or replaces the bot's object with the same `localId` in place. |
| `RemoveObject` | Removes the bot's object. |
| `PutLayer` | Creates the bot's layer with the frame program `frameLocalIds` (new IDs create frames, repeated ones repeat them, missing ones remove them), or replaces the program of an existing one. A new layer goes at `position`, or on top; an existing one keeps its place. |
| `SetPlayhead` | Shows a frame of a `MANUAL` layer to everyone. |
| `RemoveLayer` | Removes the bot's layer with its frames and objects. |
| `CheckSession` | Cancels the request's whole drawing, silently, unless the room is still on that drawing session. Must come before the other `sp.*` actions. |
| `Clear` | Clears the canvas after the request's drawing, given the clearing permission, if it is still on that session. |

A layer can also have a name for the Layers panel (`withName`), stay above everything people draw
(`LayerPosition.overlay()`, with the `sp.overlay` permission), roll together with others
(`withOwnAnimationGroup`), and be reserved: `withDrawRefs(List.of(userId))` lets only the bot and those
people draw on it, and an empty list only the bot. **Every put sets `drawRefs` and `modRefs`**, so a put
without them makes a reserved layer public again.

What the platform guarantees, and what it asks:

- **A request's drawing is atomic.** Its `sp.*` actions apply together, in order, with nothing else in
  between. A missing target — removing what is gone, drawing on a frame of a removed layer — is
  skipped, and the rest still applies.
- **Only the bot's own things can be changed.** Global IDs name anything in the room; local IDs only
  ever name the bot's own. A frame local ID belongs to one layer of the bot, which `Validation` checks
  within a request.
- **Permissions.** Drawing needs the drawing permission in the room, and filled polygons (`lineWidth`
  0) or lines wider than 2.5 need the fill tool permission; without them the request fails with
  `403` before anything is drawn. Bot drawing does not count as activity, so it cannot keep a room
  from being cleared.
- **Limits.** `lineWidth` 0–100, 1–2000 points per object, up to 256 entries in `frameLocalIds`,
  and at most `Action.MAX_ACTIONS` (5000) actions and `Action.MAX_PAYLOAD_BYTES` (4 MB) of JSON per
  request or hook reply — all checked before anything is sent.
- **Colours go out unsigned.** `rgba` is a Java `int` with the same bits as the wire's unsigned
  32-bit number, so `0xff0000ff` (opaque red, negative as an `int`) is sent as `4278190335`.

A bot that restarted can find what it drew: `state.ownLayers()`, `state.ownFrames()` and
`state.ownObjects()` key the bot's own things by its local IDs (other bots' local IDs are never
shown).

## Canvas areas

So that two games do not draw over each other, bots can book parts of the canvas on a 12×12 grid. It is a
gentleman's agreement: nothing is clipped or rejected.

```java
var claim = bot.claimArea("main", List.of(Area.TOP_LEFT, Area.TOP_RIGHT));   // the first one free
if (claim.isGranted()) {
    draw(claim.granted().toBounds());                                         // canvas coordinates
}
```

A claim lasts half an hour unless a `ClaimAreaPayload` says otherwise, and ends with the drawing. See also
`releaseArea` and `getClaimedAreas`.

## Privacy policy

The [Bot Terms](https://scribble.pub/docs/bot-terms) require a link to a privacy policy, which people see
next to the bot's profile link. An AI bot also says who gets the messages, and people read that before
agreeing to it:

```java
bot.setPrivacyPolicy(new PrivacyPolicyPayload("https://bots.example.com/privacy", "Anthropic", null, false));
```

Under Spring, `scribble.privacy-policy.*` does this at startup. Each call replaces the whole declaration,
and an empty URL removes it.

## Plain text

Rooms render no markup. `PlainText.flatten` is the safety net for when a model hands you
`**bold**` anyway: it strips HTML and unambiguous Markdown, keeps link targets (`<a href="u">t</a>`
becomes `t (u)`), and deliberately leaves single `*`/`_` alone, because mangling `some_var_name` or
`3 * 4` would be worse than a stray asterisk. `onAddressed` applies it for you.

## Testing your bot

`bot.signature().sign(body)` produces the header the platform would send, so a test can forge a
delivery without shelling out to `openssl`:

```java
var body = triggerJson.getBytes(UTF_8);
var result = bot.handleHook(body, bot.signature().sign(body));
```

Against a running service:

```bash
TOKEN=$(cat scribble_token.txt); BODY='{"trigger":{"type":"chat.addressed","room":"main","timestamp":1779999999,"text":"@mary hi","username":"you","userId":"u1a2b3c4d5","messageId":42,"directUrl":"https://eu.scribble.pub"}}'; SIG=$(printf '%s' "$BODY" | openssl dgst -sha256 -hmac "$TOKEN" -hex | sed 's/^.*= //'); curl -sS -X POST localhost:8087/webhook -H 'Content-Type: application/json' -H "X-Scribble-Pub-Signature: sha256=$SIG" -d "$BODY"
```

## Building

```bash
./gradlew build                 # compile + test both modules
./gradlew publishToMavenLocal   # into ~/.m2, for trying it in another project
```

## Upgrading to 0.9.0

From 0.5.0, covering upstream 0.6.0 to 0.9.0. A bot left on 0.5.0 keeps working, as the platform still
accepts `chat.addMessage`; what changes when you upgrade:

| Before | Now |
| --- | --- |
| `new AddMessage(…)`, `Action.addMessage(…)` | `new PutMessage(…)`, `Action.putMessage(…)`. The old ones still work, deprecated. |
| `Addressed.say` / `replyWith` / `replyQuoting` return `AddMessage` | they return `PutMessage` |
| the SDK sends `chat.addMessage` | it sends `chat.putMessage`, which needs a server on 0.7.0 or later |
| `scribble.always-answer` apologises for any failed trigger | only for `chat.addressed`; the others answer 500 |
| an exhaustive `switch` over `Trigger`, `Action`, `RoomMessage` or `AnimationMode` | has new cases to cover |

**Whatever version you are on, the platform changed `localId`.** Sending one again used to be dropped and
now edits the message — so a retry must send the same text, and a counter must not start over.

## Upgrading to 0.4.0

Upstream calls it "a massive breaking update": once the server is on 0.4.0, bots that were not
upgraded stop responding, because they drop the trigger they no longer recognise. This port follows
it without a compatibility layer — including skipping the 0.3.0 spellings that 0.4.0 removed, which
never shipped here at all.

| Before | Now |
| --- | --- |
| trigger `chat.mention`, discriminated by `trigger` | trigger `chat.addressed`, discriminated by `type` |
| action `addMessage` | action `chat.addMessage` |
| `Mention`, `MentionHandler`, `onMention` | `Addressed`, `AddressedHandler`, `onAddressed` |
| `HookHandler.handle(HookRequest)` | `HookHandler.handle(Trigger)`, and `ChatAddressedHandler` for the typed one |
| — | `userId`, `messageId`, `replyToMessageId`, `replyTo` on every chat trigger |
| — | `localId` and `replyTo` on outbound messages |
| — | `getScratchpadState`, `getScratchpadPreviewImage`, `getLogoImage` |

The rename is the whole migration for most bots: `Mention` → `Addressed` and `onMention` →
`onAddressed`, with the same method names on it. What is genuinely new is that `text()` may now
arrive with no tag in it at all, because a reply addressed you instead — if your bot assumed a tag
was always present, that assumption is now wrong.

**Key storage on `userId`, not `username`.** Usernames change; the ID does not. Its first letter is
the author type (`u` registered, `g` guest, `b` bot), and more letters are expected later, so treat
it as one opaque case-sensitive string rather than parsing it.

## Getting a token

Bot access is still private: ask `support@scribble.pub`. The token arrives as a file, which is why
`scribble.token-file` exists.

## Licence

MIT.
