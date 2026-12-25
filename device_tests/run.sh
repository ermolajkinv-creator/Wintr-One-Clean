#!/bin/sh
set -eu
cd "$(dirname "$0")"
out="$(mktemp ./test-device-XXXXXX)"
trap 'unlink "$out"' EXIT
gcc -Wall -Wextra -Werror -pedantic -std=c11 -O2 -fstack-protector-strong test_device.c -o "$out"
"$out"
