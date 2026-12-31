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
        home=true;
        reset();
        bar("راهنما",this::help);
        LinearLayout c=card(16);
        add(c,new Artwork(this,Artwork.TUBE),0,166);
        TextView name=latin("PavoTube II 6C",23,WHITE,true);
        name.setGravity(Gravity.CENTER);
        add(c,name,6);
        TextView label=latin("NANLITE    /    BLE  UART",11,GOLD,true);
        label.setLetterSpacing(.13f); label.setGravity(Gravity.CENTER);
        add(c,label,3);
        add(c,center("کنترل شدت و دمای رنگ با بلوتوث گوشی",14,MUTED,false),13);
        add(page,c,14);
        LinearLayout find=row();
        find.setGravity(Gravity.CENTER);
        find.setBackground(press(GOLD,16,0));
        find.setFocusable(true);
        find.setClickable(true);
        find.setContentDescription("جست‌وجوی نور");
        cell(find,new Artwork(this,Artwork.BT),23,26,0);
        cell(find,center("جست‌وجوی نور",16,BG,true),WRAP,WRAP,8);
        find.setOnClickListener(v->startSearch());
        add(page,find,19,56);
        add(page,button("امتحان با چراغ مجازی",LIGHT,this::simulate),10);
        add(page,center("پیش از جست‌وجو، چراغ را روشن کن و اتصال آن به برنامه‌های دیگر را ببند.",13,MUTED,false),16);
        add(page,link("گزارش اتصال",this::report),6);
    }
    private void help() {
        dialog("راهنمای اتصال",
                "۱. چراغ را روشن کن. بلوتوث چراغ و گوشی باید روشن باشد. اتصال NANLINK را قطع کن.\n\n"
                +"۲. «جست‌وجوی نور» را بزن و مجوز دستگاه‌های نزدیک را بده. در اندروید ۸ تا ۱۱ مجوز مکان و روشن بودن مکان برای جست‌وجو لازم است.\n\n"
                +"۳. نام چراغ ممکن است با NL دیده شود. اگر در فهرست نیست، همهٔ دستگاه‌ها را ببین. فقط چراغ خودت را انتخاب کن.\n\n"
                +"۴. برای PavoTube II 6C پروفایل UART را امتحان کن. ابتدا فقط شدت خوانده می‌شود. بدون پاسخ معتبر، تغییری اعمال نمی‌شود.\n\n"
                +"۵. برای مدل‌های دیگر «فقط بررسی» را بزن. برای چراغ‌های Mesh فعلاً فقط گزارش سازگاری داریم.\n\n"
                +"برنامه مستقل و آزمایشی است. خروج از صفحهٔ کنترل یا رفتن برنامه به پس‌زمینه، اتصال و فید را متوقف می‌کند. روشنایی به مقدار قبلی برنمی‌گردد.\n\nنسخه ۰٫۱  •  بدون دسترسی به اینترنت");
    }
    private void dialog(String title,String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("باشه",null).show();
    }
    private void issue(String message) {
        release();
        home=false;
        reset();
        bar("خانه",this::landing);
        section("وضعیت اتصال",message);
        add(page,button("جست‌وجوی دوباره",GOLD,this::startSearch),24);
        add(page,button("گزارش اتصال",LIGHT,this::report),10);
        add(page,link("راهنمای اتصال",this::help),8);
    }
    @Override public void trace(String line) {
        if (traces.size()>=160) traces.removeFirst();
        traces.add(line);
    }
    private void report() {
        StringBuilder b=new StringBuilder("LumaCue 0.1.0 / Android API ").append(Build.VERSION.SDK_INT).append('\n');
        if (traces.isEmpty()) b.append("هنوز ارتباطی ثبت نشده است.");
        for(String t:traces) b.append(t).append('\n');
        String content=b.toString();
        TextView log=latin(content,12,WHITE,false);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        log.setPadding(dp(18),dp(10),dp(18),dp(12));
        ScrollView sv=new ScrollView(this);
        sv.addView(log);
        new AlertDialog.Builder(this).setTitle("گزارش اتصال").setView(sv)
            .setPositiveButton("بستن",null).setNeutralButton("کپی گزارش",(d,w)->{
                ClipboardManager cm=getSystemService(ClipboardManager.class);
                cm.setPrimaryClip(ClipData.newPlainText("LumaCue",content));
                if (Build.VERSION.SDK_INT<33) toast("کپی شد");
            }).show();
    }
    private void release() {
        home=false;
        stopScan();
        fixtures.clear();
        if (session!=null) session.close();
        session=null;
        if (link!=null) link.close();
        link=null;
        console=null;
        demo=false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    @Override public void onBackPressed() {
        if (!home) landing(); else super.onBackPressed();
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
        release();
        landing();
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            issue("بلوتوث کم‌مصرف روی این دستگاه در دسترس نیست. حالت چراغ مجازی همچنان کار می‌کند.");
            return;
        }
        if (!granted()) { requestPermissions(required(),10); return; }
        try {
            BluetoothManager manager=getSystemService(BluetoothManager.class);
            BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
            if(adapter==null) { issue("بلوتوث روی این دستگاه در دسترس نیست."); return; }
            if(!adapter.isEnabled()) { startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),11); return; }
            if (Build.VERSION.SDK_INT<31) {
                LocationManager m=getSystemService(LocationManager.class);
                boolean on=Build.VERSION.SDK_INT>=28 ? m.isLocationEnabled()
                        : Settings.Secure.getInt(getContentResolver(),Settings.Secure.LOCATION_MODE,0)!=0;
                if (!on) {
                    new AlertDialog.Builder(this).setMessage("در این نسخهٔ اندروید، مکان گوشی برای جست‌وجوی بلوتوث باید روشن باشد. پس از فعال‌سازی، دوباره جست‌وجو کن.")
                        .setPositiveButton("تنظیمات",(d,w)->startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                        .setNegativeButton("بستن",null).show();
                    return;
                }
            }
            scanner=adapter.getBluetoothLeScanner();
            if(scanner==null) { issue("جست‌وجوی بلوتوث فعلاً در دسترس نیست."); return; }
            scanPage();
        } catch (RuntimeException e) {
            trace("Scan error " + e.getClass().getSimpleName());
            issue("مجوز بلوتوث و روشن بودن آن را بررسی کن.");
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] grants) {
        super.onRequestPermissionsResult(code,perms,grants);
        if(code!=10) return;
        if(granted()) main.post(this::startSearch);
        else new AlertDialog.Builder(this).setMessage("برای پیدا کردن و کنترل چراغ، دسترسی بلوتوث لازم است. می‌توانی مجوزها را در تنظیمات برنامه فعال کنی.")
            .setNegativeButton("بعداً",null).setPositiveButton("تنظیمات",(d,w)->startActivity(
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==11 && result==RESULT_OK) main.post(this::startSearch);
    }
    private static final class Fixture {
        final BluetoothDevice device;
        final String suffix;
        String name="";
        boolean likely, uart, mesh, connectable;
        int rssi;
        Fixture(BluetoothDevice d) {
            device=d;
            String address=d.getAddress();
            suffix=address.substring(Math.max(0,address.length()-5));
        }
        void update(ScanResult r) {
            ScanRecord record=r.getScanRecord();
            String ad=record==null?null:record.getDeviceName();
            if(ad==null && name.isEmpty()) ad=device.getName();
            if(ad!=null) {
                name=ad.replaceAll("[\\p{Cc}\\p{Cf}]","").trim();
                String upper=name.toUpperCase(Locale.ROOT);
                likely|=upper.matches(".*(NANLITE|NANLINK|NANGUANG|PAVO|NANLUX|FORZA|ALIEN|NL[ 0-9_-]).*");
            }
            if(record!=null && record.getServiceUuids()!=null) for(ParcelUuid id:record.getServiceUuids()) {
                uart|=Pavo.SERVICE.equals(id.getUuid());
                mesh|=Pavo.PROVISION.equals(id.getUuid())||Pavo.PROXY.equals(id.getUuid());
            }
            rssi=r.getRssi();
            connectable=r.isConnectable();
        }
        String title() { return name.isEmpty()?"Unnamed BLE":name; }
    }
    private final Runnable redraw=()->{ if(scan!=null) drawResults(); };
    private void scanPage() {
        home=false; all=false;
        traces.clear();
        trace("Scan / BLE");
        reset(); bar("خانه",this::landing);
        section("نورهای نزدیک","نام چراغ ممکن است با NL شروع شود. اگر دستگاهت را نمی‌بینی، نمایش همه را بزن.");
        scanStatus=text("",14,GOLD,true);
        add(page,scanStatus,16);
        LinearLayout row=row();
        filterButton=button("نمایش همه",LIGHT,()->{ all=!all; drawResults(); });
        scanButton=button("توقف جست‌وجو",LIGHT,()->{
            if(scan!=null){stopScan();drawResults();}else startSearch();
        });
        cell(row,filterButton,0,WRAP,0); cell(row,scanButton,0,WRAP,8);
        add(page,row,12);
        results=column(0);
        add(page,results,8);
        add(page,link("گزارش اتصال",this::report),12);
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
                    issue("جست‌وجو انجام نشد. ۳۰ ثانیه صبر کن و دوباره امتحان کن. کد "+fa(code));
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
                if(fixtures.size()>=160) return;
                fixtures.put(address,f=new Fixture(d));
            }
            f.update(r);
            if(!redrawPending) { redrawPending=true; main.postDelayed(redraw,450); }
        } catch(SecurityException e) { issue("مجوز بلوتوث را دوباره بررسی کن."); }
    }
    private void drawResults() {
        redrawPending=false;
        boolean running=scan!=null;
        results.removeAllViews();
        filterButton.setText(all?"فقط گزینه‌های محتمل":"نمایش همه ("+fa(fixtures.size())+")");
        scanButton.setText(running?"توقف جست‌وجو":"جست‌وجوی دوباره");
        int count=0;
        for(Fixture f:fixtures.values()) {
            if(!all && !(f.likely||f.uart||f.mesh)) continue;
            count++;
            LinearLayout box=column(14);
            box.setBackground(press(CARD,17,RULE));
            TextView label=latin(f.title(),16,WHITE,true);
            label.setMaxLines(2);
            add(box,label,0);
            String kind=f.uart?"UART":f.mesh?"Mesh":f.likely?"Light ?":"BLE";
            add(box,latin(kind+"    /    "+f.rssi+" dBm    /    …"+f.suffix,13,MUTED,false),5);
            add(box,text(f.connectable?"انتخاب دستگاه":"اتصال در دسترس نیست",13,f.connectable?GOLD:MUTED,true),6);
            if(f.connectable) { box.setFocusable(true); box.setOnClickListener(v->select(f)); }
            add(results,box,8);
        }
        scanStatus.setText((running?"در حال جست‌وجو…     ":"پایان جست‌وجو     ")+fa(count)+" دستگاه در فهرست");
        if(count==0) add(results,center(running?"گوشی را به چراغ نزدیک کن.":"چیزی پیدا نشد. روشن بودن بلوتوث چراغ و قطع بودن اتصال قبلی را بررسی کن.",14,MUTED,false),28);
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
        new AlertDialog.Builder(this).setTitle(f.title()+"   …"+f.suffix)
                .setMessage("فقط چراغ خودت را انتخاب کن. اگر مدل چراغ PavoTube II 6C است، برای خواندن شدت «اتصال 6C» را بزن. برای مدل‌های دیگر، «فقط بررسی» فهرست سرویس‌ها را بدون ارسال فرمان می‌خواند.")
                .setPositiveButton("اتصال 6C",(d,w)->connect(f,false))
                .setNeutralButton("فقط بررسی",(d,w)->connect(f,true))
                .setNegativeButton("لغو",null).show();
    }
    private void connect(Fixture f,boolean inspect) {
        if(!active) return;
        release();
        trace(inspect?"Inspect only":"PavoTube II 6C / UART");
        progress("در حال اتصال به دستگاه…");
        link=new UartLink(main,this,inspect);
        link.open(this,f.device);
    }
    private void simulate() {
        release();
        traces.clear();
        trace("SIMULATION / local only");
        fakeDim=42; fakeCct=4400; demo=true;
        available();
    }
    @Override public void available() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        session=new ControlSession(this,(int)(now()%255));
        console=new Console(this,session,demo,this::landing,this::report);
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
