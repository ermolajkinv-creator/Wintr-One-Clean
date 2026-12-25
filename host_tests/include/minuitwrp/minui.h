#pragma once
/* Host-only declarations. The device build uses minuitwrp's own header. */
int gr_fb_width();
int gr_fb_height();
void gr_noclip();
void gr_color(unsigned char,unsigned char,unsigned char,unsigned char);
void gr_fill(int,int,int,int);
void gr_flip();
int ev_init();
void ev_exit();
