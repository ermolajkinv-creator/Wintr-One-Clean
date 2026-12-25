#ifndef TERRA_OTA_H
#define TERRA_OTA_H
#include "storage.h"

typedef struct {
    uint64_t bytes,dev,ino;
    uint32_t offset,length;
    char headers[512],target;
    unsigned char signature[256];
} TerraOTA;
typedef void (*OtaProgress)(const char *,uint64_t,uint64_t);
int ota_preview(const char *root,const char *path,TerraOTA *plan,OtaProgress cb,char err[TS_ERR]);
int ota_install(const char *root,const char *path,const TerraOTA *confirmed,OtaProgress cb,char err[TS_ERR]);
#endif
