package studio.lumacue;

import android.bluetooth.*;
import android.content.Context;
import android.os.*;
import java.util.Arrays;

/** Simulated Android BLE callbacks. This test double never opens the radio. */
public class GattTest implements UartLink.Events {
    static int checks;
    static void expect(boolean pass) {
        checks++;
        if(!pass)throw new AssertionError("GATT check "+checks);
    }
    final Handler handler=new Handler();
    final BluetoothDevice device=new BluetoothDevice();
    final BluetoothGatt g=device.connection;
    final BluetoothGattCharacteristic tx=new BluetoothGattCharacteristic(Pavo.TX,16);
    final BluetoothGattCharacteristic rx=new BluetoothGattCharacteristic(Pavo.RX,8);
    final BluetoothGattDescriptor d=new BluetoothGattDescriptor(Pavo.CCCD);
    final UartLink link;
    int ready, successes, received, errors;
    String lastError="";
    byte[] sample;
    GattTest(boolean inspect){this(inspect,false);}
    GattTest(boolean inspect, boolean allowSnl){
        tx.descriptor=d;
        link=new UartLink(handler,this,inspect,allowSnl);
        link.open(new Context(),device);
    }
    public void trace(String line){}
    public void progress(String message){}
    public void available(){ready++;}
    public void written(boolean success){if(success)successes++;}
    public void incoming(byte[] data){sample=data;received++;}
    public void ended(String message){lastError=message;errors++;}
    void setup(BluetoothGattService profile){
        g.services.add(profile);
        link.onConnectionStateChange(g,0,2);
        expect(g.found);
        link.onServicesDiscovered(g,0);
    }
    void setup(){setup(new BluetoothGattService(Pavo.SERVICE,tx,rx));}
    void noCommands(){
        expect(errors==1 && g.closed && g.disconnected && !g.subscribed && g.cccdWrites==0);
        expect(ready==0 && !link.send(Pavo.read(6,1)) && g.sent.isEmpty());
    }
    void roundTrip(boolean useResponse){
        if(!useResponse)rx.props=4;
        setup();
        expect(ready==0 && g.cccdWrites==1 && g.subscribed && g.modern==(Build.VERSION.SDK_INT>=33));
        expect(!link.send(Pavo.read(6,1)));
        link.onDescriptorWrite(g,d,0);
        for(Runnable timer:handler.timers)timer.run();
        expect(ready==1 && !g.closed && errors==0);
        byte[] read=Pavo.read(6,1);
        expect(link.send(read) && g.dest==rx && g.type==(useResponse?2:1));
        expect(g.sent.size()==1 && Arrays.equals(g.sent.get(0),read));
        link.onCharacteristicWrite(g,tx,0);
        link.onCharacteristicChanged(g,rx,read);
        expect(successes==0 && received==0);
        link.onCharacteristicWrite(g,rx,0);
        byte[] response=Pavo.reply(6,1,50);
        if(Build.VERSION.SDK_INT>=33)link.onCharacteristicChanged(g,tx,response);
        else {tx.setValue(response);link.onCharacteristicChanged(g,tx);}
        response[0]=0;
        expect(Pavo.decode(sample,6,1)==50 && received==1 && successes==1);
        expect(link.send(Pavo.write(7,1,36)));
        expect(g.sent.size()==2 && g.dest==rx && Pavo.word(g.sent.get(1),9)==36);
        link.onConnectionStateChange(g,0,0);
        expect(g.closed && g.disconnected && errors==1);
        link.onCharacteristicChanged(g,tx,Pavo.reply(8,1,20));
        link.onCharacteristicWrite(g,rx,0);
        expect(received==1 && successes==1 && !link.send(read));
    }
    public static void main(String[] args) {
        for(int api:new int[]{26,30,31,33,35}) {
            Build.VERSION.SDK_INT=api;
            new GattTest(false).roundTrip(true);
            new GattTest(false).roundTrip(false);
            BluetoothGattCharacteristic dest=new BluetoothGattCharacteristic(Profiles.SNL_CONTROL,4);
            BluetoothGattService profile=new BluetoothGattService(Profiles.SNL,dest);
            GattTest unsupported=new GattTest(false);unsupported.setup(profile);unsupported.noCommands();
            GattTest look=new GattTest(true,true);look.setup(profile);look.noCommands();
            GattTest snl=new GattTest(false,true);snl.setup(profile);
            expect(snl.ready==1 && snl.link.sendOnly() && snl.g.sent.isEmpty());
            expect(!snl.link.send(Pavo.read(6,1)));
            expect(snl.link.send(Profiles.snlFrame(Pavo.DIM,25)) && snl.g.dest==dest);
            snl.link.onCharacteristicWrite(snl.g,dest,0);
            expect(snl.successes==1);
            GattTest inspect=new GattTest(true);inspect.setup();inspect.noCommands();
            GattTest mesh=new GattTest(false);mesh.setup(new BluetoothGattService(Pavo.PROXY));mesh.noCommands();
            expect(mesh.lastError.contains("Mesh"));
            GattTest incomplete=new GattTest(false);incomplete.tx.descriptor=null;incomplete.setup();incomplete.noCommands();
            GattTest props=new GattTest(false);props.rx.props=2;props.setup();props.noCommands();
            GattTest badSubscription=new GattTest(false);badSubscription.setup();
            badSubscription.link.onDescriptorWrite(badSubscription.g,badSubscription.d,133);
            expect(badSubscription.g.closed && badSubscription.ready==0 && badSubscription.g.sent.isEmpty());
            GattTest timeout=new GattTest(false);timeout.handler.timers.get(0).run();timeout.noCommands();
        }
        System.out.println("PASS: simulated GATT, old and new Android API calls, diagnostic-only, Mesh, disconnect, timeout");
        System.out.println("OK: "+checks+" GATT checks (fakes)");
    }
}
