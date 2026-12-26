"""Attach TerraEmu's optional Android MMIO peripheral to upstream QEMU 10.2.4."""
import sys
import shutil
from pathlib import Path
src = Path(sys.argv[1]) / 'hw/arm/virt.c'
text = src.read_text()
if '#include "terra-android.inc"' not in text:
    for marker, repl in [
        ('static void create_rtc(const VirtMachineState *vms)',
         '#include "terra-android.inc"\n\nstatic void create_rtc(const VirtMachineState *vms)'),
        ('    create_rtc(vms);', '    create_rtc(vms);\n    if (terra_android) { terra_create(vms); }'),
        ('    object_class_property_add_bool(oc, "mte", virt_get_mte, virt_set_mte);',
         '    object_class_property_add_bool(oc, "mte", virt_get_mte, virt_set_mte);\n'
         '    object_class_property_add_bool(oc, "terra-android", terra_get_android, terra_set_android);\n'
         '    object_class_property_add_bool(oc, "terra-large", terra_get_large, terra_set_large);')
    ]:
        if text.count(marker) != 1:
            raise RuntimeError(f"Unknown virt board source, expected {marker}")
        text = text.replace(marker, repl)
    src.write_text(text)
shutil.copyfile(Path(__file__).with_name('terra-android.inc'), src.with_name('terra-android.inc'))
