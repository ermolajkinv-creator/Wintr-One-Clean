package com.nachofarm.farm;

import android.opengl.GLSurfaceView;
import android.util.Log;
import java.util.Random;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;
import static android.opengl.GLES20.*;

/** Renderer receives immutable snapshots. Only the UI thread touches the farm simulation. */
final class FarmScene implements GLSurfaceView.Renderer {
    static final class Frame {
        final float left,scale,top,x,z,catX,catZ,phase,turn,direction;
        final boolean night,moving;
        final int focus,companion;
        final long absent;
        final int crops;
        Frame(FarmView v,long t,long now,boolean dark,int index,float angle) {
            left=v.o(); scale=v.e0; top=v.g0; night=dark; x=v.T; z=v.U;
            moving=v.c0; direction=v.d0; companion=v.a.j; catX=v.q0; catZ=v.r0;
            phase=(t%60000)/1000f; focus=index;turn=angle;
            long mask=0;
            for(int i=0;i<v.o.size();i++)if(i==companion || v.a.o[i]>0)mask|=1L<<i;
            absent=mask;
            int bits=0;
            for(int i=0;i<6;i++)if(v.a.a[i]>0)bits|=(now>=v.a.a[i]?2:1)<<(2*i);
            crops=bits;
        }
    }
    volatile Frame frame;
    private final float[] penX,penZ;
    private final Runnable fail;
    private int program, transform, tint, width, height;
    private FarmMesh world,cats,live;
    private long cached=-1;
    FarmScene(FarmView v,Runnable fail) {
        this.fail=fail;
        penX=new float[v.o.size()];penZ=new float[penX.length];
        for(TypeUpperC spot:v.o) {
            penX[spot.e]=spot.b;penZ[spot.e]=spot.c-9;
        }
    }
    private int shader(int type,String text) {
        int shader=glCreateShader(type);
        glShaderSource(shader,text);glCompileShader(shader);
        int[] ok={0};glGetShaderiv(shader,GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(glGetShaderInfoLog(shader));
        return shader;
    }
    @Override public void onSurfaceCreated(GL10 unused,EGLConfig config) {
        try {
            int v=shader(GL_VERTEX_SHADER,
                "attribute vec3 p;attribute vec3 c;uniform vec4 view;uniform vec4 light;varying vec3 color;"+
                "void main(){float sy=p.z*light.x-p.y*light.y;"+
                "gl_Position=vec4((p.x-view.z)*view.x-1.,1.-(sy+view.w)*view.y,-(p.z*light.y+p.y*light.x)*.0011,1.);"+
                "color=c*mix(vec3(1.),vec3(.55,.65,.87),light.z)+vec3(.02,.015,.04)*light.z;}");
            int f=shader(GL_FRAGMENT_SHADER,"precision mediump float;varying vec3 color;void main(){gl_FragColor=vec4(color,1.);}");
            program=glCreateProgram();glAttachShader(program,v);glAttachShader(program,f);
            glBindAttribLocation(program,0,"p");glBindAttribLocation(program,1,"c");
            glLinkProgram(program);glDeleteShader(v);glDeleteShader(f);
            int[] ok={0};glGetProgramiv(program,GL_LINK_STATUS,ok,0);
            if(ok[0]==0)throw new IllegalStateException(glGetProgramInfoLog(program));
            glUseProgram(program);
            transform=glGetUniformLocation(program,"view");tint=glGetUniformLocation(program,"light");
            glEnable(GL_DEPTH_TEST);glEnableVertexAttribArray(0);glEnableVertexAttribArray(1);
            if(world==null){
                world=new FarmMesh(50000);cats=new FarmMesh(90000);live=new FarmMesh(18000);
                landscape(world);
            }
        } catch(RuntimeException problem) {
            Log.e("Kotiki","Cannot open 3D farm",problem);
            program=0;fail.run();
        }
    }
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){
        width=w;height=h;glViewport(0,0,w,h);
    }
    @Override public void onDrawFrame(GL10 gl){
        Frame f=frame;
        if(f==null || program==0 || width==0 || height==0)return;
        boolean studio=f.focus>=0;
        if(studio)glClearColor(.09f,.26f,.26f,1);
        else if(f.night)glClearColor(.13f,.19f,.32f,1);
        else glClearColor(.65f,.85f,.91f,1);
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        live.clear(); live.detail=studio;
        float t=f.phase, ox=2*f.scale/width, oy=2*f.scale/height;
        if(studio){
            glUniform4f(transform,ox,oy,0,height*.754f/f.scale);
            glUniform4f(tint,.25f,.968246f,0,0);
            float center=width*.687f/f.scale;
            live.local(center,0,0,170,0);
            live.ring(0xe4a056,0,0,0,1.26f,1.26f,-.21f,-.06f,1,1,1);
            live.ring(0xffdf98,0,0,0,1.26f,1.26f,-.07f,0,1,1,1);
            live.disk(0xffefc6,0,0,0,1.26f,1.26f);
            live.disk(0xd0a367,0,.005f,0,.69f,.5f);
            live.local(center,1,0,170,f.turn+.06f*(float)Math.sin(t*2));
            live.cat(CatCatalog.catalogIndex(f.focus),(float)Math.sin(t*3),t%4<.16f?.11f:1);
        } else {
            glUniform4f(transform,ox,oy,f.left,f.top/f.scale+FarmDisplay.BASE);
            glUniform4f(tint,FarmDisplay.TILT,.649923f,f.night?1:0,0);
            world.draw();
            if(f.left<1450 && f.left+width/f.scale>958){
                if(cached!=f.absent){
                    cats.clear();
                    for(int i=0;i<penX.length;i++) if((f.absent&(1L<<i))==0){
                        cats.local(penX[i],.6f,penZ[i],19, (i%5-2)*.12f);
                        cats.disk(0x779855,0,0,0,.81f,.5f);
                        cats.cat(i%CatCatalog.CATS.size(),0,1);
                    }
                    cached=f.absent;
                }
                cats.draw();
            }
            for(int i=0;i<6;i++){
                int crop=f.crops>>(2*i)&3;
                if(crop==0)continue;
                for(int s=-1;s<2;s++){
                    float x=138+i%3*140+s*32,z=202+i/3*119;
                    live.box(0x38734a,x,15,z,4,30,4);
                    live.ball(0x8cbe45,x-6,17,z,9,5,4);
                    live.ball(0x729e45,x+6,10,z,9,5,4);
                    if(crop==2)live.ball(0xffca36,x,33,z,8,14,7);
                }
            }
            if(f.companion>=0) {
                live.local(f.catX,1,f.catZ,26,f.moving?f.direction*.95f:0);
                live.disk(0xa58b59,0,0,0,.68f,.44f);
                live.cat(CatCatalog.catalogIndex(f.companion),(float)Math.sin(t*4),1);
            }
            live.local(f.x,0,f.z,1,f.moving?.86f*f.direction:0);
            live.disk(0x937653,0,1,0,21,13);
            float stride=f.moving?(float)Math.sin(t*14)*8:0;
            for(int s=-1;s<=1;s+=2){
                live.box(0x44333b,s*7,8,s*stride,10,15,12);
                live.ball(0xffbc8d,s*16,23,-s*stride,5,7,5);
            }
            live.ball(0x1f5862,0,26,0,16,19,14);
            live.ball(0xffbe88,0,49,0,19,19,18);
            live.ball(0x713938,0,51,-6,20,20,15);
            for(int s=-1;s<=1;s+=2)live.ball(0x291e34,s*7,51,16,2,3,2);
            live.ball(0xca5236,0,65,0,22,12,20);
            live.ball(0xf78144,0,62,1,24,5,23);
            live.ball(0xffe6c6,0,78,0,6,6,6);
        }
        live.draw();
    }
    private static void tree(FarmMesh m,int x,int z,float h,boolean apple) {
        m.disk(0x749850,x,1,z,28,21);
        m.box(0x885738,x,h*.3f,z,11,h*.58f,11);
        m.ball(apple?0x729d31:0x39885c,x,h*.7f,z,h*.39f,h*.49f,h*.36f);
        m.ball(apple?0x91bb42:0x5ca45e,x-6,h*.84f,z,h*.32f,h*.4f,h*.31f);
        if(apple)for(int j=-1;j<2;j++)m.ball(0xff583c,x+j*15,h*.86f-j*9,z+h*.32f,6,6,6);
    }
    private static void hut(FarmMesh m,int x,int z,int w,int h,int color) {
        m.disk(0x779451,x,1,z,w*.72f,w*.46f);
        m.box(0xffdea1,x,h*.5f,z,w,h,w*.66f);
        for(int i=0;i<7;i++)m.box(color,x,h+i*6,z,w+17-i*7,7,w*.74f-i*w*.09f);
        m.box(0x95573d,x,h*.32f,z+w*.33f,w*.24f,h*.64f,4);
        for(int s=-1;s<=1;s+=2){
            m.box(0x654340,x+s*w*.32f,h*.58f,z+w*.33f,w*.21f,h*.44f,5);
            m.box(0xffce67,x+s*w*.32f,h*.58f,z+w*.33f+2,w*.15f,h*.33f,4);
        }
        m.box(0x914941,x+w*.28f,h+35,z-9,15,44,16);
    }
    private static void landscape(FarmMesh m) {
        Random r=new Random(13);
        m.box(0x94bd65,1800,-3,241,7600,6,720);
        for(int i=-700;i<4400;i+=140)
            m.ball(0x73abab,i,-11,-184,r.nextInt(90)+124,r.nextInt(90)+105,97);
        for(int i=-100;i<3740;i+=58)tree(m,i,r.nextInt(24)-14,62+r.nextInt(61),false);
        m.box(0xeac88c,1800,.5f,421,3530,1,65);
        m.box(0xebca8d,632,1,337,72,1,134);
        m.box(0xe5c68c,786,1,273,465,1,56);
        for(int x=36;x<3580;x+=50) {
            m.box(0xf7deab,x,11,483,7,24,7);
            m.box(0xbb8356,x+25,12,483,50,5,4);
            if(x%150==36)m.ball(0x7aaa55,x,4,520,26,12,15);
        }
        for(int x=0;x<6;x++){
            int cx=138+x%3*140,cz=202+x/3*119;
            m.box(0xa96a47,cx,3,cz,116,7,90);
            for(int j=-2;j<3;j++)m.box(0xbf8051,cx+22*j,7,cz,18,4,83);
        }
        hut(m,626,193,154,70,0xd5593d);hut(m,817,196,139,62,0x218687);
        m.box(0xaacf71,1203,.1f,221,410,.4f,330);
        for(int x=995;x<=1411;x+=26)for(int z:new int[]{54,388}){
            m.box(0xffdfaa,x,9,z,5,18,5);
            if(z==54||Math.abs(x+13-1203)>30)m.box(0xb78757,x+13,7,z,26,5,4);
        }
        for(int x:new int[]{995,1411})m.box(0xbb8b5a,x,7,221,6,10,334);
        for(int x=1460;x<1610;x+=55)tree(m,x,176,77,true);
        hut(m,1749,130,114,54,0x7676af);
        m.disk(0xecd99e,2000,1,218,156,92);m.disk(0x449fa6,2000,2,218,148,86);
        m.disk(0x64c9c4,2000,3,218,130,71);
        for(int i=0;i<7;i++)m.box(0xb87e4c,2000,5,255+12*i,85,6,11);
        hut(m,2250,296,156,72,0xca5160);hut(m,2580,295,144,65,0x378684);
        m.box(0x995732,2400,17,342,83,34,48);
        m.ball(0xffbb33,2400,41,342,35,13,16);
        m.box(0xffffff,2435,1,184,128,2,79);
        for(int i=0;i<10;i+=2)m.box(0xf69278,2378+i*12,3,184,10,2,79);
        m.box(0x316363,2625,23,183,94,46,48);
        m.ball(0x91d5d6,2625,23,214,21,21,12);
        m.box(0x66514e,2774,30,338,7,60,7);m.ball(0xffcf56,2774,67,338,14,18,14);
        for(int i=0;i<35;i++)tree(m,2850+r.nextInt(720),r.nextInt(260)+45,54+r.nextInt(47),false);
        for(int i=0;i<300;i++){
            int x=r.nextInt(3500),z=r.nextBoolean()?r.nextInt(22)+454:42+r.nextInt(40);
            m.cone(i%3==0?0xffdfa0:0xff9a73,x,0,z,5,10,5);
        }
    }
}
