package studio.lumacue;

import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.content.Context;
import android.os.Build;
import android.os.Handler;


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
    private boolean ready, sendOnly;
    private final boolean allowSnl;
    boolean sendOnly(){return sendOnly;}
    private int timeoutId;
    private final String reconnect = "Turn on the light, close other control apps and try again.";

    UartLink(Handler main, Events events, boolean inspectOnly) {
        this(main,events,inspectOnly,false);
    }
    UartLink(Handler main, Events events, boolean inspectOnly,boolean allowSnl) {
        this.allowSnl=allowSnl;
        this.main = main;
        this.events = events;
        this.inspectOnly = inspectOnly;
    }
    void open(Context context, BluetoothDevice device) {
        try {
            link = device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE);
            if (link == null) { end("Bluetooth could not start a connection."); return; }
            deadline(15000);
        } catch (RuntimeException e) { problem(e); }
    }
    private void deadline(int ms) {
        int id = ++timeoutId;
        main.postDelayed(() -> {
            if (id == timeoutId && link != null) end("Connection timed out. " + reconnect);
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
        end("Check Bluetooth and Nearby devices permissions.");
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
                end("Device disconnected. " + reconnect);
            } else if (next == BluetoothProfile.STATE_CONNECTED && !ready) {
                events.progress("Checking Bluetooth services…");
                deadline(12000);
                if (!g.discoverServices()) end("Could not request the service list.");
            }
        });
    }
    @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
        dispatch(g, () -> {
            if (ready) return;
            if (status != 0) { events.trace("Discover error " + status); end("Service discovery failed."); return; }
            for (BluetoothGattService svc : g.getServices()) {
                events.trace("Service " + svc.getUuid());
                for (BluetoothGattCharacteristic c : svc.getCharacteristics()) {
                    events.trace("  " + c.getUuid() + " props=0x" + Integer.toHexString(c.getProperties()));
                }
            }
            BluetoothGattService profile = g.getService(Pavo.SERVICE);
            if (profile == null) {
                BluetoothGattService snl = g.getService(Profiles.SNL);
                if (snl!=null) {
                    rx=snl.getCharacteristic(Profiles.SNL_CONTROL);
                    if(inspectOnly || !allowSnl || rx==null ||
                            (rx.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)==0) {
                        end("NEEWER service detected. Live control requires a supported SNL model name and a compatible write channel. No controls sent.");
                        return;
                    }
                    sendOnly=true;
                    ready=true;
                    timeoutId++;
                    events.trace("Legacy SNL / send only");
                    events.available();
                    return;
                }
                boolean mesh = g.getService(Pavo.PROVISION) != null || g.getService(Pavo.PROXY) != null;
                end(mesh ? "Bluetooth Mesh detected. This version can inspect Mesh services only. No lighting commands were sent."
                        : "No compatible control service was found. You can copy the service list from the report.");
                return;
            }
            BluetoothGattCharacteristic tx = profile.getCharacteristic(Pavo.TX);
            rx = profile.getCharacteristic(Pavo.RX);
            if (rx == null || tx == null
                    || (rx.getProperties() & (BluetoothGattCharacteristic.PROPERTY_WRITE |
                            BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) == 0
                    || (tx.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0
                    || tx.getDescriptor(Pavo.CCCD) == null) {
                end("The UART service does not have the expected control and notification channels. No commands were sent.");
                return;
            }
            if (inspectOnly) {
                end("Compatible UART channels found. Inspection is complete. Choose Connect to check for a valid light response.");
                return;
            }
            events.progress("Enabling light feedback…");
            deadline(7000);
            if (!g.setCharacteristicNotification(tx, true) || !subscribe(g, tx.getDescriptor(Pavo.CCCD)))
                end("Could not subscribe to light updates.");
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
            if (status != 0) { events.trace("Notify status " + status); end("The device did not enable notifications."); return; }
            ready = true;
            timeoutId++;
            events.trace("UART notifications enabled");
            main.postDelayed(() -> { if (link == g && ready) events.available(); }, 180);
        });
    }
    @SuppressWarnings("deprecation")
    boolean send(byte[] frame) {
        if (link == null || !ready || inspectOnly || frame.length != (sendOnly?5:17)) return false;
        int type = !sendOnly && (rx.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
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
        dispatch(g, () -> {
            if (c!=rx || !ready) return;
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
        dispatch(g, () -> end("Device services changed. Reconnect to check compatibility."));
    }
}
