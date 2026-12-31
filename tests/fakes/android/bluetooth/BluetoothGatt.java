package android.bluetooth;
import java.util.*;
public class BluetoothGatt {
    public final List<BluetoothGattService> services=new ArrayList<>();
    public boolean closed, disconnected, found, subscribed, modern;
    public int cccdWrites, type;
    public final List<byte[]> sent=new ArrayList<>();
    public BluetoothGattCharacteristic dest;
    public void disconnect(){disconnected=true;}
    public void close(){closed=true;}
    public boolean discoverServices(){return found=true;}
    public List<BluetoothGattService> getServices(){return services;}
    public BluetoothGattService getService(UUID id){
        for(BluetoothGattService s:services) if(s.uuid.equals(id))return s; return null;
    }
    public boolean setCharacteristicNotification(BluetoothGattCharacteristic c,boolean b){return subscribed=b;}
    public boolean writeDescriptor(BluetoothGattDescriptor d){return write(d.data,false);}
    public int writeDescriptor(BluetoothGattDescriptor d,byte[] data){return write(data,true)?0:1;}
    private boolean write(byte[] data,boolean m){
        if(!subscribed || !Arrays.equals(data,new byte[]{1,0}))throw new AssertionError();
        modern=m; cccdWrites++;return true;
    }
    public int writeCharacteristic(BluetoothGattCharacteristic c,byte[] data,int writeType){
        if(android.os.Build.VERSION.SDK_INT<33) throw new AssertionError();
        dest=c;type=writeType;sent.add(data);return 0;
    }
    public boolean writeCharacteristic(BluetoothGattCharacteristic c){
        if(android.os.Build.VERSION.SDK_INT>=33) throw new AssertionError();
        dest=c;type=c.type;sent.add(c.getValue());return true;
    }
}
