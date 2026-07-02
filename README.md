# QQGroupAuth

一个只给 Minecraft 1.21.11 服务端用的 QQ 群验证注册/登录插件。

玩家第一次进服：

```text
/register 密码
```

插件给玩家一个验证码。玩家去 QQ 群发送：

```text
注册验证 123456
```

机器人确认后，玩家回游戏：

```text
/login 密码
```

就这么简单。

## 功能

- 内置注册和登录系统。
- 未登录玩家不能移动、破坏、交互、聊天。
- 第一次启动自动创建 SQLite 数据库。
- 第一次启动自动创建 `secrets.yml` 密钥文件。
- QQ 群验证码注册。
- 兼容 OneBot v11：NapCat、Lagrange、LLOneBot 等。
- 无需 QQ 开放平台，无需 AppID。
- 用户密码哈希保存，不明文保存。

## 安装

1. 在 GitHub Releases 下载 `QQGroupAuth-0.1.0.jar`。
2. 放进服务器 `plugins/` 文件夹。
3. 启动一次服务器。
4. 关闭服务器。
5. 编辑：

```text
plugins/QQGroupAuth/config.yml
```

## 配置 QQ 机器人

先启动 NapCat 或其他 OneBot 框架。

然后改 `config.yml`：

```yaml
onebot:
  enabled: true
  ws-url: "ws://127.0.0.1:3001"
  access-token: ""
  allowed-group-ids:
    - "123456789"
```

把 `123456789` 换成你的 QQ 群号。

然后重启服务器。

控制台看到类似日志就说明连接成功：

```text
Connected to OneBot websocket.
```

## 玩家使用

注册：

```text
/register 你的密码
```

去 QQ 群发送：

```text
注册验证 游戏里显示的验证码
```

登录：

```text
/login 你的密码
```

退出登录：

```text
/logout
```

## 管理命令

需要 OP 或权限：

```text
qqgroupauth.admin
```

查看状态：

```text
/qga status
```

重载配置并重连机器人：

```text
/qga reload
```

手动确认验证码：

```text
/qga confirm 验证码 QQ号 群号
```

这个命令适合你暂时没接机器人时测试。

## 文件说明

插件会自动创建：

```text
plugins/QQGroupAuth/auth.db
plugins/QQGroupAuth/config.yml
plugins/QQGroupAuth/secrets.yml
```

`auth.db` 是账号数据库。

`secrets.yml` 是插件自动生成的密钥文件。个人服直接用默认即可。不要上传到 GitHub。

## 安全提醒

- 用户密码不会明文保存。
- `secrets.yml` 里的密钥是明文，这是为了简单好用。
- 不要把 `auth.db`、`config.yml`、`secrets.yml` 发到公开仓库。
- 机器人账号不要用主号。
- 不要高频刷群消息，避免 QQ 风控。

## 编译

需要 Java 21 或更高版本。

```bash
mvn package
```

生成的 jar 在：

```text
target/qq-group-auth-mc-0.1.0.jar
```

本仓库本地构建后也会放一份方便使用的文件：

```text
dist/QQGroupAuth-0.1.0.jar
```

## License

MIT
