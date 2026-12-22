# 青橙TV（QingChengTV）v1.1.6

面向 **Android TV 电视大屏** 的本地浏览器：固定大屏桌面模式（1600 宽电脑版网页）、百度 / 必应 / 360 三路搜索，遥控器 + 虚拟鼠标 + 实体鼠标 + 语音输入，HTML5 视频播放与全屏适配、**视频播放结束自动连播下一个（兼容所有视频平台）**，弹窗 / 子窗口独立滚动，**纯局域网** 手机扫码遥控（固定端口 39285、无口令、支持多台手机同时连接，新手机扫码连上后自动关闭二维码界面）。

> **v1.1.6 新增**：**视频播放结束后自动播放下一个视频**——监听页面视频 `ended` 事件，自动识别并点击常见平台（央视网、YouTube、B 站、西瓜/抖音、腾讯、爱奇艺、优酷、芒果等）的下一集按钮，或按选集列表当前项 / 标题集数（第 N 集 → 第 N+1 集）/ 「下一集、Next episode」等文字按钮查找下一个，信息流站点回退方向键；若网站自己已经连播则自动放弃避免跳集，并带 6 秒防重锁；跳转后自动续播下一页视频。**修复鼠标在子窗口 / 弹窗内无法单独滑动子窗口和弹窗**——真实鼠标滚轮、虚拟鼠标边缘滚动、手机遥控滑动现在优先滚动鼠标下方的弹窗 / 子窗口内部滚动容器，边界处也不会带动底层页面，主页面仍可正常滚动。

> **v1.1.5**：**取消手机扫码随机口令**，改用固定端口 `39285`（被占用时顺延 39286–39304），只要电视 IP 不变，重启应用后地址依然有效；**支持多台手机同时连接并同时遥控**；**删除首页/手机遥控页/历史弹窗中的“纯本地运行、无推送、无广告、数据仅保存在本机不上传不统计不追踪”等提示**（扫码界面的局域网说明与隐私合规说明按需求保留）；**电视端首页底部新增公司信息**「蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc」，官网可点击并在青橙TV 内打开；**手机遥控页删除功能键旁的小字说明，最底部新增可折叠的完整使用说明书**；**修复电视端经常闪退**（WebView 渲染进程崩溃自动原地重建、全局未捕获异常自动回首页、弹窗生命周期与低内存加固）。

> **v1.1.4**：**所有弹窗（扫码、设置、隐私、输入、历史等）里都能用虚拟鼠标点击**；**用手机确认键点击顶栏不再误触「再按一次返回退出青橙TV」**；隐私说明里的**开发者官网 `qy69.cn` 可点击，点击后通过青橙TV 直接打开**（手机遥控页页脚官网链接同样可在电视上打开）；**手机滑动板速度调慢**，滑动更稳。

> **v1.1.3**：打开应用时**首先显示「手机扫码遥控」二维码界面**；**虚拟鼠标和真实鼠标都能操控上方导航栏**；**手机遥控新增「滑动屏幕」按钮与上下左右滑动板**；隐私说明与手机遥控页加入开发者信息——**蒙阴乾羽网络科技有限公司**（官网 `qy69.cn`、邮箱 `qy@qycn.cc`）。

> 一句话定位：**所有数据、计算与业务逻辑全部在电视本机或你自己的局域网内闭环运行**——没有账号、没有云端校验、没有统计埋点、没有广告、没有推送、没有自动更新、没有后台服务。

---

## 1. 交付物

| 文件 | 说明 |
|---|---|
| `dist/青橙TV-v1.1.6.apk` | 可直接安装的 release 安装包（本地发布目录，581,641 字节，约 568 KB）；可直接覆盖安装 v1.1.5 / v1.1.4 / v1.1.3 / v1.1.2 / v1.1.1 / v1.1.0 / v1.0.0（同一签名） |
| `release/qingcheng-tv-v1.1.6.apk` | 开源仓库附带的同一安装包（与 `dist/青橙TV-v1.1.6.apk` 字节一致） |
| `dist/青橙TV-v1.1.5.apk` | 上一版安装包（保留备查） |
| `app/` | 完整工程源码（Java + 原生资源 + 网页资产） |
| `docs/screenshots/` | 真机（模拟器）实测截图（v1.1.6 测试截图见 `_work/`） |
| `README.md` | 本文档 |

**安装包校验信息**

- 包名：`com.qianyu.qingchengtv`　版本：`1.1.6`（versionCode `8`）
- 文件大小：581,641 字节（约 568 KB）
- SHA-256：`e9ab3b484e07eccbc0491d0ada5c46313cda9e9c0ec197f6c51ef8283201efd3`
- MD5：`020e173c9b018f50a21067b3d54b282a`
- 签名：APK Signature Scheme **V1 + V2** 校验通过；使用本机 debug keystore 本地签名（证书 `C=US, O=Android, CN=Android Debug`，SHA-256 指纹 `6ad55ff4a5f35fd6cafe9dd217bf1afc75c16c3a03263bd2010e055af9c2b073`，与 v1.1.5 / v1.1.4 / v1.1.3 / v1.1.2 / v1.1.1 / v1.1.0 / v1.0.0 相同）。**没有使用任何云端签名 / 远程验签服务**。
- 系统要求：Android 6.0（API 23）及以上；推荐 Android 8.0+ 的电视 / 电视盒子；`minSdk 23`、`targetSdk 34`。纯 Java 代码、**不含任何 .so 原生库**，armv7 / arm64 / x86 全架构通用。

**发布与下载（v1.1.6）**

- GitHub 仓库：https://github.com/Wqy0514-3/qingcheng-tv
- GitHub Release：https://github.com/Wqy0514-3/qingcheng-tv/releases/tag/v1.1.6
- Gitee 仓库：https://gitee.com/qywangluokeji/qingcheng-tv
- Gitee Release：https://gitee.com/qywangluokeji/qingcheng-tv/releases/tag/v1.1.6
- 官网下载页（电视 TV 版浏览器）：https://www.qy69.cn/qingcheng-tv/
- 官网 APK：https://www.qy69.cn/downloads/qingcheng-tv-v1.1.6.apk
- 官网说明：https://www.qy69.cn/qingcheng-tv/README.md

**安装方法（任选其一）**

1. U 盘拷入 APK → 电视文件管理器里点击安装（需允许「安装未知来源应用」）。
2. 电脑 adb：`adb connect 电视IP:5555` → `adb install -r 青橙TV-v1.1.6.apk`（已装旧版的电视会升级并保留设置与历史）。
3. 电视助手类 App 的「本地安装」功能。

---

## 2. 需求对照表

| # | 需求 | 实现情况 |
|---|---|---|
| 1 | 基础搜索源：百度、必应、360（v1.1.0 已按新需求移除 B 站快捷入口与抖音搜索源） | ✔ 三路通用搜索（首页搜索栏、顶栏地址栏、手机遥控「搜索」均使用当前搜索源）；`SearchEngine` 只保留 `BAIDU / BING / SO`，APK 内已无抖音、B 站相关代码与字符串（`douyin` / `bilibili` 扫描 0 命中） |
| 2 | 遥控器（方向键、确认、返回）+ 鼠标 + 语音输入；**没有鼠标连接时模拟一个鼠标**：遥控器与手机方向键控制箭头移动，移到最下方再向下 = 滑动页面，最上方再向上 = 滑动，左右同理；**TV 版固定大屏桌面模式（不要手机模式）** | ✔ `tvnav.js` v1.7：**未检测到“真正在用”的物理鼠标且不在首页时自动启用“虚拟鼠标”**（v1.1.1 修复电视端误判）。**v1.1.2：去掉「桌面版网页 / 手机模式」切换，TV 版固定为 1600 宽电脑版大屏布局**——统一 Windows Chrome 桌面 UA（WebSettings + HTTP 请求头 + 桌面 Client Hints），主文档 HTML 改写注入 `viewport width=1600` 与桌面身份脚本（`navigator.platform=Win32`、`maxTouchPoints=0`、无触摸事件属性、`screen=1600×900`、`matchMedia` 与 CSS 媒体查询 `pointer/hover` 伪装成电脑鼠标），设置菜单与手机遥控页已移除「桌面版网页」开关；虚拟鼠标、焦点框、手机遥控方向键照常工作。**v1.1.4：虚拟鼠标在所有弹窗内同样可用**（弹窗内叠加独立箭头光标，方向键移动、确认键点击、到边缘滚动弹窗内列表） |
| 3 | 电视端网页视频播放，兼容网页播放器，适配大屏；**央视网内视频可播放** | ✔ v1.1.1 在 TCL 电视（Android 9，WebView Chromium 66）实测本地 MP4 / HLS 可播、修复虚拟鼠标后能点中自定义播放按钮。**v1.1.2 修复央视网（tv.cctv.com / cctv.com / cctv.cn / cntv.cn）视频无法播放**：对央视域名注入 iPad 桌面 UA 视图（页面 JS 认为 `isIPad()=true`、`judgeisMobile()=false` 仍保持电脑版排版），并把播放器的 `isHlsVodPlayer()` 改为 `false`，走“iPad 原生 HLS 播放器”分支（`<video src="...m3u8">`），绕开需要新版内核 MSE/WASM 的现代 H5E 播放器；模拟器实测央视《剧说很好看》页自动加载旧播放器，点页面中央播放键后 `readyState=4、paused=false、duration=2699.8s、时间正常推进、error=null`。其余网页（百度等）实测仍为桌面版 1600 宽正常渲染；虚拟鼠标、自绘播放器点击、全屏、诊断均保留 |
| 4 | 局域网扫码遥控：手机扫 App 内二维码，在同一内网远程控制（前进、后退、输入网址、切换搜索源）；**扫码连上手机后扫码界面自动关闭**；**流量只走内网，不经过外网服务器** | ✔ 电视端内置纯 Java HTTP 服务 `RemoteServer`（`ServerSocket`，随机高位端口）；二维码由本机 ZXing 离线生成；手机打开的是电视本机生成的单页 `remote.html`（CSP `default-src 'self'`，页面无任何外链资源）；全部请求只到 `http://电视局域网IP:端口`，**不经过任何外网服务器**。**v1.1.2：手机扫码打开遥控页并开始轮询（即连上）后，电视上的「手机扫码遥控」二维码弹窗自动关闭并 Toast「手机已连接，可以开始遥控」**（打开弹窗时手机若早已连着则不会误关闭；状态每 400ms 刷新一次） |
| 5 | 核心强制约束：所有数据/计算/业务逻辑本机闭环；禁止第三方云端校验、境外接口、远程验签、外发上报；身份校验授权判断本地实现；审计全部依赖，移除遥测/统计/埋点/自动外发 | ✔ 见 §6 合规审计（唯一第三方库 `zxing:core:3.4.1` 纯算法；dex 内零遥测 SDK、零外发地址；唯一主动网络行为是 WebView 加载用户亲自搜索/输入的网页） |
| 6 | 不自动附加广告、推送、更新后台、统计上报 | ✔ 无任何 Service / BroadcastReceiver / ContentProvider / JobScheduler / WorkManager / 通知；`allowBackup=false`；无版本检查、无下载更新逻辑；未集成任何广告 SDK |
| 7 | 名字：青橙TV | ✔ 应用名（launcher / leanback / 系统设置）均为「青橙TV」；首页品牌字样「青橙TV」 |
| 8 | 图标使用上传的图片 | ✔ 512×512 原图 → 各密度 `mipmap-*` 启动图标（含自适应图标前景）、Android TV `tv_banner` 横幅、首页 `assets/logo.png`；顶栏/对话框沿用同一套青橙配色 |
| 9 | 打开青橙TV时，首先显示手机扫码遥控界面 | ✔ `MainActivity.onCreate` 冷启动即弹出「手机扫码遥控」二维码弹窗（复用 `RemoteDialog`；关闭弹窗或手机扫码连上后自动收起、回到浏览器首页） |
| 10 | 虚拟鼠标和真实鼠标都能操控上方导航栏 | ✔ `mouseCursor` 移到根布局覆盖顶栏；虚拟指针移到网页上沿后进入顶栏，逐个高亮 9 个顶栏按钮，确认键触发点击（不抢焦点）；真实鼠标在顶栏悬停高亮（`setOnHoverListener`），点击保持原生响应。**v1.1.4：手机确认键点击顶栏时优先按虚拟指针位置点击，不再误点之前聚焦的返回按钮、不再弹出「再按一次返回退出青橙TV」** |
| 11 | 手机界面新增滑动按钮，可以上下左右滑动屏幕 | ✔ 手机遥控页新增「滑动屏幕（上下左右）」展开按钮 + 滑动板（按住往任意方向拖）+ 四个快捷滑动键；电视端合成触摸滑动滚动网页（上/下/左/右四向实测通过）。**v1.1.4：滑动速度调慢**——竖向滑动行程由 78%→18% 收窄为 86%→14%、10 步 / 170ms 改为 12 步 / 220ms、抬手延迟 85ms 削弱惯性、指令节流 250ms→330ms、手机端节流 240ms→340ms、拖动判定阈值 22px→26px |
| 12 | 新增开发者官网与邮箱 | ✔ 隐私与合规说明【开发者】：蒙阴乾羽网络科技有限公司、官网 `qy69.cn`、邮箱 `qy@qycn.cc`；手机遥控页页脚同步显示。**v1.1.4：开发者官网可点击**——隐私弹窗内「官网：qy69.cn（点击在青橙TV中打开）」按钮（虚拟鼠标或真实鼠标均可点），点击后在青橙TV 内置 WebView 打开 `https://qy69.cn`（自动跳转 `https://www.qy69.cn/`）；手机遥控页页脚 `qy69.cn` 为可点链接，点后在电视上打开官网 |
| 13 | 虚拟鼠标无法点击弹窗（窗口） | ✔ `DialogCursor` 为每个弹窗叠加独立虚拟箭头光标：弹窗显示时自动出现，方向键移动、长按连发加速，确认键按光标坐标命中可点击控件（兼容滚动偏移），到达上下/左下边缘滚动弹窗内部列表；扫码弹窗、设置菜单、隐私说明、输入框、历史记录等所有弹窗均可操作（详见 §3.11） |
| 14 | 手机确认键点顶栏提示「再按一次返回退出浏览器」 | ✔ `remoteOk()` 在虚拟鼠标模式下优先执行 `sendOk()` → `cursorClick()` 按虚拟指针位置点击顶栏按钮，不再先触发旧焦点（返回按钮）；实测顶栏地址栏可正常打开输入弹窗，无返回提示 |
| 15 | 开发者官网点击通过青橙TV进入 | ✔ 隐私弹窗官网按钮与手机遥控页页脚链接均在青橙TV 内置页面打开 `https://qy69.cn`；APK 内新增的 URL 仅此一条，仅在用户主动点击时访问 |
| 16 | 手机滑动板滑动太快 | ✔ 见第 11 项；实测测试页单次上滑滚动距离由 v1.1.3 约 813px 降到约 403px（约一半），手机端连续拖动节流同步放宽 |
| 17 | 取消手机扫码随机口令，IP 不变永久连接，可多台手机同时连接（v1.1.5） | ✔ `RemoteServer` 重写：首选固定端口 `39285`（被占用顺延 39286–39304，最后回退系统分配）；删除全部口令生成/校验与 403 失效页，二维码地址固定为 `http://电视IP:39285/`；服务运行期间只要电视 IP 不变，重启应用地址仍然有效；按来源 IP 以 25 秒活跃窗口统计在线手机（`ConcurrentHashMap`），支持多台手机同时连接与遥控；扫码弹窗仅对“打开后新出现的手机 IP”自动关闭，已连接手机不误关 |
| 18 | 删除“纯本地运行 / 无推送 / 无广告 / 全部数据仅保存在本机不上传不统计不追踪”等提示（v1.1.5） | ✔ 手机遥控页删除全部合规标语、首页页脚与历史弹窗删除相关提示、语音与权限提示去掉“不出本机/不联网”等措辞；按需求保留扫码弹窗的「所有控制流量只在局域网内传输，不经过任何外网服务器。」及隐私合规说明（`PrivacyDialog`） |
| 19 | 在青橙TV 电视端加上公司信息（v1.1.5） | ✔ 首页底部显示「蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc」，官网 `qy69.cn` 可聚焦/点击并在青橙TV 内打开；首页最近访问改为 2 条确保公司信息在 1080p 首屏可见；扫码弹窗与手机遥控页页脚同样显示公司信息 |
| 20 | 删除手机端遥控器功能键旁的小字说明；最底部加使用说明书（v1.1.5） | ✔ `remote.html` 删除方向键/输入/浏览设置三处 `.hint` 小字及滑动板长文案；页脚最底部新增可折叠 `<details id="manual">` 使用说明书（连接、方向键/功能键、滑动屏幕、搜索源与输入、虚拟鼠标、播放控制、常见问题七节） |
| 21 | 修复电视端经常闪退（v1.1.5） | ✔ WebView 渲染进程崩溃时 `recoverFromRendererCrash` 原地销毁损坏实例并重建、自动重载当前页（60 秒内连续 ≥3 次回首页）；新增 `QCTVApp` 全局未捕获异常兜底：记录恢复标记并尝试自动拉起回首页（受系统后台启动限制时下次手动打开自动回首页并清理坏页）；`DialogCursor.dismissAllFor` + 各弹窗/页面操作 finishing/destroyed 守卫、`HistoryStore` 数据库异常捕获、`onTrimMemory/onLowMemory` 释放内存、`largeHeap=true`；模拟器实测杀死 WebView 渲染进程后应用不退出，1.5 秒内原地重建并 Toast「网页内核异常，已自动恢复」 |
| 22 | 开源到 GitHub 与 Gitee，把安装包和说明放到 qy69.cn 并注明是电视 TV 版浏览器（v1.1.5） | ✔ 已完成：GitHub 仓库、v1.1.5 Release、Gitee 仓库、Gitee v1.1.5 发行版（含 APK 附件）、qy69.cn 下载页与 README 均已上线；官网首页与青橙浏览器页均加 TV 版入口 |
| 23 | 播放完一个视频继续自动播放下一个，兼容所有视频平台（v1.1.6） | ✔ `tvnav.js` v1.8：捕获 `ended` 事件 → 依次按「央视网播放列表 → 各平台固定下一集选择器 → 通用选集列表当前项 → 标题/列表集数 N→N+1 → 下一集文字按钮 → 信息流模拟方向键」查找并点击；点击前写 `sessionStorage.qctvAutoNext`，新页面 20 秒内自动续播；若网站自己已切集/已播放则放弃，6 秒防重复；实测平台按钮、文字按钮、选集列表、集数匹配、CCTV 播放列表（含干扰 tab）均自动跳转并续播，禁用按钮场景不误跳 |
| 24 | 修复鼠标在子窗口 / 弹窗内无法单独滑动子窗口和弹窗（v1.1.6） | ✔ 真实鼠标滚轮、虚拟鼠标边缘滚动、手机遥控滑动均优先命中指针下方的可滚动子容器 / 弹窗（含同源 iframe），弹窗内滚到边界时消费事件、不带动底层页面；脚本滚动测试、真实 `ACTION_SCROLL` 注入、手机滑动与虚拟光标边缘滚动全部通过 |

