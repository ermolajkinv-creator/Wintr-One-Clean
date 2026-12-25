#include <math.h>
#include <zlib.h>
#include <string.h>
#include "ui.h"

struct Glyph { int pos,w,h,l,t,adv; };
#include "atlas.h"
Color pixels[HEIGHT][WIDTH];

bool font_init(void) {
    uLongf n=sizeof atlas;
    return uncompress(atlas,&n,zipped,sizeof zipped)==Z_OK && n==sizeof atlas;
}
Color mix(Color a,Color b,int k) {
    if(k<=0)return a;
    if(k>=255)return b;
    unsigned rb=((a&0xff00ff)*(256-k)+(b&0xff00ff)*k)>>8;
    unsigned g=((a&0xff00)*(256-k)+(b&0xff00)*k)>>8;
    return (rb&0xff00ff)|(g&0xff00);
}
static int max(int a,int b){return a>b?a:b;}
static int min(int a,int b){return a<b?a:b;}
static void span(int x,int y,int end,Color c) {
    if(y<0||y>=HEIGHT)return;
    for(int i=max(0,x);i<min(end,WIDTH);i++)pixels[y][i]=c;
}
void rect(float x,float y,float w,float h,float r,Color c) {
    int l=lroundf(3*x),t=lroundf(3*y),e=lroundf(3*(x+w)),b=lroundf(3*(y+h));
    int a=min(lroundf(r*3),min(b-t,e-l)/2);
    for(int row=t;row<b;row++) {
        float dy=a-.5f-min(row-t,b-1-row);
        int dx=dy>0 ? lroundf(a-sqrtf(a*a-dy*dy)):0;
        span(l+dx,row,e-dx,c);
    }
}
void circle(float x,float y,float r,Color c){rect(x-r,y-r,2*r,2*r,r,c);}
void stroke(float x,float y,float x2,float y2,float w,Color c){
    int n=1+(int)(fmaxf(fabsf(x2-x),fabsf(y2-y))*3);
    for(int k=0;k<=n;k++)circle(x+(x2-x)*k/n,y+(y2-y)*k/n,w*.5f,c);
}
void outline(float x,float y,float r,float w,Color c){
    for(int i=0;i<100;i++){
        float a=i*6.283185f/100;
        circle(x+r*cosf(a),y+r*sinf(a),w/2,c);
    }
}
void icon(int type,float x,float y,float size,Color c){
    float s=size/24;
    #define L(a,b,d,e) stroke(x+(a)*s,y+(b)*s,x+(d)*s,y+(e)*s,s*1.95f,c)
    #define O(a,b,r) outline(x+(a)*s,y+(b)*s,(r)*s,1.9f*s,c)
    #define D(a,b,r) circle(x+(a)*s,y+(b)*s,(r)*s,c)
    #define B(a,b,d,e) L(a,b,d,b);L(d,b,d,e);L(d,e,a,e);L(a,e,a,b)
    switch(type){
    case G_TERRA:
        for(int i=0;i<13;i++)L(1,4+i*.19,23-i*.2,4+i*.19);
        for(int i=0;i<14;i++)L(10+i*.29,6,4+i*.29,20);
        for(int i=0;i<10;i++)L(15-i*.14,11+i*.24,20-i*.2,11+i*.24);
        L(14,13,11,20);L(15.6,13,12.6,20);break;
    case G_BACK:L(19,12,4,12);L(4,12,11,5);L(4,12,11,19);break;
    case G_RIGHT:L(4,12,20,12);L(20,12,13,5);L(20,12,13,19);break;
    case G_CHEVRON:L(9,6,15,12);L(15,12,9,18);break;
    case G_FOLDER:L(3,5,9,5);L(9,5,12,8);L(12,8,21,8);L(21,8,21,19);L(21,19,3,19);L(3,19,3,5);L(3,11,21,11);break;
    case G_DRIVE:L(5,8,10,3);L(10,3,19,3);L(19,3,19,21);L(19,21,5,21);L(5,21,5,8);L(10,7,10,10);L(14,7,14,10);break;
    case G_USB:B(6,9,18,21);B(8,3,16,9);L(9,13,9,17);break;
    case G_LOG:B(4,3,20,21);L(8,8,16,8);L(8,12,16,12);L(8,16,13,16);break;
    case G_INFO:O(12,12,9);D(12,8,1.23);L(12,12,12,16);break;
    case G_SHIELD:L(4,6,12,3);L(12,3,20,6);L(20,6,19,15);L(19,15,12,21);L(12,21,5,15);L(5,15,4,6);L(9,12,11,14);L(11,14,15,10);break;
    case G_LOCK:B(5,10,19,20);L(8,10,8,5);L(8,5,12,3);L(12,3,16,5);L(16,5,16,10);D(12,15,1.4);break;
    case G_THEMES:O(12,12,9);D(8,10,1.5);D(13,7.5,1.5);D(16.5,11,1.4);D(11,16.5,2);break;
    case G_FILE:L(5,3,14,3);L(14,3,19,8);L(19,8,19,21);L(19,21,5,21);L(5,21,5,3);L(14,3,14,8);L(14,8,19,8);break;
    case G_UP:L(6,15,12,9);L(12,9,18,15);break;
    case G_DOWN:L(6,9,12,15);L(12,15,18,9);break;
    case G_COPY:B(8,8,20,20);L(4,15,4,4);L(4,4,15,4);break;
    case G_TICK:L(4,12,10,18);L(10,18,20,6);break;
    case G_CLOSE:L(6,6,18,18);L(6,18,18,6);break;
    case G_REFRESH:O(12,12,8);L(20,4,20,10);L(20,10,14,10);break;
    case G_SAVE:L(12,3,12,15);L(7,10,12,15);L(12,15,17,10);L(4,16,4,20);L(4,20,20,20);L(20,20,20,16);break;
    case G_PLUS:L(12,5,12,19);L(5,12,19,12);break;
    case G_MINUS:L(5,12,19,12);break;
    }
}
static const struct Glyph* glyph(const char **s,int heavy) {
    const unsigned char *p=(const unsigned char *)*s;
    int ch=*p++;
    if(ch>=128){
        int n=(ch&224)==192?1:(ch&240)==224?2:(ch&248)==240?3:0;
        ch&=(1<<(6-n))-1;
        while(n-- && (*p&192)==128)ch=(ch<<6)|(*p++&63);
    }
    *s=(const char*)p;
    const int count=sizeof(codes)/sizeof(codes[0]);
    int j=ch>=32&&ch<=126?ch-32:ch>=1040&&ch<=1103?ch-1040+95:159;
    while(j<count&&codes[j]!=ch)j++;
    if(j==count)j='?'-32;
    return &glyphs[heavy*count+j];
}
float measure(const char *s,float size,int bold){
    float w=0;
    while(*s)w+=glyph(&s,bold)->adv*size/576.f;
    return w;
}
void text(float x,float baseline,float size,int bold,Color col,float limit,const char *s){
    if(!s||!s[0])return;
    float zoom=size*3/72.f, start=x;
    bool overflow=measure(s,size,bold)>limit;
    while(*s){
        const struct Glyph* g=glyph(&s,bold);
        if(overflow&&x-start+g->adv*size/576.f+size>limit){s="…";g=glyph(&s,bold);}
        int y0=lroundf(3*baseline+g->t*zoom),x0=lroundf(x*3+g->l*zoom);
        int w=lroundf(g->w*zoom),h=lroundf(g->h*zoom);
        for(int yy=0;yy<h;yy++){
            int y=y0+yy;
            if(y<0||y>=HEIGHT)continue;
            int sy=(yy*g->h*2+g->h)/(h*2);
            for(int xx=0;xx<w;xx++){
                int dx=x0+xx;
                if(dx<0||dx>=WIDTH)continue;
                int sx=(xx*g->w*2+g->w)/(w*2);
                int a=atlas[g->pos+sy*g->w+sx];
                if(a)pixels[y][dx]=mix(pixels[y][dx],col,a);
            }
        }
        x+=g->adv*size/576.f;
    }
}
void centered(float x,float y,float size,int bold,Color c,float width,const char *s) {
    text(x-fminf(width,measure(s,size,bold))/2,y,size,bold,c,width,s);
}
void planet(int top,Color a,Color secondary){
    // Wide, backlit arc above a dark planet. Quantised runs for minui.
    unsigned seed=300;
    for(int i=0;i<83;i++){
        seed=seed*1664525u+1013904223u;
        int x=22+seed%319;
        seed=seed*1664525u+1013904223u;
        int y=top+8+seed%104;
        if(x>151||y>top+48)circle(x,y,(i%7==0)?.82:.43,mix(0x161a23,0xffeee6,80+seed%140));
    }
    for(int x=18*3;x<342*3;x+=3){
        float xx=x/3.f;
        float focus=expf(-powf((xx-259)/56,2));
        float rim=top+78+(.0012f*(xx-250)*(xx-250))-.062f*(xx-250);
        for(int y=top*3+4;y<(top+137)*3;y++){
            float d=y/3.f-rim;
            float intensity=d<0?(0.14+.83*focus)*expf(d/(15+focus*8)):
                               (0.32+.35*focus)*expf(-d/11);
            if(fabsf(d)<1.6f) intensity=.83;
            if(d>0)intensity+=.035f*sinf(.4f*d+.035f*xx);
            if(intensity<.019f)continue;
            float dx=fmaxf(0,fabsf(xx-180)-137), dy=fmaxf(0,fabsf(y/3.f-top-70.5f)-45.5f);
            if(dx*dx+dy*dy>=625)continue;
            Color c=d<0?a:secondary;
            if(fabsf(d)<1.3f)c=mix(a,0xfffce9,145+104*focus);
            for(int v=0;v<3;v++)pixels[y][x+v]=mix(pixels[y][x+v],c,(int)(255*intensity));
        }
    }
}
