package chess.server;

/**
 * Dedicated countdown timer thread per active GameRoom (CMP180 Ch. 3).
 */
public class ChessClockThread extends Thread {
    private final GameRoom room;
    private volatile boolean running = true;

    public ChessClockThread(GameRoom room) {
        super("Clock-" + room.getRoomId());
        setDaemon(true);
        this.room = room;
    }

    public void stopClock() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        long lastTick = System.currentTimeMillis();
        long sinceLastSync = 0;
        while (running) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                if (!running) break;
            }
            long now = System.currentTimeMillis();
            long delta = now - lastTick;
            lastTick = now;
            sinceLastSync += delta;

            boolean shouldSync = sinceLastSync >= 1000;
            if (shouldSync) sinceLastSync = 0;

            boolean stillPlaying = room.tickClock(delta, shouldSync);
            if (!stillPlaying) break;
        }
    }
}
