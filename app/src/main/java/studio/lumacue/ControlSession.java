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
    private final boolean sendOnly;
    private int queued=-1, sentDim=-1, sentCct=-1;
    private boolean streaming;
    private long nextWrite;
    private int response = -1, attempt, generation;
    private Runnable onRead;
    private static final long PACE = 155;

    ControlSession(Host host, int seed) { this(host,seed,false); }
    ControlSession(Host host, int seed, boolean sendOnly) {
        this.host=host;
        this.sendOnly=sendOnly;
        seq=seed & 255;
    }
    boolean sendOnly(){ return sendOnly; }
    boolean interactive(){ return canWrite() || streaming; }
    private boolean valid(int v){ return sendOnly ? Profiles.validSnl(param,v) : Pavo.valid(param,v); }

    // Only the most recent level survives a busy radio. A quiet interval
    // triggers one readback, instead of reading between every two drag events.
    void live(int v) {
        if (!interactive() || !valid(v)) return;
        if (!streaming && v==value) return;
        queued=v;
        if(streaming) return;
        streaming=true;
        change(State.WRITING);
        later(Math.max(0,nextWrite-host.now()),this::flush);
    }
    private void flush() {
        if(!streaming || state==State.CLOSED) return;
        int n=queued;
        queued=-1;
        transmit(false,n);
    }
    private void settle() {
        if(queued>=0 && queued!=lastSent) { flush(); return; }
        queued=-1;
        if(sendOnly) {
            streaming=false;
            if(param==Pavo.DIM) sentDim=lastSent; else sentCct=lastSent;
            value=lastSent;
            change(State.READY);
            return;
        }
        change(State.CHECKING);
        later(125,()->{
            if(queued>=0 && queued!=lastSent){change(State.WRITING);flush();return;}
            queued=-1;
            request(()->{
                if(queued>=0 && queued!=value) {
                    change(State.WRITING);
                    later(PACE,this::flush);
                } else {
                    queued=-1;
                    streaming=false;
                    change(value==lastSent?State.READY:State.DIFFERENT);
                }
            });
        });
    }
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
        streaming=false; queued=-1; state = State.CLOSED;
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
        if(sendOnly) {
            value=param==Pavo.DIM?sentDim:sentCct;
            change(State.READY);
            return;
        }
        value = -1;
        change(State.READING);
        request(() -> change(State.READY));
    }
    void apply(int goal, int seconds) {
        if (sendOnly || !canWrite() || !Pavo.valid(param, goal) || seconds < 0 || seconds > 30) return;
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
        byte[] frame = sendOnly ? Profiles.snlFrame(param,v) : read ? Pavo.read(seq, param) : Pavo.write(seq, param, v);
        host.trace((read ? "GET " : "SET ") + label() + (read ? "" : " " + v) + " #" + seq);
        if (!host.send(frame)) { fail("Bluetooth write failed. Reconnect to the light."); return; }
        later(3500, () -> {
            if (awaitingGatt) fail("Bluetooth timed out. Check the connection.");
        });
    }
    private String label() { return param == Pavo.DIM ? "DIM" : "CCT"; }
    void written(boolean success) {
        if (!awaitingGatt || state == State.CLOSED) return;
        awaitingGatt = false;
        if (!success) { fail("The write failed. Check the connection."); return; }
        if (reading) {
            if (response >= 0) finishRead();
            else later(1650, () -> {
                if (!awaitingReply) return;
                awaitingReply = false;
                if (++attempt < 3) transmit(true, 0);
                else {
                    host.trace("No valid reply for " + label());
                    value = -1; streaming=false; queued=-1;
                    change(State.UNKNOWN);
                }
            });
        } else {
            host.changed();
            if (streaming) {
                nextWrite=host.now()+PACE;
                later(PACE,this::settle);
            } else if (state == State.FADING && lastSent != target && !stopping) later(PACE, this::tick);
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
