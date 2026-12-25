/* Simulated updater. No partition access or writes. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <assert.h>
int main(int argc,char **argv){
    int fd,status;
    unsigned long offset,length;
    assert(argc==6);
    assert(sscanf(argv[1],"--payload=file:///proc/self/fd/%d",&fd)==1);
    assert(sscanf(argv[2],"--offset=%lu",&offset)==1);
    assert(sscanf(argv[3],"--size=%lu",&length)==1 && length>1000000000);
    assert(strstr(argv[4],"--headers=FILE_HASH=")==argv[4]);
    assert(sscanf(argv[5],"--status_fd=%d",&status)==1);
    FILE *f=fopen(argv[1]+17,"rb");
    assert(f && fd>=0 && !fseek(f,(long)offset,SEEK_SET));
    char magic[4];
    assert(fread(magic,1,4,f)==4 && !memcmp(magic,"CrAU",4));
    fclose(f);
    dprintf(status,"ui_print Step 1/2\nprogress 0.5 0\nset_progress 0.5\nui_print Step 2/2\nprogress 0.5 0\nset_progress 1\n");
    return getenv("TERRA_TEST_FAILURE")?17:0;
}
