#ifndef TERRA_FOX_HOST_H
#define TERRA_FOX_HOST_H
#ifdef __cplusplus
extern "C" {
#endif

/* OrangeFox main thread, after gui_init, on manual boots only.
 * 1 means the native owner flow was requested (including cancellation).
 * It is NOT an authorization flag. 0 keeps the usual Decrypt_Page path. */
int terra_fox_session(void);

#ifdef __cplusplus
}
#endif
#endif
