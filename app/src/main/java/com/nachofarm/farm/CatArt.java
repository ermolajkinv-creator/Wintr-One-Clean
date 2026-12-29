package com.nachofarm.farm;

import android.graphics.*;

/** Coat, bib, markings and eyes. The same palette is used for both renderers. */
public final class CatArt {
    static final int[][] COATS = {
        {0xe49d60,0xffefd4,0xa85835,0x679877}, {0x92867e,0xfff0d7,0x53494a,0xe5b957},
        {0xe9dbc8,0xfff4e3,0x706363,0x79bfe4}, {0xf6ebdf,0xfffaf0,0x303540,0x9ccb68},
        {0xccc6be,0xf5ebdf,0x615864,0x72bbb5}, {0x967f70,0xfff2d4,0x573f39,0x82c4d2},
        {0xe9b789,0xfff5ec,0xbc774e,0x659bc7}, {0x776762,0xf7edd9,0x423436,0xe1b855},
        {0xd9b7a5,0xffeee0,0x945947,0x9fb858}, {0x696d80,0xe7dada,0x3c4151,0x81d0a6},
        {0x444255,0xe4d7d4,0x282938,0xf3c865}, {0xd3c2b9,0xfff0d2,0x8e807f,0x80b779},
        {0xeee7db,0xfff6e8,0x929197,0x73c2be}, {0xd4a164,0xfff2d9,0xffefd2,0xa0bc46},
        {0xab9687,0xfcebd6,0x523e36,0x79b690}, {0xfef5df,0xffffff,0xdfb798,0x82aee2},
        {0xa29995,0xfff4e0,0x736364,0xa4c981},
        {0xf69844,0xffebc8,0xb85229,0x54a98f}, {0x474554,0xf7f1e0,0x272235,0xf4c154},
        {0xfff8ef,0xffffff,0xddd4d5,0x56b5ce}, {0xe7bb90,0xffe6c6,0x704440,0x87caef},
        {0xffefe0,0xfffbef,0x413744,0xafbd55}, {0x8781bd,0xefe9ff,0x524881,0xfac25c},
        {0xb4be7c,0xfff4d8,0x626e44,0x93d4c7}, {0xf1a9ad,0xffeee4,0xba686e,0x62a0b7}
    };
    static int accent(int id) {return id==21 ? 0xf59642 : COATS[id][2];}
    private final Bitmap image = Bitmap.createBitmap(480,512, Bitmap.Config.ARGB_8888);
    private final Canvas canvas = new Canvas(image);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    public static Bitmap portrait(int id) {
        CatArt a=new CatArt();
        a.paint(id);
        return a.image;
    }
    void oval(int c, float x,float y,float w,float h) {
        p.setColor(0xff000000|c);
        canvas.drawOval(x-w,y-h,x+w,y+h,p);
    }
    void line(int c,float width,float x,float y,float cx,float cy,float endX,float endY) {
        p.setColor(0xff000000|c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        Path path=new Path();
        path.moveTo(x,y); path.quadTo(cx,cy,endX,endY);
        canvas.drawPath(path,p);
        p.setStyle(Paint.Style.FILL);
    }
    void ear(int color,float x,float y,float w) {
        Path path=new Path();
        path.moveTo(x,y+128*w);
        path.quadTo(x-3*w,y-26*w,x+19*w,y);
        path.lineTo(x+126*w,y+82*w);
        path.close();p.setColor(0xff000000|color);canvas.drawPath(path,p);
    }
    void paint(int id) {
        int[] c=COATS[id];
        int ink=0x342539,f=c[0],bib=c[1],spot=c[2];
        line(spot,51,275,441,449,491,437,304);
        line(f,52,275,441,439,491,441,352);
        oval(spot,235,376,126,102);
        oval(f,235,363,122,103);
        oval(bib,232,375,70,78);
        for(int s : new int[]{-1,1}){
            oval(spot,232+s*56,411,39,66);
            oval(f,232+s*56,402,38,61);
            oval(bib,232+s*56,463,41,26);
            canvas.save();
            if(s==1){canvas.translate(464,0);canvas.scale(-1,1);}
            ear(s==1?accent(id):spot,60,21,1.15f);
            ear(0xff9f9e,78,56,.78f);
            canvas.restore();
        }
        oval(spot,232,212,182,145);
        oval(f,232,202,182,145);
        canvas.save();
        Path clip=new Path(); clip.addOval(50,57,414,347,Path.Direction.CW);
        canvas.clipPath(clip);
        if(id==20 || id==21 || id==18) {
            oval(spot,123,136,90,100);oval(accent(id),346,134,85,96);
            oval(f,232,146,34,71);
        }else for(int s=-1;s<=1;s++)
            oval(spot,232+s*51,57,16,s==0?63:48);
        for(int s:new int[]{-1,1}) {
            oval(spot,232+s*175,218,36,9);oval(spot,232+s*170,248,27,8);
        }
        canvas.restore();
        for(int s:new int[]{-1,1}) {
            int x=232+79*s;
            oval(ink,x,210,35,43);oval(c[3],x,212,30,37);
            oval(ink,x,205,23,34);oval(0xffffff,x-10,187,10,10);
            oval(0xffffff,x+11,217,5,5);
            oval(0xf39291,232+s*114,261,19,10);
            oval(bib,232+s*26,269,41,33);
            line(ink,6,232,267,232+s*16,298,232+s*33,277);
            for(int j=0;j<2;j++)line(ink,4,232+s*134,264+15*j,232+s*178,255+22*j,232+s*215,250+43*j);
        }
        oval(ink,232,257,17,12);oval(0xff9990,232,253,13,7);
        line(0x196761,17,161,352,232,376,303,352);
        oval(0xb46731,232,376,22,22);oval(0xffcb55,232,372,21,21);oval(0xfff3ce,226,366,7,6);
    }
}
