package com.nachofarm.farm;

import java.nio.*;
import static java.lang.Math.*;
import static android.opengl.GLES20.*;

/** Small flat-shaded mesh builder. Vertices are batched by lifetime, not by shape. */
final class FarmMesh {
    private FloatBuffer data;
    private float tx,ty,tz,cosA=1,sinA;
    private static final float[] sinTable=new float[21],cosTable=new float[21];
    static {
        for(int i=0;i<=20;i++){
            sinTable[i]=(float)sin(i*PI*.1);
            cosTable[i]=(float)cos(i*PI*.1);
        }
    }
    private static FloatBuffer allocate(int n){
        return ByteBuffer.allocateDirect(n*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }
    FarmMesh(int triangles){data=allocate(triangles*18);}
    void clear(){data.clear();local(0,0,0,1,0);}
    void local(float x,float y,float z,float scale,float angle){
        tx=x;ty=y;tz=z;cosA=(float)cos(angle)*scale;sinA=(float)sin(angle)*scale;
        size=scale;
    }
    private float size=1;
    private void vertex(float x,float y,float z,float r,float g,float b) {
        data.put(tx+x*cosA+z*sinA).put(ty+y*size).put(tz+z*cosA-x*sinA).put(r).put(g).put(b);
    }
    private void face(int tint,float l,float x,float y,float z,float u,float v,float w,
                      float a,float b,float c,float d,float e,float f) {
        if(data.remaining()<36){
            FloatBuffer bigger=allocate(data.capacity()*2);
            data.flip(); bigger.put(data); data=bigger;
        }
        float r=((tint>>16)&255)*l/255,g=((tint>>8)&255)*l/255,blue=(tint&255)*l/255;
        vertex(x,y,z,r,g,blue);vertex(u,v,w,r,g,blue);vertex(a,b,c,r,g,blue);
        vertex(x,y,z,r,g,blue);vertex(a,b,c,r,g,blue);vertex(d,e,f,r,g,blue);
    }
    void box(int color,float x,float y,float z,float width,float height,float depth) {
        float a=x-width/2,b=x+width/2,c=y-height/2,d=y+height/2,e=z-depth/2,f=z+depth/2;
        face(color,1.04f,a,d,e,b,d,e,b,d,f,a,d,f);
        face(color,.92f,a,c,f,b,c,f,b,d,f,a,d,f);
        face(color,.76f,b,c,e,a,c,e,a,d,e,b,d,e);
        face(color,.80f,b,c,f,b,c,e,b,d,e,b,d,f);
        face(color,.98f,a,c,e,a,c,f,a,d,f,a,d,e);
    }
    void ring(int color,float x,float y,float z,float rx,float rz,float low,float high,float bottom,float top,int step) {
        for(int i=0;i<20;i+=step){
            float a=rx*sinTable[i],b=rz*cosTable[i],c=rx*sinTable[i+step],d=rz*cosTable[i+step];
            float light=bottom>top?1f:.88f;
            light+=.08f*(cosTable[i]-sinTable[i]);
            face(color,light,x+a*bottom,y+low,z+b*bottom,x+c*bottom,y+low,z+d*bottom,
                    x+c*top,y+high,z+d*top,x+a*top,y+high,z+b*top);
        }
    }
    void cone(int color,float x,float y,float z,float rx,float h,float rz) {
        ring(color,x,y,z,rx,rz,0,h,1,0,2);
    }
    void disk(int color,float x,float y,float z,float rx,float rz){
        ring(color,x,y,z,rx,rz,0,0,1,0,1);
    }
    boolean detail;
    void ball(int color,float x,float y,float z,float rx,float ry,float rz){
        int count=detail?10:4;
        for(int j=0;j<count;j++){
            double a=PI*(j/(double)count-.5),b=a+PI/count;
            ring(color,x,y,z,rx,rz,ry*(float)sin(a),ry*(float)sin(b),(float)cos(a),(float)cos(b),detail?1:2);
        }
    }
    void draw(){
        int n=data.position();
        if(n==0)return;
        data.position(0);glVertexAttribPointer(0,3,GL_FLOAT,false,24,data);
        data.position(3);glVertexAttribPointer(1,3,GL_FLOAT,false,24,data);
        glDrawArrays(GL_TRIANGLES,0,n/6);
        data.position(n);
    }
    void cat(int kind,float swing,float blink) {
        int[] c=CatArt.COATS[kind];
        int fur=c[0],patch=c[2],chest=c[1],ink=0x302339;
        for(int i=0;i<7;i++){
            float a=i*.34f;
            ball(i>4?patch:fur, .28f+.47f*(float)sin(a)+i*.019f*swing, .15f+.31f*(1-(float)cos(a)), -.31f, .107f,.12f,.10f);
        }
        ball(fur,0,.53f,-.04f,.47f,.54f,.42f);
        ball(chest,0,.54f,.23f,.32f,.42f,.21f);
        ball(fur,0,1.24f,.05f,.655f,.54f,.54f);
        for(int s=-1;s<2;s+=2){
            float x=s*.435f;
            int ear=s==1?CatArt.accent(kind):patch;
            cone(ear,x,1.49f,.048f,.238f,.537f,.23f);
            cone(0xf89a9e,x,1.58f,.168f,.132f,.288f,.12f);
            ball(fur,s*.278f,.30f,.19f,.15f,.30f,.15f);
            ball(chest,s*.28f,.135f+.022f*s*swing,.298f,.175f,.135f,.192f);
            if(!detail) {
                ball(ink,s*.255f,1.30f,.535f,.085f,.115f,.06f);
                continue;
            }
            if(kind==21||kind==20||kind==18)ball(ear,s*.31f,1.476f,.375f,.21f,.206f,.148f);
            else ball(patch,s*.145f,1.644f,.317f,.041f,.097f,.064f);
            float eye=s*.245f;
            ball(ink,eye,1.292f,.561f,.108f,.135f*blink,.069f);
            if(blink>.5f) {
                ball(c[3],eye,1.289f,.586f,.095f,.119f,.058f);
                ball(ink,eye,1.304f,.611f,.073f,.104f,.052f);
                ball(0xffffff,eye-.034f,1.35f,.655f,.026f,.027f,.022f);
                ball(0xffffff,eye+.034f,1.27f,.661f,.014f,.014f,.01f);
            }
            ball(0xfd9e9a,s*.389f,1.145f,.488f,.078f,.032f,.037f);
            ball(chest,s*.082f,1.086f,.553f,.127f,.102f,.086f);
            for(int j=0;j<2;j++)box(0x513744,s*.547f,1.1f+.053f*j,.45f,.34f,.011f,.013f);
        }
        ball(0x176c69,0,.80f,0,.437f,.075f,.414f);
        ball(0xffbf42,0,.722f,.454f,.095f,.1f,.061f);
        ball(0x922f42,0,1.136f,.633f,.066f,.041f,.039f);
        if(detail){
            ball(0xffb3a5,0,1.15f,.651f,.05f,.022f,.023f);
            if(kind!=20 && kind!=21 && kind!=18)ball(patch,0,1.648f,.344f,.054f,.123f,.071f);
            for(int s=-1;s<=1;s+=2)for(int j=0;j<5;j++)
                ball(ink,s*(.015f+.023f*j),1.065f+.008f*(j-2)*(j-2),.641f,.018f,.012f,.01f);
        }
    }
}
