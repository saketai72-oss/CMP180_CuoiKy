package chess.common.protocol;

import java.io.Serializable;

/**
 * Serializable envelope for all TCP ObjectInputStream/ObjectOutputStream communication (CMP180 Ch. 6).
 */
public final class GamePacket implements Serializable {
    private static final long serialVersionUID = 1L;

    private final PacketType type;
    private final Object payload;

    public GamePacket(PacketType type, Object payload) {
        this.type = type;
        this.payload = payload;
    }

    public GamePacket(PacketType type) {
        this(type, null);
    }

    public PacketType getType() {
        return type;
    }

    public Object getPayload() {
        return payload;
    }

    @SuppressWarnings("unchecked")
    public <T> T payloadAs(Class<T> clazz) {
        return clazz.isInstance(payload) ? (T) payload : null;
    }

    @Override
    public String toString() {
        return "GamePacket{type=" + type + ", payload=" + payload + '}';
    }
}
