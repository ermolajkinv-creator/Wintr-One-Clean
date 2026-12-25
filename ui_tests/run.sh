#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p screenshots/media/{Download,TerraBoot-a-1798120000-000} out
printf 'Terra Recovery test data\n' >screenshots/media/TerraOS.txt
printf 'log\n' >screenshots/media/recovery.log
(cd screenshots/media && sha256sum TerraOS.txt > TerraOS.txt.sha256)
gcc -std=c11 -O1 -g -Wall -Wextra -Werror -fno-omit-frame-pointer -fsanitize=address,undefined -no-pie -Igen -Iapp ui_tests/screen.c app/{draw,storage,ota}.c -lm -lz -lcrypto -o out/ui
ASAN_OPTIONS=detect_leaks=1 out/ui
for file in screenshots/*.ppm;do convert "$file" -strip "${file%.ppm}.png";unlink "$file";done
montage screenshots/{main,owner,owner-files,flash,backup,stock}.png -tile 3x2 -background '#2f3035' -geometry '300x667+3+3' screenshots/contact.jpg
