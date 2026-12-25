#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
bin=$(mktemp ./owner-test.XXXXXX)
trap 'unlink "$bin"' EXIT
cc -std=c11 -O1 -Wall -Wextra -Werror -fno-omit-frame-pointer -fsanitize=address,undefined -no-pie test.c -o "$bin"
"$bin"
