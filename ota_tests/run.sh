#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
ota=$(realpath "$1")
mkdir -p out
cc -Wall -Wextra -Werror ota_tests/mock.c -o out/mock-engine
cc -std=c11 -O2 -Wall -Wextra -Werror -DTERRA_FIXTURE -DTERRA_MOCK_ENGINE -fsanitize=address,undefined -no-pie ota_tests/check.c -lcrypto -lz -o out/ota-test
out/ota-test "$(dirname "$ota")" "$(basename "$ota")"
