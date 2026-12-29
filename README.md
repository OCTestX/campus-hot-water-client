# 校园热水机 Dt（客户端）

宿舍热水机一键开水 Android 客户端（Kotlin + Jetpack Compose + Material 3）。

- 注册开通、凭证登录、管理页（余额/开水/关水/用水记录）
- 复制提示词：把接口说明 + 私密凭证复制给任意 AI Agent 使用
- 数据只走 FC 接口（UID + TOTP 动态码鉴权），不直连校源网

签名：release.keystore 与 keystore.properties 放在仓库外（上级目录），不进 git。
