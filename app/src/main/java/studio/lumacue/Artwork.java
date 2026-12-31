package studio.lumacue;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Resolution-independent lamp, wordmark symbol and dimmer scales. */
final class Artwork extends View {
    static final int MARK = 0, TUBE = 1, METER = 2, BT = 3;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int kind;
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
    private float fraction(int v) { return cct ? (v-2700)/4800f : v/100f; }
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
        } else if (kind==TUBE) {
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
            c.rotate(-17);
            for (int r=92;r>=16;r-=2) {
                fill(Color.argb((int)(1+10*Math.pow(1-r/100f,2)),255,161,49));
                c.drawRoundRect(-86-r*.48f,-r*.78f,86+r*.48f,r*.78f,r*.66f,r*.66f,p);
            }
            fill(0xff17191e);
            c.drawRoundRect(-123,-12,123,12,5,5,p);
            p.setShader(new LinearGradient(0,-12,0,12,
                    new int[]{0xff303030,0xff505258,0xff22252a,0xff101114,0xff373b40},
                    null,Shader.TileMode.CLAMP));
            c.drawRoundRect(-121,-12,121,12,5,5,p);
            fill(0xffffd168);
            p.setShader(new LinearGradient(0,-11,0,11,
                    new int[]{0xffffa72b,0xffffdc80,0xfffff8dd,0xfffff7cd,0xffffd267,0xffffa031},
                    null,Shader.TileMode.CLAMP));
            c.drawRoundRect(-99,-11,99,11,2,2,p);
            stroke(1.3f,0xff141517);
            for (int sign : new int[]{-1,1}) {
                for (int i=0;i<4;i++) c.drawLine(sign*(110+i*2.7f),-10,sign*(110+i*2.7f),10,p);
                c.drawLine(sign*102,-11,sign*102,11,p);
            }
            fill(0xff84e4be); c.drawCircle(-106,-3,1.3f,p);
            stroke(1,0x62ffffff); c.drawLine(-97,-7,97,-7,p);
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
