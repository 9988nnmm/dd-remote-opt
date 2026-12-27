# DD-Remote-Opt 定制说明

本仓库是 [ybblab/DD-Remote](https://github.com/ybblab/DD-Remote) 0.4.1 的本地定制分支，遵循 Apache-2.0。
所有上游功能保留，只调整以下三处，便于在可信局域网 / Tailscale 链路上获得更高码率、更低延迟、以及无需反复输入访问密码的连接体验。

## 1. 更高码率

`RemoteHttpServer.kt` 的画质档位（预设名不变，控制端 UI 继续可用）：

| 预设 | 上游码率 | 定制版码率 | 缩放 |
|---|---|---|---|
| original（原画） | 10 Mbps | **30 Mbps** | 1000‰ |
| ultra（超清，默认） | 6 Mbps | **20 Mbps** | 800‰ |
| high（高清） | 3.5 Mbps | **12 Mbps** | 667‰ |
| smooth（流畅） | 1.8 Mbps | **5 Mbps** | 500‰ |

同时：

- 引擎 `VirtualDisplayController.setStreamQuality` 的码率上限从 12 Mbps 提升到 **30 Mbps**。
- 单帧 H.264 交付上限从 512 KiB 提升到 **768 KiB**（`EngineBridge.MAX_FRAME` 与引擎侧检查一起调整），避免高码率 IDR 立刻触发 35% 降码；若仍超过 Binder 交易上限，上游的自动降码/关键帧恢复逻辑保留。
- 控制端 `maxKbps` 上限由 12,000 提升到 **30,000**。
- 网络差时控制端仍会主动下发较低的 `maxKbps` / `maxFps`，上游的自适应降档保留。

## 2. 更低延迟（发送侧）

- `OutboundQueue.MAX_QUEUED_VIDEO`：8 → **4 帧**，队列满时仍沿用上游的“丢弃旧视频并请求关键帧”策略。
- `RtcLink.VIDEO_QUEUE_MS`：120 ms → **60 ms**，DataChannel 缓冲上限从 160 KiB 收紧到 **128 KiB**（按码率比例换算，最低 16 KiB）。
- WebRTC/WS 两条链路都经过上述队列，因此只更新 Host APK 也能降低延迟；控制端的 `maxPacketLifeTime`、视频解码队列和重连逻辑保持上游实现。

## 3. 全程免访问密码

上游要求每次连接都输入访问密码，或设置控制端本机验证（Face ID / Windows Hello 等）。定制版做了 Host 侧改动：

- `AccessLock.check()` 对已经通过配对令牌认证的设备直接放行，不再要求 grant 与访问密码。
- `GET /api/lock` 返回 `required:false`，控制端页面跳过密码输入并直接进入串流。
- HTTP session 接口在定制版允许空的 `X-DD-Unlock` grant。
- 首次引导会跳过密码设置页；Host 首次启动时会自动生成一个随机内部口令（不展示、不出现在界面上，仅用于满足上游 Service 的 `lock.isSet` 启动条件）。因此全新安装也不需要用户设置或输入访问密码。
- 配对流程、控制器令牌、设备匹配、设备撤销、远程开关和通知栏断开全部保留。**首次配对仍然正常进行**；已配对设备此后重连不再询问访问密码。
- 如需恢复上游行为，把 `CustomOpt.PASSWORDLESS_PAIRED_ACCESS` 改为 `false` 并重新构建 Host 即可。

> 安全提示：定制版把“持有已配对令牌”视为足够授权。请只给自己信任的设备配对，不要把 Host 端口暴露给不可信网络；跨网建议继续使用内置 Tailscale。若要临时撤销某台控制端，在 Host 的“设备”列表中移除它即可。

## 4. 帧率优先（0.4.1-opt2）

上游在拥塞或直连 WebRTC RTT 抖动时会先把帧率降到 30/20/15 fps。定制版改为保住 60 fps（Android 虚拟屏本身以 60 Hz 为上限），拥塞时先降码率：

- `QualityController.LEVELS`：先出现 4 个 60 fps 档（100% / 75% / 55% / 35% 码率），只有继续拥塞才降到 30 / 15 / 5 fps。
- 官方旧控制器在直连 RTT 抖动时会发来 `maxFps=30/20/15`（对应 `maxKbps=2000/1000/600`）。Host 识别这一组参数后保持 60 fps，只采纳其较低的码率上限；中继（15 fps/1000 kbps）与 Tailcat（8 fps/320 kbps）仍按原限制执行。
- `controller/web/app.js` 同步改为直连 RTT 限速只降码率、不降帧率；官方 0.4.1 旧控制器无需更新也能由 Host 侧规则获得同样效果。
- 60 fps 上限来自 DD-Remote 的 Android 虚拟屏 60 Hz 合成上限；要突破 60 需要虚拟屏本身以更高刷新率合成并重建编码器，当前版本没有改这个上限。

## 5. 安装与验证

- 定制版使用独立的自签调试证书（`signing/opt-release.jks`）签名，**与原版签名不同**，无法覆盖安装官方 Host。请先卸载官方 Host，再安装本定制版；卸载会清除官方版的配对与设置，因此需要重新授权并配对一次。
- 控制端可继续使用官方 0.4.1 的 Controller（APK / iOS IPA / 桌面端）：Host 的接口和协议没有破坏性变更。
- 不再要求用户设置或输入访问密码。Host 会在首次启动时自动生成一个不展示给用户的随机内部口令，以满足 Service 启动条件；如该自动口令生成失败，引导流程会按上游流程显示一次密码设置页作为兜底。
- 构建由 `.github/workflows/opt-build.yml` 在 Ubuntu 24.04 runner 上完成：安装 Android SDK 35、NDK 28.2.13676358、CMake 3.22.1，构建内置 Tailscale helper，然后执行 `./gradlew :app:assembleRelease`。
- 真机测试建议核对：画质统计中的 kbps 是否到达新档位；Wi-Fi / Tailscale 下手感和延迟；控制端重新打开时是否直接出现画面；撤销设备后是否立刻失效。

### 构建记录（本地定制首次构建）

- 代码提交：`74268fd5`（后续文档提交 `9d137363` 重新触发构建）；CI 运行 `52138023874`（run #5），Ubuntu Runner 上 Host 构建与 Release 均通过。
- 产物：`DD-Remote-Host-0.4.1-opt1-opt-android.apk`（48.6 MB，versionCode 12，versionName `0.4.1-opt1`，minSdk 33 / targetSdk 35）。
- 最新 Release 产物 SHA-256：`4c120aca123d409fb84f6dcce1a6e33ce3a578c395f0b95dfde3f01d5d124be2`（同一份 Host 代码重复构建会因签名/时间戳字节不同而改变 hash）。
- 签名证书 SHA-256：`24df8d1594d32c97c6d6b7fdbf045aeba25fe784c1d66aacabedd503358cc50e`（与官方证书不同）。
- 本仓库 CI 只覆盖编译与打包；未在真机上自动验证高码率吞吐、延迟体感与免密重连，需在手机上实测确认。控制端原有 0.4.1 的 `lock.required=false` 流程与空 `X-DD-Unlock` 路径已按源码逐行核对。
