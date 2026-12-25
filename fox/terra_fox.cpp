// SPDX-License-Identifier: GPL-3.0-or-later
// Built into OrangeFox Recovery, not a standalone executable or a Binder API.
#include "terra_fox.h"

#if defined(OF_ADVANCED_SECURITY) && !defined(OF_DEVICE_WITHOUT_PERSIST) && \
    defined(TW_INCLUDE_CRYPTO) && defined(TW_INCLUDE_FBE) && defined(TW_INCLUDE_FBE_METADATA_DECRYPT)
#include <cerrno>
#include <cstdint>
#include <sys/stat.h>
#include <string>
#include <sys/syscall.h>
#include <unistd.h>
#include "data.hpp"
#include "gui/gui.h"
#include "partitions.hpp"
#include "variables.h"

namespace {
// Only the main thread touches these flags. Never persist authentication.
bool in_page = false;
pid_t confirmed_process = 0;
pid_t persist_checked_process = 0;
bool lock_seen = false;

bool main_thread() {
    return syscall(SYS_gettid) == getpid();
}

bool idle() {
    return DataManager::GetStrValue(TW_ACTION_BUSY) == "0" &&
           DataManager::GetStrValue(TW_SIMULATE_ACTIONS) == "0";
}

bool no_pending_requests() {
    // OrangeFox uses /data/cache on A/B devices, as well as /tmp.
    // Unknown file status is treated as a request to defer to native recovery.
    for (const char* path : {SCRIPT_FILE_TMP, "/cache/recovery/command",
                             "/cache/recovery/openrecoveryscript", "/data/cache/command",
                             "/data/cache/recovery/openrecoveryscript", "/data/cache/recovery/command"}) {
        struct stat st{};
        if (lstat(path, &st) == 0 || errno != ENOENT) return false;
    }
    return true;
}

bool safe_session() {
    if (persist_checked_process != getpid() || lock_seen || !idle()) return false;
    // tw_fastboot_mode indicates feature availability. The boot-mode property
    // set by main() identifies an actual fastbootd session.
    for (const char* key : {"fox_use_pass", "tw_gui_done", "tw_enable_fastboot",
                            "tw_enable_adb_backup", "of_decrypt_from_menu",
                            "fox_startup_executed", "property.ro.twrp.fastbootd",
                            "property.orangefox.crash_counter", "property.orangefox.adb.status"}) {
        if (DataManager::GetStrValue(key) != "0") return false;
    }
#ifdef TW_HAS_MTP
    if (PartitionManager.is_MTP_Enabled()) return false;
#endif
    const auto adb = DataManager::GetStrValue("property.init.svc.adbd");
    return (adb.empty() || adb == "stopped") && no_pending_requests();
}

bool supported() {
    // OrangeFox fox_16.0 pages/mount.xml dispatches type 3 to decrypt_pin.
    // PartitionManager also processes sibling profiles during owner unlock.
    // Decline such devices rather than requesting authentication for them.
    const auto* users = PartitionManager.Get_Users_List();
    return users && users->size() == 1 && users->front().userId == "0" &&
           users->front().type == 3 && DataManager::GetStrValue(TW_IS_FBE) == "1" &&
           DataManager::GetStrValue(TW_CRYPTO_PWTYPE) == "3" &&
           DataManager::GetStrValue("tw_crypto_pwtype_0") == "3";
}

int current_state() {
    if (!safe_session() || !supported()) return TERRA_FOX_UNAVAILABLE;
    const auto& owner = PartitionManager.Get_Users_List()->front();
    if (!owner.isDecrypted)
        return DataManager::GetStrValue(TW_IS_ENCRYPTED) == "1"
                   ? TERRA_FOX_LOCKED : TERRA_FOX_UNAVAILABLE;
    // Metadata-only access to /data does not establish owner access.
    if (DataManager::GetStrValue(TW_IS_ENCRYPTED) != "0" ||
        DataManager::GetStrValue(TW_IS_DECRYPTED) != "1" ||
        PartitionManager.Is_Mounted_By_Path("/data") != 1)
        return TERRA_FOX_UNAVAILABLE;
    return TERRA_FOX_UNLOCKED;
}

int native_page() {
    if (DataManager::SetValue(FOX_ENCRYPTED_DEVICE, std::string("1")) != 0 ||
        DataManager::SetValue("tw_crypto_user_id", std::string("0")) != 0 ||
        DataManager::GetStrValue("tw_crypto_user_id") != "0")
        return TERRA_FOX_UNAVAILABLE;

    // Use the startup page, with ORS/Fox command input disabled and the
    // normal stop-on-page-done behavior. OrangeFox owns the entire prompt.
    if (gui_startPage("decrypt", 0, 1) != 0) return TERRA_FOX_UNAVAILABLE;

    // The theme can finish the page just before operation_end clears tw_busy.
    // Never inspect the profile vector while the native action is still busy.
    for (int i=0; i<50 && DataManager::GetStrValue(TW_ACTION_BUSY) == "1"; ++i)
        usleep(10000);

    const int state = current_state();
    if (state != TERRA_FOX_UNLOCKED) return state;
    // runPages changes to main before returning, whose clear_vars action
    // resets tw_operation_state and tw_crypto_user_id. Do not rely on either.
    if (DataManager::GetStrValue("tw_page_done") != "1" ||
        DataManager::GetStrValue("tw_gui_done") != "0" ||
        DataManager::GetStrValue("tw_operation") != "Decrypt" ||
        DataManager::GetStrValue("tw_operation_status") != "0" ||
        DataManager::GetStrValue("data_decrypted") != "1")
        return TERRA_FOX_UNAVAILABLE;
    return TERRA_FOX_UNLOCKED;
}
}  // namespace

