#pragma once
#include <stdint.h>
#include <stddef.h>
#include <stdbool.h>
enum { WIDTH=1080, HEIGHT=2400 };
enum { G_BACK,G_FOLDER,G_DRIVE,G_LOG,G_INFO,G_SHIELD,G_THEMES,G_CHEVRON,G_RIGHT,G_FILE,G_DOWN,G_UP,G_COPY,G_TICK,G_CLOSE,G_USB,G_STAR,G_TERRA,G_REFRESH,G_LOCK,G_SAVE,G_PLUS,G_MINUS };
typedef uint32_t Color;
extern Color pixels[HEIGHT][WIDTH];
bool font_init(void);
void rect(float x,float y,float w,float h,float r,Color color);
void stroke(float x,float y,float x2,float y2,float weight,Color color);
void circle(float x,float y,float r,Color color);
void outline(float x,float y,float r,float w,Color color);
void icon(int type,float x,float y,float size,Color c);
void text(float x,float y,float size,int bold,Color color,float width,const char *s);
float measure(const char *s,float size,int bold);
void centered(float x,float y,float size,int bold,Color c,float width,const char *s);
void planet(int top, Color accent, Color secondary);
Color mix(Color a,Color b,int amount);
void display(void);
int64_t millis(void);
void draw(void);
int run_app(void);
void tap(int x,int y);
void press(int key);
int active(void);
void boot_menu(int seconds);
void startup(void);
void cleanup(void);
int go_stock(void);