---

## 3. 界面与功能说明

### 3.1 顶栏（从上到下、从左到右）

`返回`　`前进`　`首页`　`刷新`　`搜索源（点按轮换 百度→必应→360）`　`地址栏（点按输入网址/搜索）`　`语音`　`手机遥控`　`菜单`

- 在网页区域按 **↑** 可回到顶栏（焦点框消失、顶栏按钮高亮），顶栏按 **↓** 回到网页。
- **v1.1.3：虚拟鼠标也能操控顶栏**——指针从网页上沿继续上移到顶栏（页面已滚到顶时才进入），用方向键在 9 个顶栏按钮之间移动并高亮，按确认键直接点击（如地址栏打开输入框、遥控图标打开扫码弹窗），不会把焦点抢回网页区。
- **v1.1.3：真实鼠标悬停顶栏按钮会高亮**（`setOnHoverListener`），点击行为与原生按钮一致；直接点菜单图标可打开设置弹窗。
- 地址栏实时显示当前网页标题 + 网址（去掉 `www.` 与协议头，过长截断）。
- **v1.1.3：冷启动进入应用时最上层先显示「手机扫码遥控」二维码弹窗**，点「关闭」或手机扫码连上后自动收起，露出下方首页与顶栏。

### 3.2 首页（`assets/home.html`）

- 搜索栏：点按（或遥控器确认键）打开「输入网址或搜索内容」对话框。
- 搜索源 chips：百度 / 必应 / 360，按确认键即切换并**保存在本机**，同时更新顶栏搜索源按钮，不重载页面。
- 快捷入口：百度、必应、360 三张卡片（等宽铺满一行）；v1.1.0 已移除哔哩哔哩（B 站）与抖音入口。
- 最近访问：来自本机 SQLite 历史（最多 200 条），点按直接打开；「清空记录」一键清空本机历史。
- 页脚：固定文案「全部数据仅保存在本机 · 不上传、不统计、不追踪」＋ 右侧「手机扫码遥控已就绪 · IP:端口（仅局域网）」。
- 方向键路径（`data-nav-*` 提示）：搜索框 ↓ 当前搜索源 → ←/→ 切换搜索源 → ↓ 快捷入口第一张卡片 → ←/→ 横移 → ↓ 清空记录 / 最近访问。
- 首页不启用虚拟鼠标，始终用**焦点框导航**（最顺手）；从首页打开任意网页后，若未接物理鼠标会自动出现虚拟鼠标指针（见 §3.8）。

### 3.3 输入对话框（`InputDialog`）

- 标题右侧显示「当前搜索源：xxx」。
- 输入框获得焦点；按 **↓** 进入**内置全键盘**（数字 / 字母 / `.com .cn .tv .org www. / : ? @ 空格` / 退格），纯遥控器即可打字，不依赖任何输入法。
- 输入框上按确认键可调出**系统输入法**（若电视装有支持遥控器的输入法，可配合其语音键说话）。
- 底部按钮：`语音`、`取消`、`前往`（网页输入框场景为「填入并提交」）。
- 网址（含 `http://` `https://`、`xxx.com`、`192.168.1.1`、`localhost:8080` 等形态）直接打开，其余内容用当前搜索源搜索。

### 3.4 设置菜单（遥控器 `MENU` 键或顶栏 ☰）

弹窗标题为「设置」，**右上角有「关闭」按钮**，滚动到最底部还有第二个「关闭」按钮；按遥控器返回键也能关闭。

1. 搜索源：百度 / 必应 / 360（点按即切换；已移除抖音）
2. 网页缩放：100% → 110% → 120% → 130% → 150% 循环（`WebSettings.setTextZoom`，持久化）
3. **虚拟鼠标：自动 / 始终开启 / 关闭**（点按轮换。自动 = 没接物理鼠标且不在首页时显示；始终开启 = 所有页面包括首页都显示箭头；关闭 = 永不显示箭头）
4. 视频控制（仅页面检测到视频时出现）：弹出视频控制面板——后退 10 秒 / 播放·暂停 / 前进 10 秒 / 全屏 / 音量− / 音量+ / 静音
5. 手机扫码遥控（仅局域网）
6. 历史记录（本机历史列表，可一键清空；关闭或点击条目即打开）
7. 清除缓存与 Cookie（同时清空历史、`WebStorage`、`clearCache(true)`、`clearHistory()`）
8. 隐私与合规说明（可上下滚动阅读；v1.1.4 起弹窗内用虚拟鼠标或方向键滚动，底部【开发者】蒙阴乾羽网络科技有限公司、官网按钮「官网：qy69.cn（点击在青橙TV中打开）」、邮箱 `qy@qycn.cc`；点击官网按钮通过青橙TV 内置页面打开官网；版本行显示 1.1.4）
9. 退出青橙TV
10. 关闭（底部按钮；顶部「关闭」在任意位置按 ↑ 即可快速到达）

> v1.1.2 起设置菜单**不再有「桌面版网页」开关**：TV 版固定使用大屏桌面模式（详见 §3.9）。

### 3.5 遥控器键位总表

| 场景 | 按键 | 行为 |
|---|---|---|
| 网页区域（**未接物理鼠标**，v1.1.0 默认） | 方向键 | 移动屏幕上的**白色箭头虚拟鼠标**；指针到画面边缘后继续按同方向 = 滑动页面（详见 §3.8） |
| 网页区域（接有实体鼠标/触屏设备，或内置首页） | 方向键 | 按元素位置移动橙色焦点框（自动滚动到可见区域）；没有可去的元素时上下方向翻页滚动 |
| 网页区域 | 确认 / Enter | 虚拟鼠标模式：在指针位置点击；焦点框模式：点击链接/按钮，聚焦输入框打开输入对话框，聚焦 `<video>` 播放/暂停 |
| 网页区域 | ↑ 到顶 | 虚拟鼠标模式：指针移到页顶后继续按 ↑ 进入顶栏（在顶栏内方向键继续移动/高亮按钮，确认键点击，↓ 回到网页）；焦点框模式：没有上方元素时焦点进入顶栏 |
| 顶栏（虚拟鼠标模式，v1.1.3） | 方向键 / 确认 | 方向键在 9 个顶栏按钮间移动并高亮当前按钮；确认键触发按钮点击（地址栏打开输入框、遥控打开扫码弹窗等），不抢网页焦点 |
| 顶栏（真实鼠标，v1.1.3） | 移动 / 点击 | 鼠标悬停按钮高亮，点击保持原生响应（菜单、返回、地址栏、遥控等均可直接点） |
| 任意弹窗（v1.1.4） | 方向键 / 确认 / 长按方向 | 弹窗内出现独立虚拟箭头，方向键移动（按住 0.32 秒后连发并加速），确认键按箭头位置点击按钮/列表项；移到弹窗内容上下边缘继续同方向滚动内部列表（隐私说明、设置等）；返回键关闭弹窗 |
| 手机遥控（v1.1.4） | 确认键点顶栏 | 光标在顶栏时确认键按光标位置点击（如地址栏打开输入框、遥控图标打开扫码弹窗、菜单打开设置），不再误触返回按钮提示 |
| 任意 | 返回 | 弹窗打开时先关闭弹窗；全屏 → 退出全屏；可后退 → 后退；不在首页 → 回首页；在首页 → 双击返回退出应用 |
| 任意 | MENU | 打开/关闭设置菜单 |
| 任意 | 媒体键 播放/暂停、快进、快退、上一曲、下一曲 | 控制网页视频（±10 秒支持连按倍速） |
| 任意 | 频道 +/− | 网页视频 ±10 秒 |
| 全屏视频 | ← / → | 后退 / 前进 10 秒（连按累加） |
| 全屏视频 | 确认 / Enter | 播放 / 暂停 |
| 全屏视频 | ↑ / ↓ | 呼出 HUD 提示条：「◀◀ 后退10秒　确认键 播放/暂停　前进10秒 ▶▶」 |
| 全屏视频 | 返回 | 退出全屏回到网页（虚拟指针恢复到原位） |
| 任意 | 音量键 | 调节系统媒体音量 |

> 「返回键历史」特别处理：网页点击由 `tvnav.js` 在**受信任的 keydown 事件**里执行（宿主向 WebView 派发真实 `KeyEvent`，而不是 `evaluateJavascript` 调 `el.click()`），因此 Chromium 不会把该页判定为「无手势跳转」而在返回时跳过它；表单「填入并提交」也是先填入、再由真实 Enter 触发提交，提交后按返回可回到表单页。

### 3.6 视频播放与全屏

- **播放兼容性加固（v1.1.0 起，v1.1.1 增强）**：
  - 虚拟鼠标的确认键 = 真实触摸点击，能点中网页播放器**自带的播放按钮**、自定义控件（普通 `<div>` 点击层）和 `<video>` 原生播放圆钮。焦点框模式点不到这些控件；v1.1.1 修好了“电视上虚拟鼠标不出现”的误判 bug，所以真实视频网站上的播放按钮现在也点得到；
  - `onPermissionRequest` 放行 `RESOURCE_PROTECTED_MEDIA_ID`（EME / Widevine 受保护媒体解密，正规视频网站播放必需），其余权限（摄像头、麦克风等）仍一律拒绝；
  - WebView 开启 Cookie 与第三方 Cookie（`CookieManager.setAcceptCookie(true)` + `setAcceptThirdPartyCookies(true)`，仅本机 Cookie 管理器，不会因此产生任何额外联网请求）；
  - 继续关闭多窗口/自动弹窗（`setSupportMultipleWindows(false)`、`setJavaScriptCanOpenWindowsAutomatically(false)`），播放器用同窗口 `<video>` 或内嵌 iframe 都能正常加载；
  - 点击播放后若 `video.play()` 被浏览器拒绝或出错，会把具体原因（如 `NotAllowedError`）Toast 到电视屏幕上，同时写入手机遥控状态卡（`errTip` 字段），不再静默失败；`MEDIA_ERR_NETWORK` 网络错误会自动 `load()` 重试一次；
  - 页面里的 `<video>` 仍会被 `findVideo()` 识别，上报宿主（`web:media|…`）后菜单出现「视频控制」，手机遥控上「播放 / 暂停」按钮文案同步变化；
  - **新增网页诊断 `QCTV.diag()`**：对手机/电脑端发送 `POST /api/cmd {"action":"diag"}` 后，`GET /api/poll` 的 `vid` 字段会返回当前网页视频诊断 JSON（视频数量、`readyState / networkState / error.code / currentSrc / 缓冲 / 宽高`、是否支持 HLS 与 MSE、页面 JS 报错）；只在局域网内可读，不对外发送。
  - **真实电视实测（v1.1.1 期间，TCL 电视 `192.168.31.229`）**：电视系统 WebView 上报的真实内核为 `Android 9; x32a0 … wv … Chrome/66.0.3359.158`（老旧 Chromium 66）；在电视上实测本地 MP4 与本地 HLS(`m3u8`+`ts`) 都在 1 秒内 `canplay` 并正常播放、时间每秒推进（`playing=true`），`canPlayType` 对 HLS 返回 `maybe`、MSE H.264 可用。说明电视解码与 WebView 视频管线本身没问题；之前“点视频没反应”主因是虚拟鼠标不出现，播放按钮点不到。
  - **央视网专项修复（v1.1.2）**：央视网视频页的现代 H5 播放器在旧内核电视上初始化失败/不出流；v1.1.2 对央视系域名自动切换为旧“iPad 原生 HLS 播放器”通路（`<video src="...m3u8">`），模拟器实测播放成功（详见 §3.9）。
- **全屏**：
  - 虚拟指针直接点网页自带的全屏按钮 → `requestFullscreen / webkitEnterFullscreen` → `WebChromeClient.onShowCustomView` 用原生全屏视图承载；全屏期间**自动隐藏虚拟指针**，退出全屏回到网页后恢复指针原位置。
  - 电视遥控器 / 手机遥控按「全屏」：宿主先在网页里放一个临时按钮并聚焦，再向 WebView 派发**真实 Enter 按键**触发点击（用户手势），浏览器不会再把 `requestFullscreen` 当成“无手势脚本调用”而拒绝；网页不允许标准全屏时自动回退到 `webkitEnterFullscreen()`。
  - 进入全屏后宿主接管方向键/确认键/返回键：左右 ±10 秒（连按累加）、确认播放/暂停、上下呼出 HUD、返回退出全屏。
- 进入全屏期间网页脚本**暂停所有 JS 弹窗（prompt 通道）**，退出全屏后补报状态——规避 WebView「全屏中弹 prompt 会强制退出全屏」的问题。
- 大屏适配：`viewport 1:1`、`useWideViewPort + loadWithOverviewMode`、视频宽度自适应容器；页面缩放可调。
- **自动连播下一个（v1.1.6）**：视频 `ended` 后由 `tvnav.js` 自动查找并点击「下一集 / 下一个视频」；详见 §3.13。网站自己已切集或正在播下一个时自动放弃，避免重复跳集。

### 3.7 错误页

- 主框架加载失败（断网 / 域名解析失败等）时显示本机内联错误页：网址、错误原因（如 `net::ERR_NAME_NOT_RESOLVED`）、`重新加载` / `返回首页` 按钮。
- 失败页不写入历史（标题为「无法打开网页」或地址为错误页占位基址时均过滤）。
- SSL 证书错误一律拒绝并提示「证书不安全，已阻止访问」；HTTP 基本认证 / 客户端证书请求一律取消。

### 3.8 虚拟鼠标（没有鼠标连接时的“模拟鼠标”，v1.1.0 新增，v1.1.1 修复电视端误判）

电视只插了遥控器、没接 USB 鼠标时，青橙TV 会自动在网页区域显示一个**白色箭头指针**（深色描边，初始在屏幕正中），用遥控器方向键就能像鼠标一样操作网页。

- **什么时候出现（v1.1.1 修复）**：自动模式下，只有“检测到物理鼠标 **且** 真的在用”时才会隐藏虚拟鼠标；插上 USB 鼠标后收到鼠标移动/悬停事件才切回焦点框导航，拔掉后自动恢复虚拟鼠标（`InputManager.InputDeviceListener` 实时感知热插拔）。
  - **修复的电视端 bug**：原来只要系统输入设备表里存在任意一个带 `SOURCE_MOUSE` 能力的设备就判定“已接物理鼠标”。实测用户 TCL 电视上有这类设备（自带飞鼠/遥控器或不可见的“幽灵鼠标设备”，但从不产生鼠标移动事件），导致电视一直显示橙色焦点框、**虚拟鼠标永远不出现**，网页播放器的自定义播放按钮也点不到。
  - v1.1.1 改进：带键盘/方向键/手柄能力的设备（电视遥控器、飞鼠遥控器、键鼠接收器等）、触摸屏、Android 虚拟设备、模拟器 PS/2 鼠标全部跳过；电视（`UI_MODE_TYPE_TELEVISION`）上还必须真的收到 `ACTION_HOVER_MOVE / HOVER_ENTER` 鼠标移动事件才算物理鼠标。这样电视的幽灵输入设备不会再误判，模拟器/真电视没接鼠标时都能自动出现指针。
  - **手动开关兜底**：设置菜单和手机遥控页都新增「虚拟鼠标：自动 / 始终开启 / 关闭」——自动（默认）；始终开启（所有页面包括首页都显示箭头）；关闭（永不显示箭头）。若某个电视型号仍然误判，直接在手机遥控页点一下「虚拟鼠标」切到「始终开启」即可，不用回电视菜单。
  - **诊断字段**：`/api/poll` 返回 `cursor`（当前网页是否启用）、`cursorMode`（auto/on/off）、`mouse`（系统设备表判定）、`mouseSeen`（是否真的收到过鼠标移动）、`tv`（是否电视模式）、`mouseDev`（检测到的鼠标类设备清单及跳过原因），方便远程排查。
