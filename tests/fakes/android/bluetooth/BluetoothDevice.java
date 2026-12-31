package android.bluetooth;
import android.content.Context;
public class BluetoothDevice {
    public static final int TRANSPORT_LE=2;
    public final BluetoothGatt connection=new BluetoothGatt();
    public BluetoothGatt connectGatt(Context ctx,boolean auto,BluetoothGattCallback cb,int transport) {
        if(auto || transport!=TRANSPORT_LE) throw new AssertionError();
        return connection;
    }
}
