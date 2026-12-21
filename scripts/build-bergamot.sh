#!/usr/bin/env bash
# Builds libbergamot_jni.so (Mozilla's bergamot-translator + our small JNI bridge) for Android arm64
# and copies it into the keyboard module's jniLibs. Needs: cmake, ninja, git, an Android NDK (ANDROID_NDK_HOME).
set -euo pipefail

BT_COMMIT="9271618ebbdc5d21ac4dc4df9e72beb7ce644774"   # pinned bergamot-translator revision
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORK="${BERGAMOT_WORK:-$ROOT/build-bergamot}"
NDK="${ANDROID_NDK_HOME:?ANDROID_NDK_HOME is not set}"
OUT="$ROOT/feature/ime/src/main/jniLibs/arm64-v8a"
export CMAKE_POLICY_VERSION_MINIMUM=3.5   # newer CMake versions reject some old third-party projects without this

mkdir -p "$WORK" "$OUT"
if [ ! -d "$WORK/bt/.git" ]; then
  git clone --recursive --shallow-submodules https://github.com/browsermt/bergamot-translator.git "$WORK/bt"
  git -C "$WORK/bt" checkout "$BT_COMMIT"
  git -C "$WORK/bt" submodule update --init --recursive --depth 1
fi

# Add our JNI target next to the project's own app targets (it then sees the same include paths and libraries).
cp "$ROOT/native/bergamot-jni/bergamot_jni.cpp" "$WORK/bt/app/bergamot_jni.cpp"
if ! grep -q bergamot_jni "$WORK/bt/app/CMakeLists.txt"; then
  cat >> "$WORK/bt/app/CMakeLists.txt" <<'CMAKE'

add_library(bergamot_jni SHARED bergamot_jni.cpp)
target_link_libraries(bergamot_jni PRIVATE bergamot-translator log)
target_link_options(bergamot_jni PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384)
CMAKE
fi

cmake -S "$WORK/bt" -B "$WORK/build" -G Ninja \
  -DCMAKE_BUILD_TYPE=MinSizeRel \
  -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-28 -DANDROID_STL=c++_static -DANDROID_ARM_NEON=TRUE \
  -DCMAKE_C_FLAGS="-ffunction-sections -fdata-sections" -DCMAKE_CXX_FLAGS="-ffunction-sections -fdata-sections" \
  ${CCACHE:+-DCMAKE_C_COMPILER_LAUNCHER=ccache -DCMAKE_CXX_COMPILER_LAUNCHER=ccache} \
  -DCOMPILE_CUDA=off -DCOMPILE_CPU=on -DCMAKE_HAVE_THREADS_LIBRARY=1 -DCMAKE_USE_WIN32_THREADS_INIT=0 \
  -DCMAKE_USE_PTHREADS_INIT=1 -DTHREADS_PREFER_PTHREAD_FLAG=ON -DBUILD_ARCH=armv8-a -DSSPLIT_USE_INTERNAL_PCRE2=ON \
  -DCOMPILE_TESTS=off -DCOMPILE_UNIT_TESTS=off -Wno-dev -Wno-deprecated

cmake --build "$WORK/build" --target bergamot_jni -j"$(nproc)"

LIB="$(find "$WORK/build" -name libbergamot_jni.so | head -1)"
"$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded "$LIB" -o "$OUT/libbergamot_jni.so"
ls -l "$OUT/libbergamot_jni.so"
