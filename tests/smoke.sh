#!/usr/bin/env bash
# Run on a Linux ARM64 host, or x86_64 with qemu-aarch64 user-mode installed.
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(realpath "${NATIVE_DIR:-work}")
t=$(mktemp -d)
pid=
cleanup(){
    if [[ -n "$pid" ]];then kill "$pid" 2>/dev/null || true;wait "$pid" 2>/dev/null || true;fi
    rm -rf "$t"
}
trap cleanup EXIT
mkdir "$t/classes"
javac -encoding UTF-8 -d "$t/classes" src/dev/terra/emu/{GuestScreen,TouchStream,Rfb,Machine,ArmAndroid,OpenHarmony,HarmonyInstaller,ImageTransfer,AndroidGuest}.java tests/*.java
java -cp "$t/classes" DisplayProtocolTest
java -cp "$t/classes" dev.terra.emu.TouchTest
java -cp "$t/classes" dev.terra.emu.HarmonyTest
java -cp "$t/classes" dev.terra.emu.AndroidGuestTest
java -cp "$t/classes" dev.terra.emu.MachineTest "$@"
out="$PWD/out/tests"
mkdir -p "$out"
cd "$t"
runner=()
if [[ "$(uname -m)" != aarch64 ]];then runner=("${ARM_RUNNER:-qemu-aarch64}");fi
cp "$work/fw/check.img" .
mapfile -t argv < <(java -cp classes Commands . DEMO "$work/lib/arm64-v8a" "$work/fw")
"${runner[@]}" "${argv[@]}" >"$out/demo.log" 2>&1 & pid=$!
for i in {1..100}; do if [[ -S control ]];then break;fi;sleep .1;done
sleep 7
timeout 15 java -cp classes DisplayTest . "$out/before.png" enter
sleep 1
timeout 15 java -cp classes DisplayTest . "$out/after.png"
if cmp -s "$out/before.png" "$out/after.png";then echo 'No keyboard response';exit 1;fi
echo "Check $out/after.png for Keyboard OK"
