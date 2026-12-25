# 来电接力（CallRelay）

方案 C 实现：**vivo 手机来电 → 同一 WiFi 内的华为平板全屏响铃提醒**。

同一个 APK 同时包含「手机端（发送）」和「平板端（接收）」两种角色，首次打开选择即可。

- 手机端通过 `NotificationListenerService` 读取系统来电通知，提取来电号码与联系人；
- 平板端运行局域网 HTTP 服务（默认端口 48765）并用 UDP 广播（48899）供手机自动发现；
- 手机端把来电/挂断事件 POST 到平板，平板弹出全屏提醒页并播放铃声、振动；
- 配对码校验 + 仅局域网通信，不上传任何来电信息。

> 限制：只能提醒「谁打来」，不能在平板上接听或挂断通话；两段设备需处于同一局域网。
> **不在同一 WiFi 时，用 vivo 手机开个人热点让平板连入即可，APK 无需改动**（用法见「个人热点模式」）。

## 目录结构

```
app/src/main/java/com/kongl/callrelay/
├── CallRelayApp.kt                   # 应用入口，初始化通知渠道
├── MainActivity.kt                   # 角色选择与主界面
├── core/
│   ├── Models.kt                     # 事件模型、端口与协议常量
│   ├── Prefs.kt                      # 本机配置与配对码持久化
│   └── RelayBus.kt                   # 手机端事件总线 / 平板端状态
├── net/LanDiscovery.kt               # UDP 设备发现与应答
├── phone/
│   ├── IncomingCallListener.kt       # 来电通知监听（识别来电与结束）
│   └── PhoneRelayService.kt          # 前台服务，HTTP 推送事件
├── tablet/
│   ├── TabletReceiverService.kt      # 前台服务，NanoHTTPD 接收 + 发现应答
│   ├── TabletNotifier.kt             # 高优先级全屏通知（铃声/振动）
│   └── IncomingCallActivity.kt       # 全屏来电提醒页
└── ui/                               # Compose 界面（角色选择/手机端/平板端/主题）
```

## 出包方式一：不装任何软件，云端自动编译（推荐）

> 没注册过 GitHub、没用过命令行？看 **[docs/零基础上手.md](docs/零基础上手.md)**：从注册账号到装到手机平板，每一步点击位置、命令、正常现象和报错处理都写了。

工程已配置 `.github/workflows/build-apk.yml`，由 GitHub Actions 在云端安装 JDK 17、Android SDK 34、Gradle 8.6 并编译出 **免签名的 debug APK**。本地只需 git，不需要 Android Studio、Java 或 Gradle。

1. 在 github.com 新建一个空仓库（如 `callrelay`，私有仓库也可以）。
2. 在本机 Git Bash 中进入项目目录并执行：
   ```bash
   cd /c/Users/kongl/WorkBuddy/2026-12-25-15-50-14/CallRelay
   git init
   git add .
   git commit -m "init callrelay"
   git branch -M main
   git remote add origin https://github.com/<你的用户名>/callrelay.git
   git push -u origin main
   ```
   首次使用 git 需先设置 `git config user.name` 和 `git config user.email`；HTTPS 推送按 GitHub 提示用账号或 Personal Access Token 登录。
3. 推送后 Actions 会自动运行 `build-apk`，首次约 5–10 分钟。打开仓库 **Actions → 最新一次运行 → Artifacts**，下载 `callrelay-debug-apk` 并解压得到 `app-debug.apk`。
4. **更方便（推荐给平板直接下载）**：Actions → `build-apk` → **Run workflow** → 保持「同时发布到 Releases」勾选 → 运行完成后到仓库 **Releases** 页面直接下载 `app-debug.apk`。
5. 把同一个 APK 分别安装到 vivo 手机和华为平板（两边都允许「安装未知来源应用」），然后按下面「个人热点模式」配置。

> 免费额度：公开仓库免费，私有仓库每月约 2000 分钟构建时长，日常出包完全够用。构建失败时看 Actions 日志，多为依赖下载超时，重跑一次即可。
> `ci-reference/` 是商店上架用的 Fastlane 参考配置（需要签名密钥 Secrets），自用出包不需要，可忽略或删除。

## 出包方式二：本地 Android Studio（可选）