- **移动**：每次按方向键移动 `max(24px, 屏幕短边 × 4.5%)`（1080p 下约 42 像素）；**按住方向键**约 0.32 秒后开始连发（每 60ms 一步），并在 1.4 秒内逐渐加速到 2.4 倍；指针移动时同步向网页发送 `mousemove / mouseover` 悬停事件，网页的 hover 菜单、按钮高亮会跟着指针走。
- **边缘滑动（上下左右）**：指针已经到达画面边缘时，**继续按同一方向**就是滑动页面——v1.1.6 起先滚动指针下方的弹窗 / 子窗口内部滚动容器，内部不可滚动时再滚网页主体；连续按连续滚。例如指针在最下方还按 ↓ 就向下滚；指针在最上方还按 ↑ 就向上滚，滚到页顶后再按 ↑ 则把焦点移交顶栏。
- **弹窗 / 子窗口独立滚动（v1.1.6）**：真实鼠标滚轮、虚拟鼠标边缘滚动、手机遥控滑动都按指针所在位置命中最近的可滚动子容器或弹窗（含同源 iframe）；弹窗内容滚到边界时事件被消费，不再带动底层页面一起滚。
- **点击**：按遥控器**确认键 / Enter** 在指针当前位置点击（发送触摸 DOWN/UP，自动把屏幕坐标按 WebView 缩放换算成网页坐标），能点中普通链接、网页自定义按钮、**iframe 里的按钮**、视频网站里不可聚焦的 `div` 播放按钮/点击层，也能点中视频播放器的原生播放/全屏按钮；如果指针下面是输入框 / 文本域 / 可编辑区域，会直接弹出青橙TV的原生输入对话框（内置全键盘 + 离线语音）。
- **全屏与顶栏**：视频进入全屏时指针自动隐藏，退出全屏后恢复到原位置；**v1.1.3 起指针可进入顶栏操作按钮**（指针在网页顶部继续按 ↑，进入顶栏后方向键高亮按钮、确认键点击）；或按返回键退出。
- **弹窗内点击（v1.1.4）**：弹窗是独立窗口，网页区的 `mouseCursor` 位于其下方点不到；v1.1.4 新增 `DialogCursor`，在每个弹窗外层叠加自己的 44dp 箭头光标（默认隐藏，弹窗显示且虚拟鼠标激活时出现）。方向键移动光标、确认键按光标位置命中的按钮/条目执行点击；隐私说明等长内容在光标到达内容上下边缘时自动滚动；长按方向键连发并逐渐加速；返回键关闭弹窗。扫码遥控、设置、隐私说明、输入对话框、历史记录等弹窗都可直接用虚拟鼠标操作（物理鼠标照常点击）。
- **手机遥控同步**：手机遥控页的方向键同样驱动这个虚拟指针（按住手机方向键可连发），确认键 = 在指针位置点击；手机遥控页还有「虚拟鼠标」切换按钮。
- **不影响**：内置首页仍用橙色焦点框（“始终开启”时首页也会显示指针）；插了实体鼠标并用它移动时网页区域切回焦点框导航，鼠标本身照常点击/滚轮。

### 3.9 固定大屏桌面模式与央视网视频修复（v1.1.2）

**固定大屏桌面模式（TV 版不要手机模式）**

- 去掉「桌面版网页：开/关」与手机模式切换：设置菜单、手机遥控页均无此开关；`Prefs` 不再保存 `desktop` 键；`/api/poll` 的 `desktop` 字段固定返回 `true` 仅作兼容。
- 新增 `DesktopMode.java` 与 `DesktopHtml.java`（参考用户开源安卓浏览器 `qywangluokeji/qingcheng-browser` 的 DesktopHtml / DesktopFit / DesktopFingerprint，改写为纯 Android API，**未引入 AndroidX**）：
  1. WebView 固定 Windows Chrome 桌面 UA（`Windows NT 10.0; Win64; x64 … Chrome/124.0.0.0 Safari/537.36`）；
  2. `QWebClient.shouldInterceptRequest` 拦截主文档 GET：用桌面 UA + 桌面 `Sec-CH-UA-*` Client Hints 重新请求（带原请求头与 Cookie，`Accept-Encoding: identity`），流式读取 `<head>`（最多 128KB，遇到 `</head>` 提前停），移除页面原 viewport，在 `<head>` 最前面注入 `<meta name="viewport" content="width=1600, user-scalable=yes">` 与桌面身份脚本，其余内容用 `SequenceInputStream` 原样流回内核；同步 `Set-Cookie` 并修正 `Content-Length`；含 GBK / UTF-8 编码探测；非 HTML、非 200、重定向、POST、压缩响应或 UTF‑16 页面一律回退 WebView 原生请求；
  3. 桌面身份脚本：`navigator.platform='Win32'`、`vendor='Google Inc.'`、`maxTouchPoints=0`、删除 `ontouchstart/ontouchend/...` 触摸痕迹、`screen 1600×900`、`outerWidth/Height`、`navigator.userAgentData`（Windows / mobile:false）、`window.chrome`、`matchMedia` 伪装 `pointer: fine / hover: hover`；同时守护 viewport 始终为 1600 宽，并把同源 CSS 中 `(hover: none)/(pointer: coarse)` 等媒体查询改写为恒假 / `(hover: hover)/(pointer: fine)` 恒真；
  4. 配合 `useWideViewPort + loadWithOverviewMode`，1600 宽布局自动等比缩放到屏幕宽度（模拟器 2340×1080 下实测 `innerWidth = clientWidth = 1600`、`visualViewport.scale ≈ 0.532`，一屏完整显示，右侧无裁切）；`onPageFinished` 再执行 `DesktopMode.verify()` 与 `fitWithRetry()` 兜底；内置首页为 `file://` 资源不受影响。

**央视网（tv.cctv.com / cctv.com / cctv.cn / cntv.cn）视频修复**

- 根因：央视视频页的播放器按 UA 分派——桌面 Windows UA 走 `createVodPlayer` 的现代 H5E/MSE 播放器（`vodh5player.min.js`，依赖较新内核、MSE/WASM/加密流），TCL 电视系统 WebView 是 Chromium 66，无法正常初始化/出流；直接改手机 UA 又会被网站下发手机版页面。
- v1.1.2 做法（仅在央视系域名启用，不影响其他网站）：
  1. 在 `<head>` 最前注入脚本，把页面 JS 看到的 `navigator.userAgent` 覆盖为**不带 Mobile 的 iPad 桌面 UA**（`Mozilla/5.0 (iPad; CPU OS 12_0 like Mac OS X) … Version/12.0 Safari/604.1`）：`judgeisMobile()` 返回 false（页面保持电脑版排版），而央视播放器 `isIPad()` 返回 true、`parseVideoData` 的 m3u8 分支因此命中；HTTP 请求头仍为桌面 UA，服务器仍下发电脑版页面；
  2. 每 25ms 轮询检查（最多约 22 秒）并在 `vodplayer.js` 定义后立即把 `window.isHlsVodPlayer` 覆盖为 `function(){return false;}`：`createVodPlayer` 于是进入**旧 iPad 原生 HLS 播放器**分支（加载 `html5player_standard_multi.js` + `getIpadVideoInfo.do`，设置 `<video src="https://…/main.m3u8?maxbr=2048&minbr=400">`），避开现代 MSE/WASM 播放器；
  3. 页面中央出现央视自己的 45×45 播放按钮（`#playbtn_img__video`），用虚拟鼠标指针移到按钮上按确认（真实触摸点击）即可开始播放；播放后 `<video controls=true>`，可用视频控制菜单/手机遥控控制全屏、±10 秒、音量。
- 模拟器实测（v1.1.2 debug & release，Android 12 WebView Chrome/91）：央视《剧说很好看》20261220《家在澳门》页——`navigator.userAgent` 为 iPad UA、`navigator.platform=Win32`、`maxTouchPoints=0`、`ontouchstart in window=false`、`__qctvDesktopFp=1`、`__qctvVpGuard=1`、`__qctvCctv=1`、`innerWidth=clientWidth=1600`、`isHlsVodPlayer()===false`、自动加载 `html5player_standard_multi.js`；`<video src="https://newcntv.qcloudcdn.com/asp/hls/main/…/main.m3u8?maxbr=2048&minbr=400">`，点击后 `readyState=4、paused=false、duration=2699.8s、currentTime` 递增、`controls=true、videoWidth×Height=480×270、error=null`（旧 iPad 播放器取 450p 流）。

### 3.10 v1.1.3 更新：启动扫码界面、顶栏双鼠标、手机滑动板与开发者信息

1. **启动首先显示手机扫码遥控界面**：`MainActivity.onCreate` 在冷启动（`savedInstanceState == null`）时 `webView.post(this::openRemoteDialog)` 弹出二维码界面；弹窗打开期间仍有 `isFinishing()/isDestroyed()/destroyed` 守卫；手机扫码连上后沿用 v1.1.2 的自动关闭 + Toast「手机已连接，可以开始遥控」。
2. **虚拟鼠标与真实鼠标都能操控顶栏**：
   - `activity_main.xml` 把 `mouseCursor` 从 `webContainer` 移到根 `FrameLayout`，指针坐标仍以 WebView 左上角为原点，通过 `webOffsetY()`（模拟器实测 154px）换算屏幕位置，指针可覆盖到顶栏上方；
   - `moveCursor` 在规定方向到达网页上沿时先调 `QCTV.canScrollUp`：页面还能上滚就继续滚动网页，已到顶才把指针移入顶栏；顶栏区域不再向网页发 hover，而是用 `findToolbarButtonAt` 命中 9 个按钮并 `setSelected(true)` 高亮（各 selector 增加 `state_selected` 样式）；
   - `cursorClick` 在顶栏时走 `cursorClickToolbar()` → `performClick()`（不抢网页焦点）；`dispatchKeyEvent` 把 `cursorMode` 的方向/确认处理移到顶栏焦点分支之前；`remoteNav` 在 `cursorMode` 时直接 `sendNav(dir)`，不再强制把焦点拉回网页区；
   - 真实鼠标：为 9 个顶栏按钮设置 `setOnHoverListener`（非虚拟鼠标模式时 HOVER_ENTER 高亮、HOVER_EXIT 取消高亮），原生 `OnClickListener` 保留。
3. **手机遥控新增上下左右滑动**：`remote.html` 在方向键卡片下方新增「滑动屏幕（上下左右）▾」按钮，展开 `#slideBox`：`#slidePad` 按住拖动超过 22px 判定主方向并发送 `cmd('swipe', dir)`（节流 240ms）；下方还有 `↑上滑 / ↓下滑 / ←左滑 / →右滑` 四个快捷按钮。电视端 `handleRemoteCommand` 新增 `case "swipe"` → `remoteSwipe(value)`：全屏时忽略、250ms 节流、在 WebView 中央区域合成真实触摸滑动（上/下滑：中央竖向 78%→18% 或 22%→82%；左/右滑：中央横向 78%→18% 或 22%→82%；10 步 / 170ms），触发网页正常滚动或触摸手势。
4. **开发者信息**：`PrivacyDialog` 的【开发者】新增「官网：qy69.cn」「邮箱：qy@qycn.cc」、版本行改为 1.1.3；`remote.html` 页脚加入「开发者：蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc」。

### 3.11 v1.1.4 更新：弹窗虚拟鼠标、顶栏确认键、官网可点击与滑动减速

1. **弹窗里也能用虚拟鼠标点击**：新增 `DialogCursor.java`，重写 `Dialogs.java`。每个弹窗内容外层包一层 `FrameLayout layer` 并叠加独立箭头 `ImageView cursor`（默认隐藏，tag 为 `qctv_dialog_layer` / `qctv_dialog_cursor`）；`MainActivity.isDialogCursorActive()` 在非全屏、偏好非「关闭」且（偏好「始终开启」或无有效物理鼠标）时返回 true，弹窗显示时显示光标并暂停网页区光标。方向键步长 `max(20, min(w,h)*0.045)`，长按 0.32 秒后每 65ms 连发、速度最高 1.9 倍；确认键按光标坐标递归查找可点击控件（考虑 ScrollView 滚动偏移、跳过光标自身）并 `requestFocus` + `performClick`；到达上下/左下边缘自动 `scrollBy(0, ±64dp)` 滚动弹窗内部列表；返回键关闭顶层弹窗。手机遥控的方向键/确认/返回同样转发给弹窗光标（`DialogCursor.handleRemoteDirection/Click/Back`）。
2. **修复手机确认键点顶栏误触「再按一次返回退出青橙TV」**：`remoteOk()` 在虚拟鼠标模式下优先执行 `sendOk()` → `cursorClick()`，按虚拟指针当前位置点击顶栏按钮，不再先去点 `getCurrentFocus()`（旧焦点可能是顶栏返回按钮）。实测手机确认键在顶栏地址栏上直接打开「输入网址或搜索内容」输入弹窗，无返回提示。
3. **开发者官网可点击，通过青橙TV 打开**：`PrivacyDialog` 新增 `OnOpenSite` 回调与 `btnPrivacySite` 按钮「官网：qy69.cn（点击在青橙TV中打开）」；点击后先关闭弹窗，延迟 100ms 由 `MainActivity` Toast「正在青橙TV中打开官网 qy69.cn」并 `openUrlSmart("https://qy69.cn")`（WebView 内置打开，自动跳转到 `https://www.qy69.cn/`）；隐私正文在屏幕内动态设定滚动高度，完整显示开发者信息与官网按钮。手机遥控页页脚 `qy69.cn` 改为链接 `#devSite`，点击发送 `cmd('open','https://qy69.cn')` 并在电视上 Toast「正在电视上打开官网 qy69.cn」，电视直接跳转官网。
4. **手机滑动板减速**：`remoteSwipe` 竖向行程 86%→14%（上滑）/ 14%→86%（下滑），12 步 / 220ms，抬手延迟 85ms 削弱惯性，`swipeBusyUntil = now + 330`；`remote.html` 拖动/连发节流 240ms→340ms，拖动判定阈值 22px→26px；实测测试页单次上滑滚动距离从约 813px 降到约 403px，慢约一半。
5. **版本号**：`versionCode 5→6`、`versionName 1.1.3→1.1.4`；`MainActivity` 首页状态 `version` 与隐私说明版本行同步为 1.1.4。

### 3.12 v1.1.5 更新：固定端口多手机连接、清理提示、公司信息、说明书与闪退修复

1. **固定端口、无口令、多手机同时连接**：`RemoteServer` 首选绑定 `39285`（被占用依次尝试 39286–39304，全部被占用才回退系统随机端口），`setReuseAddress(true)` 移到 `bind` 之前；删除随机口令的生成、校验、403 失效页与 `?t=` 参数，旧链接里残留的 `?t=` 会被忽略；按来源 IP 记录 25 秒活跃窗口内的在线手机，`onlineCount()/isClientOnline()/onlineIps()` 供扫码弹窗与 `/api/poll` 使用；线程池改为有界（4–64 线程，SynchronousQueue，拒绝任务时安全关闭 socket）；请求 `SoTimeout 15s`，长轮询 20s。
2. **扫码弹窗不误关**：`RemoteDialog` 打开时记录当前已在线手机 IP 集合作为基线，每 400ms tick 仅在出现“基线之外的新手机 IP”时 Toast 并自动关闭；已连接手机刷新页面/再次轮询不会导致弹窗被误关；状态文案支持「● 已连接 1 台手机，可以开始遥控」「● 已连接 N 台手机，可以同时遥控」。
3. **清理界面提示语**：`remote.html` 删除全部三处功能键旁 `.hint` 小字与滑动板长文案；删除手机页页脚合规标语与“重启需重新扫码”；首页页脚只保留「手机遥控已就绪 · 地址」并新增公司信息；`dialog_history.xml` 副标题改为“最多保留最近 200 条”；`VoiceHelper` 与麦克风权限拒绝文案去掉“不出本机/不联网”等表述。扫码弹窗的局域网说明与 `PrivacyDialog` 隐私合规说明按需求保留并更新为无口令、固定端口、多手机的条款，版本行更新为 `版本 1.1.5（离线开发版，本地签名）`。
4. **电视端公司信息**：`home.html` 页脚左侧显示「蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc」，`#devSite` 可聚焦可点击（`role="link" tabindex="0"`），点击或确认键调用 `nativeCmd('home:open|https://qy69.cn')` 在青橙TV 内打开官网；`MainActivity.buildHomeStateJson()` 首页最近访问从 6 条改为 2 条，使页脚在 1080p 首屏完整可见（实测截图 `_work/v115_home_footer.png`、点击后 `_work/v115_home_qy69_open.png`）；扫码弹窗与手机遥控页页脚同步显示公司信息。
5. **手机遥控说明书**：`remote.html` 最底部新增可折叠 `<details class="card manual" id="manual" open>`「使用说明书」，包含连接电视、方向键与功能键、滑动屏幕、搜索源与输入、虚拟鼠标、播放控制、常见问题七节，默认展开、点击标题可收起。
6. **闪退修复**：
   - `DialogCursor.dismissAllFor(MainActivity)` 在 `onDestroy` 最前关闭属于该 Activity 的全部弹窗并清理静态引用；`attach`/`Dialogs.showClamped` 增加 finishing/destroyed 守卫与 try/catch；`HistoryStore.record/recent` 捕获数据库异常。
   - `onStart/onStop` 调用 WebView `resumeTimers/pauseTimers`；`onTrimMemory(RUNNING_LOW)`、`onLowMemory` 调用 `freeMemory()/clearCache(false)`；`QCTVApp` 设置 `android:largeHeap="true"`。
   - `MainActivity` 新增 `webContainer` 与布局监听：`QWebClient/QChromeClient` 回调检查 `destroyed || view != webView`；`onRenderProcessGone` 调用 `recoverFromRendererCrash(view)` 销毁损坏 WebView、在容器 index 0 重建 `WebView` 并 `setupWebView()`、重新加载当前页（60 秒内 ≥3 次或当前页无效则回 `HOME_URL`），Toast「网页内核异常，已自动恢复 / 网页内核连续异常，已回到首页」。
   - 新增 `QCTVApp extends Application` 全局 `UncaughtExceptionHandler`：未捕获异常时向 SharedPreferences `qctv_crash_guard` 写入 `recover_home=true`、`last_crash_time`、`recent_crash_count`，用 `AlarmManager.set` 约 600ms（连续 ≥4 次退避 2s）安排 `PendingIntent.getActivity(MainActivity)`（`NEW_TASK|CLEAR_TASK|NO_ANIMATION|EXCLUDE_FROM_RECENTS`）后结束进程；`MainActivity.onCreate` 读取 `consumeCrashRecovery()`，若为 true 则强制加载首页、跳过启动扫码弹窗并 Toast「上次页面异常，已自动返回首页」。注：Android 10+ 的后台启动限制可能拦截自动拉起（Android 12 模拟器日志 `Abort background activity starts`），此时下次手动打开应用仍会走恢复标记回首页；Android TV 9 等旧系统不受此限制，可自动拉起。
   - `onShowCustomView`/`cleanupCustomView`/`exitFullscreen`/`onHideCustomView`、`onBackPressed`、各弹窗入口及 `submitInput`/`openUrlSmart`/`setEngine`/`goHome`/`showErrorPage`/`clearBrowsingData`/`enterWebZone`/`handleRemoteCommand`/`remoteNav`/`remoteOk`/顶栏按钮等全部增加 `webView` 判空与 finishing/destroyed 守卫；`buildHomeStateJson` 版本号改为 `1.1.5`。
7. **版本号**：`versionCode 6→7`、`versionName 1.1.4→1.1.5`。

