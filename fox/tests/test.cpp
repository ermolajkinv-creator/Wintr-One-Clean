// Host tests only. No credential values or Android services.
#include "terra_fox.h"
#include "data.hpp"
#include "gui/gui.h"
#include "partitions.hpp"
#include "variables.h"
#include <cassert>
#include <cstring>
#include <iostream>
#include <map>
#include <thread>
#include <cerrno>
#include <sys/stat.h>

using namespace std;
static map<string,string> flags;
static vector<users_struct> users;
static bool mounted, unavailable, write_fails, persist_mount, mtp;
static int pending;
extern "C" int __wrap_lstat(const char *path,struct stat *s) {
    if (!strcmp(path,"/") || !strcmp(path,"/persist")) {
        s->st_mode=S_IFDIR;
        s->st_dev=(!strcmp(path,"/persist") && persist_mount)?2:1;
        return 0;
    }
    if (pending==1 && !strcmp(path,SCRIPT_FILE_TMP)) return 0;
    errno=pending==2 ? EACCES : ENOENT;
    return -1;
}
bool TWPartitionManager::is_MTP_Enabled() {return mtp;}
enum Action { CANCEL, WRONG, ERROR, PAGE_ONLY, STATUS_FAILED, NO_OWNER, NO_MOUNT,
              NO_DECRYPT, STILL_ENCRYPTED, NO_SUCCESS_PAGE, CHANGED_PROFILE, SIMULATION, QUIT, SUCCESS };
