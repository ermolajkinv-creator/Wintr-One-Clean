#ifndef TERRA_STORAGE_H
#define TERRA_STORAGE_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define TS_ERR 256
typedef struct { char name[256]; uint64_t size; int dir; } TsEntry;

/*
 * Single-threaded. All operations return 0 on success, -1 with a message
 * on error. Roots are absolute paths to already mounted, real directories.
 * rel is slash-separated, relative to root; "" means root for directories.
 * Never pass a UI-provided path as a root. Caller owns the ts_list result
 * and releases it with free(). ts_verify takes the data file, not its sidecar.
 */
int ts_preview(const char *root,const char *rel,char data[4097],char err[TS_ERR]);
int ts_list(const char *root,const char *rel,TsEntry **out,size_t *count,char err[TS_ERR]);
int ts_sha256(const char *root,const char *rel,char hex[65],char err[TS_ERR]);
int ts_verify(const char *root,const char *rel,char err[TS_ERR]);
int ts_copy_limited(const char *root,const char *rel,const char *destroot,uint64_t *budget,char err[TS_ERR]);
int ts_copy(const char *root,const char *rel,const char *destroot,char err[TS_ERR]);
/* slot must be "_a" or "_b" from verified active-slot metadata. */
int ts_backup(const char *destroot,const char *slot,char folder[256],char err[TS_ERR]);
int ts_check_backup(const char *root,const char *rel,char err[TS_ERR]);
/* Read-only preview and explicit, confirmed restore to the other slot only.
 * active must be "_a" or "_b". source is the backup's origin, not a target.
 * recovery=1 identifies the approved TerraRecovery 1.0 image, 0 TerraOS 1.5.
 * recovery=2 means another boot authenticated by the configured Terra AVB
 * policy, not a claim about a specific build or the presence of recovery.
 * Always pass the exact preview returned for the confirmation displayed. */
typedef struct {
    char source[3],target[3],manifest[65];
    uint64_t bytes;
    int recovery;
} TsRestorePlan;
int ts_restore_preview(const char *root,const char *rel,const char *active,
                       TsRestorePlan *out,char err[TS_ERR]);
int ts_restore(const char *root,const char *rel,const char *active,
               const TsRestorePlan *confirmed,char err[TS_ERR]);
/* Optional synchronous file progress. Name valid during the callback only. */
void ts_progress(void (*callback)(const char *name,uint64_t done,uint64_t total));

#ifdef __cplusplus
}
#endif
#endif
