package chess.common.protocol;

import java.io.Serializable;

public final class ClockSyncPayload implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long whiteTimeMs;
    private final long blackTimeMs;

    public ClockSyncPayload(long whiteTimeMs, long blackTimeMs) {
        this.whiteTimeMs = whiteTimeMs;
        this.blackTimeMs = blackTimeMs;
    }

    public long getWhiteTimeMs() { return whiteTimeMs; }
    public long getBlackTimeMs() { return blackTimeMs; }
}