static Action selected;
static int calls;
TWPartitionManager PartitionManager;
vector<users_struct>* TWPartitionManager::Get_Users_List() {
    return unavailable ? nullptr : &users;
}
int TWPartitionManager::Is_Mounted_By_Path(string path) {
    assert(path == "/data"); return mounted;
}
string DataManager::GetStrValue(const string& key) {
    return flags.count(key) ? flags.at(key) : "";
}
int DataManager::SetValue(const string& key,const string& val,int persist) {
    assert(!persist);
    assert((key==FOX_ENCRYPTED_DEVICE && val=="1") || (key=="tw_crypto_user_id" && val=="0"));
    if (write_fails) return -1;
    flags[key]=val;
    return 0;
}
int gui_startPage(const char *page,int commands,int stop_on_done) {
    assert(!strcmp(page,"decrypt") && commands==0 && stop_on_done==1);
    assert(flags.at("tw_crypto_user_id")=="0");
    assert(terra_fox_request_owner_unlock()==TERRA_FOX_UNAVAILABLE);
    ++calls;
    if (selected==ERROR) return -1;
    flags["tw_page_done"]="1";
    if (selected==CANCEL) return 0;
    flags["tw_operation"]="Decrypt";
    flags["tw_operation_state"]="1";
    flags["tw_operation_status"]=selected==STATUS_FAILED || selected==WRONG ? "1" : "0";
    if (selected==WRONG || selected==PAGE_ONLY) return 0;
    if (selected!=NO_OWNER) users[0].isDecrypted=true;
    flags[TW_IS_ENCRYPTED]=selected==STILL_ENCRYPTED ? "1" : "0";
    flags[TW_IS_DECRYPTED]=selected==NO_DECRYPT ? "0" : "1";
    if (selected!=NO_SUCCESS_PAGE) flags["data_decrypted"]="1";
    if (selected==CHANGED_PROFILE) users[0].userId="10";
    if (selected==NO_MOUNT) mounted=false;
    if (selected==SIMULATION) flags[TW_SIMULATE_ACTIONS]="1";
    // runPages leaves via main/clear_vars and clears these fields.
    flags["tw_operation_state"]="0";
    flags["tw_crypto_user_id"]="";
    if (selected==QUIT) flags["tw_gui_done"]="1";
    return 0;
}
static void reset() {
    calls=0;
    mounted=true;
    unavailable=write_fails=false;
    users={{"0","",3,false}};
    flags={{TW_ACTION_BUSY,"0"},{TW_SIMULATE_ACTIONS,"0"},{TW_IS_ENCRYPTED,"1"},
           {TW_IS_DECRYPTED,"0"},{TW_IS_FBE,"1"},{TW_CRYPTO_PWTYPE,"3"},
           {"tw_crypto_pwtype_0","3"},{"tw_gui_done","0"}};
    for (const char* key : {"fox_use_pass", "tw_enable_fastboot",
                            "tw_enable_adb_backup", "of_decrypt_from_menu",
                            "fox_startup_executed", "property.ro.twrp.fastbootd",
                            "property.orangefox.crash_counter", "property.orangefox.adb.status"})
        flags[key]="0";
    pending=0; mtp=false;
}
static void denied() {
    assert(terra_fox_request_owner_unlock()==TERRA_FOX_UNAVAILABLE);
    assert(calls==0);
}
int main() {
    reset(); assert(!terra_fox_session_allowed()); denied();
    terra_fox_persist_checked(1);
    assert(!terra_fox_session_allowed()); denied();
    persist_mount=true;
    terra_fox_persist_checked(1);
    persist_mount=false;
    assert(terra_fox_session_allowed());
    assert(terra_fox_owner_state()==TERRA_FOX_LOCKED);
    for(const char* key: {"fox_use_pass","tw_enable_fastboot","tw_enable_adb_backup",
                          "of_decrypt_from_menu","tw_gui_done","tw_busy","tw_simulate_actions",
                          "property.ro.twrp.fastbootd","property.orangefox.crash_counter",
                          "property.orangefox.adb.status","fox_startup_executed"}) {
        reset(); flags[key]="1"; assert(!terra_fox_session_allowed()); denied();
        flags.erase(key); assert(!terra_fox_session_allowed()); denied();
    }
    reset(); flags["property.init.svc.adbd"]="running"; assert(!terra_fox_session_allowed()); denied();
    reset(); pending=1; assert(!terra_fox_session_allowed()); denied();
    reset(); pending=2; assert(!terra_fox_session_allowed()); denied();
    reset(); mtp=true; assert(!terra_fox_session_allowed()); denied();
    reset(); unavailable=true; denied();
    reset(); users.clear(); denied();
    reset(); users.push_back({"11","",3,false}); denied();
    reset(); users[0].userId="11"; denied();
    reset(); users[0].isDecrypted=true; flags[TW_IS_DECRYPTED]="1"; flags[TW_IS_ENCRYPTED]="0"; denied();
    for (int type : {-1,0,1,2,4,9}) {
        reset(); flags[TW_CRYPTO_PWTYPE]=flags["tw_crypto_pwtype_0"]=to_string(type);
        users[0].type=type; denied();
    }
    reset(); flags[TW_SIMULATE_ACTIONS]="1"; denied();
    reset(); flags[TW_ACTION_BUSY]="1"; denied();
    reset(); flags[TW_IS_FBE]="0"; denied();
    reset(); flags.erase("tw_crypto_pwtype_0"); denied();
    reset(); write_fails=true; denied();
    reset(); thread worker(denied); worker.join();

    for (Action a : {CANCEL, WRONG, ERROR, PAGE_ONLY, STATUS_FAILED, NO_OWNER,
                     NO_MOUNT, NO_DECRYPT, STILL_ENCRYPTED, NO_SUCCESS_PAGE, CHANGED_PROFILE, SIMULATION, QUIT}) {
        reset(); selected=a;
        assert(terra_fox_request_owner_unlock()!=TERRA_FOX_UNLOCKED);
        assert(calls==1 && terra_fox_owner_state()!=TERRA_FOX_UNLOCKED);
    }

    reset(); selected=SUCCESS;
    assert(terra_fox_request_owner_unlock()==TERRA_FOX_UNLOCKED);
    assert(terra_fox_owner_state()==TERRA_FOX_UNLOCKED);
    assert(terra_fox_request_owner_unlock()==TERRA_FOX_UNLOCKED && calls==1);
    mounted=false;
    assert(terra_fox_owner_state()==TERRA_FOX_UNAVAILABLE);
    mounted=true;
    assert(terra_fox_owner_state()==TERRA_FOX_UNAVAILABLE);
    reset(); terra_fox_persist_checked(0); assert(!terra_fox_session_allowed()); denied();
    persist_mount=true; terra_fox_persist_checked(1);
    assert(!terra_fox_session_allowed()); denied();
    cout<<"Owner UI handoff state tests passed (mock services only).\n";
}