### 3.13 v1.1.6 更新：视频结束自动连播、弹窗 / 子窗口独立滚动

1. **视频结束自动连播（`tvnav.js` v1.8）**：
   - 在 `document` 捕获阶段监听 `<video>` 的 `ended` 事件（兼容动态插入与 iframe 同源页面），记录当前地址、video 元素与 src，延迟约 1.6 秒后查找并点击下一个；最多尝试 3 次（间隔 1.4 秒），成功后 6 秒内防重复触发（`autoNextBusyUntil`）。
   - **查找顺序（尽量兼容所有视频平台）**：
     1. **央视网专项**：`#playlist_sj li.cur` / `#playlist_sj2 li.cur` / `[id*=playlist] li.cur` 等播放列表当前项的下一个兄弟项里的 `.text a[href]`（只接受真实链接，过滤 `javascript:` / `#`，并限制在播放列表容器内，避免误点页面 tab 的 `li.cur`）；
     2. **平台已知「下一集」控件**：YouTube `.ytp-next-button`、B 站 `.bpx-player-ctrl-next` / `.bilibili-player-video-btn-next` / `.squirtle-video-next`、西瓜 `.xgplayer-playswitch-next`、腾讯 / 爱奇艺 / 优酷 / 芒果等播放器类名，以及 `[data-testid*=next]`、`[data-e2e=arrow-right]`、`next-episode` / `next-video` / `next-btn` 等，允许透明隐藏控件（只检查可点击与尺寸，不要求可见文本）；
     3. **通用选集列表当前项**：`li.cur / current / active / playing / selected`、`aria-current`、`aria-selected` 等，跳过 tab 导航、分页等无关区域，找下一个列表项的链接或可点击项；
     4. **标题 / 列表集数解析**：识别 `第N集 / 第N期 / 第N话 / 第N回 / 第N部`、中文数字、`EP / Episode / No.` 等，当前集数记为 N，从列表/页面中查找 N+1；
     5. **文字 / aria-label / title 匹配**：「下一集 / 下一期 / 下一话 / 下集 / 下一个视频 / 下一首 / Next episode / Next video / Next up」等，按距离播放器由近到远打分；
     6. **信息流站点**（抖音 / TikTok / 快手 / 小红书 / 微博）：无「下一集」按钮时模拟 `ArrowDown` 切到下一条。
   - **避免跳两集**：`autoNextStillValid` 在点击前检查 URL 未变、同一个 `<video>` 仍在且 src 未变、该 video 未在播放、页面无其他 video 正在播放；若网站自身的连播脚本已把 src 换掉或开始播放下一个，则本次放弃。点击 `_blank` 链接时改为当前窗口打开。
   - **自动续播**：点击前写 `sessionStorage.qctvAutoNext` 时间戳；新页面注入 `tvnav.js` 时读取 20 秒内的时间戳并删除，延迟 450ms 启动 `waitAutoPlayAfterNext()`（最长 12 秒，轮询到 video 暂停且 `readyState>=1` 时执行静默播放并尝试点击播放器附近的播放按钮）；同页 SPA 切换同样触发。成功时 Toast「已自动播放下一个」。
   - 可在网页控制台调用 `QCTV.autoNextNow()` 手动触发、`QCTV.setAutoNext(false)` 关闭本页自动连播；`QCTV.diag()` 增加 `an / anc / anf / anm / anr` 诊断字段。
2. **弹窗 / 子窗口独立滚动（两处协同）**：
   - `tvnav.js` 新增 ES5 滚动模块：`isScrollableEl / canScrollEl / popupAncestor / pickTopElementAt / scrollInDoc`，对外暴露 `QCTV.scrollAt(x,y,dx,dy)`（优先滚动指针下方最近的可滚动子容器 / 弹窗，其次同源 iframe 递归，找不到内部滚动容器才滚主页面；指针在弹窗内但无内部滚动容器或已滚到边界时返回 `3` 消费事件，不带动背景）与 `QCTV.scrollInner(x,y,dx,dy)`（只滚内部容器，未命中返回 `0`）；`canScrollUpAt()` 先看内部容器再回退主页面；`diag()` 增加 `sc / scm`。
   - `MainActivity.dispatchGenericMotionEvent` 对鼠标滚轮（`ACTION_SCROLL` + `SOURCE_MOUSE`）调用新增的 `handleMouseWheel(ev)`：把屏幕坐标换算为网页 CSS 坐标，按 Android 轴定义把 `AXIS_VSCROLL / AXIS_HSCROLL` 转为 `dx / dy`，交给 `QCTV.scrollAt` 并消费事件（首页、错误页、加载中与非 http 页面不处理）。
   - 虚拟鼠标边缘滚动路径 `requestCursorScroll` 先调 `QCTV.scrollAt`，命中内部容器或弹窗边界消费时不再走整页触摸滑动；手机遥控 `remoteSwipe` 先按虚拟光标位置（无光标用屏幕中心）调 `QCTV.scrollInner`，命中则跳过触摸滑动，否则执行原有真实触摸滑动。
3. **模拟器实测（Android 12，release APK）**：
   - 自动连播：平台按钮模式（`.ytp-next-button`）、文字按钮模式（「下一集」）、选集列表模式（`li.cur` 下一项）、集数模式（标题第 1 集 → 列表第 2 集）均在 `ended` 后约 1.6 秒点击下一集，第二页加载并自动续播成功；禁用下一集模式不误点不跳转。央视真实路径模拟（页面包含前置 tab 的 `li.cur` 干扰、`#playlist_sj li.cur`、`.text a[href]`）约 2 秒跳到下一节目页并自动播放，未误点 tab。
   - 弹窗滚动：脚本测试中弹窗内滚动只改变弹窗 `scrollTop`、底层页面 `scrollY` 不变；弹窗固定头部边界返回消费不滚背景，背景区域滚动仅滚主页面；真实 `ACTION_SCROLL` 鼠标注入（`SOURCE_MOUSE`，屏幕坐标 1863,710）向下滚弹窗 160、向上回到 0，在背景坐标 200,700 滚动仅页面 `scrollY=160`；手机遥控 `swipe down/up` 仅弹窗滚动；虚拟鼠标移到弹窗内容区按方向键触发边缘滚动，弹窗滚动到边界且底层页面不动（`diag sc=13 scm=at:3`）。
4. **版本号**：`versionCode 7→8`、`versionName 1.1.5→1.1.6`；`MainActivity` 首页状态 `version` 与 `PrivacyDialog` 版本行同步为 `1.1.6`。

---

## 4. 局域网扫码遥控（纯内网）

### 使用步骤

1. **手机和电视连同一个 Wi-Fi / 路由器局域网**（电视插网线、手机连同一路由器的 Wi-Fi 也可以）。
2. 电视上**打开青橙TV，冷启动即首先显示「手机扫码遥控」二维码界面**；之后也可通过菜单 →「手机扫码遥控（仅局域网）」或顶栏「遥控」图标再次打开。
3. 手机相机 / 微信扫电视屏幕上的二维码，打开 `http://电视局域网IP:39285/`（v1.1.5 起固定端口、无口令，旧版 `?t=` 参数会被忽略）。
4. 手机页面显示「已连接」，**电视上的扫码弹窗会自动关闭**并提示「手机已连接，可以开始遥控」，即可在手机上遥控；打开弹窗时已连接的手机不会误关弹窗，最多可同时连接多台手机并同时遥控：

| 分组 | 功能 |
|---|---|
| 方向区 | ▲ ◀ 确定 ▶ ▼（没接鼠标时驱动电视上的**虚拟鼠标指针**，按住可连发；指针到边缘后继续按同方向 = 滑动页面；指针可移入顶栏操控按钮） |
| 功能行 | 返回、主页、刷新、**前进** |
| 滑动区（v1.1.3 新增，v1.1.4 减速） | 「滑动屏幕（上下左右）」按钮展开滑动板：按住滑动板往任意方向拖（超过 26px 即发送 swipe，节流 340ms），或点 `↑上滑 / ↓下滑 / ←左滑 / →右滑` 四个快捷按钮；电视网页随之向上/下/左/右滚动（v1.1.4 起每次滑动更慢更稳） |
| 搜索源 | 百度 / 必应 / 360——点一下电视立即切换（已移除抖音） |
| 浏览设置 | 「虚拟鼠标」自动 / 始终开启 / 关闭一键轮换（v1.1.2 起已移除「桌面版网页」切换，TV 版固定大屏桌面模式）；网页点不动、视频点不了时可直接在手机上切到“始终开启” |
| 输入区 | 输入网址或关键词 →「搜索」（用电视当前搜索源）或「打开网址」（自动补 `https://`，只允许 http/https）。**手机上可直接用输入法自带的语音键说话输入** |
| 快捷与播放 | 播放/暂停、全屏/退出、后退 10 秒、前进 10 秒、静音切换、音量 +、音量 −、重新加载 |
| 状态卡 | 实时显示电视当前页面标题、网址、搜索源高亮、是否在播放；视频播放失败时显示原因（`errTip`） |

> 手机遥控页页脚显示开发者信息：**官网 `qy69.cn` 是链接**（点击后在电视青橙TV 中打开官网），`qy@qycn.cc` 仅作展示；页脚最底部提供可折叠的**使用说明书**（v1.1.5），功能键旁不再显示小字说明。

> 说明：手机遥控的方向键与电视遥控器方向键完全等价——在网页里驱动虚拟指针（按住可连发）、到达边缘继续按即滑动页面；在内置首页里移动焦点框。

### 技术实现与安全边界

- 服务端：`RemoteServer.java`，**纯 Java 标准库**（`ServerSocket` + 有界线程池 4–64 线程），无任何第三方网络库。
- 监听：`0.0.0.0` 的**固定端口 `39285`**；被占用时依次尝试 `39286–39304`，全部被占用才回退系统分配随机端口；仅在应用进程存活期间存在。**v1.1.5 起不再使用随机口令**，二维码地址固定为 `http://电视IP:端口/`，只要电视 IP 不变、端口未被其它程序占用，重启应用后地址仍然有效；`setReuseAddress(true)` 在 bind 前设置以避免重启时端口占用。
- 访问控制：
  1. **来源 IP 限制**：只接受「本机回环（127.0.0.1）」或「局域网私有地址（RFC1918：10/8、172.16/12、192.168/16）」的 TCP 连接，其他来源一律 `403 Forbidden`（`InetAddress.isLoopbackAddress() || isSiteLocalAddress()`）。
  2. **无口令、支持多手机**：按来源 IP 记录 25 秒活跃窗口内的在线手机（`ConcurrentHashMap<String,Long> clients`），任意数量的局域网内手机可同时连接并同时下发遥控指令；旧版链接携带的 `?t=` 参数会被忽略。
  3. **请求约束**：请求体上限 8 KB、请求头上限 100 行、`action` 只允许 `^[a-z_]{1,20}$`、`value` ≤ 2048 字符；请求 `SoTimeout` 15 秒；所有响应带 `Cache-Control: no-store`、`X-Content-Type-Options: nosniff`、`Referrer-Policy: no-referrer`。
- 手机页面：`assets/remote.html`，由电视本机直接下发（v1.1.5 起无 `__TOKEN__` 占位符）。
  - `<meta http-equiv="Content-Security-Policy" content="default-src 'self' 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'none'">` —— 页面不能加载、不能请求任何非电视本机的地址。
  - 无外部字体、无 CDN、无统计脚本；`fetch('api/cmd')`、`fetch('api/poll?seq=…')` 均为**同源相对地址**。
- 通信模型：`GET /`（遥控页）、`GET /api/poll?seq=`（20 秒长轮询，状态变化或超时返回，JSON 含 `online`、`clients`、`seq`、`state`）、`POST /api/cmd`（JSON `{action,value}`）。原有 `cursor`、`diag`、`swipe` 等指令保持不变；**v1.1.5 的扫码弹窗自动关闭**：`RemoteDialog` 打开时记录已在线手机 IP 集合 `seenIps` 作为基线，每 400ms 检查 `onlineIps()`，只有出现“基线之外的新手机 IP”时才 Toast「手机已连接，可以开始遥控」并自动关闭弹窗，已连接手机刷新/其余手机在线都不会误关；状态文案显示「● 已连接 1 台手机，可以开始遥控 / ● 已连接 N 台手机，可以同时遥控」。所有控制流量只在「手机 ↔ 电视」这条局域网 TCP 连接内，**不经过任何外网服务器**。
- 已知限制：部分路由器开了「AP 隔离 / 访客网络隔离」时手机与电视互访会被拦截，此时请关闭隔离或把两台设备接到同一非隔离网段；电视有多个网卡时（如同时插网线和 Wi-Fi）统一取分数最高的无线/有线私有 IPv4 地址。无口令模式面向可信家庭局域网，请勿在公共 Wi-Fi 下开放此功能（应用仅在当前页面运行期间监听，关闭应用即停止）。

---

## 5. 语音输入

- 仅调用 **Android 12（API 31）及以上系统自带的设备端离线语音识别**：`SpeechRecognizer.createOnDeviceSpeechRecognizer()`，并传 `EXTRA_PREFER_OFFLINE=true`。
- **绝不回退**到会把音频发到云端的联网识别服务：识别引擎不可用、不支持中文、无响应时一律直接提示，录音不出本机。
- 入口：顶栏「语音」按钮（打开输入对话框并自动开始识别）、输入对话框左下「语音」按钮。
- 看门狗：4.5 秒内离线引擎没有响应，则自动结束本次识别并提示原因与替代方案（手机扫码遥控 + 手机输入法语音键）。
- 首次使用按系统弹窗申请 `RECORD_AUDIO`；不申请、未授权时不会录音。
- 模拟器（Android 14 AOSP，无离线语音包）实测提示：「语音输入不可用：本机离线语音识别没有响应……不会改用任何联网语音服务」，并给出两条替代方案（截图 `11-voice-unavailable.png`）。

---

## 6. 隐私与合规审计（核心强制约束的逐条落实）

### 6.1 设计约束（写进代码，不靠承诺）

| 约束 | 实现 |
|---|---|
| 所有数据、计算、业务逻辑本机闭环 | 搜索、导航、历史、二维码生成、局域网遥控服务、语音识别全部本机完成；无服务器、无账号、无云端接口 |
| 禁止第三方云端校验 / 境外接口 / 远程验签 / 外发上报 | 源码中不存在任何上报地址；APK 内 URL 清单见 §6.4；签名是本机 keystore 本地签名 |
| 身份校验、授权判断本地实现 | 无登录、无付费、无会员校验；唯一的「口令」是局域网遥控的每次启动随机 8 位 token，本机生成、本机校验 |
| 检查全部依赖库，移除遥测/统计/埋点/自动外发 | 依赖树只有 `com.google.zxing:core:3.4.1` 一行（§6.2） |
| 不偷偷上传内容、设备信息、浏览记录、日志 | 无任何上传代码；不读取 IMEI / MAC / ANDROID_ID / 位置 / 账号；不写 `Log`；`allowBackup=false` 防止系统云备份带走历史 |
| 禁止数据出境 | 应用自身不对外发起任何请求；只有 WebView 在用户主动搜索或输入网址时访问对应网站（和普通浏览器一样） |

### 6.2 依赖审计

`gradle :app:dependencies --configuration releaseRuntimeClasspath`（Gradle 8.10.1 / AGP 8.7.3）：

```
releaseRuntimeClasspath - Resolved configuration for runtime for variant: release
\--- com.google.zxing:core:3.4.1
```

- **唯一第三方库**：ZXing Core 3.4.1 —— 纯 Java 二维码编解码算法库，不申请权限、不声明组件、无网络代码、无统计埋点（只用到 `QRCodeWriter` 与 `BitMatrix` 生成二维码）。
- 未引入 AndroidX / Kotlin / OkHttp / Gson / Firebase / 任何广告或统计 SDK；`android.useAndroidX=false`。
- 构建期仅使用 Android Gradle 插件（不影响 APK 内容）。

### 6.3 权限与组件审计（release APK 实测）

`aapt2 dump badging app-release.apk` 摘要：

```
package: name='com.qianyu.qingchengtv' versionCode='6' versionName='1.1.4'
minSdkVersion:'23'  targetSdkVersion:'34'
uses-permission: name='android.permission.INTERNET'
uses-permission: name='android.permission.RECORD_AUDIO'
application-label:'青橙TV'
application: label='青橙TV' icon='res/BW.xml' banner='res/9n.png'
launchable-activity: name='com.qianyu.qingchengtv.MainActivity'
leanback-launchable-activity: name='com.qianyu.qingchengtv.MainActivity'
uses-feature: android.hardware.screen.landscape
uses-feature-not-required: leanback / touchscreen / microphone / wifi / ethernet
```

`aapt2 dump xmltree AndroidManifest.xml` 要点：

- 权限**只有** `INTERNET`（WebView 加载网页）与 `RECORD_AUDIO`（仅点击「语音」时使用）。
- 组件**只有** `MainActivity` 一个 Activity：`MAIN + LAUNCHER`、`MAIN + LEANBACK_LAUNCHER`（电视启动器可见，带 banner）、`VIEW http/https`（可设为系统浏览器候选）。**没有任何 Service、Receiver、Provider、Widget、快捷方式、通知监听**。
- `android:allowBackup="false"`、`android:hardwareAccelerated="true"`、`android:usesCleartextTraffic="true"`（浏览器需要能打开 http 网页）、`screenOrientation="landscape"`。
- `<queries>` 仅声明 `android.speech.RecognitionService`（Android 11+ 查询离线语音服务所需）。

### 6.4 APK 内容与 dex 字符串扫描（release APK 实测）

APK 内文件（除资源表与 66 个 `res/*` 外）：

```
AndroidManifest.xml
assets/home.html  assets/remote.html  assets/tvnav.js (约 29 KB)  assets/logo.png
classes.dex (约 542 KB)  resources.arsc  META-INF/*
```

- **没有任何 `.so` / `.jar` / 额外 `assets` / 二级 dex**。
- 对 `classes.dex` + 全部 `assets` 全量扫描，全部 `http(s)://` 字符串只有下面几条（v1.1.0 已删除抖音、B 站全部地址；v1.1.2 新增的是请求拦截器（复用用户当前访问的 URL，不内置任何新外链）与 UA 字符串，未新增外部地址）：

