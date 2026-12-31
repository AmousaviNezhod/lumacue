package android.bluetooth;
import java.util.UUID;
public class BluetoothGattDescriptor {
    public static final byte[] ENABLE_NOTIFICATION_VALUE={1,0};
    public UUID uuid;
    public byte[] data;
    public BluetoothGattDescriptor(UUID id){uuid=id;}
    public UUID getUuid(){return uuid;}
    public boolean setValue(byte[] bytes){data=bytes;return true;}
}
