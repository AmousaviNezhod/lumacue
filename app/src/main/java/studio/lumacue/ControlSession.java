package studio.lumacue;

/**
 * Serialized transactions. All methods run on the same thread.
 * Transport must complete each accepted send asynchronously via written().
 * A transport acknowledgement is never a measured fixture value.
 */
final class ControlSession {
    interface Host {
        long now();
        void after(long ms, Runnable task);
        boolean send(byte[] frame);
        void changed();
        void trace(String message);
        void lost(String reason);
    }
    enum State { IDLE, READING, WRITING, FADING, CHECKING, READY, DIFFERENT, UNKNOWN, CLOSED }
    private final Host host;
    private final Pavo.Stream stream = new Pavo.Stream();
    private State state = State.IDLE;
    private int seq, param = Pavo.DIM, value = -1, target, lastSent, from;
    private long started, duration;
    private boolean reading, awaitingGatt, awaitingReply, stopping;
    private int response = -1, attempt, generation;
    private Runnable onRead;
    private static final long PACE = 155;

    ControlSession(Host host, int seed) { this.host = host; seq = seed & 255; }
    State state() { return state; }
    int parameter() { return param; }
    int value() { return value; }
    int sent() { return lastSent; }
    boolean busy() {
        return state == State.READING || state == State.WRITING
                || state == State.CHECKING || state == State.FADING;
    }
    boolean canWrite() { return state == State.READY || state == State.DIFFERENT; }
    boolean canStop() { return state == State.FADING && !stopping; }
    void close() {
        generation++;
        awaitingGatt = awaitingReply = false;
        state = State.CLOSED;
    }
    private void fail(String why) {
        close();
        host.lost(why);
    }
    private void later(long delay, Runnable task) {
        int token = generation;
        host.after(delay, () -> {
            if (token == generation && state != State.CLOSED) task.run();
        });
    }
    private void change(State next) {
        state = next;
        host.changed();
    }
    void read(int which) {
        if (state == State.CLOSED || busy() || (which != Pavo.DIM && which != Pavo.CCT)) return;
        // A verified brightness reply must be the first exchange of a new link.
        if (which == Pavo.CCT && param != Pavo.CCT && !canWrite()) return;
        param = which;
        value = -1;
        change(State.READING);
        request(() -> change(State.READY));
    }
    void apply(int goal, int seconds) {
        if (!canWrite() || !Pavo.valid(param, goal) || seconds < 0 || seconds > 30) return;
        if (seconds != 0 && param != Pavo.DIM) return;
        target = goal;
        stopping = false;
        duration = seconds * 1000L;
        if (duration == 0) {
            change(State.WRITING);
            transmit(false, goal);
        } else {
            // Refresh first: someone may have moved the physical dimmer.
            lastSent = value;
            change(State.FADING);
            request(() -> {
                from = lastSent = value;
                if (stopping || from == target) { change(State.READY); return; }
                started = host.now();
                host.changed();
                later(PACE, this::tick);
            });
        }
    }
    void stop() {
        if (!canStop()) return;
        stopping = true;
        host.changed();
        if (!awaitingGatt && !awaitingReply) check();
    }
    private void tick() {
        if (state != State.FADING || stopping) return;
        long elapsed = Math.min(duration, Math.max(0, host.now() - started));
        int step = from + (int)((target - from) * elapsed / duration);
        if (elapsed < duration && step == lastSent) later(PACE, this::tick);
        else transmit(false, step);
    }
    private void check() {
        generation++;
        change(State.CHECKING);
        later(230, () -> request(() -> change(value == lastSent ? State.READY : State.DIFFERENT)));
    }
    private void request(Runnable done) {
        onRead = done;
        attempt = 0;
        transmit(true, 0);
    }
    private void transmit(boolean read, int v) {
        if (state == State.CLOSED) return;
        if (awaitingGatt || awaitingReply) throw new IllegalStateException("overlapping GATT operations");
        reading = read;
        response = -1;
        generation++;
        seq = seq % 255 + 1;
        awaitingGatt = true;
        awaitingReply = read;
        if (!read) lastSent = v;
        byte[] frame = read ? Pavo.read(seq, param) : Pavo.write(seq, param, v);
        host.trace((read ? "GET " : "SET ") + label() + (read ? "" : " " + v) + " #" + seq);
        if (!host.send(frame)) { fail("ارسال بلوتوث انجام نشد. دوباره وصل شو."); return; }
        later(3500, () -> {
            if (awaitingGatt) fail("بلوتوث ارسال را تأیید نکرد. اتصال را دوباره بررسی کن.");
        });
    }
    private String label() { return param == Pavo.DIM ? "DIM" : "CCT"; }
    void written(boolean success) {
        if (!awaitingGatt || state == State.CLOSED) return;
        awaitingGatt = false;
        if (!success) { fail("ارسال به چراغ ناموفق بود. اتصال را دوباره بررسی کن."); return; }
        if (reading) {
            if (response >= 0) finishRead();
            else later(1650, () -> {
                if (!awaitingReply) return;
                awaitingReply = false;
                if (++attempt < 3) transmit(true, 0);
                else {
                    host.trace("No valid reply for " + label());
                    value = -1;
                    change(State.UNKNOWN);
                }
            });
        } else {
            host.changed();
            if (state == State.FADING && lastSent != target && !stopping) later(PACE, this::tick);
            else check();
        }
    }
    void receive(byte[] data) {
        if (state == State.CLOSED) return;
        stream.push(data, f -> {
            if (!awaitingReply) return;
            int n = Pavo.decode(f, seq, param);
            if (n < 0) { host.trace("Unmatched reply ignored"); return; }
            response = n;
            if (!awaitingGatt) finishRead();
        });
    }
    private void finishRead() {
        generation++;
        awaitingReply = false;
        value = response;
        host.trace("VALUE " + label() + " " + value + " #" + seq);
        onRead.run();
    }
}
