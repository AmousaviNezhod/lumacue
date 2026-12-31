package studio.lumacue;

import java.util.Arrays;
import java.util.UUID;

/**
 * Unencrypted USR UART profile only. Independent Java implementation of the
 * short frames documented by Mara (vmedea), with corrections by Michal Hošna.
 * See NOTICE.md for attribution, scope and sample data.
 */
final class Pavo {
    static final UUID SERVICE = UUID.fromString("0003cdd0-0000-1000-8000-00805f9b0131");
    static final UUID TX = UUID.fromString("0003cdd1-0000-1000-8000-00805f9b0131");
    static final UUID RX = UUID.fromString("0003cdd2-0000-1000-8000-00805f9b0131");
    static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final UUID PROVISION = UUID.fromString("00001827-0000-1000-8000-00805f9b34fb");
    static final UUID PROXY = UUID.fromString("00001828-0000-1000-8000-00805f9b34fb");
    static final int DIM = 1, CCT = 3;
    private static final int LENGTH = 17;

    static boolean valid(int parameter, int value) {
        return parameter == DIM ? value >= 0 && value <= 100
                : parameter == CCT && value >= 2700 && value <= 7500;
    }
    static byte[] read(int seq, int parameter) { return frame(seq, 1, parameter, 0); }
    static byte[] write(int seq, int parameter, int value) {
        if (!valid(parameter, value)) throw new IllegalArgumentException("Invalid light setting");
        return frame(seq, 32, parameter, value);
    }
    // A reply encoder used only by the local simulator and tests.
    static byte[] reply(int seq, int parameter, int value) { return frame(seq, 2, parameter, value); }

    private static byte[] frame(int seq, int flags, int parameter, int value) {
        if (parameter != DIM && parameter != CCT) throw new IllegalArgumentException();
        byte[] f = {(byte)0xfa, 0x55, 0, LENGTH, 1, (byte)seq, (byte)flags, 1, (byte)parameter,
                (byte)(value >>> 8), (byte)value, 0, (byte)(flags == 32 ? 4 : 0), 0, 0, 13, 10};
        int sum = checksum(f);
        f[13] = (byte)(sum >>> 8);
        f[14] = (byte)sum;
        return f;
    }
    private static int checksum(byte[] f) {
        int sum = 1;
        for (int i = 0; i < 13; i++) sum += f[i] & 255;
        return sum;
    }
    static int word(byte[] f, int offset) {
        return ((f[offset] & 255) << 8) | (f[offset + 1] & 255);
    }
    private static boolean intact(byte[] f) {
        return f.length == LENGTH && f[0] == (byte)250 && f[1] == 85 && word(f, 2) == LENGTH
                && f[4] == 1 && f[7] == 1 && word(f, 13) == checksum(f) && f[15] == 13 && f[16] == 10;
    }
    static int decode(byte[] f, int seq, int parameter) {
        if (!intact(f) || (f[5] & 255) != seq || f[6] != 2 || f[8] != parameter) return -1;
        int v = word(f, 9);
        return valid(parameter, v) ? v : -1;
    }
    // Bounded sliding window. A notification can contain noise or partial frames.
    static final class Stream {
        private final byte[] buf = new byte[LENGTH];
        private int n;
        interface Sink { void accept(byte[] f); }
        void push(byte[] data, Sink sink) {
            for (byte b : data) {
                if (n == 0 && b != (byte)250) continue;
                buf[n++] = b;
                if (n == LENGTH) {
                    if (intact(buf)) {
                        n = 0;
                        sink.accept(Arrays.copyOf(buf, LENGTH));
                    } else {
                        int start = 1;
                        while (start < LENGTH && buf[start] != (byte)250) start++;
                        n = LENGTH - start;
                        System.arraycopy(buf, start, buf, 0, n);
                    }
                }
            }
        }
    }
}
