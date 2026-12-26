/* SPDX-License-Identifier: GPL-2.0-only
 * Android SDK Ranchu support for QEMU virt. Only created when requested.
 * Device ABI: Linux goldfishfb and goldfish_events, android-goldfish-3.18.
 */
#include "ui/console.h"
#include "ui/input.h"
#include "hw/irq.h"
#include "qemu/units.h"

#define TERRA_TYPE "terra-android-ui"
#define TERRA_FIFO 768
typedef struct TerraUI {
    SysBusDevice parent;
    MemoryRegion mmio;
    QemuConsole *console;
    qemu_irq fb_irq, input_irq;
    uint32_t base, mask, pending, page, axis[2], fifo[TERRA_FIFO];
    unsigned idx, used, width, height, tracking;
    uint64_t ram_base, ram_end;
    uint8_t *guest;
    bool blank, dirty, contact, pressed, moved;
} TerraUI;

static bool terra_android, terra_large;
static bool terra_get_android(Object *o, Error **errp) { return terra_android; }
static bool terra_get_large(Object *o, Error **errp) { return terra_large; }
static void terra_set_android(Object *o, bool on, Error **errp) { terra_android = on; }
static void terra_set_large(Object *o, bool on, Error **errp) { terra_large = on; }

/* Copy only dirty frames from the assigned bank of guest RAM. Never use an
 * arbitrary physical address for I/O, even if a guest changes FB_SET_BASE.
 */
static void terra_paint(void *opaque)
{
    TerraUI *s = opaque;
    uint64_t bytes = (uint64_t)s->width * s->height * 2;
    DisplaySurface *ds = qemu_console_surface(s->console);
    if (!s->dirty || !ds || surface_width(ds) != s->width ||
        surface_height(ds) != s->height || surface_bits_per_pixel(ds) != 32) {
        return;
    }
    s->dirty = false;
    bool valid = !s->blank && s->base >= s->ram_base &&
                 (uint64_t)s->base + bytes <= s->ram_end;
    for (unsigned y = 0; y < s->height; y++) {
        uint32_t *dst = (uint32_t *)(surface_data(ds) + y * surface_stride(ds));
        if (!valid) {
            memset(dst, 0, s->width * 4);
            continue;
        }
        uint8_t *src = s->guest + (s->base - s->ram_base) + y * s->width * 2;
        for (unsigned x = 0; x < s->width; x++) {
            uint32_t c = lduw_le_p(src + x * 2);
            uint32_t rgb = ((c & 0xf800) << 8) | ((c & 0x7e0) << 5) |
                           ((c & 0x1f) << 3);
            dst[x] = 0xff000000 | rgb | ((rgb >> 5) & 0x070007) |
                     ((rgb >> 6) & 0x000300);
        }
    }
    dpy_gfx_update(s->console, 0, 0, s->width, s->height);
}
static void terra_refresh(void *opaque)
{
    ((TerraUI *)opaque)->dirty = true;
}
static const GraphicHwOps terra_graphics = {
    .gfx_update = terra_paint, .invalidate = terra_refresh,
};

