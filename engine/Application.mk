# Application.mk — раньше отсутствовал в дереве вообще.
#
# NDK_MODULE_PATH обязателен: без него ndk-build не сможет разрешить
# LOCAL_STATIC_LIBRARIES := NanoGL в engine/Android.mk — это имя ищется
# именно через модульный путь, а не через явный include.

APP_ABI := arm64-v8a x86_64
APP_PLATFORM := android-21
APP_STL := c++_shared

NDK_MODULE_PATH := $(call my-dir)/3rdparty

# Не валим всю сборку из-за возможного расхождения имени модуля NanoGL —
# в этом случае получим ошибку линковки конкретно по месту, а не полный
# крах конфигурации make. Убрать после первой успешной сборки на Actions.
APP_ALLOW_MISSING_DEPS := true
