#pragma once
enum OwnerResult { OWNER_DENIED, OWNER_OK, OWNER_UNSUPPORTED, OWNER_MEDIA_ERROR, OWNER_IO_ERROR };
/* No credential or key crosses this interface. */
int owner_unlock(void);
const char *owner_media(void);
int owner_confirm_mount(void);
void owner_end(void);
