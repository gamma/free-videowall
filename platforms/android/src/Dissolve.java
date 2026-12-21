package de.gammaproduction.freevideowall;

/** Two frame buffers. Only a successfully drawn first frame can change the visible slot. */
final class Dissolve {
    private int current = -1;
    private long started, duration, outgoing;

    int current() { return current; }
    int next() { return current == 0 ? 1 : 0; }

    void present(long now, long fadeAfter) {
        duration = outgoing;
        outgoing = fadeAfter;
        started = now;
        current = next();
    }

    float amount(long now) {
        if (duration == 0) return 1f;
        return Math.max(0f, Math.min(1f, (float) (now - started) / duration));
    }
}
