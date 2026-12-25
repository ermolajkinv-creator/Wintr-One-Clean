#ifndef TERRA_FOX_OWNER_H
#define TERRA_FOX_OWNER_H
#ifdef __cplusplus
extern "C" {
#endif

enum {
    TERRA_FOX_UNAVAILABLE = -1,
    TERRA_FOX_LOCKED = 0,
    TERRA_FOX_UNLOCKED = 1
};

/* Called only by native Fox lock discovery after it has checked /persist.
 * Receives a yes/no policy result, never credentials or lock settings. */
void terra_fox_persist_checked(int lock_disabled);

/* Additional preflight for a normal, manual startup. The caller must also
 * reject bootloader requests, skip-decryption, scripted and special modes. */
int terra_fox_session_allowed(void);

/* Recovery main thread only. Call after FBE initialization, with no GUI loop
 * active. A positive result requires a successful native owner PIN page in
 * this process. A prior mount or a credential-free profile never qualifies. */
int terra_fox_owner_state(void);

/* Manual sessions only. Suspend Terra input before handing off to OrangeFox.
 * This call blocks until the native page exits. No credentials enter this API. */
int terra_fox_request_owner_unlock(void);

#ifdef __cplusplus
}
#endif
#endif
