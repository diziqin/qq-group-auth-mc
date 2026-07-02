# QQGroupAuth 0.2.0

## 重点更新

- 新增插件内置设置后端。
- 新增 `/qga setup`，直接输出带 token 的网页配置链接。
- 设置页可直接配置 OneBot 地址、Access Token、允许验证的 QQ 群号和后端公开地址。
- 新增 `backend.public-url`，避免远程服主/用户拿到 `127.0.0.1` 这种无法访问的地址。
- 默认 OneBot 地址不再写死为 `127.0.0.1`，改为 `ws://your-onebot-host:3001`。
- README 改为优先使用网页设置流程。

## 关于机器人框架

插件已内置 OneBot 连接、注册系统、登录系统、配置后端和本地数据库。

QQ 登录协议本身仍需要 NapCat、Lagrange、LLOneBot 等 OneBot 框架提供扫码登录能力。服主不需要写机器人代码，只需要启动 OneBot 框架，扫码登录后打开 `/qga setup` 填地址和群号。
