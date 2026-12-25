$(call inherit-product, $(SRC_TARGET_DIR)/product/base.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit_only.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/emulated_storage.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/developer_gsi_keys.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/virtual_ab_ota/launch.mk)
PRODUCT_SHIPPING_API_LEVEL := 30
PRODUCT_USE_DYNAMIC_PARTITIONS := true
AB_OTA_UPDATER := true
AB_OTA_PARTITIONS := boot dtbo product system system_ext vbmeta vbmeta_system vbmeta_vendor vendor
PRODUCT_PACKAGES += update_engine_sideload android.hardware.boot-service.default_recovery
PRODUCT_PACKAGES += f2fs_io check_f2fs
include device/xiaomi/rosemary/mtk-local/mtk-vendor.mk

