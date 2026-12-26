#define _GNU_SOURCE
#include <unistd.h>
#include <sys/prctl.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>

// Don't leave a child using a disk image after Android reclaims the parent.
// The thread that spawns this binary also waits for it until shutdown.
int main(int argc, char **argv){
    if(argc < 3) return 2;
    if(prctl(PR_SET_PDEATHSIG, SIGKILL) < 0 || getppid()!=atoi(argv[1])){
        perror("Parent check");return 3;
    }
    execv(argv[2], &argv[2]);
    perror("VM start");return 4;
}