若以后愿意装 Android Studio（JDK 17 + Android SDK 34）：

1. 用 Android Studio 打开 `CallRelay` 目录，等待 Gradle Sync 完成（首次会下载依赖）。
2. 若提示缺少 Gradle Wrapper，可在项目根目录执行 `gradle wrapper --gradle-version 8.6`。
3. 构建调试包：`./gradlew assembleDebug`，产物 `app/build/outputs/apk/debug/app-debug.apk`。
4. 发布签名包：Build → Generate Signed App Bundle / APK，自行保管 keystore（不要提交到仓库）。

## 使用步骤

1. **华为平板**：打开应用 → 选「我是华为平板」→ 点「启动接收」→ 记下界面上的 **平板 IP、端口、6 位配对码**。
   - 首次请点「开启通知权限」，并在「系统通知设置」中允许全屏通知、锁屏通知、铃声与振动。
2. **vivo 手机**：打开应用 → 选「我是 vivo 手机」→
   - 点「去开启通知使用权」，在系统设置中允许「来电接力」读取通知；
   - 点「扫描局域网平板」选中设备（若扫描不到则手动填写平板 IP 和端口），输入 6 位配对码并保存；
   - 点「启动转发」；建议先用「发送测试提醒」验证平板能响铃。
3. **vivo 后台保活（关键）**：
   - i管家 → 自启动管理 → 允许「来电接力」；
   - 设置 → 电池 → 后台高耗电 → 允许「来电接力」；
   - 多任务界面下拉锁定该应用；
   - 通知使用权若被系统重置，需重新开启。
4. **华为平板保活**：设置 → 应用 → 来电接力 → 电池 → 允许后台活动；通知权限保持开启。
5. 来电时：手机正常响铃接听，平板同时全屏弹出「来电人/号码」并响铃振动；手机挂断后平板提醒自动关闭，也可在平板上点「知道了」或「仅静音」。

## 个人热点模式（不同 WiFi 场景推荐）

两台设备不在同一 WiFi 时，无需改代码：vivo 手机开个人热点，华为平板连接该热点，双端即处于同一局域网。

1. vivo 手机：设置 → 移动网络 → 个人热点 → 开启「WLAN 热点」，建议频段选 2.4 GHz（兼容性更好）。
2. vivo 手机：设置 → 移动网络 → 个人热点 → 开启「休眠时/锁屏时保持热点开启」，并在电池设置中避免低电量自动关闭热点；否则来电或熄屏后平板会断网。
3. 华为平板：连接该热点，在 WLAN 详情中确认已获取 `192.168.x.x` 的 IP。
4. 之后按上面「使用步骤」配置即可：平板启动接收并记下 IP/端口/配对码，手机扫描或手动填写平板 IP、启动转发。
5. 若 UDP 扫描不到平板（个别 ROM 限制 AP 广播），直接手动填写平板在热点详情页显示的 IP、端口 `48765` 和平板端配对码即可，直连 HTTP 不受广播限制。

代价：平板走手机移动数据，手机耗电增加；来电提醒依然可用，但通话仍需在手机上接听。

## 常见问题

| 现象 | 排查 |
|---|---|
| 扫描不到平板 | 确认同一 WiFi；路由器若开启「AP 隔离」需手动填写平板 IP；平板接收服务必须处于运行中 |
| 推送失败 HTTP 401 | 手机端配对码与平板端不一致 |
| 手机端收不到来电 | 检查通知使用权、vivo 后台高耗电与自启动；用「发送测试提醒」可先排除网络问题 |
| 平板不响铃/不弹窗 | 检查通知权限、全屏通知与锁屏通知；华为「消息免打扰/静默通知」需关闭 |
| 来电人显示为空 | 不同 ROM 来电通知格式有差异，查看手机端日志并把实际通知文案发给开发者调整 `IncomingCallListener.kt` 的识别规则 |

## 合规与隐私

- 不申请通话录音、READ_PHONE_STATE 等高敏权限，不读取通话音频；
- 来电信息仅在局域网内传输并通过配对码校验，不经过第三方服务器；
- 若要上架应用商店，需补充隐私政策，并按商店要求说明通知使用权与前台服务的用途；`USE_FULL_SCREEN_INTENT` 在部分商店有额外审核要求。
