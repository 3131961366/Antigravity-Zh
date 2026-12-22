#!/usr/bin/env bash
# 一键构建 Antigravity 中文化模块 APK（无 Gradle，aapt2 + javac + d8 + apksigner）。
#
# 环境变量（均可选）：
#   ANDROID_SDK_ROOT / ANDROID_HOME  Android SDK 根目录（默认探测常见位置）
#   BUILD_TOOLS_VERSION              build-tools 版本（默认取 SDK 下最高版本）
#   AAPT2 / D8 / APKSIGNER / ZIPALIGN 工具路径覆盖
#   JAVA_HOME                        JDK 17 根目录
#   KEYSTORE_PATH / KEYSTORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD
#                                    正式签名；缺失时生成 debug 临时签名并提示
#   VERSION_NAME                     产物文件名版本（默认从 AndroidManifest 读取）
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
MAIN="$ROOT/app/src/main"
BUILD="$ROOT/build"
DIST="$ROOT/dist"

log() { printf '\033[1;34m==>\033[0m %s\n' "$*"; }
die() { printf '错误: %s\n' "$*" >&2; exit 1; }

# --- 定位工具链 ---
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [ -z "$SDK" ]; then
  for c in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" /opt/android-sdk /usr/lib/android-sdk "$ROOT/../.toolchain/sdk"; do
    [ -d "$c/platforms" ] && SDK="$c" && break
  done
fi
[ -n "$SDK" ] && [ -d "$SDK" ] || die "找不到 Android SDK，请设置 ANDROID_SDK_ROOT"
ANDROID_JAR="$(ls "$SDK"/platforms/android-34/android.jar 2>/dev/null || ls "$SDK"/platforms/*/android.jar 2>/dev/null | sort -V | tail -1)"
[ -n "$ANDROID_JAR" ] || die "SDK 下没有 platforms/*/android.jar"
BT_VERSION="${BUILD_TOOLS_VERSION:-$(ls "$SDK/build-tools" 2>/dev/null | sort -V | tail -1)}"
BT="$SDK/build-tools/$BT_VERSION"
AAPT2="${AAPT2:-$BT/aapt2}"; [ -x "$AAPT2" ] || AAPT2="$(command -v aapt2 || true)"
D8="${D8:-$BT/d8}"; APKSIGNER="${APKSIGNER:-$BT/apksigner}"; ZIPALIGN="${ZIPALIGN:-$BT/zipalign}"
for t in "$AAPT2" "$D8" "$APKSIGNER"; do [ -x "$t" ] || die "工具不可执行: $t"; done
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"; KEYTOOL="${JAVA_HOME:+$JAVA_HOME/bin/}keytool"
command -v "$JAVAC" >/dev/null || die "找不到 javac，请安装 JDK 17 或设置 JAVA_HOME"
# d8 / apksigner 是调用 java 的脚本，确保 JDK 在 PATH 中
[ -n "${JAVA_HOME:-}" ] && export PATH="$JAVA_HOME/bin:$PATH"
command -v python3 >/dev/null || die "找不到 python3（校验译文资产需要）"
command -v zip >/dev/null && command -v unzip >/dev/null || die "需要 zip/unzip"

