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

1. 在 GitHub Releases 下载 `QQGroupAuth-MC-1.21.11-0.2.1.jar`。
2. 放进服务器 `plugins/` 文件夹。
3. 启动服务器。
4. 控制台或 OP 输入：

```text
/qga setup
```

5. 打开提示里的设置链接，填写 OneBot 地址和 QQ 群号。

插件也会自动创建配置文件：

```text
plugins/QQGroupAuth/config.yml
```

## 配置 QQ 机器人

先启动 NapCat、Lagrange 或其他 OneBot v11 框架。

最简单方式是打开 `/qga setup` 给出的网页，填写：

- OneBot WebSocket 地址
- Access Token，没有就留空
- 允许验证的 QQ 群号

如果你想手动改配置，也可以编辑 `config.yml`：

```yaml
onebot:
  enabled: true
  ws-url: "ws://你的机器人服务器IP:3001"
  access-token: ""
  allowed-group-ids:
    - "123456789"

backend:
  public-url: "http://你的MC服务器IP:8765"
```

注意：如果 OneBot 框架不在 Minecraft 服务端同一台机器，`ws-url` 不能写 `127.0.0.1`。`127.0.0.1` 只代表“当前这台机器自己”。

保存后输入：

```text
/qga reload
```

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

打开网页设置：

```text
/qga setup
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

内置设置后端默认监听：

```text
0.0.0.0:8765
```

如果你要让远程浏览器打开设置页，请在 `config.yml` 里设置：

```yaml
backend:
  public-url: "http://你的服务器IP:8765"
```

## 安全提醒

- 用户密码不会明文保存。
- `secrets.yml` 里的密钥是明文，这是为了简单好用。
- 不要把 `auth.db`、`config.yml`、`secrets.yml` 发到公开仓库。
- 机器人账号不要用主号。
- 不要高频刷群消息，避免 QQ 风控。

## 关于内置机器人

插件已经内置 OneBot 连接和配置后端，但 QQ 登录协议本身仍需要 NapCat、Lagrange、LLOneBot 这类 OneBot 框架提供登录二维码。

也就是说，服主不需要自己写机器人代码，只需要启动一个 OneBot 框架，扫码登录后在 `/qga setup` 页面填地址和群号即可。

## 编译

需要 Java 21 或更高版本。

```bash
mvn package
```

生成的 jar 在：

```text
target/qq-group-auth-mc-0.2.1.jar
```

本仓库本地构建后也会放一份方便使用的文件：

```text
dist/QQGroupAuth-MC-1.21.11-0.2.1.jar
```

## License

MIT
