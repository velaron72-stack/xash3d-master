# android_config.mk — project-level build config for engine/Android.mk
#
# NanoGL клонируется отдельным шагом в .github/workflows/android.yml
# (git clone, не submodule — так не нужен git внутри контейнера сборки
# и не нужны локальные git-команды при первом клоне репозитория).

NANOGL_PATH := $(LOCAL_PATH)/../3rdparty/nanogl
