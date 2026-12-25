/* Offline acceptance, wrong image and corruption checks. Never writes the fixture. */
#include "trust.h"
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>
#include <string.h>

enum { PART = 64 * 1024 * 1024 };

static int run(const char *file) {
    FILE *f = fopen(file,"rb");
    if (!f) {perror(file);return 1;}
    unsigned char *mem = malloc(PART+1);
    if (!mem) {fclose(f);return 2;}
    unsigned char *p = mem+1; /* verify unaligned callers too */
    int result = 1;
    if (fread(p,1,PART,f) != PART || fgetc(f) != EOF || ferror(f)) goto end;
    if (terra_trusted_boot(NULL,PART) || terra_trusted_boot(p,0) ||
        terra_trusted_boot(p,PART-1) || terra_trusted_boot(p,PART+1) ||
        !terra_trusted_boot(p,PART)) goto end;
    uint64_t vb = 0;
    for (unsigned j=0; j<8; ++j) vb = (vb << 8) | p[PART-64+20+j];
    if (vb < 4096 || vb > PART-4096) goto end;
    const size_t marks[] = {
        0,2048,vb-1,vb,vb+112,vb+256,vb+288,vb+544,vb+576,
        vb+576+140,vb+576+424,vb+1535,PART-4096,PART-64,PART-1
    };
    for (size_t i=0; i<sizeof(marks)/sizeof(*marks); ++i) {
        p[marks[i]] ^= 1;
        if (terra_trusted_boot(p,PART)) {
            fprintf(stderr,"unexpected acceptance at %zu\n",marks[i]); goto end;
        }
        p[marks[i]] ^= 1;
    }
    printf("Terra verified %s and rejected 19 invalid cases\n",file);
    result = 0;
end:
    if (result) fprintf(stderr,"test failed for %s\n",file);
    fclose(f);
    free(mem);
    return result;
}

int main(int argc, char **argv) {
    if (argc < 2) return 2;
    for (int i=1; i<argc; ++i) if (run(argv[i])) return 1;
    return 0;
}