static uint32_t terra_cap(uint32_t page, unsigned offset)
{
    /* Name, EV_KEY/EV_ABS, BTN_TOUCH, ABS_MT_SLOT/X/Y/TRACKING_ID. */
    static const char name[] = "qwerty2";
    switch (page) {
    case 0:
        return offset < sizeof(name) - 1 ? name[offset] : 0;
    case 0x10000: return offset == 0 ? 0x0b : 0;
    case 0x10001:
        if (offset == 0) { return 0xfe; }
        if (offset < 15) { return 0xff; }
        if (offset == 15) { return 0x4c; }
        if (offset == 19) { return 0x40; } /* BACK */
        if (offset == 17) { return 0x08; } /* MENU */
        if (offset == 21) { return 0x10; } /* HOME */
        if (offset == 72) { return 0x10; } /* APP_SWITCH */
        if (offset == 41) { return 0x04; } /* BTN_TOUCH */
        return 0;
    case 0x10003:
        if (offset == 5) { return 0x80; }
        if (offset == 6) { return 0x60; }
        return offset == 7 ? 0x02 : 0;
    case 0x20003:
        if (offset % 16 != 4) { return 0; }
        switch (offset / 16) {
        case 47: return 4;
        case 53: case 54: return INPUT_EVENT_ABS_MAX;
        case 57: return 65535;
        default: return 0;
        }
    default: return 0;
    }
}
static uint64_t terra_read(void *opaque, hwaddr off, unsigned size)
{
    TerraUI *s = opaque;
    if (off >= 0x1008) { return terra_cap(s->page, off - 0x1008); }
    switch (off) {
    case 0: return s->width;
    case 4: return s->height;
    case 8: {
        uint32_t v = s->pending & s->mask;
        s->pending = 0;
        qemu_irq_lower(s->fb_irq);
        return v;
    }
    case 12: return s->mask;
    case 28: return (s->width * 254 + 800) / 1600;
    case 32: return (s->height * 254 + 800) / 1600;
    case 36: return 4; /* RGB565 */
    case 0x1000: {
        if (!s->used) { return 0; }
        uint32_t val = s->fifo[s->idx++];
        s->idx %= TERRA_FIFO;
        if (--s->used == 0) { qemu_irq_lower(s->input_irq); }
        return val;
    }
    case 0x1004:
        switch (s->page) {
        case 0: return 7;
        case 0x10000: return 1;
        case 0x10001: return 73;
        case 0x10003: return 8;
        case 0x20003: return 58 * 16;
        default: return 0;
        }
    default: return 0;
    }
}
static void terra_write(void *opaque, hwaddr off, uint64_t v, unsigned size)
{
    TerraUI *s = opaque;
    switch (off) {
    case 12: s->mask = v & 3; break;
    case 16:
        s->base = v;
        s->dirty = true;
        s->pending |= 2;
        break;
    case 24: s->blank = v != 0; s->dirty = true; break;
    case 0x1000: s->page = v; return;
    default: return;
    }
    qemu_set_irq(s->fb_irq, !!(s->pending & s->mask));
}
static const MemoryRegionOps terra_ops = {
    .read = terra_read, .write = terra_write, .endianness = DEVICE_LITTLE_ENDIAN,
    .valid = { .min_access_size = 1, .max_access_size = 4 },
    .impl = { .min_access_size = 1, .max_access_size = 4 },
};
static void terra_emit(TerraUI *s, unsigned type, unsigned code, int value)
{
    uint32_t words[3] = {type, code, value};
    if (s->used + 3 > TERRA_FIFO) { return; }
    for (int i = 0; i < 3; i++) {
        s->fifo[(s->idx + s->used++) % TERRA_FIFO] = words[i];
    }
    qemu_irq_raise(s->input_irq);
}
static void terra_event(DeviceState *dev, QemuConsole *src, InputEvent *event)
{
    TerraUI *s = (TerraUI *)dev;
    if (event->type == INPUT_EVENT_KIND_ABS) {
        InputMoveEvent *a = event->u.abs.data;
        if ((unsigned)a->axis < 2) {
            s->axis[a->axis] = CLAMP(a->value, 0, INPUT_EVENT_ABS_MAX);
            s->moved = true;
        }
    } else if (event->type == INPUT_EVENT_KIND_BTN) {
        InputBtnEvent *b = event->u.btn.data;
        if (b->button == INPUT_BUTTON_LEFT) { s->pressed = b->down; }
    } else if (event->type == INPUT_EVENT_KIND_KEY) {
        InputKeyEvent *key = event->u.key.data;
        unsigned n = qemu_input_key_value_to_qcode(key->key);
        if (n < qemu_input_map_qcode_to_linux_len) {
            unsigned k = qemu_input_map_qcode_to_linux[n];
            if (k == 1) { k = 158; } /* Escape -> Android Back */
            if (!k || k > 158) { return; }
            /* Toolbar F1..F4 -> HOME, APP_SWITCH, POWER, MENU. */
            if (k >= 59 && k <= 62) {
                static const unsigned android_keys[] = {172, 580, 116, 139};
                k = android_keys[k - 59];
            }
            terra_emit(s, 1, k, key->down);
        }
    }
}
static void terra_sync(DeviceState *dev)
{
    TerraUI *s = (TerraUI *)dev;
    if (s->pressed == s->contact && (!s->pressed || !s->moved)) { return; }
    if (s->used + (s->pressed ? 36 : 18) > TERRA_FIFO) { return; }
    terra_emit(s, 3, 47, 0); /* select slot zero */
    if (s->pressed != s->contact) {
        int id = s->pressed ? (++s->tracking & 65535) : -1;
        terra_emit(s, 3, 57, id);
    }
    if (s->pressed) {
        terra_emit(s, 3, 53, s->axis[0]);
        terra_emit(s, 3, 54, s->axis[1]);
    }
    if (s->pressed != s->contact) { terra_emit(s, 1, 330, s->pressed); }
    terra_emit(s, 0, 0, 0);
    s->contact = s->pressed;
    s->moved = false;
}
static const QemuInputHandler terra_handler = {
    .name = "TerraEmu touchscreen", .event = terra_event, .sync = terra_sync,
    .mask = INPUT_EVENT_MASK_ABS | INPUT_EVENT_MASK_BTN | INPUT_EVENT_MASK_KEY,
};
static void terra_realize(DeviceState *dev, Error **errp)
{
    TerraUI *s = (TerraUI *)dev;
    s->width = terra_large ? 600 : 480;
    s->height = terra_large ? 1024 : 800;
    s->console = graphic_console_init(dev, 0, &terra_graphics, s);
    qemu_console_resize(s->console, s->width, s->height);
    qemu_input_handler_register(dev, &terra_handler);
}
static void terra_class(ObjectClass *oc, const void *data)
{
    DEVICE_CLASS(oc)->realize = terra_realize;
    DEVICE_CLASS(oc)->user_creatable = false;
}
static const TypeInfo terra_info = {
    .name = TERRA_TYPE, .parent = TYPE_SYS_BUS_DEVICE,
    .instance_size = sizeof(TerraUI), .class_init = terra_class,
};
static void terra_register(void) { type_register_static(&terra_info); }
type_init(terra_register)

