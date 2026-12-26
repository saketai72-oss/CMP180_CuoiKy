package chess.common.protocol;

import java.io.Serializable;

public final class ChatMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String sender;
    private final String text;
    private final String timestamp;

    public ChatMessage(String sender, String text, String timestamp) {
        this.sender = sender;
        this.text = text;
        this.timestamp = timestamp;
    }

    public String getSender() { return sender; }
    public String getText() { return text; }
    public String getTimestamp() { return timestamp; }
}
