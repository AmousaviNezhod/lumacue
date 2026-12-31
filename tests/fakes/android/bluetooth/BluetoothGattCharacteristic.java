package android.bluetooth;
import java.util.UUID;
public class BluetoothGattCharacteristic {
    public static final int PROPERTY_WRITE=8,PROPERTY_WRITE_NO_RESPONSE=4,PROPERTY_NOTIFY=16;
    public static final int WRITE_TYPE_DEFAULT=2,WRITE_TYPE_NO_RESPONSE=1;
    public UUID uuid;
    public int props, type;
    public BluetoothGattDescriptor descriptor;
    public byte[] data;
    public BluetoothGattCharacteristic(UUID id,int props){uuid=id;this.props=props;}
    public UUID getUuid(){return uuid;}
    public int getProperties(){return props;}
    public BluetoothGattDescriptor getDescriptor(UUID id){return descriptor!=null&&descriptor.uuid.equals(id)?descriptor:null;}
    public void setWriteType(int t){type=t;}
    public boolean setValue(byte[] bytes){data=bytes;return true;}
    public byte[] getValue(){return data;}
}
