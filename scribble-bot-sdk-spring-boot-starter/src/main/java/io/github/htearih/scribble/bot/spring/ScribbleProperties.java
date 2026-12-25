package io.github.htearih.scribble.bot.spring;

import io.github.htearih.scribble.bot.ScribblePubBot;
import io.github.htearih.scribble.bot.model.PrivacyPolicyPayload;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Everything under {@code scribble.*}. */
@ConfigurationProperties("scribble")
public class ScribbleProperties {

    /** Serve the scribble.pub webhook. Off by default; the whole starter is conditional on it. */
    private boolean enabled = false;

    /** Bot token (from support@scribble.pub); also the HMAC key for webhook signatures. */
    private String token = "";

    /** File to read the token from when {@code scribble.token} is empty. */
    private String tokenFile = "";

    /** The bot's handle without {@code @}; stripped from mention text before your handler sees it. */
    private String handle = "";

    /** Path the webhook is served on. Must match the URL registered with the platform. */
    private String webhookPath = "/webhook";

    /** Origin of the scribble.pub API. */
    private String baseUrl = ScribblePubBot.DEFAULT_BASE_URL;

    /** Public URL of this webhook. When set, it is registered with the platform at startup. */
    private String publicUrl = "";

    /**
     * How long a handler may take before the fallback line is returned instead. scribble.pub hangs
     * up around 10s after the delivery and the room then gets nothing at all, so keep this under it.
     */
    private Duration replyTimeout = Duration.ofSeconds(9);

    /** Longest reply posted into a room; longer answers are truncated. 0 disables truncation. */
    private int maxMessageLength = 2000;

    /**
     * Answer as a reply to the message that addressed the bot, keeping the exchange in one thread,
     * rather than posting a standalone message. Only affects an {@code AddressedHandler}; a
     * {@code ChatAddressedHandler} decides per message.
     */
    private boolean replyInThread = false;

    /**
     * Answer a failed handler with {@link Messages#getError()} and HTTP 200 instead of a 500, so the person
     * who wrote to the bot still gets a line. Only for {@code chat.addressed}: nobody is waiting for the
     * answer to the other triggers, and a 500 makes the platform send a {@code chat.playerMessages} again.
     */
    private boolean alwaysAnswer = true;

    private final Messages messages = new Messages();

    private final PrivacyPolicy privacyPolicy = new PrivacyPolicy();

    /** What people are told about the bot's handling of their messages; sent to the platform at startup. */
    public static class PrivacyPolicy {

        /** The https URL of the bot's privacy policy. Nothing is sent while it is empty. */
        private String url = "";

        /** For an AI bot: the AI provider's name, as people should read it. */
        private String aiProvider;

        /** For an AI bot: true when you run the model yourself. Not with ai-provider. */
        private Boolean ownModel;

        /** For an AI bot: whether messages may be used to train AI, by you or your provider. */
        private Boolean trainsOnMessages;

        PrivacyPolicyPayload toPayload() {
            return new PrivacyPolicyPayload(url, aiProvider, ownModel, trainsOnMessages);
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getAiProvider() {
            return aiProvider;
        }

        public void setAiProvider(String aiProvider) {
            this.aiProvider = aiProvider;
        }

        public Boolean getOwnModel() {
            return ownModel;
        }

        public void setOwnModel(Boolean ownModel) {
            this.ownModel = ownModel;
        }

        public Boolean getTrainsOnMessages() {
            return trainsOnMessages;
        }

        public void setTrainsOnMessages(Boolean trainsOnMessages) {
            this.trainsOnMessages = trainsOnMessages;
        }
    }

    /** Lines the starter posts when the handler could not. */
    public static class Messages {

        /** Posted when the handler overruns {@code scribble.reply-timeout}. */
        private String timeout = "Sorry, that took too long to think about — ask me again?";

        /** Posted when the handler failed and {@code scribble.always-answer} is on. */
        private String error = "Sorry, I couldn't answer that right now.";

        public String getTimeout() {
            return timeout;
        }

        public void setTimeout(String timeout) {
            this.timeout = timeout;
        }

        public String getError() {
            return error;
        }

        public void setError(String error) {
            this.error = error;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getTokenFile() {
        return tokenFile;
    }

    public void setTokenFile(String tokenFile) {
        this.tokenFile = tokenFile;
    }

    public String getHandle() {
        return handle;
    }

    public void setHandle(String handle) {
        this.handle = handle;
    }

    public String getWebhookPath() {
        return webhookPath;
    }

    public void setWebhookPath(String webhookPath) {
        this.webhookPath = webhookPath;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getPublicUrl() {
        return publicUrl;
    }

    public void setPublicUrl(String publicUrl) {
        this.publicUrl = publicUrl;
    }

    public Duration getReplyTimeout() {
        return replyTimeout;
    }

    public void setReplyTimeout(Duration replyTimeout) {
        this.replyTimeout = replyTimeout;
    }

    public int getMaxMessageLength() {
        return maxMessageLength;
    }

    public void setMaxMessageLength(int maxMessageLength) {
        this.maxMessageLength = maxMessageLength;
    }

    public boolean isReplyInThread() {
        return replyInThread;
    }

    public void setReplyInThread(boolean replyInThread) {
        this.replyInThread = replyInThread;
    }

    public boolean isAlwaysAnswer() {
        return alwaysAnswer;
    }

    public void setAlwaysAnswer(boolean alwaysAnswer) {
        this.alwaysAnswer = alwaysAnswer;
    }

    public PrivacyPolicy getPrivacyPolicy() {
        return privacyPolicy;
    }

    public Messages getMessages() {
        return messages;
    }
}