VERSION_NAME="${VERSION_NAME:-$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$MAIN/AndroidManifest.xml" | head -1)}"
VERSION_CODE="$(sed -n 's/.*android:versionCode="\([^"]*\)".*/\1/p' "$MAIN/AndroidManifest.xml" | head -1)"
OUT="$DIST/Antigravity中文化-v${VERSION_NAME}.apk"
log "SDK=$SDK build-tools=$BT_VERSION version=$VERSION_NAME ($VERSION_CODE)"

# --- 生成/校验译文资产（资产不入库，由源文件生成） ---
if [ -f "$MAIN/assets/translations.bin.gz" ]; then
  python3 tools/build_translations.py --check
else
  python3 tools/build_translations.py
fi

rm -rf "$BUILD"; mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/stub-classes" "$BUILD/dex" "$DIST"

log "aapt2 compile + link"
"$AAPT2" compile --dir "$MAIN/res" -o "$BUILD/compiled.zip"
"$AAPT2" link -o "$BUILD/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$MAIN/AndroidManifest.xml" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --java "$BUILD/gen" -A "$MAIN/assets" "$BUILD/compiled.zip"

log "javac（xposed_stub 仅编译期，不打进 dex）"
find xposed_stub -name '*.java' > "$BUILD/stub-sources.txt"
"$JAVAC" -source 8 -target 8 -encoding UTF-8 -classpath "$ANDROID_JAR" \
  -d "$BUILD/stub-classes" @"$BUILD/stub-sources.txt" 2>/dev/null || \
"$JAVAC" --release 8 -encoding UTF-8 -classpath "$ANDROID_JAR" \
  -d "$BUILD/stub-classes" @"$BUILD/stub-sources.txt"
find "$MAIN/java" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
"$JAVAC" -source 8 -target 8 -encoding UTF-8 \
  -classpath "$ANDROID_JAR:$BUILD/stub-classes" \
  -d "$BUILD/classes" @"$BUILD/sources.txt" 2>/dev/null || \
"$JAVAC" --release 8 -encoding UTF-8 \
  -classpath "$ANDROID_JAR:$BUILD/stub-classes" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"

log "d8"
# shellcheck disable=SC2046
"$D8" --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" $(find "$BUILD/classes" -name '*.class')

log "合并 classes.dex（resources.arsc 保持未压缩 Stored）"
cp "$BUILD/unsigned.apk" "$BUILD/merged.apk"
(cd "$BUILD/dex" && zip -q "$BUILD/merged.apk" classes.dex)
if [ -x "$ZIPALIGN" ] && "$ZIPALIGN" 2>&1 | grep -qi "zipalign\|Zip alignment"; then
  "$ZIPALIGN" -f -p 4 "$BUILD/merged.apk" "$BUILD/aligned.apk" && mv "$BUILD/aligned.apk" "$BUILD/merged.apk"
else
  log "zipalign 不可用（缺失或架构不匹配），跳过对齐（不影响签名与安装）"
fi

# --- 签名 ---
if [ -n "${KEYSTORE_PATH:-}" ] && [ -n "${KEYSTORE_PASSWORD:-}" ] && [ -n "${KEY_ALIAS:-}" ] && [ -n "${KEY_PASSWORD:-}" ]; then
  log "使用环境变量提供的正式签名密钥"
  KS="$KEYSTORE_PATH"; KS_PASS="$KEYSTORE_PASSWORD"; ALIAS="$KEY_ALIAS"; KEY_PASS="$KEY_PASSWORD"
else
  log "未提供 KEYSTORE_* 环境变量，使用 debug 临时签名（仅供验证，勿作为正式发布包）"
  KS="$BUILD/debug.keystore"; KS_PASS="debugpass"; ALIAS="debug"; KEY_PASS="debugpass"
  if [ ! -f "$KS" ]; then
    "$KEYTOOL" -genkeypair -keystore "$KS" -storepass "$KS_PASS" -keypass "$KEY_PASS" \
      -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 3650 \
      -dname "CN=Antigravity-Zh Debug,O=Debug,C=CN" >/dev/null 2>&1
  fi
fi
"$APKSIGNER" sign --ks "$KS" --ks-pass "pass:$KS_PASS" --ks-key-alias "$ALIAS" \
  --key-pass "pass:$KEY_PASS" \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$BUILD/signed.apk" "$BUILD/merged.apk"

# --- 自检（先在 ASCII 文件名上验证，最后再落到中文名产物） ---
log "自检"
BADGING="$("$AAPT2" dump badging "$BUILD/signed.apk" | head -1)"
echo "$BADGING"
echo "$BADGING" | grep -q "name='com.antigravity.zh'" || die "包名不正确"
echo "$BADGING" | grep -q "versionCode='$VERSION_CODE'" || die "versionCode 不正确"
echo "$BADGING" | grep -q "versionName='$VERSION_NAME'" || die "versionName 不正确"
LISTING="$(unzip -l "$BUILD/signed.apk")"
echo "$LISTING" | grep -q 'classes.dex' || die "APK 缺少 classes.dex"
echo "$LISTING" | grep -q 'assets/xposed_init' || die "APK 缺少 assets/xposed_init"
echo "$LISTING" | grep -q 'assets/translations.bin.gz' || die "APK 缺少 assets/translations.bin.gz"
# resources.arsc 必须 Stored（未压缩）：zipinfo -v 中该条目 compression method 为 stored
if unzip -v "$BUILD/signed.apk" resources.arsc | grep -qi 'deflated'; then die "resources.arsc 被压缩存储"; fi
unzip -v "$BUILD/signed.apk" | grep -E 'resources.arsc|classes.dex|assets/' || true
"$APKSIGNER" verify --verbose "$BUILD/signed.apk" | head -6
cp "$BUILD/signed.apk" "$OUT"
log "构建完成: $OUT"
