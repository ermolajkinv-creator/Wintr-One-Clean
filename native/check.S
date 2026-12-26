# Original BIOS boot sector. Tests the CPU, text output and virtual keyboard.
.code16
.global _start
_start:
    cli
    xorw %ax, %ax
    movw %ax,%ss
    movw $0x7c00,%sp
    movw %ax,%ds
    sti
    cld
    movw $3,%ax
    int $0x10
    movw $0xb800,%ax
    movw %ax,%es
    xorw %di,%di
    movw $0x1120,%ax
    movw $2000,%cx
    rep stosw
    movw $668,%di
    movb $0x1b,%ah
    movw $top,%si
    call print
    movw $994,%di
    movb $0x1f,%ah
    movw $title,%si
    call print
    movw $1314,%di
    movb $0x1a,%ah
    movw $boot,%si
    call print
    movw $1954,%di
    movb $0x1f,%ah
    movw $hint,%si
    call print
    movw $2908,%di
    movb $0x1b,%ah
    movw $top,%si
    call print
wait_key:
    xorw %ax,%ax
    int $0x16
    movw $2274,%di
    movb $0x1a,%ah
    movw $ok,%si
    call print
    jmp wait_key
print:
    lodsb
    testb %al,%al
    jz done
    stosw
    jmp print
done:
    ret
top: .asciz "=================================================="
title: .asciz "TerraEmu   /   x86 virtual machine"
boot: .asciz "CPU, BIOS and display                    OK"
hint: .asciz "Press Enter to test the keyboard."
ok: .asciz "Keyboard                                 OK"
.org 510
.word 0xaa55