```
https://www.baidu.com/                 百度首页
https://www.baidu.com/s?wd=%s          百度搜索
https://cn.bing.com/                   必应首页
https://cn.bing.com/search?q=%s        必应搜索
https://www.so.com/                    360 首页
https://www.so.com/s?q=%s              360 搜索
https://qctv.invalid/error             本机错误页占位基址（RFC 2606 保留域名，不解析、不访问）
https://qy69.cn                        开发者官网（v1.1.4 新增；仅在用户点击隐私弹窗「官网」按钮或手机遥控页页脚链接时打开）
http://192.168.1.2:38270/?t=ABCD1234   remote.html 输入框里的“网址示例占位文字”，仅本地展示、不访问
```

- 本机网络相关地址：局域网遥控服务只监听本机私有/回环地址（`new ServerSocket(0, 16, 0.0.0.0)`，运行时再拒绝非私有来源），二维码里的 `http://电视局域网IP:端口/?t=口令` 由运行时本机地址动态拼出，不写入安装包。
- v1.1.3 新增的开发者信息（「蒙阴乾羽网络科技有限公司」「qy69.cn」「qy@qycn.cc」）均为隐私说明与手机遥控页中的纯展示文本，不发起任何请求；**v1.1.4 将官网 `https://qy69.cn` 改为可点击入口**（隐私弹窗按钮、手机遥控页页脚链接），只在用户主动点击时由 WebView 打开，应用自身不会自动请求。

- dex 中的类包只有 `android.*`、`java.*`、`org.json/json`、`org.w3c.*`、`com.google.zxing.*`（ZXing）和本应用 `com.qianyu.qingchengtv.*`。
- 关键字扫描：`douyin` / `抖音` / `bilibili` / `哔哩` / `firebase` / `crashlytics` / `admob` / `doubleclick` / `googlesyndication` / `umeng` / `bugly` / `talkingdata` / `appsflyer` / `adjust`(SDK) / `sentry` / `amplitude` / `mixpanel` / `segment` / `facebook` / `onesignal` / `jpush` / `okhttp` / `retrofit` / `volley` / `telemetry` / `beacon` / `upload` / `tracker` / `push` 等 **均 0 命中**（宽泛子串 `bili` 的命中全部是 `visibility` / `usable`，`getui` 的命中是编译器生成的字段访问器 `fgetui`，与个推 SDK、B 站均无关）。
- 敏感 API 扫描：`TelephonyManager`、`getImei`、`getMacAddress`、`LocationManager`、`getLastKnownLocation`、`AccountManager`、`getAccounts`、`ANDROID_ID` 等 **均 0 命中**。v1.1.1 字符串扫描里 `getDeviceId` 出现 1 次，是 `MotionEvent.getDeviceId()`（输入事件来自哪个输入设备，用于排除电视幽灵鼠标设备），**不是** `TelephonyManager.getDeviceId()`；`TelephonyManager` 本身 0 命中。
- `addJavascriptInterface` **0 命中**：网页与宿主之间只用 `WebChromeClient.onJsPrompt` 的 `QCTV|…` 前缀进行纯字符串通道通信（任何网页都可以调 `prompt` 但只有 `QCTV|` 前缀才被识别），不向网页暴露任何 Java 对象。
- 新增的虚拟鼠标、`armFs` 全屏手势铺垫均为纯本机 WebView / 触摸事件处理，没有任何网络、统计、日志代码。
- 源码中**没有** `android.util.Log` / `System.out` / `printStackTrace`，没有 `setWebContentsDebuggingEnabled` 调用；release 包不可调试（`pkgFlags` 无 `DEBUGGABLE`）。
- 资产扫描：`home.html`、`tvnav.js` 不引用任何外部 CSS/JS/字体/图片；`remote.html` 仅 `fetch('api/cmd…')`、`fetch('api/poll…')` 两个同源相对地址。

### 6.5 WebView 加固（`MainActivity.setupWebView`）

| 项目 | 设置 | 目的 |
|---|---|---|
| JavaScript / DOM Storage | 开 / 开 | 现代网页正常显示（H5 播放器需要） |
| 数据库、多窗口、JS 自动开窗 | 关 | 不落盘 IndexedDB/WebSQL，不弹广告窗口 |
| 地理位置 | 关 | 不申请定位权限，网页无法获取位置 |
| **安全浏览联网查询** | 关（`setSafeBrowsingEnabled(false)`） | 不把网址发给 Google 安全浏览服务 |
| 系统自动填充 | 关（`IMPORTANT_FOR_AUTOFILL_NO`）＋ `setSaveFormData(false)` | 表单数据不进入系统自动填充服务 |
| 文件访问 | `allowFileAccess=true`（仅用于加载 `file:///android_asset/` 内置首页）；`allowContentAccess=false`；`allowFileAccessFromFileURLs=false`；`allowUniversalAccessFromFileURLs=false` | 内嵌首页可用，同时禁止本地文件被网页读取或跨域带出 |
| 混合内容 | `MIXED_CONTENT_COMPATIBILITY_MODE` | 兼容部分 http 资源的视频站点 |
| 视口 / 缩放 | `useWideViewPort`、`loadWithOverviewMode` 开；双指缩放关；`textZoom` 可调 | 大屏自适应 |
| 其他 | `setSupportMultipleWindows(false)`、`setJavaScriptCanOpenWindowsAutomatically(false)`、禁用长按与文本选择菜单 | 减少弹窗与误触 |
| 权限回调 | `onPermissionRequest` → 仅放行 `RESOURCE_PROTECTED_MEDIA_ID`（EME/Widevine 受保护媒体解密，供正规视频播放），其余（摄像头、麦克风、地理位置等）一律 `deny()`；`onGeolocationPermissionsShowPrompt` → 拒绝；`onReceivedClientCertRequest` → 取消；`onReceivedSslError` → `cancel()`；未实现 `onShowFileChooser`（网页无法弹出文件选择）；`onConsoleMessage` 丢弃网页日志 | 网页拿不到摄像头/麦克风/定位/文件；坏证书不信任；不打印网页日志 |
| Cookie（v1.1.0） | `CookieManager.setAcceptCookie(true)` + `setAcceptThirdPartyCookies(webView, true)` | 兼容需要 Cookie 的视频站；只是本机 WebView 的 Cookie 管理器，不会因此发出任何额外网络请求 |
| 视频播放（v1.1.1） | `setMediaPlaybackRequiresUserGesture(false)`、`setSupportMultipleWindows(false)`，播放失败原因通过本机 `web:toast` 通道显示并记入 `errTip`；`QCTV.diag()` 仅通过本机 `evaluateJavascript` 读取并放进局域网 `/api/poll` 的 `vid` 字段 | 网页自动播放/点击播放更兼容；不弹额外窗口；诊断数据不离开局域网 |
| 桌面模式 / 央视适配（v1.1.2） | 固定桌面 UA；`shouldInterceptRequest` 仅对主文档 GET 的 HTML 响应改写 head（`DesktopHtml`）；非 HTML / 非 200 / 压缩 / UTF‑16 回退原生；`DesktopMode` 注入桌面身份、viewport=1600 守护与央视专项脚本（仅央视域名） | TV 版固定电脑版大屏布局，修复央视网视频；不改动其它网站请求与本地首页 |
| 顶栏鼠标 / 手机滑动（v1.1.3） | `mouseCursor` 位于根 `FrameLayout`，虚拟指针进入顶栏时 `findToolbarButtonAt` 高亮并 `performClick()`；真实鼠标 `setOnHoverListener` 只切换按钮高亮；`swipe` 指令在 WebView 内合成 `MotionEvent` 触摸滑动 | 纯本机视图与触摸事件，不新增权限、网络请求或日志 |
| 弹窗虚拟鼠标（v1.1.4） | `Dialogs.base()` 在弹窗内容外包 `FrameLayout layer` 并叠加 `ImageView cursor`；`DialogCursor` 通过 `decorView` tag 找到图层并接管弹窗内方向/确认/返回；点击用 `View.performClick()`，滚动用 `ScrollView.scrollBy()` | 纯本机视图事件，不注入网页、不新增权限/网络/日志 |
| 开发者官网入口（v1.1.4） | 隐私弹窗 `btnPrivacySite` 回调 `MainActivity` 用 `openUrlSmart("https://qy69.cn")`；手机页 `#devSite` 发送 `open` 局域网指令 | 仅在用户点击后由 WebView 打开；不自动请求、无统计参数 |

### 6.6 本地数据清单（全部在应用私有目录，卸载即清除）

| 数据 | 位置 | 内容 | 清除方式 |
|---|---|---|---|
| 偏好设置 | `SharedPreferences` `qctv_prefs` | `engine`（当前搜索源）、`zoom`（网页缩放）、`cursor_mode`（虚拟鼠标：auto / on / off）；v1.1.2 起移除 `desktop` 键（固定桌面模式） | 菜单「清除缓存与 Cookie」不重置偏好；卸载清除 |
| 浏览历史 | SQLite `qctv_local.db` 表 `history`，最多 200 条 | `url`、`title`、`time` | 首页「清空记录」、菜单「历史记录 → 清空历史」、菜单「清除缓存与 Cookie」、卸载 |
| WebView 缓存 / Cookie / LocalStorage | 系统 WebView 私有目录 | 网页缓存 | 菜单「清除缓存与 Cookie」、系统「清除数据」、卸载 |

**本应用没有任何上传/同步/备份逻辑**：`allowBackup=false`，所以系统换机/云备份也不会带走历史与设置。

---

## 7. 构建方式

环境：Windows + JDK 17（Amazon Corretto 17.0.19）+ Gradle 8.10.1 + Android SDK（compileSdk / targetSdk 34，build-tools 37.0.0）+ AGP 8.7.3。

```powershell
# 在工程根目录 C:\Users\Administrator\Desktop\文件集合\青橙浏览器TV
$env:JAVA_TOOL_OPTIONS="-Duser.language=en -Duser.country=US"

# Debug 版（包名自动加 .debug 后缀，方便与正式版并存测试）
& "C:\Gradle\gradle\bin\gradle.bat" --no-daemon assembleDebug
# → app\build\outputs\apk\debug\app-debug.apk

# Release 版（本地 debug keystore 签名，无需联网下载签名工具）
& "C:\Gradle\gradle\bin\gradle.bat" --no-daemon assembleRelease
# → app\build\outputs\apk\release\app-release.apk
```

- `gradle.properties` 中 `android.overridePathCheck=true` 仅用于规避本机 Gradle 对中文工程路径的检查，不影响产物。
- release 未开启混淆（`minifyEnabled false`）——工程无第三方 SDK，代码量小（APK 约 553 KB），保留类名便于审计与复查。
- 若首次构建提示缺少依赖缓存，需要能访问 `google()` / `mavenCentral()` 仓库下载 AGP 与 ZXing（仅构建期需要，与 App 运行时无关）。

---

## 8. 工程结构

```
青橙浏览器TV/
├─ dist/青橙TV-v1.1.4.apk          交付安装包（v1.1.4，可覆盖 v1.1.3 / v1.1.2 / v1.1.1 / v1.1.0 / v1.0.0）
├─ dist/青橙TV-v1.1.3.apk          上一版安装包（保留备查）
├─ dist/青橙TV-v1.1.2.apk          上一版安装包（保留备查）
├─ dist/青橙TV-v1.1.1.apk          上一版安装包（保留备查）
├─ dist/青橙TV-v1.1.0.apk          上一版安装包（保留备查）
├─ docs/screenshots/*.png           实测截图（18 张）
├─ README.md                        本文档
├─ build.gradle / settings.gradle / gradle.properties
├─ app/
│  ├─ build.gradle                  仅依赖 com.google.zxing:core:3.4.1
│  └─ src/main/
│     ├─ AndroidManifest.xml        权限：INTERNET + RECORD_AUDIO；仅 1 个 Activity
│     ├─ java/com/qianyu/qingchengtv/
│     │  ├─ MainActivity.java       浏览器主界面：v1.1.3 冷启动先弹扫码界面；顶栏（虚拟鼠标/真实鼠标均可操控）、WebView 配置、按键分发、JS 桥、视频全屏、菜单回调、局域网指令处理（含 swipe 合成触摸滑动；v1.1.4 接入弹窗虚拟鼠标：`isDialogCursorActive`/`setDialogShowing`/`applyBaseCursorVisibility`，remoteOk 优先按指针点击，隐私官网回调）
│     │  ├─ SearchEngine.java       3 个搜索源（百度 / 必应 / 360）+ 搜索 URL 编码 + 严格 find() 校验
│     │  ├─ DesktopMode.java        v1.1.2 固定大屏桌面模式：桌面身份脚本 / viewport 1600 守护 / CSS 媒体查询伪装 / 央视 iPad+HLS 补丁 / 兜底缩放自检
│     │  ├─ DesktopHtml.java        v1.1.2 主文档 HTML 改写拦截器（桌面 UA + Client Hints + Cookie、流式改写 head、GBK/UTF-8 探测）
│     │  ├─ Prefs.java              本机偏好（engine / zoom / cursor_mode）
│     │  ├─ HistoryStore.java       本机 SQLite 历史（最多 200 条）
│     │  ├─ RemoteServer.java       纯 Java 局域网 HTTP 服务（长轮询 + 口令 + 私有网段校验）
│     │  ├─ QrUtil.java             ZXing 生成二维码 Bitmap（纯本地）
│     │  ├─ RemoteDialog.java       「手机扫码遥控」弹窗（v1.1.3 启动首屏自动显示；二维码 + URL + 连接状态；手机扫码连上后自动关闭）
│     │  ├─ InputDialog.java        电视友好输入框（内置全键盘 + 系统输入法 + 语音）
│     │  ├─ MenuDialog.java         主菜单
│     │  ├─ HistoryDialog.java      历史记录弹窗
│     │  ├─ PrivacyDialog.java      隐私与合规说明（分节文案：数据 / 依赖权限 / 语音 / 局域网遥控 / 开发者；v1.1.4 加入可点击官网按钮「官网：qy69.cn（点击在青橙TV中打开）」、动态滚动高度、版本 1.1.4）
│     │  ├─ VoiceHelper.java        仅离线语音识别 + 看门狗
│     │  ├─ Dialogs.java            v1.1.4 重写：弹窗内容外层 layer + 独立光标、OnKeyListener 转发、公共样式 / 消息弹窗
│     │  ├─ DialogCursor.java       v1.1.4 新增：弹窗内虚拟鼠标控制器（方向键移动/连发加速、确认键按坐标点击、边缘滚动内部列表、返回关闭）
│     │  └─ Json.java               极简 JSON 输出
│     ├─ assets/
│     │  ├─ home.html               内置首页（搜索栏、搜索源、快捷入口、最近访问）
│     │  ├─ remote.html             手机遥控页面（同源 API、CSP 自限；v1.1.3 新增滑动按钮/滑动板/四向快捷滑动、开发者信息页脚；v1.1.4 页脚官网可点、滑动减速）
│     │  ├─ tvnav.js                v1.7 网页注入脚本（虚拟鼠标 / 空间导航 / 视频 / 输入桥 / 全屏手势铺垫 / 播放诊断 QCTV.diag）
│     │  └─ logo.png                上传图标（首页品牌位）
│     └─ res/                       图标 mipmap-*、tv_banner、布局、颜色、主题、ic_mouse_cursor.xml（虚拟鼠标箭头）
└─ _work/                           开发期本机测试辅助（本地测试站 testsite、视频诊断 vprobe、CDP 脚本、原始截图），不参与 APK
```

`tvnav.js` v1.7 对外接口（供宿主 `evaluateJavascript` 调用）：`QCTV.nav(dir)`、`QCTV.ok()`、`QCTV.focusFirst()`、`QCTV.setActive(bool)`、`QCTV.setCursorMode(bool)`、`QCTV.isCursorOn()`、`QCTV.hover(x, y)`、`QCTV.tapProbe(x, y)`、`QCTV.canScrollUp(x, y)`、`QCTV.applyInput(text, submit)`、`QCTV.prepareSubmit(text)`、`QCTV.media(cmd, arg)`、`QCTV.armFs()`、`QCTV.hasVideo()`、`QCTV.diag()`（返回当前网页视频诊断 JSON 字符串）、`QCTV.version`；`QCTV.setCursorMode()` 同时写 `<html data-qctv-cursor="1/0">`；网页可用的方向键提示：`data-nav-up/down/left/right`（CSS 选择器或 `none`）。

---

## 9. 测试记录

测试环境：Android 12（API 34/模拟器 qc12）模拟器，横屏 2340×1080 @ 440dpi；v1.1.2 测试期间模拟器具备外网（可访问百度、央视网）；本机 `_work/testsite`（端口 8899，含 HTML5 `<video>` 彩条测试视频、表单页、回显页、虚拟鼠标测试页 `cursor.html` / iframe 页 `inner.html`、仿站播放器 `siteplayer.html`）。**模拟器自带一个 QEMU 虚拟 PS/2 鼠标设备**，代码里已显式排除（vendorId `0x0002` / productId `0x0006`），因此模拟器与没有鼠标的真实电视都会进入虚拟鼠标模式。

