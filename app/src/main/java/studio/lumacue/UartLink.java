package studio.lumacue;

import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import java.util.UUID;

/** One link, one outstanding GATT request. Android permission checks are in MainActivity. */
@SuppressLint("MissingPermission")
final class UartLink extends BluetoothGattCallback {
    interface Events {
        void trace(String line);
        void progress(String message);
        void available();
        void written(boolean success);
        void incoming(byte[] bytes);
        void ended(String message);
    }
    private final Handler main;
    private final Events events;
    private final boolean inspectOnly;
    private BluetoothGatt link;
    private BluetoothGattCharacteristic rx;
    private boolean ready;
    private int timeoutId;
    private final String reconnect = "چراغ را روشن کن، اتصال NANLINK را ببند و دوباره تلاش کن.";

    UartLink(Handler main, Events events, boolean inspectOnly) {
        this.main = main;
        this.events = events;
        this.inspectOnly = inspectOnly;
    }
    void open(Context context, BluetoothDevice device) {
        try {
            link = device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE);
            if (link == null) { end("اتصال بلوتوث آغاز نشد."); return; }
            deadline(15000);
        } catch (RuntimeException e) { problem(e); }
    }
    private void deadline(int ms) {
        int id = ++timeoutId;
        main.postDelayed(() -> {
            if (id == timeoutId && link != null) end("زمان اتصال تمام شد. " + reconnect);
        }, ms);
    }
    void close() {
        BluetoothGatt old = link;
        link = null;
        ready = false;
        timeoutId++;
        if (old != null) {
            try { old.disconnect(); } catch (RuntimeException ignored) { }
            try { old.close(); } catch (RuntimeException ignored) { }
        }
    }
    private void end(String message) {
        close();
        events.ended(message);
    }
    private void problem(RuntimeException e) {
        events.trace("Bluetooth: " + e.getClass().getSimpleName());
        end("بلوتوث و مجوز دستگاه‌های نزدیک را بررسی کن.");
    }
    private void dispatch(BluetoothGatt source, Runnable action) {
        main.post(() -> {
            if (source != link) return;
            try { action.run(); } catch (SecurityException | IllegalStateException e) { problem(e); }
        });
    }
    @Override public void onConnectionStateChange(BluetoothGatt g, int status, int next) {
        dispatch(g, () -> {
            events.trace("Connection state " + next + " / status " + status);
            if (status != 0 || next == BluetoothProfile.STATE_DISCONNECTED) {
                end("ارتباط با دستگاه قطع شد. " + reconnect);
            } else if (next == BluetoothProfile.STATE_CONNECTED && !ready) {
                events.progress("بررسی سرویس‌های بلوتوث…");
                deadline(12000);
                if (!g.discoverServices()) end("فهرست سرویس‌ها دریافت نشد.");
            }
        });
    }
    @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
        dispatch(g, () -> {
            if (ready) return;
            if (status != 0) { events.trace("Discover error " + status); end("بررسی سرویس‌ها ناموفق بود."); return; }
            for (BluetoothGattService svc : g.getServices()) {
                events.trace("Service " + svc.getUuid());
                for (BluetoothGattCharacteristic c : svc.getCharacteristics()) {
                    events.trace("  " + c.getUuid() + " props=0x" + Integer.toHexString(c.getProperties()));
                }
            }
            BluetoothGattService profile = g.getService(Pavo.SERVICE);
            if (profile == null) {
                boolean mesh = g.getService(Pavo.PROVISION) != null || g.getService(Pavo.PROXY) != null;
                end(mesh ? "این دستگاه سرویس Mesh دارد. نسخهٔ فعلی فقط از پروفایل UART پشتیبانی می‌کند. هیچ فرمانی ارسال نشد."
                        : "سرویس UART مورد انتظار پیدا نشد. این نسخه با پروفایل این دستگاه سازگار نیست. هیچ فرمانی ارسال نشد.");
                return;
            }
            BluetoothGattCharacteristic tx = profile.getCharacteristic(Pavo.TX);
            rx = profile.getCharacteristic(Pavo.RX);
            if (rx == null || tx == null
                    || (rx.getProperties() & (BluetoothGattCharacteristic.PROPERTY_WRITE |
                            BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) == 0
                    || (tx.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0
                    || tx.getDescriptor(Pavo.CCCD) == null) {
                end("سرویس UART پیدا شد ولی کانال ارسال یا دریافت سازگار نیست. هیچ فرمانی ارسال نشد.");
                return;
            }
            if (inspectOnly) {
                end("سرویس و کانال‌های UART پیدا شدند. سازگاری فرمان‌ها هنوز مشخص نیست. در حالت بررسی، هیچ فرمانی ارسال نشد.");
                return;
            }
            events.progress("فعال کردن دریافت پاسخ چراغ…");
            deadline(7000);
            if (!g.setCharacteristicNotification(tx, true) || !subscribe(g, tx.getDescriptor(Pavo.CCCD)))
                end("امکان دریافت پاسخ چراغ وجود ندارد.");
        });
    }
    @SuppressWarnings("deprecation")
    private boolean subscribe(BluetoothGatt g, BluetoothGattDescriptor d) {
        byte[] value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE;
        if (Build.VERSION.SDK_INT >= 33) return g.writeDescriptor(d, value) == BluetoothStatusCodes.SUCCESS;
        return d.setValue(value) && g.writeDescriptor(d);
    }
    @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
        dispatch(g, () -> {
            if (!Pavo.CCCD.equals(d.getUuid()) || ready) return;
            if (status != 0) { events.trace("Notify status " + status); end("چراغ اعلان پاسخ را فعال نکرد."); return; }
            ready = true;
            timeoutId++;
            events.trace("UART notifications enabled");
            main.postDelayed(() -> { if (link == g && ready) events.available(); }, 180);
        });
    }
    @SuppressWarnings("deprecation")
    boolean send(byte[] frame) {
        if (link == null || !ready || inspectOnly || frame.length != 17) return false;
        int type = (rx.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                ? BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                : BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE;
        try {
            if (Build.VERSION.SDK_INT >= 33) return link.writeCharacteristic(rx, frame, type) == BluetoothStatusCodes.SUCCESS;
            rx.setWriteType(type);
            return rx.setValue(frame) && link.writeCharacteristic(rx);
        } catch (RuntimeException e) {
            events.trace("Write: " + e.getClass().getSimpleName());
            return false;
        }
    }
    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
        if (Pavo.RX.equals(c.getUuid())) dispatch(g, () -> {
            if (status != 0) events.trace("Write status " + status);
            events.written(status == 0);
        });
    }
    @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] bytes) {
        if (Pavo.TX.equals(c.getUuid()) && bytes != null) {
            final byte[] copy = bytes.clone();
            dispatch(g, () -> { if (ready) events.incoming(copy); });
        }
    }
    @Override @SuppressWarnings("deprecation")
    public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
        onCharacteristicChanged(g, c, c.getValue());
    }
    @Override public void onServiceChanged(BluetoothGatt g) {
        dispatch(g, () -> end("سرویس‌های دستگاه عوض شدند. دوباره وصل شو."));
    }
}
