# 管理器更新目录

`manager.json` 是 APP 内“设置 → 关于 → 检查更新”使用的签名更新目录。

- 更新目录地址：`https://raw.githubusercontent.com/duming338-star/astrbot-AmairoChocolata/main/updates/manager.json`
- 组件：`manager`
- 通道：`stable`
- 格式：`schema = 1`
- 有效期：目录内的 `expiresAtMs`，最长不超过签发后 31 天
- 签名算法：ECDSA P-256 / SHA-256
- 公钥：`runtime/manager-update-public.der`，已编入 APK
- 私钥：只在发布者本地保存，不进入仓库

`manager.json` 包含 `payload` 和 `signature` 两个 Base64 字段：

```json
{"payload":"...","signature":"..."}
```

签名对象是解码后的 payload 字节。payload 中的 `entries[].url` 指向对应 GitHub Release 的 APK 附件。发布新版本时需要：

1. 构建并签名新的 APK。
2. 用私钥为新的 payload 签名。
3. 更新 `updates/manager.json`，提高 `sequence` 和 `versionCode`。
4. 创建对应 GitHub Release 并上传 APK。
5. 确保 `entries[].bytes`、`sha256`、`signerSha256`、`abis`、`runtimeKind` 与实际 APK 一致。

当前私钥不在本仓库；源码仓库也不能生成新的有效目录。
