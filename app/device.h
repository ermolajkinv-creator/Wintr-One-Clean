#ifndef TERRA_RESCUE_DEVICE_H
#define TERRA_RESCUE_DEVICE_H
#define DEVICE_MAX_MEDIA 12

typedef struct { char name[32], fs[8]; int usb; } DeviceMedia;

/* Single-threaded. Only 1 permits the opt-in manual splash. */
int device_manual(int argc);
int device_exec_stock(int argc, char **argv);
int device_battery(void);        /* 0..100 or -1 */
const char *device_slot(void);   /* "a", "b", "?" */

/* One owned mount at a time, read-only unless writable == 1.
 * scan returns count, mount/unmount return 0. Errors are -1 with errno.
 * Root is valid until unmount, or NULL if not mounted. */
int device_scan(DeviceMedia *out, int capacity);
int device_mount(const DeviceMedia *media, int writable);
const char *device_root(void);
int device_unmount(void);
int device_start_android(void);
#endif