extern "C" void terra_fox_persist_checked(int lock_disabled) {
    if (!main_thread()) return;
    if (lock_disabled != 1) {
        lock_seen = true;
        return;
    }
    // During Process_Fstab_Line the /persist partition is mounted, but has
    // not yet been registered with PartitionManager. Don't mount it here.
    struct stat root{}, persist{};
    if (lstat("/", &root) == 0 && lstat("/persist", &persist) == 0 &&
        S_ISDIR(persist.st_mode) && root.st_dev != persist.st_dev)
        persist_checked_process = getpid();
}

extern "C" int terra_fox_session_allowed(void) {
    if (!main_thread() || in_page) return 0;
    // The native ctl.stop before the startup hook is asynchronous. Let init
    // finish stopping adbd without sending any service commands ourselves.
    for (int i=0; i<50; ++i) {
        const auto service = DataManager::GetStrValue("property.init.svc.adbd");
        if (service != "running" && service != "stopping") break;
        usleep(10000);
    }
    return safe_session();
}

extern "C" int terra_fox_owner_state(void) {
    if (!main_thread() || in_page) return TERRA_FOX_UNAVAILABLE;
    const int state = current_state();
    if (state != TERRA_FOX_UNLOCKED) confirmed_process = 0;
    return state == TERRA_FOX_UNLOCKED && confirmed_process != getpid() ? TERRA_FOX_UNAVAILABLE : state;
}

extern "C" int terra_fox_request_owner_unlock(void) {
    const int state = terra_fox_owner_state();
    if (state != TERRA_FOX_LOCKED) return state;
    in_page = true;
    const int result = native_page();
    in_page = false;
    confirmed_process = result == TERRA_FOX_UNLOCKED ? getpid() : 0;
    return result;
}
#else
extern "C" void terra_fox_persist_checked(int) {}
extern "C" int terra_fox_session_allowed(void) { return 0; }
extern "C" int terra_fox_owner_state(void) { return TERRA_FOX_UNAVAILABLE; }
extern "C" int terra_fox_request_owner_unlock(void) { return TERRA_FOX_UNAVAILABLE; }
#endif
