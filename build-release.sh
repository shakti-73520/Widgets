#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

echo "==> Atelier Widgets: Automated Signed ARM64-v8a Release Build"

# 1. Handle any missing project files required by Gradle plugins
if [ ! -f "$ROOT_DIR/.env" ]; then
  if [ -f "$ROOT_DIR/.env.example" ]; then
    cp "$ROOT_DIR/.env.example" "$ROOT_DIR/.env"
    echo "==> Created missing .env from .env.example"
  else
    touch "$ROOT_DIR/.env"
    echo "==> Created empty .env"
  fi
fi

# 2. Ensure signing credentials file and JKS keystore exist (reuse on subsequent builds)
SIGNING_FILE="$ROOT_DIR/release-signing.properties"
KEYSTORE_FILE="$ROOT_DIR/my-upload-key.jks"
KEY_ALIAS="upload"

if [ -f "$SIGNING_FILE" ]; then
  # shellcheck disable=SC1090
  source "$SIGNING_FILE"
fi

STORE_PASSWORD="${STORE_PASSWORD:-AtelierRelease2026!}"
KEY_PASSWORD="${KEY_PASSWORD:-$STORE_PASSWORD}"

if [ ! -f "$SIGNING_FILE" ]; then
  cat > "$SIGNING_FILE" <<EOF
STORE_PASSWORD=$STORE_PASSWORD
KEY_PASSWORD=$KEY_PASSWORD
KEY_ALIAS=$KEY_ALIAS
EOF
  echo "==> Saved signing configuration to release-signing.properties"
fi

if [ ! -f "$KEYSTORE_FILE" ]; then
  echo "==> Generating persistent release keystore at $KEYSTORE_FILE"
  keytool -genkeypair -v \
    -keystore "$KEYSTORE_FILE" \
    -storetype JKS \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -alias "$KEY_ALIAS" \
    -storepass "$STORE_PASSWORD" \
    -keypass "$KEY_PASSWORD" \
    -dname "CN=Atelier Widgets, OU=Studio, O=Atelier, L=Design, ST=CA, C=US"
else
  echo "==> Reusing existing release keystore: $KEYSTORE_FILE"
fi

export KEYSTORE_PATH="$KEYSTORE_FILE"
export STORE_PASSWORD="$STORE_PASSWORD"
export KEY_PASSWORD="$KEY_PASSWORD"

# 3. Resolve Gradle runner (auto-repair missing wrapper if needed)
GRADLE_CMD=""
if [ -f "$ROOT_DIR/gradlew" ] && [ -f "$ROOT_DIR/gradle/wrapper/gradle-wrapper.jar" ]; then
  chmod +x "$ROOT_DIR/gradlew"
  GRADLE_CMD="$ROOT_DIR/gradlew"
elif command -v gradle >/dev/null 2>&1; then
  echo "==> Wrapper incomplete; running system gradle"
  GRADLE_CMD="gradle"
elif [ -f "$ROOT_DIR/gradlew" ]; then
  chmod +x "$ROOT_DIR/gradlew"
  GRADLE_CMD="$ROOT_DIR/gradlew"
else
  echo "ERROR: Neither gradlew nor gradle is available on PATH." >&2
  exit 1
fi

# 4. Build ONLY the signed release arm64-v8a APK
echo "==> Building signed arm64-v8a release APK..."
"$GRADLE_CMD" :app:assembleRelease -Parm64Only=true --no-daemon

APK_DIR="$ROOT_DIR/app/build/outputs/apk/release"
BUILT_APK="$APK_DIR/app-arm64-v8a-release.apk"

if [ ! -f "$BUILT_APK" ]; then
  BUILT_APK="$(find "$APK_DIR" -maxdepth 1 -name '*arm64-v8a*release*.apk' | head -n 1 || true)"
fi

if [ -z "$BUILT_APK" ] || [ ! -f "$BUILT_APK" ]; then
  echo "ERROR: Expected signed arm64-v8a release APK not found in $APK_DIR" >&2
  ls -la "$APK_DIR" || true
  exit 1
fi

# 5. Copy signed arm64-v8a APK to repository root
ROOT_APK="$ROOT_DIR/AtelierWidgets-arm64-v8a-release.apk"
cp -f "$BUILT_APK" "$ROOT_APK"

# 6. Verify APK signature
APKSIGNER="$(find "${ANDROID_SDK_ROOT:-/opt/android-sdk}/build-tools" -name apksigner 2>/dev/null | sort -V | tail -n 1 || true)"
if [ -n "$APKSIGNER" ] && [ -x "$APKSIGNER" ]; then
  echo "==> Verifying signature with apksigner..."
  "$APKSIGNER" verify --print-certs "$ROOT_APK"
elif command -v jarsigner >/dev/null 2>&1; then
  echo "==> Verifying signature with jarsigner..."
  jarsigner -verify "$ROOT_APK"
fi

echo "==> SUCCESS: Signed arm64-v8a release APK ready at:"
ls -lh "$ROOT_APK"
