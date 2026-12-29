package dev.wintr.suite;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Random;

/** Wide album artwork drawn once per track at the actual display resolution. */
final class WaveCover extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private int variant, seed;
    private static final int[][] SKY={
        {0xff111a4e,0xff42749f,0xff91f6db},
        {0xff141e36,0xff3f597c,0xffd0b1c8},
        {0xff35235b,0xffc46383,0xffffbf76}
    };
    WaveCover(Context c){super(c);}
    void track(String key){
        seed=key.hashCode();
        variant=key.equals("polar")?0:key.equals("rain")?1:key.equals("station")?2:Math.floorMod(seed,3);
        invalidate();
    }
    private void ridge(Canvas c,Random rand,int level,int color,float amplitude){
        p.setColor(color);path.reset();path.moveTo(0,200);
        float y=level;
        for(int x=0;x<=420;x+=10){
            y+=(level-y)*.2f+(rand.nextFloat()-.5f)*amplitude;
            path.lineTo(x,y);
        }
        path.lineTo(420,200);path.close();c.drawPath(path,p);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();
        if(h<=0||w<=0)return;
        c.save();c.scale(w/400,h/200);
        int[] sky=SKY[variant];Random rng=new Random(seed);
        p.setShader(new LinearGradient(0,0,0,146,sky,new float[]{0,.58f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,400,200,p);p.setShader(null);
        for(int i=0;i<148;i++){
            p.setColor(Color.argb(rng.nextInt(178)+50,235,246,255));
            c.drawCircle(rng.nextFloat()*400,rng.nextFloat()*104,rng.nextFloat()*.76f,p);
        }
        float center=variant==2?115:279;
        p.setShader(new RadialGradient(center,83,86,0x71fff2cd,0x00fff2cd,Shader.TileMode.CLAMP));
        c.drawCircle(center,83,86,p);p.setShader(null);p.setColor(0xffffefcf);
        c.drawOval(center-23*h*2/w,60,center+23*h*2/w,106,p);
        if(variant==0){
            p.setShader(new LinearGradient(0,0,0,109,0x005effca,0x8864ffde,Shader.TileMode.CLAMP));
            for(int x=0;x<400;x++){
                float bottom=55+18*(float)Math.sin(x*.024)+10*(float)Math.sin(x*.04+.2);
                c.drawRect(x,0,x+1,bottom+1+rng.nextFloat()*3,p);
            }
            p.setShader(null);
        }
        ridge(c,rng,119,variant==2?0xff844965:0xff385272,28);
        ridge(c,rng,140,0xff202f4d,15);
        p.setShader(new LinearGradient(0,148,0,200,sky[1],0xff131c35,Shader.TileMode.CLAMP));
        c.drawRect(0,148,400,200,p);p.setShader(null);
        for(int i=0;i<280;i++){
            float y=148+rng.nextFloat()*52,x=center+(rng.nextFloat()-.5f)*(y-92)*.88f;
            p.setColor(Color.argb(rng.nextInt(120),255,229,182));
            c.drawRect(x,y,x+rng.nextFloat()*8,y+.75f,p);
        }
        for(int i=0;i<104;i++){
            float x=rng.nextInt(400);
            float tree=(Math.abs(x-200)/200*48+9)*rng.nextFloat()+4;
            p.setColor(0xff141e34);
            path.reset();path.moveTo(x,149-tree);path.lineTo(x-tree*.18f,149);path.lineTo(x+tree*.18f,149);
            path.close();c.drawPath(path,p);
        }
        if(variant==2){
            p.setColor(0xff101830);c.drawRect(0,157,400,162,p);
            for(int i=0;i<6;i++)c.drawRect(i*73,162,i*73+6,200,p);
            for(int x=158;x<408;x+=70){
                p.setColor(0xff28253f);c.drawRoundRect(x,141,x+68,157,3,3,p);
                p.setColor(0xffffc98a);for(int k=0;k<6;k++)c.drawRect(x+5+k*10,145,x+12+k*10,151,p);
            }
        }else if(variant==1){
            p.setStrokeWidth(.8f);
            for(int i=0;i<250;i++){
                p.setColor(Color.argb(26+rng.nextInt(88),205,226,255));
                float x=rng.nextFloat()*420,y=rng.nextFloat()*220-20;
                float len=3+rng.nextFloat()*17;
                c.drawLine(x,y,x-.28f*len,y+len,p);
            }
        }
        c.restore();
    }
}
