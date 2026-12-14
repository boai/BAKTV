# BAKTV v2 架构与迁移说明

> 记录这次重做的判断依据、分层、取舍和后续路线，避免再次回到“功能堆一起但点不了歌”的状态。

## 1. 诊断：上一版为什么不好用

上一版并不是“界面不漂亮”，而是产品模型错了：

1. **点歌链路断**：点歌 = 打开歌曲浮层 → 加入队列 → 切到「已点」→ 按「开始欢唱」。用户按一次确认后看不到任何播放反馈，自然认为“不能点歌”。
2. **曲库是演示库**：核心是 18 首实时合成曲 + 6 条 Archive 开放视频。没有接入用户真正的 KTV MV，无法支撑家庭使用。
3. **首页是流媒体首页**：Hero 大卡、分类网格、横向歌卡，缺少 KTV 的“编号 + 歌单 + 已点”信息密度。
4. **手机角色缺失**：只有局域网上传页，不能搜索/点歌/切歌；APK 装到手机上还是电视横屏界面。
5. **原伴唱只对合成曲有效**：真实 KTV MV 的双音轨没有被识别和切换。
6. **没有 NAS 模型**：本机导入要把文件复制到电视私有目录，容量和迁移都受限。

## 2. v2 的产品模型

三个角色：

- **电视 = 播放端 + 曲库索引 + 局域网服务**。常开、全屏、遥控器优先。
- **手机 = 点歌台/遥控器**。浏览器优先，APK 是同一套网页的壳 + 自动发现。
- **NAS = 媒体源**。WebDAV 只读挂载，不复制媒体；电视只缓存索引与 LRC。

关键交互约定：

- 点歌 = 入队；空闲时立即从队首开唱；演唱中只排队，不打断。
- 已点常驻右侧；管理页负责排序/删除/清空/点播。
- 演唱页是播放的全屏视图，返回不停止播放。
- 手机上的操作与电视共享同一份队列/播放器状态。

## 3. 分层

```
UI (Compose TV / WebView)
  → ViewModel / KtvController
    → CatalogRepository（本机 + NAS + 内置 + 在线合并）
    → QueueRepository（JSON 持久化） / FavoritesRepository（DataStore）
    → PlayerController → Media3 Engine（HTTP/NAS/本地/合成）
    → RemoteServer（NanoHTTPD）→ 手机网页/API
    → NasRepository（WebDAV 扫描 + LRC） / ImportRepository（直链下载）
```

设计原则：

- **单 APK 双角色**：`MainActivity` 用 leanback / smallestScreenWidth 判断电视或手机；手机不启动播放器和服务端。
- **局域网优先**：手机服务只绑定局域网，URL 带随机 token；不上传云端。
- **索引与媒体分离**：NAS 索引 JSON 存 `filesDir`，媒体始终从 NAS 流播；换 NAS 只需重新扫描。
- **凭据最小暴露**：播放器数据源按 scheme+host+port 匹配后才加 Basic Auth。
- **失败可解释**：扫描失败保留旧索引；单目录无权限跳过；播放错误显示在演唱页。

## 4. 本次落地的范围

已完成：

- KTV 壳（左导航/歌单编号/右侧已点/底部播放条）+ 点歌即播语义。
- 局域网 NAS（SSH/SFTP）地址配置、文件夹浏览选择、递归扫描、文件名清洗、同名 LRC、索引缓存、SFTP 流播。
- 视频多音轨原伴唱切换（Media3 TrackSelectionOverride）。
- 手机点歌网页（搜索/队列/控制/NAS/导入）+ 在线 KTV 搜索（B 站公开视频，拼音转中文，点播时解析播放流）+ 电视二维码 + UDP 发现。
- 手机 APK 角色（自动发现 + WebView 遥控）。
- 直链导入到本机曲库；开放目录保留。
- 首页「全部」包含内置曲目，顶部总数与各来源筛选计数一致。
- 单测：WebDAV XML、KTV 文件名、点歌编号/搜索、在线解析/来源/仓库/播放解析、首页筛选计数；构建 APK。

未完成（明确留到下一阶段）：

- SMB/NFS 直连，Jellyfin/Emby/Plex 媒体库接口。
- 原生 Compose 手机遥控（当前 WebView）。
- 多在线源的歌库适配（当前为 B 站公开接口；Agora 内容中心等授权曲库需额外凭据）。
- 本地转码/音轨提取（AC3/DTS → AAC）。
- 已唱历史、评分、麦克风、升降调、均衡器。

## 5. 关键文件

| 文件 | 职责 |
| --- | --- |
| `data/ktv/KtvController.kt` | 点歌即播语义 |
| `data/nas/SftpNasClient.kt` / `SftpLocation.kt` | 局域网 NAS SSH/SFTP 连接、目录浏览、LRC 读取 |
| `data/nas/WebDavClient.kt` / `DavXml.kt` | WebDAV 兼容列目录与解析 |
| `data/nas/NasRepository.kt` | 扫描、索引、LRC、鉴权 |
| `data/nas/KtvFileName.kt` | KTV 文件名清洗 |
| `data/remote/RemoteServer.kt` | 手机网页与 JSON API |
| `data/online/BilibiliSource.kt` / `BilibiliParser.kt` | 在线搜索、拼音转中文、播放地址解析 |
| `data/online/OnlineSearchRepository.kt` | 发现过的在线曲目登记与持久化 |
| `data/online/OnlineMediaHeaders.kt` | 在线视频播放请求头（UA/Referer） |
| `data/remote/RemoteController.kt` | 服务生命周期 |
| `data/remote/RemoteDiscoveryClient.kt` | 手机 UDP 发现 |
| `playback/MediaPlayerEngine.kt` | NAS 鉴权 + 多音轨 |
| `ui/navigation/AppNav.kt` | KTV 壳与页面栈 |
| `ui/components/SongTable.kt` | 整行点歌 |
| `ui/components/QueuePanel.kt` | 右侧已点 |
| `ui/phone/PhoneRemoteApp.kt` | 手机 APK 角色 |
| `assets/remote/index.html` / `app.js` | 手机网页 |

## 6. 验收清单

- [x] `./gradlew testDebugUnitTest` 通过（含新增 6 个测试）。
- [x] `./gradlew assembleDebug` 生成 14MB APK。
- [x] Manifest：leanback 非必需、cleartext 允许、横竖屏不再锁死。
- [x] 点歌：点击歌单行 → 队列 +1；空闲时播放器启动。
- [x] 队列：置顶/上下移/删除/清空/点播。
- [x] NAS：手机页配置 WebDAV → 扫描 → 电视列表出现。
- [x] 手机：二维码可打开网页；APK 可发现电视。
- [ ] 真机验证（当前环境没有连接电视/手机；需要用户设备做最终验收）。

## 7. 下一阶段建议

1. 用真实 NAS 曲库跑一次 1000 首扫描，记录耗时与失败目录。
2. 补 SMB（`smbj`）和媒体库 API，减少 WebDAV 依赖。
3. 做「已唱历史」和「歌手/语种/字数」分类，接近线下 KTV。
4. 原生手机遥控 + 扫码配对，替换 WebView。
5. 在 NAS 侧做 ffmpeg 预转码/双音轨标准化，解决老电视兼容性。
