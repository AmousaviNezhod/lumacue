package studio.lumacue;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import static studio.lumacue.Ui.*;

/** Only user input changes the fixture. Programmatic slider refreshes never send. */
final class Console {
    private final Ui ui;
    private final ControlSession s;
    private final Artwork meter;
    private final TextView dim, cct, down, up, number, readout, stop, refresh, tip;
    private final SeekBar slider;
    private final LinearLayout times;
    private final TextView[] chips=new TextView[4];
    private final int[] seconds={0,2,5,10};
    private int duration,goal;
    private boolean kelvin, dragging, moved;
    private final boolean simulated;

    Console(Ui a,ControlSession session,boolean demo,String selected,boolean daylight,Runnable leave,Runnable report) {
        ui=a; s=session; simulated=demo;
        a.reset();
        a.bar(demo?"Exit demo":"Disconnect",leave);
        LinearLayout title=a.row();
        TextView name=a.latin(selected,16,WHITE,true);
        name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        a.cell(title,name,0,WRAP,0);
        TextView badge=a.center(demo?"DEMO":s.sendOnly()?"SEND ONLY":"BLE",12,demo?GOLD:GREEN,true);
        badge.setPadding(a.dp(11),a.dp(5),a.dp(11),a.dp(5));
        badge.setBackground(a.shape(demo?0xff392f20:0xff17352f,15,0));
        a.cell(title,badge,WRAP,WRAP,4);
        a.add(a.page,title,8);
        LinearLayout modes=a.row();
        dim=a.button("Intensity",GOLD,()->s.read(Pavo.DIM));
        cct=a.button("Temperature",LIGHT,()->s.read(Pavo.CCT));
        a.cell(modes,dim,0,WRAP,0);
        if(!daylight) a.cell(modes,cct,0,WRAP,8);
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
        down.setContentDescription("Decrease");
        up.setContentDescription("Increase");
        slider=new SeekBar(a);
        slider.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        slider.setSplitTrack(false);
        slider.setPadding(a.dp(17),0,a.dp(17),0);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar bar) {
                dragging=true;
                moved=false;
            }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                dragging=false;
                if(!s.interactive()) return;
                if(!moved && s.sendOnly() && goal<0) {
                    goal=min()+bar.getProgress()*step();
                    s.live(goal);
                } else if(moved && timed() && goal!=s.value()) s.apply(goal,duration);
                else render();
            }
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean user) {
                if(!user || !s.interactive()) return;
                moved=true;
                goal=min()+progress*step();
                preview();
                if(!timed()) s.live(goal);
                else if(!dragging && goal!=s.value()) s.apply(goal,duration);
            }
        });
        a.cell(fader,down,48,48,0); a.cell(fader,slider,0,52,4); a.cell(fader,up,48,48,4);
        a.add(panel,fader,12);
        times=a.row();
        for(int i=0;i<chips.length;i++) {
            int n=seconds[i];
            TextView t=a.button(n==0?"Live":n+" s",LIGHT,()->{duration=n;preview();});
            t.setTextSize(13); t.setMinHeight(a.dp(44)); t.setPadding(a.dp(2),a.dp(5),a.dp(2),a.dp(5));
            chips[i]=t;
            a.cell(times,t,0,WRAP,i==0?0:5);
        }
        a.add(panel,times,12);
        a.add(a.page,panel,12);
        stop=a.button("Stop fade",GOLD,s::stop);
        a.add(a.page,stop,14);
        tip=a.center("",13,MUTED,false);
        a.add(a.page,tip,13);
        LinearLayout bottom=a.row();
        refresh=a.link("Read again",()->s.read(s.parameter()));
        if(!s.sendOnly()) a.cell(bottom,refresh,0,WRAP,0);
        a.cell(bottom,a.link("Report",report),0,WRAP,4);
        a.add(a.page,bottom,2);
    }
    private int min(){ return kelvin ? (s.sendOnly()?3200:2700) : 0; }
    private int max(){ return kelvin ? (s.sendOnly()?5600:7500) : 100; }
    private int step(){ return kelvin ? (s.sendOnly()?100:50) : 1; }
    private boolean timed(){ return duration>0 && !kelvin && !s.sendOnly(); }
    private void adjust(int direction) {
        if(!s.interactive() || goal<0 || dragging)return;
        int n=Math.max(min(),Math.min(max(),goal+direction*step()));
        if(n==goal)return;
        goal=n;
        slider.setProgress(Math.round((goal-min())/(float)step()));
        preview();
        if(timed())s.apply(goal,duration); else s.live(goal);
    }
    private String unit(int v) { return v<0?"—":v+(kelvin?" K":"%"); }
    void render() {
        kelvin=s.parameter()==Pavo.CCT;
        ui.styleButton(dim,kelvin?LIGHT:GOLD); ui.styleButton(cct,kelvin?GOLD:LIGHT);
        ui.enable(dim,!s.busy());
        ui.enable(cct,!s.busy() && (kelvin||s.canWrite()));
        ui.enable(refresh,!s.busy());
        times.setVisibility(kelvin||s.sendOnly()?View.GONE:View.VISIBLE);
        if(!s.interactive())dragging=false;
        if(!dragging && (s.canWrite() || s.state()==ControlSession.State.READING || s.state()==ControlSession.State.UNKNOWN)) {
            goal=s.value();
            slider.setMax((max()-min())/step());
            slider.setProgress(goal<0?0:Math.round((goal-min())/(float)step()));
        }
        String v=unit(s.value());
        readout.setTextColor(s.canWrite()&&!s.sendOnly()?GREEN:GOLD);
        switch(s.state()) {
            case READING: readout.setText("Reading fixture…");break;
            case WRITING: readout.setText("Sending live…");break;
            case FADING: readout.setText(s.canStop()?"Fading to "+unit(goal):"Stopping…");break;
            case CHECKING: readout.setText("Checking output setting…");break;
            case READY: readout.setText(s.sendOnly()?(s.value()<0?"Choose a level":"Last sent   "+v):
                    (simulated?"Virtual light   ":"Fixture reports   ")+v);break;
            case DIFFERENT: readout.setTextColor(RED); readout.setText("Light returned "+v+" instead");break;
            case UNKNOWN: readout.setTextColor(RED); readout.setText("No valid response");break;
            default: break;
        }
        ui.enable(slider,s.interactive());
        for(View chip:chips)ui.enable(chip,s.canWrite());
        stop.setVisibility(s.canStop()?View.VISIBLE:View.GONE);
        preview();
    }
    private void preview() {
        int display=s.state()==ControlSession.State.FADING?s.sent():goal;
        number.setText(unit(display));
        ui.enable(down,s.interactive() && goal>min());
        ui.enable(up,s.interactive() && goal>=min() && goal<max());
        meter.goal=display<0?min():display;
        meter.actual=s.sendOnly()?-1:s.value(); meter.cct=kelvin;
        meter.low=min(); meter.high=max(); meter.invalidate();
        slider.setContentDescription((kelvin?"Color temperature":"Intensity")+(goal<0?"":", target "+unit(goal)));
        for(int i=0;i<chips.length;i++) {
            boolean chosen=duration==seconds[i];
            chips[i].setBackground(ui.press(chosen?0xff382f20:LIGHT,12,chosen?0xff9f7b3b:0));
            chips[i].setTextColor(chosen?GOLD:MUTED);
            chips[i].setSelected(chosen);
        }
        if(s.state()==ControlSession.State.UNKNOWN) tip.setText(kelvin?
                "Choose CCT on the fixture and retry, or switch back to intensity.":
                "Check fixture power or try another device. Controls stay off until a valid reply.");
        else if(s.sendOnly())tip.setText("SNL sends changes immediately. Verify the level on the light. No readback.");
        else if(kelvin)tip.setText(simulated?"Live temperature control · Demo only":"Set the fixture to CCT mode. Changes are live.");
        else if(s.state()==ControlSession.State.FADING)tip.setText("Keep this screen open until the fade finishes.");
        else if(timed())tip.setText("Release the slider to start a "+duration+" second fade.");
        else tip.setText(simulated?"Move the slider to try live control. No Bluetooth commands are sent.":"Live control is on. The white dot marks the last reading.");
    }
}
