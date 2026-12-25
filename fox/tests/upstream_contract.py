"""Check the OrangeFox startup/page contract without invoking any target code."""
from pathlib import Path
import sys

root=Path(sys.argv[1])
def source(name):
    return (root/name).read_text()
def ordered(name,*pieces):
    text=source(name)
    pos=0
    for part in pieces:
        i=text.find(part,pos)
        if i<0: raise SystemExit(f"Changed OrangeFox contract in {name}: {part}")
        pos=i+len(part)

theme="gui/theme/portrait_hdpi"
ordered("twrp.cpp",'property_set("orangefox.crash_counter", crash_prop_val)',
        'property_set("ctl.stop", "adbd")','property_set("orangefox.adb.status", "0")')
ordered("twrp.cpp",'SetProperty(TW_FASTBOOT_MODE_PROP, startup.Get_Fastboot_Mode() ? "1" : "0")',
        "PartitionManager.Process_Fstab(", "gui_loadResources();","process_recovery_mode(adb_bu_fifo,")
ordered("partition.cpp",'Mount_Point == "/persist"','mounted || Mount(false)',
        'DataManager::LoadPersistValues();','DataManager::FindPasswordBackup();')
ordered("variables.h",'TW_FASTBOOT_MODE_PROP','"ro.twrp.fastbootd"')
for key in ['"fox_startup_executed"','TW_ACTION_BUSY','TW_SIMULATE_ACTIONS',
            '"tw_gui_done"','"tw_enable_fastboot"','"tw_enable_adb_backup"']:
    ordered('data.cpp',f'mData.SetValue({key}, "0")')
for key in ['fox_use_pass','of_decrypt_from_menu']:
    ordered(theme+'/resources/vars.xml',f'name="{key}" value="0"')
ordered("partition.cpp","PartitionManager.Parse_Users();",
        "DataManager::SetValue(TW_CRYPTO_PWTYPE, pwd_type);",
        'DataManager::SetValue("tw_crypto_pwtype_0", pwd_type);')
ordered("partitionmanager.cpp","void TWPartitionManager::Post_Decrypt(",
        "DataManager::SetValue(TW_IS_DECRYPTED, 1);", "dat->Mount(false)")
ordered("partitionmanager.cpp","int TWPartitionManager::Decrypt_Device(",
        "Mark_User_Decrypted(user_id);", 'Post_Decrypt("");')
ordered("gui/action.cpp","int GUIAction::decrypt(", 'operation_start("Decrypt");',
        "op_status = PartitionManager.Decrypt_Device(", 'if (userID != "0")',
        "DataManager::SetValue(TW_IS_ENCRYPTED, 0);", "operation_end(op_status);")
ordered(theme+'/pages/mount.xml','<page name="decrypt">',
        'var1="tw_crypto_pwtype" var2="3"', 'function="page">decrypt_pin',
        '<page name="trydecrypt">','<action function="decrypt"/>',
        'var1="tw_operation_status" var2="0"', 'data_decrypted=1', 'tw_page_done=1')
ordered("gui/gui.cpp", "static int runPages(", 'SetValue("tw_page_done", 0);',
        'SetValue("tw_gui_done", 0);','gui_changePage("main");')
ordered(theme+'/pages/main.xml', '<page name="main">', 'function="page">clear_vars')
ordered(theme+'/pages/universal.xml', '<page name="clear_vars">',
        'tw_operation_state=0', 'tw_crypto_user_id=</action>')
print("OrangeFox startup, owner PIN dispatch, authorization and page reset contract passed.")
