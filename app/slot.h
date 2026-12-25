#ifndef TERRA_SLOT_H
#define TERRA_SLOT_H
/* Single-threaded. Check immediately before use. Never caches approval.
 * active and target are "_a" or "_b". 0 on success, -1 with reason. */
int device_restore_ready(const char *active,const char *target,char err[256]);
int device_ota_ready(char err[256]);
#endif
