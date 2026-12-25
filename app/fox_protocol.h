#ifndef TERRA_FOX_PROTOCOL_H
#define TERRA_FOX_PROTOCOL_H

/* Synchronous single-byte messages over a private socketpair only. No user
 * input, paths, credentials, numeric PIN lengths or errors go over the wire.
 * The frame holds Terra UI pixels. The native unlock screen never uses it. */
#define TF_SOCKET 3
#define TF_FRAME 4
#define TF_WIDTH 1080
#define TF_HEIGHT 2400
#define TF_BYTES (TF_WIDTH*TF_HEIGHT*4)
#define TF_EXEC "/system/bin/terra-rescue"
#define TF_ARG "--terra-fox-session"
enum {
    TF_DRAW='D',     /* child -> host, frame is ready */
    TF_ACK='A',      /* host -> child, frame displayed */
    TF_UNLOCK='U',   /* child -> host, user tapped unlock */
    TF_OPEN='O',     /* host -> child, successful owner authentication */
    TF_LOCKED='L',   /* host -> child, still locked or cancelled */
    TF_MISSING='M',  /* host -> child, backend unavailable */
    TF_DONE='X'      /* child -> host, session ended. No response. */
};
#endif
