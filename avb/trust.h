#ifndef TERRA_BOOT_TRUST_H
#define TERRA_BOOT_TRUST_H
#include <stddef.h>
#ifdef __cplusplus
extern "C" {
#endif

/* 1 for an authenticated, full TerraOS 1.5 family boot partition, 0 otherwise.
 * The caller owns an immutable snapshot for this call and subsequent use.
 * This only verifies boot, not the live slot, other partitions or hardware state. */
int terra_trusted_boot(const unsigned char *image, size_t len);
#ifdef __cplusplus
}
#endif
#endif