| 类别 | 验证项 | 结果 |
|---|---|---|
| 首页 | 渲染、一屏显示（`scrollHeight == innerHeight == 337`）、方向键路径 搜索框→搜索源→快捷入口→最近访问/清空记录、chips 切换（不重载、保持焦点）、清空记录（页面置空 + 本机 SharedPreferences 中历史立即消失） | ✔ |
| 顶栏 | 返回 / 前进 / 首页 / 刷新 / 搜索源轮换 / 地址栏 / 语音 / 遥控 / 菜单 9 个按钮，鼠标点击与方向键焦点切换 | ✔ |
| 方向键导航 | 网页内焦点框移动、自动滚动、边界回顶栏、空元素翻页滚动；表单页 3 个链接与输入框逐项可达 | ✔ |
| 确认键与历史 | 确认键点击链接（携带 user activation）→ 返回逐级回退；表单「填入并提交」→ 结果页 → 返回回到表单页；顶栏前进/后退 | ✔ |
| 输入对话框 | 内置键盘完整显示在 1080p 内、方向键全键可达、输入并前往（URL → 加载；关键词 → 当前搜索源）、网页输入框「填入并提交」 | ✔ |
| 菜单 | 搜索源切换；桌面版网页开/关（UA 实测变为 `Windows NT 10.0 … Chrome/124`、prefs `desktop=true`）；网页缩放 100→110→120（prefs `zoom=120`、界面字号放大）；视频控制（有视频时出现）；历史记录（空态 / 清空）；清除缓存与 Cookie（toast + 首页重载）；隐私与合规说明（方向键上下滚动至【开发者】段落）；退出青橙TV（回到桌面 Launcher） | ✔ |
| 局域网遥控 | 扫码页 200（无 `__TOKEN__` 残留）；错误口令 403；`/api/poll` 状态字段（url/title/engine/playing/hasMedia/fullscreen/canGoBack/canGoForward）与实际一致；`engine` 切换生效（必应/360）；`open` 打开网址；`back` / `forward`；`search 测试搜索`（无外网 → 错误页）；`play` 播放↔暂停；`home` 回首页；手机轮询后弹窗状态变「● 手机已连接，可以开始遥控」；主页遥控打开时首页页脚显示「手机扫码遥控已就绪 · IP:端口（仅局域网）」 | ✔ |
| 视频 | 焦点选中 `<video>` → 确认键播放（`paused=false`、时间推进）；播放中菜单出现「视频控制」；「网页全屏」→ 原生全屏；全屏内 HUD「◀◀ 后退10秒 确认键 播放/暂停 前进10秒 ▶▶」、‹/› ±10 秒（1:00→0:50）、确认键暂停/播放、返回退出全屏回到网页（`fullscreenElement=null`） | ✔ |
| 语音 | 授权 `RECORD_AUDIO` 后点顶栏麦克风 → 打开输入框并显示「正在启动本地语音识别…」→ 4.5 秒无响应 → 弹出「语音输入不可用」说明（含替代方案），全程不发起任何联网识别 | ✔（模拟器无离线语音包，联网回退路径不存在） |
| 错误页 | 无外网打开 https://www.baidu.com/ → 错误页显示网址与 `net::ERR_NAME_NOT_RESOLVED`、「重新加载 / 返回首页」；失败页不写入历史 | ✔ |
| APK / 合规 | release 构建成功（526 KB）；`apksigner verify` v1+v2 通过；`aapt2 dump badging` 权限/名称/图标/leanback 正确；依赖树仅 ZXing；dex URL 与关键字扫描干净；release 安装启动正常、遥控器切源「必应」生效 | ✔ |
| 最终包复验 | 隐私说明中【局域网遥控】措辞修正后重新构建 `dist/青橙TV-v1.0.0.apk`（SHA-256 见 §1）→ 重新安装启动成功进入首页 → 菜单打开「隐私与合规说明」，方向键滚动到底部，确认新文案「遥控服务只接受本机回环地址或局域网私有地址的连接……」生效（`docs/screenshots/10-privacy-2.png` 为最终包实测截图） | ✔ |
| **v1.1.0 设置关闭按钮** | 重写 `dialog_menu.xml`：标题栏「设置」+ 右上「关闭」，底部新增「关闭」；模拟器实测：打开菜单即可见顶部「关闭」，网页焦点在搜索源 chip 时按 ↑ 焦点移到 `btnMenuCloseTop`，按确认关闭；连按 ↓ 滚到底部，底部「关闭」可聚焦高亮（`docs/screenshots/03-menu.png`、`13-menu-bottom.png`）；返回键也可关闭 | ✔ |
| **v1.1.0 移除 B 站 / 抖音** | 首页只剩百度/必应/360 三张快捷卡与 3 个搜索源 chips；设置菜单、手机遥控页、各搜索源列表均无抖音/B 站（`03-menu.png`、`13-menu-bottom.png`）；手机遥控下发 `engine=douyin` 被忽略（当前搜索源保持 360，不会被误改）；release APK 全量字符串扫描 `douyin` / `bilibili` / `抖音` / `哔哩` 均 0 命中 | ✔ |
| **v1.1.0 虚拟鼠标** | 模拟器（无物理鼠标，QEMU PS/2 已排除）进入测试页自动出现白色箭头指针，初始居中（uiautomator `mouseCursor` bounds `[1162,613][1216,667]`，约 54px 高）；按 ← 指针左移 42px；按确定点中测试页 `#hit` 按钮：`clicks=1 hover=1 title=clicked-1`；连按 ↓ 到最下边缘后继续按 = 页面向下滚动（`scrollY=145`），连按 ↑ 回到页顶后再按 ↑ = 焦点进入顶栏 `btnBack`，再按 ↓ 回到网页；打开 `#wide`（宽 2400px）连按 → 指针到右边缘后页面横向被拖动（`visualViewport.offsetLeft=579.6`），向左同理；点 iframe 内按钮：`title=iframe-clicked`；点到输入框弹出原生输入框，填入「abcm」并「填入并提交」后网页 `#inp.value == "abcm"`；点视频原生播放圆钮后视频开始播放（见下一行）；全屏视频时指针自动隐藏、返回键退出全屏后指针恢复原位（`14-virtual-mouse-click.png`、`15-virtual-mouse-scroll.png`） | ✔ |
| **v1.1.0 视频播放修复** | 虚拟指针下移 6 次到视频上按确定 → 点中 WebView 原生播放圆钮，`v.paused=false, v.currentTime=0.66s`，画面出彩色测试条（`docs/screenshots/05-video-playing.png`）；`play()` 失败会 Toast 具体原因；EME/Widevine 权限与第三方 Cookie 已开启；视频页设置菜单出现「视频控制」（`04-menu-video.png`） | ✔ |
| **v1.1.0 全屏** | ① 页面按钮/带手势调用 `requestFullscreen`：进入原生全屏，`document.fullscreenElement=true`，指针控件隐藏；全屏中按确认播放（`paused=false, currentTime=0.84`）、按 → 快进 10 秒（`1.30→11.30`）、按返回键退出全屏（`fullscreenElement=false`，视频继续播放，回到网页原页不误退） | ✔ |
| **v1.1.0 全屏（遥控器/手机遥控）** | 修复前用 `evaluateJavascript` 直接调 `requestFullscreen` 被拒（Toast「全屏失败：网页不允许」）；改为 `armFs` 临时按钮 + 宿主派发真实 Enter 键后，通过内网遥控接口（`adb forward` 模拟手机访问 `POST /api/cmd` `{"action":"fullscreen"}`）成功进入全屏（指针隐藏、原生全屏控件+HUD，`16-remote-fullscreen.png`）；再次发送 `fullscreen` 成功退出全屏并恢复指针 | ✔ |
| **v1.1.0 局域网遥控实测（本机模拟手机端）** | 从「手机扫码遥控」弹窗取二维码网址 `http://10.0.2.16:<端口>/?t=<口令>` → `adb forward` 到本机后用 HTTP 实测：`GET /api/poll` 200 返回完整状态；弹窗状态变「● 手机已连接，可以开始遥控」（`08-remote-connected.png`）；`play` → `paused=false, currentTime=0.54s` 推进；`seekfwd` → 跳到 10.71s；`fullscreen` 进入/退出全屏；`engine` 切 bing→必应、so→360、非法 douyin 被忽略、baidu→百度；`open` 打开 `cursor.html?r=1`；`down` 后 `mouseCursor` bounds 从 `[1162,613][1216,667]` 移到 `[1162,654][1216,708]`；`back` 成功后退（`canGoForward=true`）；错口令/无口令访问仍 403 | ✔ |
| **v1.1.0 电视实机连通性（用户电视 192.168.31.229）** | 电视运行旧版 v1.0.0，底部显示遥控服务 `192.168.31.229:36205`；本机（同一局域网 `192.168.31.224/24`）实测：`ping` 通、TCP 36205 可连；`GET /`（不带口令）→ **403**、带错误口令 `/api/poll` `/api/cmd` → **403**、未知路径 → **404**；响应头含 `Cache-Control: no-store`、`X-Content-Type-Options: nosniff`、`Referrer-Policy: no-referrer`。因每次启动随机生成 8 位口令、本机不知道电视当前屏幕弹窗里的 `?t=XXXXXXXX`，**未向电视发送真实控制指令**（避免暴力猜测）；完整电视端遥控实测需用户提供「手机扫码遥控」弹窗二维码下方的完整网址，或电视覆盖安装 v1.1.0 后重新打开弹窗提供新网址 | ✔（连通性与拒绝策略已验证；真实控制待口令） |
| **v1.1.0 APK / 合规复验** | release 构建成功（548,197 字节 / 535 KB）；`aapt2 dump badging`：`com.qianyu.qingchengtv` versionCode 2 / versionName 1.1.0，权限仅 INTERNET + RECORD_AUDIO，仅 1 个 Activity；`apksigner verify` V2 通过，证书 SHA-256 与 v1.0.0 一致（可覆盖安装）；解包扫描全部 URL 仅百度/必应/360 + `qctv.invalid/error` + 示例占位地址；关键遥测/广告/抖音/B 站关键词 0 命中；模拟器安装 release 包启动正常：首页 3 源、设置菜单「设置/关闭/搜索源 百度 必应 360…」无抖音、网页自动显示虚拟鼠标指针 `[1162,613][1216,667]` | ✔ |
| **v1.1.1 电视端虚拟鼠标误判定位** | 用户电视 `192.168.31.229:39285`（v1.1.0）实机遥控：`/api/poll` 显示网页已打开、焦点可移动；通过局域网诊断页实测：按遥控 `down×3+right×2` 后页面只有橙色焦点框移动、`mousemove` 悬停计数为 0 → 判定电视误判“已接物理鼠标”而一直停在焦点框模式，虚拟鼠标从未启用（根因即“没有虚拟鼠标”和“视频播放按钮点不到”） | ✔ |
| **v1.1.1 虚拟鼠标修复（模拟器）** | 更严格的物理鼠标检测（跳过遥控器/飞鼠/触摸屏/虚拟设备/模拟器 PS/2）+ 电视必须真的收到鼠标移动事件 + 手动开关：模拟器 debug/release 网页自动出现指针 `[1162,613][1216,667]`；设置菜单切「始终开启」→ 首页也出现指针 `[1162,613][1216,667]`、上移 7 次到搜索栏按确定成功弹出「输入网址或搜索内容」输入框；切「关闭」→ 首页指针节点数 0；切回「自动」→ 首页无指针、网页恢复指针；`data-qctv-cursor` 与 `QCTV.isCursorOn()` 同步为 1/0 | ✔ |
| **v1.1.1 仿视频网站播放器实测（模拟器）** | 新增 `_work/testsite/siteplayer.html`：无原生 `controls` 的 `<video>` + 普通 `div` 点击层/播放按钮（焦点框选不中，只能坐标点击）；模拟器自动虚拟鼠标模式（`QCTV.version=1.7, isCursorOn=1`）下指针居中压在橙色「播放」按钮上，按确定（合成触摸）命中 `div` 的 click → `clicks=1, paused=false, currentTime=1.67s`，画面正常播放（`17-site-player-cursor.png`、`18-site-player-playing.png`）；release 覆盖安装后同样实测通过 | ✔ |
| **v1.1.1 手机遥控新增设置与诊断（模拟器）** | 本机模拟手机访问遥控页：`GET /?t=` 含「桌面版网页」「虚拟鼠标」按钮；`POST /api/cmd`：`diag` 后 `/api/poll` 的 `vid` 返回 `{"ver":"1.7","cur":"1","hls":"maybe","mse":"1","n":1,"v":{"rs":4,"p":0,"ct":38.8,"d":60,"w":640,"h":360,"e":"","src":"http://127.0.0.1:8899/test.mp4"…}}`；`cursor` 三次轮换 auto→on→off→auto 且 `cursor` 布尔随之变化；`desktop` 两次切换 `desktop=false→true→false` 并重载页面；`/api/poll` 新增字段 `cursorMode/mouse/mouseSeen/tv/mouseDev/vid/errTip` 均正常返回 | ✔ |
| **v1.1.1 电视实机视频能力实测（用户 TCL 电视）** | 用电视自带遥控 API 打开本机 `8902` 端口视频诊断页：电视真实 WebView UA（原生媒体请求）为 `Linux; Android 9; x32a0 Build/PPR1.180610.011; wv … Chrome/66.0.3359.158`，桌面 UA 覆盖时页面 `navigator.userAgent` 被改为 Windows Chrome/124，但内核仍是 Chromium 66；本地 MP4：`loadedmetadata→canplay→playing`，`videoWidth=640`、`duration=60`、`currentTime` 以约 1 秒/秒推进、`playing=true`；本地 HLS(m3u8+ts)：同样 `playing=true`、`currentTime 2.54→4.54→5.54`、`duration=60`；`canPlayType(m3u8)=maybe`、`MediaSource.isTypeSupported(H.264)=true`。同期实测爱奇艺/腾讯/优酷/B站首页可打开（标题正常、无 `<video>` 属正常）；B站视频页有 `<video>` 但未开始播放（旧内核/站点限制，待新包 + 诊断继续定位）；搜狐视频部分页面触发站点「验证」页；西瓜视频跳转到 App 下载页，抖音网页触发「验证码中间页」 | ✔ |
| **v1.1.1 APK / 合规复验** | release 构建成功（551,711 字节 / 539 KB）；`aapt2 dump badging`：`com.qianyu.qingchengtv` versionCode 3 / versionName 1.1.1，权限仅 INTERNET + RECORD_AUDIO，仅 1 个 Activity；`apksigner verify` V1+V2 通过，证书 SHA-256 与 v1.1.0 完全一致（可直接覆盖安装）；assets 4 个文件、无 `.so`/二级 dex；全量 URL 扫描仅百度/必应/360 + `qctv.invalid/error` + 示例占位地址；抖音/B站/遥测/广告关键词 0 命中（`getDeviceId` 命中 1 次为 `MotionEvent.getDeviceId()`，非 TelephonyManager）；模拟器 release 覆盖安装 v1.1.0 启动正常，仿站播放器虚拟指针点击播放通过 | ✔ |

