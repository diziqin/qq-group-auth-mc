# QQGroupAuth 0.1.0

首个公开版本。

## 功能

- 支持 Minecraft 1.21.11 服务端。
- 玩家使用 `/register <密码>` 发起注册。
- QQ 群发送 `注册验证 123456` 完成验证。
- 玩家使用 `/login <密码>` 登录。
- 未登录玩家会被限制移动、交互、破坏、放置、聊天和其他命令。
- 插件首次启动自动创建 SQLite 数据库和 `secrets.yml`。
- 内置 OneBot v11 WebSocket 客户端，支持 NapCat、Lagrange、LLOneBot 等。
- 支持 `/qga status`、`/qga reload`、`/qga confirm <验证码> <QQ号> <群号>`。

## 安装

下载 `QQGroupAuth-0.1.0.jar`，放入服务端 `plugins/` 文件夹，启动一次后编辑：

```text
plugins/QQGroupAuth/config.yml
```

把 `onebot.enabled` 改为 `true`，并填写你的 OneBot 地址和 QQ 群号。
