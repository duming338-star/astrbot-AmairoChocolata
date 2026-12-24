# 构建说明

本项目基于 `JunWan666/astrbot-for-android`，源码仓库不包含约 1 GiB 的运行时资源。

## 必需环境

- JDK 21
- Android SDK Platform 35
- Android Build Tools 35.0.0
- Python 3
- 原版 `AstrBot 运行管理器 1.4.1` APK（用于合并内置运行时资源）

原版 APK 可以从原项目 Release 获取；它属于第三方发布物，请确认你有权使用。源码仓库不包含原版 APK，也不包含运行时大文件。

## 构建步骤

### 1. 配置 SDK

在项目根目录创建 `local.properties`（不要提交到 Git）：

```properties
sdk.dir=/path/to/android-sdk
```

### 2. 配置签名

在仓库外准备一个 `release.properties`，格式如下：

```properties
storeFile=/path/to/release.p12
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

当前构建配置要求 PKCS12 keystore。不要把 `release.properties`、keystore 或密码提交到仓库。

### 3. 构建未合并资源的 APK

```bash
./gradlew :app:assembleBundledRelease \
  -PbundledRuntime=true \
  -PreleaseSigningProperties=/absolute/path/to/release.properties \
  --no-daemon
```

输出：

```text
app/build/outputs/apk/bundled/release/app-bundled-release.apk
```

### 4. 合并运行时资源

源码里的 APK 还缺少原版 APK 中的 `assets/` 和 `lib/arm64-v8a/` 运行时资源。使用仓库根目录的 `merge_assets.py`：

```bash
python3 merge_assets.py \
  app/build/outputs/apk/bundled/release/app-bundled-release.apk \
  /path/to/original-1.4.1.apk \
  merged-unsigned.apk
```

### 5. 对齐并重新签名

```bash
$ANDROID_HOME/build-tools/35.0.0/zipalign -f -p 4 merged-unsigned.apk merged-aligned.apk

$ANDROID_HOME/build-tools/35.0.0/apksigner sign \
  --ks /path/to/release.p12 \
  --ks-pass pass:your-store-password \
  --key-pass pass:your-key-password \
  --ks-key-alias your-key-alias \
  --min-sdk-version 23 \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --out AstrBot-NRM-2.54-arm64-v8a.apk \
  merged-aligned.apk
```

### 6. 校验

```bash
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose AstrBot-NRM-2.54-arm64-v8a.apk
sha256sum AstrBot-NRM-2.54-arm64-v8a.apk
```

## 说明

- `merge_assets.py` 只合并原版 APK 中的 `assets/` 和 `lib/arm64-v8a/` 文件，不会合并原版签名。
- 如果更改版本号，请同步修改 `gradle.properties` 中的 `appVersionName`、`appVersionCode`。
- 第三方许可信息和原版版权声明必须随源码和 APK 一并保留。
- 管理器在线更新目录和公钥说明见 [updates/README.md](updates/README.md)。管理器更新签名私钥不包含在仓库中；更换它会导致现有安装包不能验证后续目录。

