package android.bluetooth;
import java.util.*;
public class BluetoothGattService {
    public UUID uuid;
    public final List<BluetoothGattCharacteristic> fields;
    public BluetoothGattService(UUID id,BluetoothGattCharacteristic... f){uuid=id;fields=Arrays.asList(f);}
    public UUID getUuid(){return uuid;}
    public List<BluetoothGattCharacteristic> getCharacteristics(){return fields;}
    public BluetoothGattCharacteristic getCharacteristic(UUID id){
        for(BluetoothGattCharacteristic c:fields) if(c.uuid.equals(id)) return c;
        return null;
    }
}
