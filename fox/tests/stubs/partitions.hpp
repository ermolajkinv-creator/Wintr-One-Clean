#pragma once
#include <vector>
#include <string>
struct users_struct {
    std::string userId;
    std::string userName;
    int type;
    bool isDecrypted;
};
struct TWPartitionManager {
    std::vector<users_struct>* Get_Users_List();
    bool is_MTP_Enabled();
    int Is_Mounted_By_Path(std::string path);
};
extern TWPartitionManager PartitionManager;
