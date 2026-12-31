package studio.lumacue;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.Locale;

abstract class Ui extends Activity {
    static final int BG=0xff0e1014, CARD=0xff191c22, LIGHT=0xff252930, RULE=0xff31353e;
    static final int WHITE=0xfff6f7fa, MUTED=0xffadb4c1, GOLD=0xffffcc69, GREEN=0xff82e3bf, RED=0xffffa793;
    static final int MATCH=-1, WRAP=-2;
    private ScrollView scroll;
    LinearLayout page;

    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    static String fa(int n) {
        String s=Integer.toString(n);
        StringBuilder out=new StringBuilder();
        for(char c:s.toCharArray()) out.append(c>='0'&&c<='9' ? (char)('۰'+c-'0') : c);
        return out.toString();
    }
    void install() {
        scroll=new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        scroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            scroll.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(a.left,a.top,a.right,a.bottom);
                return insets;
            });
        }
        page=column(0);
        page.setPadding(dp(18),dp(12),dp(18),dp(24));
        scroll.addView(page,new FrameLayout.LayoutParams(MATCH,WRAP));
        setContentView(scroll);
    }
    void reset() {
        page.removeAllViews();
        scroll.scrollTo(0,0);
        scroll.post(()->scroll.scrollTo(0,0));
    }
    LinearLayout column(int padding) {
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setPadding(dp(padding),dp(padding),dp(padding),dp(padding));
        return l;
    }
    LinearLayout card(int pad) {
        LinearLayout l=column(pad);
        l.setBackground(shape(CARD,22,RULE));
        return l;
    }
    LinearLayout row() {
        LinearLayout r=new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }
    void add(LinearLayout parent, View v, int top) { add(parent,v,top,WRAP); }
    void add(LinearLayout parent, View v, int top, int height) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(MATCH,height<0?height:dp(height));
        p.topMargin=dp(top);
        parent.addView(v,p);
    }
    void cell(LinearLayout parent, View v, int width, int height, int left) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width<0?width:dp(width),height<0?height:dp(height),width==0?1:0);
        p.leftMargin=dp(left); parent.addView(v,p);
    }
    GradientDrawable shape(int color,int corner,int line) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(corner));
        if(line!=0)g.setStroke(dp(1),line);
        return g;
    }
    Drawable press(int color,int radius,int line) {
        return new RippleDrawable(ColorStateList.valueOf(color==GOLD ? 0x25131313 : 0x24ffffff),
                shape(color,radius,line),shape(WHITE,radius,0));
    }
    TextView text(String value, int sp, int color, boolean bold) {
        TextView t=new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        t.setLineSpacing(dp(2),1.04f);
        t.setTextLocale(new Locale("fa"));
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        t.setText(value);
        return t;
    }
    TextView latin(String value,int sp,int color,boolean bold) {
        TextView t=text(value,sp,color,bold);
        t.setTextDirection(View.TEXT_DIRECTION_LTR);
        t.setTextLocale(Locale.US);
        t.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        return t;
    }
    TextView center(String value,int sp,int color,boolean bold) {
        TextView t=text(value,sp,color,bold);
        t.setGravity(Gravity.CENTER); return t;
    }
    void styleButton(TextView t,int color) {
        t.setBackground(press(color,15,color==BG?RULE:0));
        t.setTextColor(color==GOLD ? BG : WHITE);
    }
    TextView button(String title,int color,Runnable click) {
        TextView t=center(title,15,WHITE,true);
        t.setMinHeight(dp(50));
        t.setPadding(dp(9),dp(6),dp(9),dp(6));
        t.setFocusable(true);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v,info);
                info.setClassName(Button.class.getName());
            }
        });
        styleButton(t,color);
        t.setOnClickListener(v->click.run());
        return t;
    }
    TextView link(String title,Runnable run) {
        TextView t=button(title,0,run);
        t.setTextColor(MUTED);
        t.setTextSize(13);
        t.setMinHeight(dp(46));
        return t;
    }
    void enable(View v,boolean yes) {
        v.setEnabled(yes);
        v.setAlpha(yes?1:.4f);
    }
    void bar(String action,Runnable run) {
        LinearLayout row=row();
        cell(row,new Artwork(this,Artwork.MARK),27,28,0);
        cell(row,latin("LumaCue",21,WHITE,true),0,WRAP,9);
        cell(row,link(action,run),WRAP,WRAP,4);
        add(page,row,0);
    }
    void section(String title,String subtitle) {
        add(page,text(title,23,WHITE,true),16);
        add(page,text(subtitle,14,MUTED,false),5);
    }
    public void progress(String message) {
        reset();
        bar("بازگشت",this::onBackPressed);
        LinearLayout c=card(22);
        ProgressBar ring=new ProgressBar(this);
        add(c,ring,12,42);
        add(c,center(message,16,WHITE,true),20);
        add(page,c,24);
        add(page,button("انصراف",LIGHT,this::onBackPressed),14);
    }
    void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); }
}
