# Terra Recovery for the rosemary shared board. Recovery-as-boot, boot v2.
# Layout from LineageOS/android_device_xiaomi_rosemary @ 5f6de9f809b13816687e946b0ff67b236ba3b5a3.
DEVICE_PATH := device/xiaomi/rosemary
TARGET_BOARD_PLATFORM := mt6785
TARGET_BOOTLOADER_BOARD_NAME := rosemary
BOARD_VENDOR := xiaomi
BOARD_HAS_MTK_HARDWARE := true
TARGET_ARCH := arm64
TARGET_ARCH_VARIANT := armv8-2a-dotprod
TARGET_CPU_ABI := arm64-v8a
TARGET_CPU_VARIANT := generic
TARGET_CPU_VARIANT_RUNTIME := cortex-a76
TARGET_USES_64_BIT_BINDER := true
TARGET_NO_BOOTLOADER := true
BOARD_USES_RECOVERY_AS_BOOT := true
BOARD_USES_METADATA_PARTITION := true
BOARD_BUILD_SYSTEM_ROOT_IMAGE := false
BOARD_BOOT_HEADER_VERSION := 2
BOARD_KERNEL_BASE := 0x40078000
BOARD_KERNEL_PAGESIZE := 2048
BOARD_KERNEL_OFFSET := 0x00008000
BOARD_RAMDISK_OFFSET := 0x07c08000
BOARD_SECOND_OFFSET := 0xbff88000
BOARD_KERNEL_TAGS_OFFSET := 0x0bc08000
BOARD_DTB_OFFSET := 0x0bc08000
BOARD_MKBOOTIMG_ARGS := --base $(BOARD_KERNEL_BASE) --pagesize $(BOARD_KERNEL_PAGESIZE)
BOARD_MKBOOTIMG_ARGS += --kernel_offset $(BOARD_KERNEL_OFFSET) --ramdisk_offset $(BOARD_RAMDISK_OFFSET)
BOARD_MKBOOTIMG_ARGS += --second_offset $(BOARD_SECOND_OFFSET) --tags_offset $(BOARD_KERNEL_TAGS_OFFSET)
BOARD_MKBOOTIMG_ARGS += --dtb_offset $(BOARD_DTB_OFFSET) --header_version $(BOARD_BOOT_HEADER_VERSION)
BOARD_KERNEL_CMDLINE := bootopt=64S3,32N2,64N2 androidboot.init_fatal_reboot_target=recovery androidboot.serialconsole=0
BOARD_KERNEL_IMAGE_NAME := kernel
TARGET_PREBUILT_KERNEL := $(DEVICE_PATH)/inputs/kernel
TARGET_FORCE_PREBUILT_KERNEL := true
BOARD_INCLUDE_DTB_IN_BOOTIMG := true
BOARD_PREBUILT_DTBIMAGE_DIR := $(DEVICE_PATH)/inputs/dtb
BOARD_FLASH_BLOCK_SIZE := 131072
BOARD_BOOTIMAGE_PARTITION_SIZE := 67108864
BOARD_DTBOIMG_PARTITION_SIZE := 8388608
BOARD_SUPER_PARTITION_SIZE := 9126805504
BOARD_SUPER_PARTITION_GROUPS := main
BOARD_MAIN_SIZE := 9122611200
BOARD_MAIN_PARTITION_LIST := system system_ext product vendor
TARGET_COPY_OUT_VENDOR := vendor
TARGET_COPY_OUT_PRODUCT := product
TARGET_COPY_OUT_SYSTEM_EXT := system_ext
BOARD_USERDATAIMAGE_FILE_SYSTEM_TYPE := f2fs
TARGET_USERIMAGES_USE_EXT4 := true
TARGET_USERIMAGES_USE_F2FS := true

# port/terra.xml provides the two matching Android 16 policy trees.
# MediaTek includes Lineage's libperfmgr policy itself. A missing tree must
# stop the build instead of silently omitting the hardware domains.
include device/mediatek/sepolicy_vndr/SEPolicy.mk

# Recovery is packaged as boot. Without an explicit key, the development
# build has an AVB hash footer only and cannot pass the Terra release check.
BOARD_AVB_ENABLE := true
ifneq ($(strip $(TERRA_AVB_BOOT_KEY)),)
ifneq ($(words $(TERRA_AVB_BOOT_KEY)),1)
$(error TERRA_AVB_BOOT_KEY must be a single path without whitespace)
endif
ifeq ($(wildcard $(strip $(TERRA_AVB_BOOT_KEY))),)
$(error TERRA_AVB_BOOT_KEY does not exist)
endif
BOARD_AVB_BOOT_KEY_PATH := $(strip $(TERRA_AVB_BOOT_KEY))
BOARD_AVB_BOOT_ALGORITHM := SHA256_RSA2048
BOARD_AVB_BOOT_ROLLBACK_INDEX := 1
# Location in the parent vbmeta chain descriptor, not in the boot footer.
BOARD_AVB_BOOT_ROLLBACK_INDEX_LOCATION := 1
endif

TARGET_RECOVERY_DEVICE_DIRS := $(DEVICE_PATH) $(DEVICE_PATH)/mtk-local
TARGET_RECOVERY_FSTAB := $(DEVICE_PATH)/inputs/recovery.fstab
TARGET_RECOVERY_PIXEL_FORMAT := RGBX_8888
TARGET_SCREEN_WIDTH := 1080
TARGET_SCREEN_HEIGHT := 2400
TW_THEME := portrait_hdpi
TW_DEVICE_VERSION := Terra-1.2-dev
TW_INCLUDE_CRYPTO := true
TW_INCLUDE_CRYPTO_FBE := true
TW_INCLUDE_FBE_METADATA_DECRYPT := true
TW_INCLUDE_FBE := true
TW_EXCLUDE_MTP := true
TW_USE_LEGACY_BATTERY_SERVICES := true
TW_BRIGHTNESS_PATH := /sys/class/leds/lcd-backlight/brightness
TW_DEFAULT_LANGUAGE := en
TW_EXTRA_LANGUAGES := true
TW_DEFAULT_BRIGHTNESS := 110
TW_MAX_BRIGHTNESS := 255
OF_ADVANCED_SECURITY := 1
OF_FORCE_PREBUILT_KERNEL := 1
OF_AB_DEVICE := 1
OF_SCREEN_H := 2400

OF_DONT_PATCH_ON_FRESH_INSTALLATION := 1
OF_DONT_PATCH_ENCRYPTED_DEVICE := 1
OF_KEEP_DM_VERITY_FORCED_ENCRYPTION := 1
