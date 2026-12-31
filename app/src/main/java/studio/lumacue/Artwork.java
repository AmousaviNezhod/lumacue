package studio.lumacue;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Resolution-independent lamp, wordmark symbol and dimmer scales. */
final class Artwork extends View {
    static final int MARK = 0, RIG = 1, METER = 2, BT = 3;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int kind;
    int low=0, high=100;
    int goal = 40, actual = -1;
    boolean cct;
    Artwork(Context ctx, int type) {
        super(ctx);
        kind = type;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void stroke(float width, int color) {
        p.setShader(null);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
    }
    private void fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(color);
    }
    private float fraction(int v) { return (v-low)/(float)(high-low); }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w=getWidth(), h=getHeight();
        c.save();
        c.translate(w/2,h/2);
        if (kind==MARK || kind==BT) {
            float s=Math.min(w,h)/32f;
            c.scale(s,s);
            if (kind==MARK) {
                stroke(3.2f,0xffffcc69);
                for (int i=-2; i<=2; i++) {
                    int arm=13-Math.abs(i)*4;
                    c.drawLine(i*6,-arm,i*6,arm,p);
                }
            } else {
                stroke(2.2f,0xff19150f);
                Path path = new Path();
                path.moveTo(-9,-7); path.lineTo(7,6); path.lineTo(-1,13);
                path.lineTo(-1,-13); path.lineTo(7,-6); path.lineTo(-9,7);
                c.drawPath(path,p);
            }
        } else if (kind==RIG) {
            float scale=Math.min(w/315,h/166);
            c.scale(scale,scale);
            stroke(.55f,0x10ffffff);
            for (int i=-9;i<=9;i++) c.drawLine(i*20,-78,i*20,78,p);
            for (int i=-4;i<=4;i++) c.drawLine(-180,i*20,180,i*20,p);
            stroke(.7f,0x30ffffff);
            for (int i : new int[]{-1,1}) for(int j:new int[]{-1,1}) {
                c.drawLine(i*140-3,j*60,i*140+3,j*60,p);
                c.drawLine(i*140,j*60-3,i*140,j*60+3,p);
            }
            // A soft panel, Fresnel head and a vertical tube.
            for(int i=0;i<3;i++){
                c.save();
                c.translate(new int[]{-91,9,106}[i],i==0?-1:0);
                int color=new int[]{0xffa4d5ff,0xffffbf58,0xffff8345}[i];
                int r=i==1?85:63;
                fill(0xffffffff);
                p.setShader(new RadialGradient(0,-6,r,new int[]{color,(color&0xffffff)|0x48000000,0x00191c22},null,Shader.TileMode.CLAMP));
                c.drawCircle(0,-6,r,p);
                stroke(3,0xff818491);
                c.drawLine(0,29,0,64,p);
                c.drawLine(-10,64,10,64,p);
                stroke(2,0xffb4b8bd);
                if(i==0){
                    c.drawRoundRect(-39,-17,39,29,8,8,p);
                    fill(0xff303745); c.drawRoundRect(-35,-43,35,13,6,6,p);
                    fill(color);
                    p.setShader(new LinearGradient(-30,-35,26,13,0xffedf9ff,color,Shader.TileMode.CLAMP));
                    c.drawRoundRect(-31,-39,31,9,3,3,p);
                    stroke(.65f,0x32004d77);
                    for(int t=-25;t<31;t+=6)c.drawLine(t,-39,t,9,p);
                    for(int t=-33;t<8;t+=6)c.drawLine(-31,t,31,t,p);
                }else if(i==1){
                    c.drawRoundRect(-46,-17,46,39,11,11,p);
                    fill(0xff23242a); c.drawCircle(0,-12,43,p);
                    stroke(2,0xff686969);c.drawCircle(0,-12,41,p);
                    fill(color);p.setShader(new RadialGradient(0,-12,36,0xffffffe9,color,Shader.TileMode.CLAMP));
                    c.drawCircle(0,-12,35,p);
                    stroke(1,0x55ff9c23);
                    for(int t=8;t<35;t+=5)c.drawCircle(0,-12,t,p);
                }else{
                    fill(0xff393c47);c.drawRoundRect(-9,-66,9,45,4,4,p);
                    fill(color);p.setShader(new LinearGradient(-8,0,9,0,new int[]{color,0xfffff4d7,color},null,Shader.TileMode.CLAMP));
                    c.drawRoundRect(-8,-55,8,34,3,3,p);
                }
                c.restore();
            }
        } else {
            float s=Math.min(w/264,h/138);
            c.scale(s,s);
            c.translate(0,51);
            int tint=cct?Color.rgb((int)(255-65*fraction(goal)),(int)(166+55*fraction(goal)),
                    (int)(83+172*fraction(goal))):0xffffcc69;
            float f=Math.max(0,Math.min(1,fraction(goal)));
            fill(0xffffffff);
            p.setShader(new RadialGradient(0,-20,119,new int[]{(tint&0x00ffffff)|0x2a000000,0x00161920},null,Shader.TileMode.CLAMP));
            c.drawCircle(0,-18,119,p);
            RectF arc=new RectF(-98,-98,98,98);
            stroke(5.5f,0xff34373e); c.drawArc(arc,180,180,false,p);
            stroke(5.5f,tint); c.drawArc(arc,180,180*f,false,p);
            for (int i=0;i<=50;i++) {
                double a=Math.PI*(1+i/50.0);
                float x=(float)Math.cos(a), y=(float)Math.sin(a);
                float end = i%5==0 ? 116:111;
                stroke(i%5==0 ? 1.7f:1, i<=f*50 ? tint:0xff54585e);
                c.drawLine(x*107,y*107,x*end,y*end,p);
            }
            if (actual>=0) {
                double a=Math.PI*(1+fraction(actual));
                fill(0xff101217); c.drawCircle(98*(float)Math.cos(a),98*(float)Math.sin(a),5.5f,p);
                fill(0xffffffff); c.drawCircle(98*(float)Math.cos(a),98*(float)Math.sin(a),3.7f,p);
            }
        }
        c.restore();
    }
}