| **v1.1.2 固定桌面模式（去掉手机模式）与央视网修复（模拟器实测）** | ① 设置菜单、手机遥控页均无「桌面版网页」开关；`GET /?t=` 的 remote.html 不含「桌面版网页」、仍含「虚拟鼠标」；② 百度首页：UA `Windows NT 10.0 … Chrome/124.0.0.0 Safari/537.36`、`navigator.platform=Win32`、`maxTouchPoints=0`、`'ontouchstart' in window=false`、`__qctvDesktopFp=1`、`__qctvCctv` 未注入、`innerWidth=clientWidth=1600`、`zoom=""`，截图电脑版 1600 宽排版完整；③ 央视 `tv.cctv.com/2026/12/21/VIDE3NsVPaqq8cfUwk6EXdHT261221.shtml`：UA 被页面脚本读为 iPad UA（`navigator.platform` 仍 Win32）、`__qctvCctv=1`、`isHlsVodPlayer()===false`、自动加载 `html5player_standard_multi.js`、`<video src="https://newcntv.qcloudcdn.com/asp/hls/main/…/main.m3u8?maxbr=2048&minbr=400">`；刷新后重新加载（不靠任何 CDP 预注入），用 `adb shell input tap` 真实点击页面播放键 → `readyState=4、paused=false、duration=2699.8、currentTime` 递增（1.3s→27.4s）、`controls=true、480×270、error=null`；④ 本机测试页 `http://127.0.0.1:8899/index.html`：`clientWidth=1600`、本地 MP4 `readyState=4、duration=60、error=null`；⑤ `RemoteDialog` 自动关闭：打开扫码弹窗见到 `http://10.0.2.16:36531/?t=…`，用 `adb forward` 模拟手机 `GET /api/poll` 后 1.2 秒内弹窗自动关闭并 Toast「手机已连接，可以开始遥控」 | ✔ |
| **v1.1.2 APK / 合规复验** | release 构建成功（557,199 字节 / 约 544 KB）；`versionCode=4、versionName=1.1.2`；`apksigner verify` V2 通过，证书 SHA-256 与 v1.1.1 一致（可直接覆盖安装）；模拟器 release 覆盖安装 v1.1.1 启动正常进入首页；依赖仍仅 ZXing Core 3.4.1；未引入 AndroidX | ✔ |
| **v1.1.3 启动先显示扫码界面（模拟器）** | debug 与 release 冷启动首个画面均为「手机扫码遥控」二维码弹窗（背景为变暗首页，二维码下方 URL `http://10.0.2.16:<端口>/?t=<口令>`，关闭按钮聚焦）；点关闭回到首页；弹窗打开期间用 `adb forward` 模拟手机请求 `/api/poll`，1.2 秒内弹窗自动关闭并 Toast「手机已连接，可以开始遥控」 | ✔ |
| **v1.1.3 虚拟鼠标与真实鼠标操控顶栏（模拟器）** | 虚拟鼠标：默认指针在网页区居中，连按 14 次 `DPAD_UP` 指针移入顶栏地址栏并高亮青色边框，按确认键打开「输入网址或搜索内容」原生对话框；关闭后连按 24 次 `DPAD_RIGHT` 高亮顶栏「遥控」图标，按确认键成功打开二维码弹窗。真实鼠标：`adb shell input mouse tap 2260 77` 命中顶栏菜单图标并打开设置弹窗（窗口句柄切换）；9 个顶栏按钮均设置 `setOnHoverListener` 悬停高亮（本机仅用 adb 鼠标点击验证，未用实体 USB 鼠标单独复测悬停效果） | ✔ |
| **v1.1.3 手机遥控滑动板（本机手机视口 + 模拟器）** | 手机遥控页 `GET /?t=` 含「滑动屏幕」「slidePad」「qy69.cn」「qy@qycn.cc」；无头 Chrome 390×844 手机视口实测：点「滑动屏幕（上下左右）▾」展开为「收起滑动板 ▴」，显示拖动板与 ↑上滑/↓下滑/←左滑/→右滑 四键；点「↑上滑」后电视 `cursor.html` `scrollY 0→813`；在 `#slidePad` 上按住向上拖动后电视页继续滚动（`scrollY 813→2466`）。电视端 `swipe` 四向指令经 CDP 实测：`up` 0→365、`down` 365→0；固定溢出容器横向测试页 `left` `scrollLeft 0→800`、`right` 800→0 | ✔ |
| **v1.1.3 开发者信息与 release 合规（模拟器）** | 设置 →「隐私与合规说明」底部实测显示「蒙阴乾羽网络科技有限公司 / 官网：qy69.cn / 邮箱：qy@qycn.cc / 版本 1.1.3（离线开发版，本地签名）」；release 构建成功（561,042 字节 / 约 548 KB）；`aapt2 dump badging`：`com.qianyu.qingchengtv` `versionCode=5` `versionName=1.1.3`，权限仅 `INTERNET` + `RECORD_AUDIO`，仅 1 个 Activity；`apksigner verify` V2 通过，证书 SHA-256 与 v1.1.2 一致；模拟器 `adb install -r` 覆盖安装成功，冷启动即显示扫码二维码界面；依赖仍仅 ZXing Core 3.4.1 | ✔ |
| **v1.1.4 弹窗虚拟鼠标（模拟器实测）** | debug 与 release 冷启动首屏「手机扫码遥控」弹窗内出现虚拟箭头；方向键移动、确认键可点击「关闭」关闭弹窗；设置菜单弹窗内虚拟光标可见、向下移动可滚动设置列表，按光标坐标命中并触发对应设置项（实测光标压在某设置项底边时触发该项）；隐私说明弹窗内方向键驱动光标滚动到底部，完整显示开发者信息与官网按钮；输入框、历史记录等弹窗通过同一 `DialogCursor` 接入 | ✔ |
| **v1.1.4 手机确认键点顶栏（模拟器实测）** | `cursor.html` 虚拟鼠标模式下，用手机遥控 `up` 将光标移到顶栏地址栏（地址栏高亮），发送手机 `ok`：打开「输入网址或搜索内容」原生输入弹窗，不再出现「再按一次返回退出青橙TV」提示；release 版同样验证（17 次 `up` 到地址栏后 `ok` 成功） | ✔ |
| **v1.1.4 开发者官网可点击（模拟器实测）** | 隐私弹窗底部「官网：qy69.cn（点击在青橙TV中打开）」按钮可见：虚拟光标移到按钮上按手机确认键 → Toast「正在青橙TV中打开官网 qy69.cn」→ 青橙TV 加载 `https://www.qy69.cn/`（页面标题「蒙阴乾羽网络科技有限公司」）；真实触摸点击按钮也成功跳转；手机遥控页（无头 Chrome 390×844）页脚 `qy69.cn` 为链接，点击后 Toast「正在电视上打开官网 qy69.cn」，电视从 `cursor.html` 跳转到官网（release 版实测通过） | ✔ |
| **v1.1.4 手机滑动板减速（模拟器实测）** | `cursor.html` 单次上滑后 WebView CDP 读取 `window.scrollY` 由 0 到 403（v1.1.3 同测试页为 813），下滑回到 0；手机页拖动节流 340ms、阈值 26px，电视端每次滑动 12 步/220ms、抬手延迟 85ms、节流 330ms | ✔（左右滑动代码路径同竖向；测试页桌面模式下无横向溢出未产生横向位移） |
| **v1.1.4 APK / 合规复验** | release 构建成功（566,711 字节 / 约 553 KB）；`aapt2 dump badging`：`com.qianyu.qingchengtv` `versionCode=6` `versionName=1.1.4`，权限仅 `INTERNET` + `RECORD_AUDIO`，仅 1 个 Activity；`apksigner verify` V1+V2 通过，证书 SHA-256 与 v1.1.3 一致（可直接覆盖安装）；模拟器 `adb install -r` 覆盖安装并启动正常，手机遥控接口可用；源码无 `android.util.Log`/临时诊断日志残留；新增外链仅 `https://qy69.cn`（用户点击时打开）；依赖仍仅 ZXing Core 3.4.1 | ✔ |
| **v1.1.5 固定端口 / 无口令 / 多手机（模拟器实测）** | release 冷启动扫码弹窗地址为 `http://10.0.2.16:39285/`，无 `?t=`；`adb forward tcp:39285 tcp:39285` 后访问 `GET /` 返回 200（页面含「使用说明书」「蒙阴乾羽网络科技有限公司」、无 `__TOKEN__`、无 `.hint` 小字）；重启应用后仍是端口 39285；本机（127.0.0.1）与模拟器内 `/system/bin/nc`（10.0.2.16）模拟两台手机同时请求 `/api/poll`，`/api/poll` 返回 `clients=2`，扫码弹窗打开后不误关并显示「● 已连接 2 台手机，可以同时遥控」；旧链接 `?t=任意值` 不再返回 403 | ✔ |
| **v1.1.5 手机遥控页说明书与清理提示（无头 Chrome 390×844）** | 手机页顶部功能键旁无 `.hint` 小字；最底部 `#manual` 说明书默认展开，七节内容完整，可点击标题折叠；页脚仅保留公司信息（`蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc`）与「青橙TV 手机遥控器 · 电视端固定端口 39285」，无“纯本地/无推送/无广告/不统计/不追踪”等标语（截图 `_work/v115_phone_top.png`、`_work/v115_phone_bottom.png`） | ✔ |
| **v1.1.5 首页公司信息与官网点击（模拟器实测）** | 首页最近访问改为 2 条后，1080p 首屏底部完整显示「蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc」，右侧「手机遥控已就绪 · 10.0.2.16:39285」；点击 `qy69.cn` 后在青橙TV 内加载官网（标题栏显示「蒙阴乾羽网络科技有限公司 / qy69.cn」，页面完整渲染；截图 `_work/v115_home_footer.png`、`_work/v115_home_qy69_open.png`） | ✔ |
| **v1.1.5 WebView 渲染进程崩溃原地恢复（模拟器实测）** | `adb root` 后 `kill -9` WebView 渲染进程（PID 7739），日志显示 `Renderer process (7739) crash detected`；约 1.5 秒后新渲染进程 7861 启动，**应用主进程 7695 与 MainActivity 均保持前台不退出**，Toast「网页内核异常，已自动恢复」，首页重新渲染正常（截图 `_work/v115_renderer_recover_toast.png`、`_work/v115_renderer_recovered.png`） | ✔ |
| **v1.1.5 全局未捕获异常兜底（debug 自测）** | 临时在 debug 包注入 `qctv_test_crash` 抛出 `RuntimeException`：自定义 `UncaughtExceptionHandler` 执行，`qctv_crash_guard` 写入 `recover_home=true`、AlarmManager 闹钟已安排；Android 12 模拟器因后台启动限制（`Abort background activity starts`）拦截自动拉起，进程回到桌面；该限制在 Android TV 9 等旧系统不存在，且下次手动打开会由 `consumeCrashRecovery` 强制回首页并提示。临时触发代码已从源码删除 | ✔（Android 12+ 自动拉起受系统限制，代码注释已注明） |
| **v1.1.5 APK / 合规复验** | release 构建成功，`dist/青橙TV-v1.1.5.apk` 572,238 字节；`aapt2 dump badging`：`com.qianyu.qingchengtv` `versionCode=7` `versionName=1.1.5`，权限仅 `INTERNET` + `RECORD_AUDIO`，`minSdk 23` / `targetSdk 34`，leanback 入口正常；`apksigner verify -v`：V1=true、V2=true，证书 SHA-256 `6ad55ff4…b073` 与旧版一致（可覆盖安装）；SHA-256 `061d4894…52c6`、MD5 `7d7021c9…6b1c`；模拟器 `adb install -r` 覆盖安装启动正常；`_work/v115_renderer_recovered.png` 等为最终包实测截图 | ✔ |
| **v1.1.6 视频结束自动连播（模拟器 release 实测）** | 本地测试页 `_work/v116_test/auto-next.html` + `page2.html`（2 秒 MP4）：① 平台按钮模式 `.ytp-next-button`、② 文字按钮「下一集」、③ 选集列表 `li.cur` 下一项、④ 标题「第 1 集」→ 列表第 2 集 四种模式均在 `video1_ended` 后约 1.6 秒点击并跳到 page2，带标记加载后自动续播成功，第二页 diag `anr=1`；⑤ 禁用下一集按钮模式不点击、不跳转；⑥ 央视真实路径模拟（本地 HTTP 代理，页面含前置 tab 的 `li.cur` 干扰、`#playlist_sj li.cur` 与 `.text a[href]`）：`cctv_video_ended` 后约 2 秒跳到下一页、未触发误点 tab，第二页自动播放成功，diag `anr=1` | ✔ |
| **v1.1.6 弹窗 / 子窗口独立滚动（模拟器 release 实测）** | ① 脚本滚动 `scroll-test.html`：`r1=1`（仅弹窗滚动 160，页面 0）、`r2=1`、`r3=1`、`r4=3`（弹窗固定头部边界消费，页面 0）、`r5=2`（背景区滚动仅页面 180，弹窗不变）、`cs0=0/cs1=1`；② 真实鼠标滚轮注入（`ACTION_SCROLL` + `SOURCE_MOUSE`，屏幕坐标 1863,710）：向下一格弹窗 `scrollTop=160`、页面 0，向上一格回 0，背景坐标 200,700 向下一格仅页面 `scrollY=160`、弹窗不变；③ 手机遥控 `swipe down/up`：仅弹窗 `scrollTop` 160→0，页面不变，`diag sc=7 scm=in:1`；④ 虚拟鼠标移到弹窗内容区按方向键触发边缘滚动：仅弹窗 `scrollTop` 190→650，页面不变，最终 `diag sc=13 scm=at:3` | ✔ |
| **v1.1.6 APK / 合规复验** | release 构建成功，`dist/青橙TV-v1.1.6.apk` 581,641 字节；`aapt2 dump badging`：`com.qianyu.qingchengtv` `versionCode=8` `versionName=1.1.6`，权限仅 `INTERNET` + `RECORD_AUDIO`，`minSdk 23` / `targetSdk 34`，leanback 入口正常；`apksigner verify -v`：V1=true、V2=true，证书 SHA-256 `6ad55ff4…b073` 与旧版一致（可覆盖安装）；SHA-256 `e9ab3b48…1efd3`、MD5 `020e173c…282a`；模拟器 `adb install -r` 覆盖安装并复测通过；`node --check app/src/main/assets/tvnav.js` 语法检查通过 | ✔ |

**不在本次可验证范围（需真实设备/外网）**

- 真实外网下百度 / 必应 / 360 的页面加载与真实视频网站的视频播放：v1.1.1 期间已用电视自带遥控接口在用户 TCL 电视上验证了本地 MP4 / HLS 播放能力和多站点首页加载；**特定视频站点的真实播放**（B站、爱奇艺、腾讯视频、好看视频等）受电视系统 WebView 内核仅为 Chromium 66、站点反爬验证页、App 下载墙、DRM/会员等影响，部分站点仍可能播不了。v1.1.2 已针对**央视网**完成专项适配并在模拟器实测播放通过，但**尚未在 TCL 电视真机复测**（旧遥控端口/ADB 已不可用）；请把 `青橙TV-v1.1.4.apk` 装到电视后实测央视网播放，如某站点仍失败，可用 `diag` 指令远程读取 `vid`（`readyState/error/jse`）精准定位，或把具体网站名告诉我们继续做站点兼容。
- 真实电视（TCL）上的 v1.1.4 新交互复测：弹窗内虚拟鼠标点击（扫码、设置、隐私弹窗）、手机确认键点顶栏、官网按钮跳转与手机滑动板减速尚未在电视真机复测；模拟器上 debug/release 均已验证，最终效果以电视安装 v1.1.4 为准。
- 真实手机扫码与触摸拖动：手机遥控页在无头 Chrome 的 390×844 手机视口验证了页脚链接、点击快捷滑动按钮和拖动滑动板相关逻辑，电视端指令与触摸滑动在模拟器验证通过；真实手机浏览器扫码打开页面的最终手感仍需真机确认。
- 真实电视上的离线语音识别（需 Android 12+ 且系统带中文离线语音包）。
- 真实手机扫码（用本机 HTTP 经 `adb forward` 模拟了手机端全部接口调用，验证了 token、口令校验、私有地址限制与状态机；二维码内容由 ZXing 本地生成的同一份 URL 字符串）。
- v1.1.1 装到用户电视后的实机虚拟鼠标回归：新包安装后可用 `/api/poll` 的 `cursor/cursorMode/mouse/mouseSeen/tv/mouseDev` 直接确认 TCL 电视到底是哪个输入设备带 `SOURCE_MOUSE`、新检测是否正确否掉幽灵设备；如仍有问题可在手机遥控页一键切「始终开启」。

---

## 10. 已知限制与注意事项

1. **HTTP 明文**：`usesCleartextTraffic=true` 是为了能像普通浏览器一样打开 `http://` 网页（包括本机测试页、局域网设备页）。如果你只希望访问 HTTPS 站点，可以把 `AndroidManifest.xml` 的 `usesCleartextTraffic` 改为 `false` 后重新构建。
2. **DNS / 网络由系统决定**：WebView 使用系统网络栈，不做任何代理、不改 Hosts、不走 VPN。
3. **网页兼容性**：`tvnav.js` 采用通用选择器 + 位置打分，对极少数使用 Canvas/自定义渲染的页面（如部分网页游戏）焦点框无法逐项聚焦；v1.1.1 起没有真实鼠标时会在网页区域自动切换为**虚拟鼠标**，可用方向键把指针移到任意按钮/播放器控件上按确定点击（也可用鼠标或手机遥控点击）。v1.1.2 起 TV 版固定使用 Windows Chrome 桌面 UA + 1600 宽电脑版布局（不再提供手机模式切换）；极少数在电视浏览器上强制要求 App 打开或检测电视设备的网站可能仍受限，这属于站点策略。
4. **局域网遥控**：需要手机与电视同一局域网且未开启 AP 隔离；v1.1.5 起**固定首选端口 39285、无口令**，只要电视 IP 不变（且 39285 未被其它程序占用）重启应用后地址仍然有效，支持多台手机同时连接；无口令面向可信家庭局域网，请勿在公共 Wi-Fi 使用；手机扫码页说明也必须保留“流量只在局域网内传输”。
5. **网页视频全屏**：虚拟指针可直接点网页自带的播放/全屏按钮；电视遥控器或手机遥控的「全屏」走“真实 Enter 触发临时全屏按钮”的手势路径，标准 `requestFullscreen` 被拒时会自动回退 `webkitEnterFullscreen`。若某站点播放器完全不使用标准全屏 API，会 Toast 提示，可点播放器自带的放大按钮或用网页内最大化观看。个别网站限制了站外播放（Referer/DRM/会员）属于站点自身策略。
6. **虚拟鼠标**：自动模式仅在「没有真正在用的物理鼠标且不在首页」时出现；电视自带“幽灵鼠标输入设备”不再误判（电视上必须真的收到鼠标移动事件才切回焦点框）；若极个别电视仍不出现，去菜单或手机遥控页把「虚拟鼠标」切成「始终开启」即可强制显示；插上 USB 鼠标并移动后会自动切回焦点框导航；指针位置不跨页面记忆（换页后回到屏幕正中）；边缘滑动每次约滑 1/4 屏，按住方向键可连发；移动步长和速度按屏幕短边自适应，1080p 电视约每步 42 像素。**弹窗内虚拟鼠标（v1.1.4）**：弹窗出现且虚拟鼠标激活时，弹窗内叠加独立箭头（默认位于弹窗左上附近），方向键移动、长按连发加速、确认键按光标位置点击控件/列表项；光标到达内部列表上下边缘继续同方向可滚动。**弹窗 / 子窗口独立滚动（v1.1.6）**：真实鼠标滚轮、虚拟鼠标边缘滚动与手机遥控滑动优先滚动指针下方的可滚动子容器 / 弹窗（含同源 iframe），边界处不带动底层页面。若某弹窗当前不需要虚拟鼠标（例如开了「始终开启」但想只用焦点框），仍可用方向键正常聚焦按钮、确认键触发默认焦点；物理鼠标与触摸在任何弹窗下都保持原生点击。
7. **视频自动连播（v1.1.6）**：自动连播依赖页面存在可点击的「下一集 / 下一期 / 下一个视频」控件、可识别的选集列表或标题集数，或平台标准控件；网站自身已连播时不会重复跳转。若站点使用纯 Canvas 绘制播放器、把下一集藏在较长菜单里、需要会员/登录，或使用与标准 DOM 不同的自定义控件，可能无法自动点击；可在播放页用 `QCTV.autoNextNow()` 手动触发，或在 `QCTV.diag()` 查看 `an/anc/anf/anm/anr` 字段排查。信息流站点（抖音 / TikTok / 快手 / 小红书 / 微博）在找不到下一集按钮时模拟方向键切换，实际效果以站点当前页面结构为准。
8. **老电视系统 WebView 内核限制（实机发现）**：用户 TCL 电视系统 WebView 内核是 `Android 9 / Chromium 66`（2018 年），即使 App 把 UA 改成 Windows Chrome/124，实际 JS 引擎仍是 66，不能解析 `?.`、`??` 等较新语法。v1.1.2 已对**央视网**做专项兼容（页面 JS 走 iPad UA + 旧原生 HLS 播放器，避开依赖 MSE/WASM 的现代 H5E 播放器），模拟器实测可正常播放；v1.1.5 新增 WebView 渲染进程崩溃原地恢复与全局异常兜底，v1.1.6 新增自动连播与弹窗独立滚动，但**最终效果仍以 TCL 电视真机安装 v1.1.6 为准**（电视旧遥控端口/ADB 已不可用，本轮未做电视真机复测）。其它 2025 年的视频网站桌面版脚本/播放器若在 Chromium 66 上初始化失败，仍属于旧内核/站点策略限制（DRM、验证码、强制 App 打开等浏览器无法绕过）；可尝试用 `diag` 查看具体报错。
9. **签名**：当前使用本机 debug keystore 签名。若后续要发布到应用市场或需要长期升级，请换成自己保管的正式 keystore 重新签名（更换签名后旧版本无法覆盖安装，需先卸载）。
10. **闪退自动拉起限制**：`QCTVApp` 全局未捕获异常兜底会尝试通过 AlarmManager 自动拉起首页，但 Android 10+ 系统限制后台启动 Activity 时可能被拦截；被拦截时应用会退出，下次手动打开自动回首页并提示「上次页面异常，已自动返回首页」。WebView 渲染进程单独崩溃时不依赖后台启动，已能在原地重建并恢复当前页（模拟器实测）。
11. **`_work/` 目录**：仅开发期本机测试用（本地测试站、调试脚本、原始截图、视频诊断页），不参与 APK 构建，可整体删除。