static void terra_create(VirtMachineState *vms)
{
    MachineState *ms = MACHINE(vms);
    DeviceState *dev = qdev_new(TERRA_TYPE);
    TerraUI *s = (TerraUI *)dev;
    const hwaddr addr = 0x09100000;
    const char *names[] = { "generic,goldfish-fb", "generic,goldfish-events-keypad" };
    s->ram_base = vms->memmap[VIRT_MEM].base;
    s->ram_end = s->ram_base + ms->ram_size;
    s->guest = memory_region_get_ram_ptr(ms->ram);
    s->fb_irq = qdev_get_gpio_in(vms->gic, 10);
    s->input_irq = qdev_get_gpio_in(vms->gic, 11);
    memory_region_init_io(&s->mmio, OBJECT(dev), &terra_ops, s, "terra-ui", 0x2000);
    memory_region_add_subregion(get_system_memory(), addr, &s->mmio);
    sysbus_realize_and_unref(SYS_BUS_DEVICE(dev), &error_fatal);
    for (unsigned i = 0; i < 2; i++) {
        uint64_t base = addr + i * 0x1000;
        g_autofree char *node = g_strdup_printf("/terra@%" PRIx64, base);
        qemu_fdt_add_subnode(ms->fdt, node);
        qemu_fdt_setprop_string(ms->fdt, node, "compatible", names[i]);
        qemu_fdt_setprop_sized_cells(ms->fdt, node, "reg", 2, base, 2, 0x1000ULL);
        qemu_fdt_setprop_cells(ms->fdt, node, "interrupts",
                               GIC_FDT_IRQ_TYPE_SPI, 10 + i, GIC_FDT_IRQ_FLAGS_LEVEL_HI);
    }
}
