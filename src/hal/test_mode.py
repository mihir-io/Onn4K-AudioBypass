"""Execute the actual modified Thumb paths, with Android library calls mocked."""
from pathlib import Path
from struct import pack, unpack
from itertools import product
import sys
from unicorn import Uc, UC_ARCH_ARM, UC_MODE_THUMB, UC_HOOK_CODE
from unicorn.arm_const import *
from build_mode import STOCK, TRUEHD, patch, ENTRY

HAL = 0x300000
SP = 0x402000
PROP = 'vendor.media.audiohal.onn_bypass'


def check(folder, tag, digest):
    data = (folder / (tag + '.so')).read_bytes()
    image, changes = patch(data, digest)
    test = Uc(UC_ARCH_ARM, UC_MODE_THUMB)
    test.mem_map(0, 0x500000)
    test.mem_write(0x6ab20, bytes(image[0x69b20:0x11eaf0]))
    test.mem_write(ENTRY-0x200, changes[-1][1])
    reg = test.reg_read
    write = test.reg_write
    def string(at):
        return bytes(test.mem_read(at, 64)).split(b'\0')[0].decode()
    def word(at):
        return unpack('<I', test.mem_read(at, 4))[0]
    def intercept(uc, pc, size, unused):
        nonlocal lock
        a, b = reg(UC_ARM_REG_R0), reg(UC_ARM_REG_R1)
        assert reg(UC_ARM_REG_SP) % 8 == 0
        if pc == 0x11a940:
            assert string(b) == 'onn_menu_bypass' and a == reg(UC_ARM_REG_R9)
            if command is not None:
                test.mem_write(reg(UC_ARM_REG_R2), pack('<i', command))
            result = -1 if command is None else 0
        elif pc == 0x11ae50:
            assert string(a) == PROP
            lock = int(string(b))
            result = 0
        else:
            assert pc == 0x11b660 and string(a) == PROP and b == 0
            result = lock
        for r in (UC_ARM_REG_R1, UC_ARM_REG_R2, UC_ARM_REG_R3, UC_ARM_REG_R12):
            write(r, 0xbad0)
        write(UC_ARM_REG_R0, result)
        write(UC_ARM_REG_PC, reg(UC_ARM_REG_LR))
    for addr in (0x11a940, 0x11ae50, 0x11b660):
        test.hook_add(UC_HOOK_CODE, intercept, begin=addr, end=addr)
    count = 0
    for lock in (0, 1):
        write(UC_ARM_REG_R5, HAL)
        write(UC_ARM_REG_SP, SP)
        test.emu_start(0x7992b, 0x79930, count=100)
        assert word(HAL+0x194) == 5 + lock and reg(UC_ARM_REG_SP) == SP
        count += 1
    for initial, last, mode, command in product((0,1), (0,4,5,6), range(10), (None,0,1,2)):
        lock = initial
        expected = command if (command,mode) in ((1,6),(0,5)) else lock
        write(UC_ARM_REG_SP, SP)
        write(UC_ARM_REG_R4, HAL + 0x1000)
        write(UC_ARM_REG_R5, HAL)
        write(UC_ARM_REG_R9, 0x200000)
        test.mem_write(SP+28, pack('<I', mode))
        test.mem_write(HAL+0x194, pack('<I', last))
        test.emu_start(0x7a951, 0x7a980 if mode == 7 else 0x7aacc, count=150)
        assert reg(UC_ARM_REG_PC) == (0x7a980 if mode == 7 else 0x7aacc)
        assert lock == expected and reg(UC_ARM_REG_SP) == SP
        assert reg(UC_ARM_REG_R5) == HAL and reg(UC_ARM_REG_R9) == 0x200000
        assert test.mem_read(HAL+0x11f7,1)[0] == int(mode == 7)
        result = 6 if lock and mode in (0,4,5,7) else 5 if mode == 7 else mode
        assert word(HAL+0x194) == result, (initial, mode, command, result)
        count += 1
    print(tag, count, 'mode tests passed')


if __name__ == '__main__':
    check(Path(sys.argv[1]), 'stock', STOCK)
    check(Path(sys.argv[1]), 'truehd', TRUEHD)