---

## 11. 版本记录

- **v1.1.6（2026-12-22）**
  - **视频播放结束自动连播**：`tvnav.js` 升级 v1.8，监听 `<video>` 的 `ended` 事件，按央视网播放列表 → 各平台下一集控件（YouTube / B 站 / 西瓜 / 腾讯 / 爱奇艺 / 优酷 / 芒果等）→ 通用选集列表当前项 → 标题/列表集数 N→N+1 → 「下一集 / Next episode」文字按钮 → 信息流模拟方向键的顺序查找并点击；点击前写 `sessionStorage.qctvAutoNext`，新页面自动续播并 Toast「已自动播放下一个」；校验同一视频未变化、页面无其他视频正在播放，避免网站自带连播时重复跳集；支持 `QCTV.autoNextNow()` 手动触发与 `QCTV.setAutoNext(false)` 关闭。
  - **弹窗 / 子窗口独立滚动**：新增 `QCTV.scrollAt / scrollInner` 与滚动容器识别（含弹窗、同源 iframe），弹窗内滚到边界消费事件不带动背景；`MainActivity` 处理真实鼠标 `ACTION_SCROLL`（`SOURCE_MOUSE`）滚轮并换算网页坐标；虚拟鼠标边缘滚动与手机遥控滑动优先滚动指针下的内部容器，未命中再回退整页滑动；`QCTV.diag()` 新增 `sc / scm / an / anc / anf / anm / anr`。
  - **实测与文档**：模拟器 release 实测平台按钮、文字按钮、选集列表、集数匹配与央视播放列表（含 tab 干扰）自动跳转并续播，禁用按钮不误跳；脚本滚动、真实滚轮注入、手机遥控滑动与虚拟鼠标边缘滚动均仅滚动弹窗且不带动背景；release 581,641 字节（SHA-256/MD5 见 §1，V1+V2 签名，证书与旧版一致可覆盖安装，versionCode 8）。
- **v1.1.5（2026-12-22）**
  - **手机扫码遥控固定端口、无口令、多手机永久连接**：取消每次启动随机口令与 403 失效页，首选固定端口 39285（被占用顺延 39286–39304）；只要电视 IP 不变，重启应用后地址仍有效；按来源 IP 25 秒活跃窗口统计在线手机，支持多台手机同时连接并同时遥控；扫码弹窗只对打开后新出现的手机自动关闭，已连接手机不会误关。
  - **清理界面提示语**：删除手机遥控页功能键旁小字与滑动板长文案、页脚合规标语、首页页脚与历史弹窗的“纯本地/无推送/无广告/不上传/不统计/不追踪”等提示，语音与权限拒绝文案同步清理；保留扫码弹窗局域网说明与隐私合规说明（更新为 v1.1.5 无口令条款）。
  - **电视端公司信息**：首页底部显示「蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc」，官网可点击并在青橙TV 内打开；最近访问改为 2 条确保 1080p 首屏可见；扫码弹窗与手机页页脚同步显示公司信息。
  - **手机遥控页使用说明书**：最底部新增七节可折叠说明书，删除功能键旁小字说明。
  - **修复电视端经常闪退**：WebView 渲染进程崩溃原地销毁重建并重载当前页（实测 kill 渲染进程后主进程不退出，1.5 秒内恢复并 Toast「网页内核异常，已自动恢复」）；新增 `QCTVApp` 全局未捕获异常兜底回首页；弹窗 `dismissAllFor`、finishing/destroyed 守卫、数据库异常捕获、`onTrimMemory/onLowMemory` 回收、自定义 View/全屏/网络回调判空与 `largeHeap=true`。
  - **实测与文档**：模拟器 release 实测固定端口 39285 重启不变、`clients=2` 双手机在线不误关、手机页无小字且说明书完整、首页公司信息首屏可见且 qy69.cn 点击在应用内打开、渲染进程崩溃自动恢复；release 572,238 字节（SHA-256/MD5 见 §1，V1+V2 签名，证书与旧版一致可覆盖安装，versionCode 7）。
- **v1.1.4（2026-12-22）**
  - **弹窗内也能用虚拟鼠标点击**：新增 `DialogCursor`，为扫码遥控、设置、隐私说明、输入对话框、历史记录等所有弹窗叠加独立虚拟箭头光标；方向键移动（长按连发加速）、确认键按光标坐标点击控件、到达内部列表边缘滚动、返回键关闭弹窗；手机遥控的方向/确认/返回同步支持。
  - **修复手机确认键点击顶栏误弹「再按一次返回退出青橙TV」**：虚拟鼠标模式下 `remoteOk()` 优先按指针位置执行点击，不再触发旧焦点返回按钮。
  - **开发者官网可点击并通过青橙TV 进入**：隐私说明弹窗新增「官网：qy69.cn（点击在青橙TV中打开）」按钮，点击后由内置 WebView 打开 `https://qy69.cn`；手机遥控页页脚 `qy69.cn` 改为链接，点击后在电视打开官网。
  - **手机滑动板减速**：竖向滑动行程 78%→18% 收窄为 86%→14%，12 步/220ms，抬手延迟 85ms，电视端节流 330ms；手机页节流 340ms、拖动阈值 26px；实测单次上滑由约 813px 降至约 403px。
  - **实测与文档**：模拟器 debug/release 验证弹窗虚拟鼠标、手机确认键点顶栏地址栏、隐私官网按钮与手机页页脚跳转、滑动减速；release 566,711 字节（SHA-256/MD5 见 §1，V1+V2 签名，证书与旧版一致可覆盖安装）。
- **v1.1.3（2026-12-22）**
  - **启动首先显示手机扫码遥控界面**：冷启动时自动弹出「手机扫码遥控」二维码弹窗，关闭或手机扫码连上后自动收起回到浏览器。
  - **虚拟鼠标与真实鼠标均可操控顶栏**：虚拟指针可移入顶栏并逐个高亮 9 个按钮、确认键点击（地址栏、遥控、菜单等）；真实鼠标悬停高亮、点击原生响应。
  - **手机遥控新增上下左右滑动**：新增「滑动屏幕（上下左右）」按钮、可拖动的滑动板与 `↑上滑/↓下滑/←左滑/→右滑` 四键；电视端新增 `swipe` 指令，合成真实触摸滑动滚动网页。
  - **开发者信息**：隐私说明【开发者】与手机遥控页页脚加入「蒙阴乾羽网络科技有限公司 · 官网 qy69.cn · 邮箱 qy@qycn.cc」，版本升至 1.1.3。
  - **实测与文档**：模拟器 debug/release 实测冷启动扫码弹窗、虚拟鼠标点击顶栏地址栏与遥控按钮、真实鼠标点击菜单、扫码自动关闭、手机视口展开滑动板/点击与拖动滑动板、四向 swipe 滚动、隐私说明开发者文案；release 561,042 字节（SHA-256/MD5 见 §1，证书与旧版一致可覆盖安装）。
- **v1.1.2（2026-12-21）**
  - **TV 版固定大屏桌面模式（去掉手机模式）**：移除设置菜单与手机遥控页的「桌面版网页」开关、`Prefs.desktop` 持久化与局域网 `desktop` 指令；固定 Windows Chrome 桌面 UA + 桌面 Client Hints；新增 `DesktopHtml` 主文档 HTML 改写拦截与 `DesktopMode` 桌面身份脚本（`viewport width=1600`、`Win32`、`maxTouchPoints=0`、无触摸属性、`screen 1600×900`、`matchMedia`/CSS `pointer/hover` 伪装为电脑、viewport 守护与兜底缩放）。
  - **修复央视网（tv.cctv.com / cctv.com / cctv.cn / cntv.cn）视频无法播放**：仅央视域名注入 iPad 桌面 UA（`judgeisMobile()=false`、`isIPad()=true`）+ 把 `isHlsVodPlayer` 覆盖为 `false`，走旧 iPad 原生 HLS 播放器（`html5player_standard_multi.js` + `main.m3u8`），绕开旧内核（Chromium 66）不支持的现代 MSE/WASM H5E 播放器；模拟器实测点页面播放键后 `readyState=4、paused=false、duration=2699.8s、时间推进、error=null`。
  - **手机扫码连上后二维码弹窗自动关闭**：`RemoteDialog` 每 400ms 检查连接状态，手机扫码打开遥控页并开始轮询后自动收起弹窗并 Toast「手机已连接，可以开始遥控」；打开弹窗时手机若早已在线不误关。
  - **实测与文档**：模拟器 debug & release 实测央视页、百度桌面版、本机 MP4 测试页（`clientWidth=1600`、播放正常）、设置菜单无桌面版项、遥控页无桌面版按钮、模拟手机轮询后弹窗自动关闭；release 557,199 字节（SHA-256/MD5 见 §1，证书与旧版一致可覆盖安装），依赖仍仅 ZXing。
- **v1.1.1（2026-12-21）**
  - **修复电视端“没有虚拟鼠标”**：重写物理鼠标检测——跳过触摸屏、模拟器虚拟鼠标、带键盘/方向键/手柄的电视遥控器/飞鼠设备；电视上还必须真的收到物理鼠标移动事件（`ACTION_HOVER_MOVE / HOVER_ENTER`，通过 `dispatchGenericMotionEvent` 捕获）才判定“已接鼠标”，解决 TCL 电视自带“幽灵鼠标输入设备”导致一直停在焦点框模式、虚拟鼠标不出现的 bug。
  - **虚拟鼠标手动开关**：`Prefs` 新增 `cursor_mode`（auto/on/off）；设置菜单在「网页缩放」下方新增「虚拟鼠标：自动 / 始终开启 / 关闭」；手机遥控页新增「浏览设置」卡片，可一键切换「桌面版网页」和「虚拟鼠标」；`/api/poll` 新增 `cursorMode/mouse/mouseSeen/tv/mouseDev` 诊断字段。
  - **修复/增强“不能播放视频”**：① 虚拟鼠标在电视上恢复后，确认键=真实触摸点击，能点中真实视频网站里不可聚焦的自定义播放按钮/点击层（新增仿视频网站播放器 `siteplayer.html` 实测 `paused=false`、时间推进）；② `video.play()` 失败 Toast 原因并同步到手机遥控状态卡的 `errTip`；③ `MEDIA_ERR_NETWORK` 自动 `load()` 重试一次；④ 新增 `QCTV.diag()` 视频诊断（查看 `readyState/networkState/error.code/currentSrc/buffered/HLS/MSE/JS报错`），通过局域网 `POST /api/cmd {"action":"diag"}` 写入 `/api/poll` 的 `vid` 字段，不对外发送；⑤ 用电视自带遥控接口实测用户 TCL 电视（Android 9，WebView 内核 Chromium 66）：本地 MP4 与 HLS(m3u8) 均可正常播放（`playing=true`、时间推进），确认电视解码管线正常，此前主因是虚拟鼠标不出现导致播放按钮点不到。
  - **实测与文档**：模拟器全流程回归通过（菜单三态切换 + 首页“始终开启”指针可点搜索框 + 关闭/自动指针隐藏；仿站自定义播放器点击播放；release 覆盖安装 v1.1.0 成功；手机遥控新按钮与 `diag/cursor/desktop` 指令实测）；截图更新为 18 张（重拍 `03-menu.png`、`04-menu-video.png`、`13-menu-bottom.png`，新增 `17-site-player-cursor.png`、`18-site-player-playing.png`）；`tvnav.js` 升级 v1.7；release 合规审计通过（551,711 字节，SHA-256/MD5 见 §1，证书与旧版一致可覆盖安装）。
- **v1.1.0（2026-12-21）**
  - **修复设置界面没有关闭按钮**：设置菜单顶部加标题栏与右上角「关闭」按钮，底部再加一个「关闭」按钮（返回键同样可关闭）。
  - **移除 B 站和抖音搜索**：搜索源只剩百度 / 必应 / 360；首页快捷入口只剩百度 / 必应 / 360；设置菜单、手机遥控页、JS 桥、`SearchEngine` 中的抖音与 B 站代码、地址全部删除；手机遥控下发非法 `engine` 值会被忽略。
  - **修复无法播放视频**：放行 EME/Widevine 受保护媒体权限（`RESOURCE_PROTECTED_MEDIA_ID`），开启 Cookie 与第三方 Cookie；虚拟鼠标可直接触摸点击网页自定义播放器、iframe 播放器与 `<video>` 原生播放控件；`video.play()` 失败时 Toast 具体原因；修复遥控器/手机遥控「全屏」被浏览器以“无用户手势”拒绝的问题（`armFs` 临时按钮 + 宿主派发真实 Enter 键触发 `requestFullscreen`，并回退 `webkitEnterFullscreen`）。
  - **新增虚拟鼠标（无物理鼠标时模拟鼠标）**：未检测到实体鼠标/触屏设备且在网页区域时自动显示白色箭头指针；方向键移动指针（按住连发、逐渐加速），指针到达画面边缘后继续按同方向 = 在该方向滑动页面（上下左右都支持）；确认键在指针位置点击（支持普通元素、iframe、输入框弹原生输入对话框、视频播放/全屏按钮）；悬停同步发送鼠标事件；插拔 USB 鼠标自动在“虚拟鼠标 / 焦点框导航”之间切换；首页仍用焦点框；全屏视频时指针隐藏、退出恢复；手机遥控方向键同步驱动虚拟指针（手机端方向键支持按住连发）。
  - **实测与文档**：模拟器全流程实测通过（设置关闭、移除项、虚拟鼠标点击/四向边缘滑动/iframe/输入框/顶栏、视频播放/全屏/快退快进、本机 HTTP 模拟手机遥控全部指令、电视 `192.168.31.229:36205` 连通性与 403/404 拒绝探测）；release APK 合规审计通过；截图更新为 16 张；`tvnav.js` 升级到 v1.5。
- **v1.0.0（2026-12-21）**
  - 首个正式版本：四路搜索源 + B 站快捷入口；首页 / 顶栏 / 输入框（内置键盘）/ 菜单 / 历史 / 隐私说明；网页空间导航与视频播放全屏适配；局域网扫码遥控（纯内网）；离线语音输入与不可用提示；合规审计通过。
  - 本轮修复与优化：首页整页一屏显示；搜索源 chips 点击不丢焦点（不再重载首页）；首页方向键路径（搜索框 ↓ 搜索源 ↓ 快捷入口）；失败页不写入历史；隐私说明支持遥控器上下滚动，并把【局域网遥控】措辞改为与实际校验逻辑一致的「只接受本机回环地址或局域网私有地址的连接」；输入对话框高度适配 1080p；语音识别增加 4.5 秒看门狗与错误码提示；`tvnav.js` 升级到 v1.3（`data-nav-*` 方向键提示、全屏期间暂停 JS 弹窗）。
---

## 12. 发布记录

- **2026-12-22 · v1.1.6 发布**
  - GitHub `main` 分支已推送提交 `290f8e9` 与标签 `v1.1.6`：https://github.com/Wqy0514-3/qingcheng-tv
  - GitHub Release `v1.1.6` 与 APK 资产已上传：https://github.com/Wqy0514-3/qingcheng-tv/releases/tag/v1.1.6
  - 官网下载页已更新为 v1.1.6（已注明为电视 TV 版浏览器）：https://www.qy69.cn/qingcheng-tv/
  - 官网 APK：https://www.qy69.cn/downloads/qingcheng-tv-v1.1.6.apk（581,641 字节，SHA-256 `e9ab3b484e07eccbc0491d0ada5c46313cda9e9c0ec197f6c51ef8283201efd3`，与本地 / GitHub Release 完全一致）
  - 官网说明：https://www.qy69.cn/qingcheng-tv/README.md；官网首页青橙TV 入口文案同步更新为「v1.1.6 · 视频自动连播 / 弹窗独立滚动 · 介绍与下载」；修改前原文件已备份为 `*.bak-20261222-v115`。
  - Gitee 公开仓库已从 GitHub 强制同步 `main` 分支（`290f8e9`）与 `v1.1.6` 标签，仓库简介同步更新：https://gitee.com/qywangluokeji/qingcheng-tv
  - Gitee 发行版 `v1.1.6` 已创建并上传 APK 附件 `qingcheng-tv-v1.1.6.apk`（581,641 字节，SHA-256 与 GitHub / 官网一致）：https://gitee.com/qywangluokeji/qingcheng-tv/releases/tag/v1.1.6
- **2026-12-22 · v1.1.5 发布**
  - GitHub 公开仓库已创建并推送 `main` 分支：https://github.com/Wqy0514-3/qingcheng-tv
  - GitHub Release `v1.1.5` 与 APK 资产已上传：https://github.com/Wqy0514-3/qingcheng-tv/releases/tag/v1.1.5
  - 官网下载页已上线（已注明为电视 TV 版浏览器）：https://www.qy69.cn/qingcheng-tv/
  - 官网 APK：https://www.qy69.cn/downloads/qingcheng-tv-v1.1.5.apk（572,238 字节，SHA-256 `061d4894e7bbe24f24c38ced4ec20493de05fa1334aedc15abea45783c0f52c6`，与本地/Release 完全一致）
  - 官网说明：https://www.qy69.cn/qingcheng-tv/README.md
  - 官网首页新增「青橙TV · 电视 TV 版浏览器」入口卡片；青橙浏览器 Android 版页面新增「青橙TV 电视版」互链；修改前原文件已备份为 `*.bak-20261222`。
  - Gitee 公开仓库已创建并导入同步 `main` 分支与 `v1.1.5` 标签：https://gitee.com/qywangluokeji/qingcheng-tv
  - Gitee 发行版 `v1.1.5` 已创建并上传 APK 附件 `qingcheng-tv-v1.1.5.apk`（572,238 字节，SHA-256 与 GitHub / 官网一致）：https://gitee.com/qywangluokeji/qingcheng-tv/releases/tag/v1.1.5
