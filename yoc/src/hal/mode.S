init:
    push.w {r0-r3, r12, lr}
    bl locked
    cmp r0, #0
    pop.w {r0-r3, r12, lr}
    it ne
    movne r1, #6
    str.w r1, [r5, #0x194]
    bx lr

request:
    push.w {r0-r3, r12, lr}
    sub sp, #8
    mov r0, r9
    adr.w r1, command
    mov r2, sp
    blx #0x11a940
    cmp r0, #0
    bmi ordinary
    ldr r2, [sp]
    ldr r3, [sp, #60]
    cmp r2, #1
    bne release
    cmp r3, #6
    bne ordinary
    adr.w r1, on
    b store
release:
    cmp r2, #0
    bne ordinary
    cmp r3, #5
    bne ordinary
    adr.w r1, off
store:
    adr.w r0, key
    blx #0x11ae50
ordinary:
    ldr r2, [sp, #60]
    cmp r2, #5
    beq check
    cmp r2, #4
    beq check
    cmp r2, #0
    bne done
check:
    bl locked
    cmp r0, #0
    beq done
    movs r0, #6
    str r0, [sp, #60]
done:
    add sp, #8
    pop.w {r0-r3, r12, lr}
    ldr.w r1, [r5, #0x194]
    bx lr

manual:
    push.w {r0-r3, r12, lr}
    bl locked
    cmp r0, #0
    pop.w {r0-r3, r12, lr}
    it ne
    movne r0, #6
    str.w r0, [r5, #0x194]
    bx lr

locked:
    push {r3, lr}
    adr.w r0, key
    movs r1, #0
    blx #0x11b660
    pop {r3, pc}

.align 2
command:
    .asciz "onn_menu_bypass"
key:
    .asciz "vendor.media.audiohal.onn_bypass"
on:
    .asciz "1"
off:
    .asciz "0"
