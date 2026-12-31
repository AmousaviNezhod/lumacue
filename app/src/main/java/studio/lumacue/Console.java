package studio.lumacue;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import static studio.lumacue.Ui.*;

/** The only path to a SET command is the explicit Apply button. */
final class Console {
    private final Ui ui;
    private final ControlSession s;
    private final Artwork meter;
    private final TextView dim, cct, down, up, number, readout, submit, refresh, tip;
    private final SeekBar slider;
    private final LinearLayout times;
    private final TextView[] chips=new TextView[4];
    private final int[] seconds={0,2,5,10};
    private int duration,goal;
    private boolean kelvin;
    private final boolean simulated;

    Console(Ui a,ControlSession session,boolean demo,Runnable leave,Runnable report) {
        ui=a; s=session; simulated=demo;
        a.reset();
        a.bar(demo?"خروج از تمرین":"قطع اتصال",leave);
        LinearLayout title=a.row();
        a.cell(title,a.latin("PavoTube II 6C",16,WHITE,true),0,WRAP,0);
        TextView badge=a.center(demo?"چراغ مجازی":"بلوتوث متصل",12,demo?GOLD:GREEN,true);
        badge.setPadding(a.dp(11),a.dp(5),a.dp(11),a.dp(5));
        badge.setBackground(a.shape(demo?0xff392f20:0xff17352f,15,0));
        a.cell(title,badge,WRAP,WRAP,4);
        a.add(a.page,title,8);
        LinearLayout modes=a.row();
        dim=a.button("شدت نور",GOLD,()->s.read(Pavo.DIM));
        cct=a.button("دمای رنگ",LIGHT,()->s.read(Pavo.CCT));
        a.cell(modes,cct,0,WRAP,0);
        a.cell(modes,dim,0,WRAP,8);
        a.add(a.page,modes,16);
        LinearLayout panel=a.card(14);
        FrameLayout gauge=new FrameLayout(a);
        meter=new Artwork(a,Artwork.METER);
        gauge.addView(meter,new FrameLayout.LayoutParams(MATCH,MATCH));
        number=a.latin("—",39,WHITE,true);
        number.setGravity(Gravity.CENTER);
        number.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        number.setPadding(0,a.dp(36),0,0);
        number.setAutoSizeTextTypeUniformWithConfiguration(22,39,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        gauge.addView(number,new FrameLayout.LayoutParams(MATCH,MATCH));
        a.add(panel,gauge,0,132);
        readout=a.center("",14,GREEN,true);
        readout.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        a.add(panel,readout,0);
        LinearLayout fader=a.row();
        down=a.button("−",LIGHT,()->adjust(-1));
        up=a.button("+",LIGHT,()->adjust(1));
        down.setTextSize(21); up.setTextSize(21);
        down.setContentDescription("کاهش مقدار");
        up.setContentDescription("افزایش مقدار");
        slider=new SeekBar(a);
        slider.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        slider.setSplitTrack(false);
        slider.setPadding(a.dp(17),0,a.dp(17),0);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean user) {
                if(user && s.canWrite()) { goal=kelvin ? 2700+progress*50 : progress; preview(); }
            }
        });
        a.cell(fader,down,48,48,0); a.cell(fader,slider,0,52,4); a.cell(fader,up,48,48,4);
        a.add(panel,fader,12);
        times=a.row();
        for(int i=0;i<chips.length;i++) {
            int n=seconds[i];
            TextView t=a.button(n==0?"فوری":fa(n)+" ثانیه",LIGHT,()->{duration=n;preview();});
            t.setTextSize(13); t.setMinHeight(a.dp(44)); t.setPadding(a.dp(2),a.dp(5),a.dp(2),a.dp(5));
            chips[i]=t;
            a.cell(times,t,0,WRAP,i==0?0:5);
        }
        a.add(panel,times,12);
        a.add(a.page,panel,12);
        submit=a.button("",GOLD,()->{
            if(s.canStop()) s.stop();
            else if(s.canWrite() && goal!=s.value()) s.apply(goal,kelvin?0:duration);
        });
        a.add(a.page,submit,14);
        tip=a.center("",13,MUTED,false);
        a.add(a.page,tip,10);
        LinearLayout bottom=a.row();
        refresh=a.link("خواندن دوباره",()->s.read(s.parameter()));
        a.cell(bottom,a.link("گزارش اتصال",report),0,WRAP,0); a.cell(bottom,refresh,0,WRAP,4);
        a.add(a.page,bottom,2);
    }
    private void adjust(int direction) {
        if(!s.canWrite())return;
        int n=kelvin?50:1;
        goal=Math.max(kelvin?2700:0,Math.min(kelvin?7500:100,goal+direction*n));
        slider.setProgress(kelvin ? Math.round((goal-2700)/50f):goal);
        preview();
    }
    private String unit(int v) { return kelvin ? fa(v)+" کلوین" : fa(v)+"٪"; }
    void render() {
        kelvin=s.parameter()==Pavo.CCT;
        ui.styleButton(dim,kelvin?LIGHT:GOLD); ui.styleButton(cct,kelvin?GOLD:LIGHT);
        ui.enable(dim,!s.busy());
        ui.enable(cct,!s.busy() && (kelvin||s.canWrite()));
        ui.enable(refresh,!s.busy());
        times.setVisibility(kelvin?View.GONE:View.VISIBLE);
        if(s.canWrite() || s.state()==ControlSession.State.READING || s.state()==ControlSession.State.UNKNOWN) {
            goal=s.value();
            slider.setMax(kelvin?96:100);
            slider.setProgress(goal<0?0:kelvin?Math.round((goal-2700)/50f):goal);
        }
        String v=unit(s.value());
        readout.setTextColor(s.canWrite()?GREEN:GOLD);
        switch(s.state()) {
            case READING: readout.setText("در انتظار پاسخ…");break;
            case WRITING: readout.setText("در حال ارسال…");break;
            case FADING: readout.setText(s.canStop()?"فید به "+unit(goal)+"   •   فرمان "+unit(s.sent()):"توقف فید…");break;
            case CHECKING: readout.setText("بررسی مقدار روی چراغ…");break;
            case READY: readout.setText((simulated?"مقدار مجازی    ":"پاسخ چراغ    ")+v);break;
            case DIFFERENT: readout.setTextColor(RED); readout.setText("مقدار متفاوت بود. پاسخ چراغ "+v);break;
            case UNKNOWN: readout.setTextColor(RED); readout.setText("پاسخ معتبر دریافت نشد");break;
            default: break;
        }
        for(View item:new View[]{down,up,slider}) ui.enable(item,s.canWrite());
        for(View chip:chips) ui.enable(chip,s.canWrite());
        preview();
    }
    private void preview() {
        int display=s.state()==ControlSession.State.FADING?s.sent():goal;
        number.setText(display<0?"—":display+(kelvin?" K":"%"));
        number.setContentDescription(display<0?"نامشخص":unit(display));
        meter.goal=display<0?(kelvin?2700:0):display;
        meter.actual=s.value(); meter.cct=kelvin; meter.invalidate();
        slider.setContentDescription((kelvin?"دمای رنگ":"شدت نور")+(goal<0?"":"، هدف "+unit(goal)));
        for(int i=0;i<chips.length;i++) {
            boolean chosen=duration==seconds[i];
            chips[i].setBackground(ui.press(chosen?0xff382f20:LIGHT,12,chosen?0xff9f7b3b:0));
            chips[i].setTextColor(chosen?GOLD:MUTED);
            chips[i].setSelected(chosen);
        }
        boolean pending=s.canWrite() && goal!=s.value();
        ui.enable(submit,pending||s.canStop());
        if(s.canStop()) submit.setText("توقف فید");
        else if(s.busy()) submit.setText("در حال اجرا…");
        else if(!pending) submit.setText(kelvin?"اعمال دمای رنگ":"اعمال شدت");
        else submit.setText((kelvin||duration==0?"اعمال ":"فید به ")+unit(goal));
        if(s.state()==ControlSession.State.UNKNOWN) tip.setText(kelvin?
                "حالت CCT را روی چراغ انتخاب کن و دوباره بخوان، یا به شدت نور برگرد.":
                "روشن بودن چراغ را بررسی کن و دوباره بخوان. تا دریافت پاسخ، کنترل غیرفعال است.");
        else if(kelvin) tip.setText(simulated?"فقط شبیه‌سازی است. دما با گام ۵۰ کلوین تنظیم می‌شود.":
                "ابتدا روی خود چراغ حالت CCT را انتخاب کن. برنامه حالت نور را عوض نمی‌کند.");
        else if(s.state()==ControlSession.State.FADING) tip.setText("عدد بزرگ، مقدار فرمان است. پس از پایان، مقدار چراغ خوانده می‌شود.");
        else tip.setText(simulated?"حالت تمرین است. هیچ فرمانی به بلوتوث نمی‌رود.":"نقطهٔ سفید مقدار خوانده‌شده است. تغییر با دکمهٔ اعمال یا فید شروع می‌شود.");
    }
}
