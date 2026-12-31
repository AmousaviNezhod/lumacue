package studio.lumacue;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.location.LocationManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

@SuppressLint("MissingPermission")
public final class MainActivity extends Ui implements UartLink.Events, ControlSession.Host {
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ArrayDeque<String> traces=new ArrayDeque<>();
    private final Map<String,Fixture> fixtures=new LinkedHashMap<>();
    private BluetoothLeScanner scanner;
    private ScanCallback scan;
    private LinearLayout results;
    private TextView scanStatus, scanButton, filterButton;
    private boolean all, home, demo, active;
    private String selected="";
    private String query="";
    private int demoKind;
    private boolean scanVisible;
    private final Map<String,LinearLayout> cards=new HashMap<>();
    private UartLink link;
    private ControlSession session;
    private Console console;
    private int fakeDim, fakeCct;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        install();
        landing();
    }
    private void landing() {
        release();
        home=true; fixtures.clear(); cards.clear();
        reset();
        scanVisible=false;
        bar("Help",this::help);
        LinearLayout c=card(16);
        TextView label=center("BLUETOOTH   /   LIGHTING",11,GOLD,true);
        label.setLetterSpacing(.15f);
        add(c,label,4);
        add(c,new Artwork(this,Artwork.RIG),8,169);
        add(c,center("Light control",26,WHITE,true),2);
        add(c,center("Find nearby fixtures and adjust compatible lights in real time.",14,MUTED,false),5);
        add(page,c,12);
        LinearLayout find=row();
        find.setGravity(Gravity.CENTER);
        find.setBackground(press(GOLD,16,0));
        find.setFocusable(true);
        find.setContentDescription("Scan for lights");
        cell(find,new Artwork(this,Artwork.BT),23,26,0);
        cell(find,center("Scan for lights",16,BG,true),WRAP,WRAP,8);
        find.setOnClickListener(v->startSearch());
        add(page,find,18,56);
        add(page,button("Try demo lights",LIGHT,this::chooseDemo),10);
        add(page,center("Power on your fixtures and disconnect other lighting apps before scanning.",13,MUTED,false),16);
        add(page,link("Connection report",this::report),6);
    }
    private void chooseDemo() {
        new AlertDialog.Builder(this).setTitle("Choose a virtual fixture")
            .setItems(new String[]{"Key  /  Bi-color spot","Fill  /  Soft panel","Rim  /  LED tube","Daylight  /  Dimmer only"},
                (d,i)->simulate(i)).setNegativeButton("Cancel",null).show();
    }
    private void help() {
        dialog("Using LumaCue",
                "Scan with Bluetooth on. Android 8–11 also requires Location. All advertising devices reported by Android are shown, including unnamed devices. Name matches are only hints.\n\n"
                +"Choose your fixture. Inspect lists services without a control command. Connect checks for compatible channels. Mesh lights are inspection only.\n\n"
                +"Live sends changes as you drag. Select a fade duration before dragging to start a timed fade on release. The white dot marks the last value reported by the light. Use CCT mode on the fixture for temperature control.\n\n"
                +"Legacy SNL controls are send-only. Check output on the light. Leaving the app disconnects and stops further fade steps. Lights keep their last output.\n\nLumaCue 0.2.0  •  Experimental, offline");
    }
    private void dialog(String title,String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK",null).show();
    }
    private void issue(String message) {
        release();
        reset();
        bar("Home",this::landing);
        section("Connection status",message);
        if(!fixtures.isEmpty()) add(page,button("Back to devices",LIGHT,this::returnToList),18);
        add(page,button("Scan again",GOLD,this::startSearch),24);
        add(page,button("Connection report",LIGHT,this::report),10);
        add(page,link("Connection help",this::help),8);
    }
    @Override public void trace(String line) {
        if (traces.size()>=160) traces.removeFirst();
        traces.add(line);
    }
    private void report() {
        StringBuilder b=new StringBuilder("LumaCue 0.2.0 / Android API ").append(Build.VERSION.SDK_INT).append('\n');
        if (traces.isEmpty()) b.append("No connection activity yet.");
        for(String t:traces) b.append(t).append('\n');
        String content=b.toString();
        TextView log=latin(content,12,WHITE,false);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        log.setPadding(dp(18),dp(10),dp(18),dp(12));
        ScrollView sv=new ScrollView(this);
        sv.addView(log);
        new AlertDialog.Builder(this).setTitle("Connection report").setView(sv)
            .setPositiveButton("Close",null).setNeutralButton("Copy report",(d,w)->{
                ClipboardManager cm=getSystemService(ClipboardManager.class);
                cm.setPrimaryClip(ClipData.newPlainText("LumaCue",content));
                if (Build.VERSION.SDK_INT<33) toast("Copied");
            }).show();
    }
    private void release() {
        home=false;
        stopScan();
        scanVisible=false;
        if (session!=null) session.close();
        session=null;
        if (link!=null) link.close();
        link=null;
        console=null;
        demo=false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    @Override public void onBackPressed() {
        if (!home && !scanVisible && !fixtures.isEmpty()) returnToList(); else if (!home) landing(); else super.onBackPressed();
    }
    @Override protected void onStart() { super.onStart(); active=true; }
    @Override protected void onStop() {
        active=false;
        if (link!=null || session!=null) {
            trace("Session stopped: app backgrounded");
            landing();
        } else if (scan!=null) {
            stopScan();
            drawResults();
        }
        super.onStop();
    }
    @Override protected void onDestroy() {
        release();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
    private String[] required() {
        return Build.VERSION.SDK_INT>=31 ? new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }
    private boolean granted() {
        for (String p:required()) if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED) return false;
        return true;
    }
    private void startSearch() {
        if(!active) return;
        landing();
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            issue("BLE is unavailable on this device. You can still try demo lights.");
            return;
        }
        if (!granted()) { requestPermissions(required(),10); return; }
        try {
            BluetoothManager manager=getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
            if(adapter==null) { issue("Bluetooth is unavailable."); return; }
            if(!adapter.isEnabled()) { startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),11); return; }
            if (Build.VERSION.SDK_INT<31) {
                LocationManager m=getSystemService(LocationManager.class);
                boolean on=Build.VERSION.SDK_INT>=28 ? m.isLocationEnabled()
                        : Settings.Secure.getInt(getContentResolver(),Settings.Secure.LOCATION_MODE,0)!=0;
                if (!on) {
                    new AlertDialog.Builder(this).setMessage("Turn on Location to scan for BLE devices on this version of Android, then scan again.")
                        .setPositiveButton("Settings",(d,w)->startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                        .setNegativeButton("Cancel",null).show();
                    return;
                }
            }
            scanner=adapter.getBluetoothLeScanner();
            if(scanner==null) { issue("Bluetooth scanning is unavailable."); return; }
            scanPage();
        } catch (RuntimeException e) {
            trace("Scan error " + e.getClass().getSimpleName());
            issue("Check Bluetooth permissions and try again.");
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] grants) {
        super.onRequestPermissionsResult(code,perms,grants);
        if(code!=10) return;
        if(granted()) main.post(this::startSearch);
        else new AlertDialog.Builder(this).setMessage("Allow Bluetooth access in app settings to find and control lights.")
            .setNegativeButton("Later",null).setPositiveButton("Settings",(d,w)->startActivity(
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==11 && result==RESULT_OK) main.post(this::startSearch);
    }
    private static final class Fixture {
        final BluetoothDevice device;
        final String suffix,key;
        String name="";
        boolean uart, mesh, nw, connectable;
        String hint(){ return Profiles.hint(name,uart,mesh,nw); }
        int rssi;
        Fixture(BluetoothDevice d) {
            device=d;
            String address=d.getAddress(); key=address;
            suffix=address.substring(Math.max(0,address.length()-5));
        }
        void update(ScanResult r) {
            ScanRecord record=r.getScanRecord();
            String ad=record==null?null:record.getDeviceName();
            if(ad==null && name.isEmpty()) ad=device.getName();
            if(ad!=null) {
                name=ad.replaceAll("[\\p{Cc}\\p{Cf}]","").trim();
            }
            if(record!=null && record.getServiceUuids()!=null) for(ParcelUuid id:record.getServiceUuids()) {
                uart|=Pavo.SERVICE.equals(id.getUuid());
                nw|=Profiles.SNL.equals(id.getUuid());
                mesh|=Pavo.PROVISION.equals(id.getUuid())||Pavo.PROXY.equals(id.getUuid());
            }
            rssi=r.getRssi();
            connectable|=r.isConnectable();
        }
        String title() { return name.isEmpty()?"Unnamed BLE":name; }
    }
    private final Runnable redraw=()->{ if(scan!=null) drawResults(); };
    private void returnToList() {
        release();
        listLayout();
        drawResults();
    }
    private void listLayout(){
        home=false;
        scanVisible=true;
        reset(); bar("Home",this::landing);
        section("Nearby devices","All BLE devices are shown. Select only your own light.");
        EditText search=new EditText(this);
        search.setHint("Search name or address ending");
        search.setSingleLine(true);
        search.setTextColor(WHITE);
        search.setHintTextColor(MUTED);
        search.setTextSize(14);
        search.setBackground(shape(CARD,14,RULE));
        search.setPadding(dp(14),dp(10),dp(14),dp(10));
        search.setText(query); search.setSelection(query.length());
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence x,int a,int b,int c){}
            public void onTextChanged(CharSequence x,int a,int b,int c){}
            public void afterTextChanged(android.text.Editable x){query=x.toString();drawResults();}
        });
        add(page,search,14,48);
        scanStatus=text("",13,GOLD,true);
        add(page,scanStatus,10);
        LinearLayout row=row();
        filterButton=button("",LIGHT,()->{ all=!all; drawResults(); });
        scanButton=button("",LIGHT,()->{
            if(scan!=null){stopScan();drawResults();}else startSearch();
        });
        cell(row,filterButton,0,WRAP,0); cell(row,scanButton,0,WRAP,8);
        add(page,row,10);
        cards.clear();
        results=column(0);
        add(page,results,8);
        add(page,link("Connection report",this::report),12);
    }
    private void scanPage() {
        all=true; query="";
        traces.clear();
        trace("Scan / BLE");
        listLayout();
        scan=new ScanCallback(){
            @Override public void onScanResult(int type,ScanResult r) {
                main.post(()->{ if(scan==this) found(r); });
            }
            @Override public void onBatchScanResults(List<ScanResult> items) {
                main.post(()->{ if(scan==this) for(ScanResult r:items) found(r); });
            }
            @Override public void onScanFailed(int code) {
                main.post(()->{
                    if(scan!=this) return;
                    trace("Scan failed / "+code);
                    issue("Could not scan. Wait 30 seconds and try again. Error "+code);
                });
            }
        };
        ScanCallback current=scan;
        drawResults();
        scanner.startScan(null,new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),scan);
        main.postDelayed(()->{ if(current==scan) { stopScan(); drawResults(); } },15000);
    }
    private boolean redrawPending;
    private void found(ScanResult r) {
        try {
            BluetoothDevice d=r.getDevice();
            String address=d.getAddress();
            Fixture f=fixtures.get(address);
            if(f==null) {
                fixtures.put(address,f=new Fixture(d));
            }
            f.update(r);
            if(!redrawPending) { redrawPending=true; main.postDelayed(redraw,450); }
        } catch(SecurityException e) { issue("Check Bluetooth permissions."); }
    }
    private void drawResults() {
        redrawPending=false;
        boolean running=scan!=null;
        filterButton.setText(all?"Likely lights only":"Show all BLE");
        scanButton.setText(running?"Stop scan":"Scan again");
        String q=query.toLowerCase(Locale.ROOT).trim();
        ArrayList<Fixture> visible=new ArrayList<>();
        for(Fixture f:fixtures.values()) {
            if(!all && f.hint().isEmpty())continue;
            if((f.title()+" "+f.suffix+" "+f.hint()).toLowerCase(Locale.ROOT).contains(q)
                    || f.suffix.replace(":","").toLowerCase(Locale.ROOT).contains(q))visible.add(f);
        }
        // Stable ordering while scanning prevents nearby devices swapping places during a tap.
        visible.sort(Comparator.comparingInt(f->f.uart?0:!f.hint().isEmpty()?1:2));
        int pos=0;
        for(Fixture f:visible) {
            LinearLayout box=cards.get(f.key);
            if(box==null){
                box=column(14);
                cards.put(f.key,box);
                box.setBackground(press(CARD,17,RULE));
                TextView label=latin("",16,WHITE,true);
                label.setMaxLines(2);
                add(box,label,0);
                add(box,latin("",13,MUTED,false),4);
                add(box,latin("",13,GOLD,true),5);
                box.setOnClickListener(v->select(f));
            }
            ((TextView)box.getChildAt(0)).setText(f.title());
            ((TextView)box.getChildAt(1)).setText(f.rssi+" dBm     /     …"+f.suffix);
            String kind=f.hint().isEmpty()?"Other BLE":f.hint();
            ((TextView)box.getChildAt(2)).setText(kind+(f.connectable?"   ›":"   ·   Broadcast only"));
            box.setEnabled(f.connectable);
            box.setFocusable(f.connectable);
            box.setAlpha(f.connectable?1:.64f);
            if(results.getChildAt(pos)!=box) {
                if(box.getParent()!=null) results.removeView(box);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH,WRAP);
                lp.topMargin=dp(8); results.addView(box,pos,lp);
            }
            pos++;
        }
        if(results.getChildCount()>pos)results.removeViews(pos,results.getChildCount()-pos);
        scanStatus.setText((running?"Scanning…":"Scan stopped")+"    /    "+pos+" of "+fixtures.size()+" devices");
        if(pos==0) add(results,center(running?"Move close to your light.":"No matches. Check the filter, turn on Bluetooth and scan again.",14,MUTED,false),24);
    }
    private void stopScan() {
        main.removeCallbacks(redraw);
        redrawPending=false;
        ScanCallback old=scan;
        scan=null;
        if(old!=null && scanner!=null) {
            try { scanner.stopScan(old); } catch(RuntimeException ignored) { }
            trace("Scan done / "+fixtures.size()+" device(s)");
        }
        scanner=null;
    }
    private void select(Fixture f) {
        stopScan(); drawResults();
        String detail=Profiles.legacy(f.name)?
                "Legacy SNL candidate. Changes send immediately without readback. Confirm the model and watch the light.":
                "Connect checks for a compatible control profile. The live slider sends changes immediately. Inspect only lists Bluetooth services.";
        new AlertDialog.Builder(this).setTitle(f.title()+"   …"+f.suffix)
                .setMessage(detail)
                .setPositiveButton("Connect",(d,w)->connect(f,false))
                .setNeutralButton("Inspect",(d,w)->connect(f,true))
                .setNegativeButton("Cancel",null).show();
    }
    private void connect(Fixture f,boolean inspect) {
        if(!active) return;
        release();
        selected=f.title()+"  ·  "+f.suffix;
        trace((inspect?"Inspect":"Connect")+" / "+(f.hint().isEmpty()?"BLE":f.hint())+" / "+f.rssi+" dBm");
        progress("Connecting to "+f.title()+"…");
        link=new UartLink(main,this,inspect,Profiles.legacy(f.name));
        link.open(this,f.device);
    }
    private void simulate(int kind) {
        release();
        traces.clear();
        trace("SIMULATION / local only");
        demoKind=kind;
        selected=new String[]{"Key · Bi-color spot","Fill · Soft panel","Rim · LED tube","Daylight · Spot"}[kind];
        fakeDim=new int[]{42,26,65,57}[kind];
        fakeCct=new int[]{4400,5600,3200,5600}[kind];
        demo=true;
        available();
    }
    @Override public void available() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        session=new ControlSession(this,(int)(now()%255),!demo && link.sendOnly());
        console=new Console(this,session,demo,selected,demo && demoKind==3,this::onBackPressed,this::report);
        session.read(Pavo.DIM);
    }
    @Override public void ended(String message) { trace(message); issue(message); }
    @Override public void lost(String reason) { ended(reason); }
    @Override public void incoming(byte[] bytes) { if(session!=null)session.receive(bytes); }
    @Override public void written(boolean success) { if(session!=null)session.written(success); }
    @Override public void changed() { if(console!=null)console.render(); }
    @Override public long now(){ return SystemClock.elapsedRealtime(); }
    @Override public void after(long delay,Runnable task){ main.postDelayed(task,delay); }
    @Override public boolean send(byte[] data) {
        if(!demo) return link!=null && link.send(data);
        final ControlSession owner=session;
        main.postDelayed(()->{
            if(owner!=session || !demo) return;
            int param=data[8]&255;
            if(data[6]==32) {
                if(param==Pavo.DIM) fakeDim=Pavo.word(data,9); else fakeCct=Pavo.word(data,9);
            }
            owner.written(true);
            if(data[6]==1) {
                byte[] response=Pavo.reply(data[5]&255,param,param==Pavo.DIM?fakeDim:fakeCct);
                main.postDelayed(()->{ if(owner==session) owner.receive(response); },70);
            }
        },30);
        return true;
    }
}
