#ifdef __ANDROID__
#error Test doubles must never be linked into recovery
#endif
#pragma once
#include <string>
class DataManager {
public:
    static std::string GetStrValue(const std::string&);
    static int SetValue(const std::string&, const std::string&, int persist=0);
};
