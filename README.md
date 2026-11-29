<p align="center">
  <a href="https://github.com/mallocfeng/PurpleBear/releases/download/v0.8.1/PurpleBear-0.8-promo.mp4">
    <img src="assets/purplebear-promo-preview.webp" alt="PurpleBear 0.8 宣传片预览" width="100%">
  </a>
</p>

<p align="center">
  <a href="https://github.com/mallocfeng/PurpleBear/releases/download/v0.8.1/PurpleBear-0.8-promo.mp4"><b>▶ 观看完整宣传片（63 秒，含配音）</b></a>
</p>

<h1 align="center">PurpleBear</h1>

<p align="center">
  好看又好用的 Android 代理客户端，基于 Xray 内核。
</p>

<p align="center">
  <a href="https://github.com/mallocfeng/PurpleBear/releases/latest"><img src="https://img.shields.io/github/v/release/mallocfeng/PurpleBear?label=%E6%9C%80%E6%96%B0%E7%89%88%E6%9C%AC&color=6B4CF6" alt="最新版本"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-34A853" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/ABI-arm64--v8a-555" alt="arm64-v8a">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT"></a>
</p>

<p align="center">
  <a href="https://github.com/mallocfeng/PurpleBear/releases/latest"><b>下载最新版</b></a> ·
  <a href="CHANGELOG.md">更新日志</a> ·
  <a href="privacy-policy.html">隐私政策</a>
</p>

PurpleBear 通过 Android 系统 VPN 接入 Xray 内核，把订阅管理、节点测速、分流规则、分应用代理、流媒体出口和 Tailscale 组网放进一个干净、顺手的界面里。应用不内置任何服务器或机场，所有节点都由你自己导入。

## 亮点

- **全新界面**：分组列表式设计，信息清楚，操作少，支持浅色、深色两种主题。
- **液态玻璃导航**：底部导航栏是真正的液态玻璃，内容在下面滚过时会被模糊折射；选中指示可以用手指拖动，按住时透镜放大图标，松手自动吸附。
- **一键连接**：首页一个按钮，连接状态、时长和速度一目了然。
- **一秒导入**：订阅链接、分享链接、二维码、文件都能导入，主流协议都支持。
- **分流随心**：规则分流和全局代理一键切换，国内直连、海外走代理；还可以按应用、按流媒体服务单独指定线路。规则页按匹配顺序一行一项，滑一下就能分析哪些规则真正生效、哪些被覆盖。
- **更安全**：本地代理端口每次随机分配并强制认证，自签证书节点会自动固定证书指纹。
- **AI 远程控制**：开启 MCP 后，电脑上的 Codex、Claude Code 可以直接查询状态、切换节点、修改配置；修改前在手机上确认，凭据不会交给 AI。

## 功能

### 连接

- 基于 Android `VpnService` 建立系统级 VPN，一键连接、断开、切换线路。
- 首页显示连接状态、当前节点、运行时长和上下行速率；当前节点卡片可以直接测速、看详情、切换。
- 支持系统通知栏状态和下拉菜单快捷开关（Quick Settings 磁贴）。
- 支持打开应用时自动连接；断线自动重连在 VPN 服务里进行，界面不在后台也会重连。
- 开机自动连接：配合系统的“始终开启的 VPN”，设置里有入口和步骤说明。

### 节点与订阅

- 导入 `http` / `https` 订阅、单节点分享链接（可一次粘贴多条）、二维码（相机或相册）和本地文件。
- 订阅格式：Base64 / 明文链接列表、Clash / Clash Meta（含 `proxy-providers` 的过滤与覆盖、`dialer-proxy` 链式代理）、sing-box、SIP008、Xray / v2rayN JSON、Surge、Loon、Quantumult X。
- 获取订阅时同时以普通方式和 Clash Meta 方式请求，自动采用节点更完整的一份；面板返回网页或错误时也能拿到节点。
- 订阅分组和 Local 本地分组，可折叠，默认只展开正在使用的分组；支持收藏置顶、搜索和按地区、低延迟筛选。
- 一键测速整组节点，延迟按快慢显示绿、黄、红。Xray 运行的节点测的是真实延迟（经节点发一次请求），连接中也能测，过期或被封的节点会显示失败。
- 节点下载测速：单个节点或整组测真实下载速度，可选测速数据量和测速服务器；可按“下载快”筛选。
- 订阅手动刷新，或在非计费网络下每日自动更新；同来源节点自动去重和覆盖。
- 支持不能刷新的订阅：一次性链接自动识别、只获取一次；订阅可设为“不再刷新”，节点一直保留；订阅失效后返回的提示不会替换掉原有节点。
- 订阅管理页显示服务商报告的已用流量、总流量和到期时间。
- 节点详情展示协议、安全层、传输层、地址和全部参数（默认折叠）。
- 节点可以分享：二维码、复制或发送到其他应用；优先使用分享链接，没有通用链接的节点以 Clash / Xray 配置片段分享。
- 在应用内手动新建节点，支持 TLS / REALITY、WebSocket、gRPC、mKCP、HTTP Upgrade 等参数，也可以用分享链接预填。

### 支持的协议

| 协议 | 说明 |
| --- | --- |
| VLESS | TLS、REALITY、Vision；TCP / WebSocket / gRPC / XHTTP / HTTPUpgrade / mKCP |
| VMess | TCP、WebSocket、gRPC、mKCP 等 |
| Trojan | TLS 及各类传输 |
| Shadowsocks | 2022 与 AEAD 加密；obfs / shadow-tls / restls 插件 |
| Hysteria2 | 基于 QUIC，支持 salamander 混淆和端口跳跃 |
| SOCKS / HTTP | 现成的 SOCKS5 或 HTTP 代理 |
| WireGuard | 链接、Clash、sing-box、Surge 均可导入 |
| TUIC / AnyTLS / Hysteria v1 / Snell / Mieru / SSH | 通过内置 mihomo 兼容内核运行 |
| SSR / ShadowsocksR | 通过内置 mihomo 兼容内核运行 |

Xray 能运行的节点交给 Xray；Xray 不支持的协议和配置（包括新版 Xray 已移除的 HTTP/2 传输、旧版 XTLS 流控、旧式 SS 加密等）自动交给内置的 mihomo 运行。两个内核都不支持的节点（如 naive、旧 V2Ray 的 QUIC 传输）会在导入时说明原因。实际可用性取决于节点参数、服务端配置和网络环境。

### 线路组合

- **前置代理**：让节点先经另一个节点中转再出站，支持多跳链式出口；任何可用节点（包括兼容内核运行的 TUIC、AnyTLS、Snell 等）都可作为前置。出口跳过证书校验时，证书经前置链路获取，不会直连出口服务器。兼容内核运行的节点作出口时暂不支持前置代理。
- **备用节点**：主节点检测失败时自动切换到备用节点，主节点恢复稳定后自动切回；检测在 VPN 服务里运行，不依赖界面在前台。
- **自动选择节点**：按延迟、下载速度或两者兼顾自动挑选节点；可限定订阅组、国家或地区（也可以只在当前国家内切换，避免 IP 跳到别的国家）、收藏和关键词，可设定只在节点失效时切换、有更好的节点时切换或每次连接时选一次。

### 分流规则

- **匹配顺序**：规则页按实际匹配顺序排列——最高优先级规则、分应用代理、自定义规则、流媒体分流、默认规则、直连地区、其余流量，先命中先生效，每项一行显示状态。
- **其余流量**：没命中任何规则的连接走代理（默认）还是直连，点一下就能切换。
- **规则分析**：滑动页面顶部的滑块，生成一份图文报告：每组规则是否生效、流量走哪里、被哪条更高的规则覆盖了多少条（附域名示例），以及未生效的原因。
- **最高优先级规则**：排在所有规则之前的一组文本规则，全局模式下也生效，适合“这个网站无论如何都要直连 / 走代理”的场景；写错会影响全部网络，请谨慎设置。
- **代理模式**：在“规则分流”和“全局代理”之间一键切换。全局代理下，除局域网外所有流量都走代理；自定义、流媒体和默认规则暂不生效，最高优先级规则和应用单独指定的节点仍然生效。
- **直连地区**：可选中国、美国或俄罗斯，对应的网站和 IP 直连（基于 geosite / geoip）；中文和英语界面默认中国，俄语界面默认俄罗斯。
- **规则源**：内置 Shadowrocket / Surge 默认规则，支持添加文本规则或规则 URL，可单独启用、禁用和刷新。
- **Geo 数据**：内置 `geoip.dat` 与 `geosite.dat`，可在“直连地区”选择框底部更新。

### 分应用代理

- 只让选中的应用进入 VPN，其他应用保持直连。
- 每个应用可跟随当前节点、单独指定节点，或设为不代理。
- 支持按应用名称或分类搜索；VPN 连着时修改名单，点一次“应用”重连生效。
- 应用单独指定的节点排在自定义、流媒体和默认规则之前，只有最高优先级规则比它高。

### 流媒体分流

- 为 Netflix、Disney+、YouTube、Prime Video、Hulu、Max、Spotify、Apple TV、Bahamut、AbemaTV、BiliBili、DAZN 等服务单独指定出口节点。
- 每个服务可走默认线路、单独指定节点，或设为直连；流媒体规则会转换成 Xray 路由规则生效。

### Tailscale

- 内置 Tailscale 节点，使用认证密钥加入你的 Tailnet，可与代理 VPN 同时运行。
- 支持自定义控制服务器（如 Headscale）、始终使用 DERP、选择出口节点。
- 支持子网路由：自动识别 Tailnet 已公布的私有网段，也可手动添加，仅在你选择后才接管对应流量。
- 支持 MagicDNS：VPN 内可直接用设备名（如 `nas` 或 `nas.xxx.ts.net`）访问 Tailnet 设备，其他域名的 DNS 和走向保持不变。
- Tailscale 进程意外退出时自动恢复连接。

### 安全

- **本地代理认证**：Xray 的 SOCKS / HTTP 入站和兼容内核（mihomo）的端口每次连接都随机分配，并带随机账号密码，其他应用无法借用本地代理绕过分应用设置或探测出口 IP。
- **证书固定**：新版 Xray 已移除 `allowInsecure`。节点链接中标记跳过证书校验时（`allowInsecure` / `insecure` / `skip-cert-verify`），应用会在连接前获取服务器证书并固定其 SHA-256 指纹；也可以在节点中手动填写证书指纹（`pcs`）或按名称校验（`vcn`）。

### 诊断与设置

- **系统诊断**：一键检查配置解析、规则资源、Xray 内核、VPN、DNS、节点连通性和代理出口，并可复制诊断摘要。
- **日志**：应用内查看运行日志、Xray 错误日志和访问日志；日志级别可选 error、warning、info、debug；最多保留半年。访问日志（连接过的网站）只在 info 和 debug 级别记录。
- **备份与恢复**：把节点、订阅、规则和设置导出成一个文件，换手机或重装后恢复。文件未加密，包含节点密码和订阅链接。应用数据不进入系统云备份。
- **DNS**：系统 DNS、远程 DNS、自定义 DNS 三种模式；自定义 DNS 支持普通 IP 和加密 DNS（DoH / DoT / DoQ）。
- **其他**：中文、英文、俄文界面；浅色、深色主题；VPN MTU 设置；备用节点心跳间隔设置。
- **应用内更新**：每天自动检查 GitHub Release，可在应用内直接下载 APK 并交给系统安装。

## 下载与安装

1. 在 [GitHub Releases](https://github.com/mallocfeng/PurpleBear/releases/latest) 下载 `app-release.apk`。
2. 需要 Android 8.0 及以上的 64 位 ARM 设备（`arm64-v8a`）。
3. 首次连接时按系统提示授予 VPN 权限。

之后有新版本时，应用会自动提示升级，也可以在“我的 → 设置 → 关于 → 检查更新”中手动检查。

## 隐私与数据

- PurpleBear 不内置任何订阅、机场或代理服务器。
- 导入的订阅、节点、规则和设置只保存在本机。
- 只有在你同步订阅、规则、Geo 数据或检查更新时，应用才会访问对应地址。
- VPN 功能需要系统 VPN 授权；分应用代理需要读取本机应用列表。
- 详见 [隐私政策](privacy-policy.html)。

## 从源码构建

### 环境

- JDK 17
- Android SDK：compileSdk 37.1，targetSdk 35，minSdk 26
- 仓库内置 Gradle Wrapper（Gradle 9.9.1，AGP 9.5.1，Kotlin 2.4.21）
- 发布包只面向 `arm64-v8a`

### 构建

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

Release 包输出在 `app/build/outputs/apk/release/app-release.apk`。签名读取仓库根目录的 `keystore.properties`（不纳入版本控制），没有配置时请使用 Debug 构建。

### 内置的原生组件

| 组件 | 位置 | 说明 |
| --- | --- | --- |
| Xray-core / libXray | `app/libs/libXray.aar` | 代理核心，用 gomobile 构建（含 `xray-patches/` 里的分应用与直连补丁） |
| mihomo | `app/src/main/jniLibs/arm64-v8a/libmihomo.so` | 兼容内核 sidecar（SSR、TUIC、AnyTLS 等），GPL-3.0；缺失时 Xray 协议不受影响 |
| Tailscale bridge | `app/src/main/jniLibs/arm64-v8a/libtailscalebridge*.so` | 由 `tailscale-bridge/build-android.sh` 构建 |

各组件的版本、源码地址和校验值记录在 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 项目结构

| 路径 | 内容 |
| --- | --- |
| `app/` | Android 应用：Kotlin 源码、Compose 界面、资源、预编译内核与 Geo 数据 |
| `tailscale-bridge/` | Tailscale 用户态节点的 Go 桥接源码与构建脚本 |
| `assets/` | README 与宣传用图片 |
| `LICENSES/` | 第三方许可证全文 |
| `index.html`、`privacy-policy.html` | GitHub Pages 项目页与隐私政策 |

## 更新日志

### 0.9.5.10

- 新功能：在订阅管理里查看订阅链接（二维码、复制、发送）。
- 改进：从“我的”打开订阅管理时底部高亮“我的”；英文、俄文界面的长名称不再被截断，更新时间按语言显示。

### 0.9.5.9

- 改进：新版本红点提醒在每次打开 App 时重新出现，直到升级为止。

### 0.9.5.8

- 改进：自动选择节点的“指定地区”可以选到所有国家和地区；说明哪些节点因哪项设置没被算进来；连接时换节点会在状态里写明。

### 0.9.5.7

- 新功能：自动选择节点（按延迟、下载速度或兼顾两者，可限定国家、订阅组和切换方式）；节点下载测速。
- 改进：节点列表右侧改为箭头；节点筛选新增“下载快”。

### 0.9.5.6

- 改进：统计看板和远程面板里，Google 网站和服务的连接显示为“Google 服务”规则，不再误显示为“Google Play 下载”。

### 0.9.5.5

- 改进：节点页的订阅组菜单里可以直接更新订阅。

### 0.9.5.4

- 新功能：统计看板（每个连接走了哪条规则、哪个节点，按应用和节点统计流量，分清代理和直连）；电脑远程面板；按 Wi-Fi 自动连接或断开；一键导入订阅；显示机场名称和官网；到期和流量提醒；选中的应用不走 VPN；主题跟随系统。
- 改进：关闭“允许 QUIC 走代理”时国外连接更稳定；在国内使用国外公共 DNS 时自动通过代理查询。
- 修复：App 未运行时一键导入和通知栏快捷开关没有反应；英文界面单复数显示。

### 0.9.5.3

- 新功能：支持不能刷新的机场订阅。一次性订阅链接自动识别，只获取一次；一刷新就失效的订阅可设为“不再刷新”，节点一直保留；订阅失效后机场返回的提示不会替换掉原来能用的节点。

### 0.9.5.2

- 新功能：设置里新增“关于”页；“我的”页显示 Tailscale 开关状态；直连地区、其余流量等选项改为底部选择框。
- 改进：节点分组默认只展开正在使用的一组，展开收起带动画，折叠时不能测速；首页连接按钮和测速卡片加入动效；规则分析报告精简。
- 修复：引导页按返回键卡在启动页；没有节点时诊断显示“失败”；规则分析里长节点名排版错乱；英文、俄文界面下部分提示显示中文。

### 0.9.5.1

- 新功能：规则页“其余流量”可选走代理或直连；MCP 新增 `set_default_route`。
- 修复：英文、俄文界面下最高优先级规则的名称和条数显示；规则分析报告里的引号按界面语言显示。

### 0.9.5

- 新功能：规则分析（滑动生成报告，看清哪些规则生效、被谁覆盖）；最高优先级规则；规则页按匹配顺序重新设计，分应用代理和流媒体分流移到规则页；MCP 新增 `analyze_rules`，可设置最高优先级规则。
- 修复：分应用节点优先级严格高于自定义规则；全局模式下分应用代理显示“部分生效”并说明原因。

### 0.9.4

- 新功能：测速改为真实延迟（连接中也能测）；订阅显示流量和到期时间；节点分享（二维码 / 链接）；配置备份与恢复；断线自动重连移到 VPN 服务里；设置里新增“开机自动连接”入口。
- 修复：开着 VPN 时系统不再把网络当成按流量计费；前置节点不可用时拒绝连接而不是悄悄直连；机场给节点换 IP 后保留分应用、流媒体等设置；整组测速不再互相干扰；手机短暂断网不再误切备用节点。
- 隐私：应用数据不再进入云备份；访问日志只在 info / debug 级别记录。

### 0.9.3.1

- 手机时间被校正后订阅和规则刷新不再一直被丢弃，刷新未保存时不再卡在“刷新中”；锁定模式下删除唯一可用节点会正确断开，被拒绝的断开不会在重启后重放，快捷开关会提示原因；同步时单个规则缓存写入失败不再丢掉整次同步；MCP 添加规则源下载失败时不再保存失败记录。

### 0.9.3

- 订阅刷新（包括每日后台同步）让节点消失时，同样提示被清除的设置并自动重连；规则中指定的节点被删时也会提示；按 VPN 实际使用的节点判断是否重连；同步和刷新不再覆盖同步期间的修改、复活已删除的订阅或回滚较新的结果；拒绝无效的 DoH 地址。
- 修复正式版无法导入 Clash / YAML 订阅；支持系统“始终开启的 VPN”；单个分流节点无法启动时不再拖垮整个 VPN。
- 订阅提供者的 `override`、`filter`、`use:` 和前置代理组（含 `default-selected`）按 mihomo 的规则处理，转换节点时不再丢失传输方式、证书校验名或 TLS；链式代理最多 8 个前置节点，循环引用或无效前置在导入、设置和连接时明确拒绝，不再静默截断或直连。

### 0.9.2.1

- 删除节点或订阅后前置代理、备用节点、分应用、流媒体等设置正确回退并提示清除了哪些设置，正在使用的节点被删时自动切换；DoT 支持所有 DNS 记录类型；自定义 DNS 拒绝回环地址并自动把全角标点换成半角。

### 0.9.2

- 自定义 DNS 支持加密 DNS（DoH / DoT / DoQ），可直接输入地址或选用常用服务器；DoH、DoT 按分流规则直连或经代理，在国内也能使用。

### 0.9.1.2

- 流媒体规则下载失败会提示并可重试；规则更新失败继续用上次的规则；订阅换序后保留节点和线路绑定；主备关系在换网络后保留；自定义 DNS 严格校验。

### 0.9.1.1

- 修复节点切换失败后断网却仍显示已连接；保存的数据损坏时先备份，不再直接清空。

### 0.9.1

- 换网络（Wi-Fi 与流量切换、换 Wi-Fi）后自动更新 DNS 并恢复上网；修复在没有 IPv6 的网络上部分国内网站打不开。

### 0.9.0.5

- 修复 DNS 选 Cloudflare 1.1.1.1（经代理）时开启代理后所有域名无法解析。

### 0.9.0.4

- 安装包从约 76 MB 缩小到约 51 MB（开启代码压缩，Tailscale 组件去掉调试符号），功能不变。

### 0.9.0.3

- 修复国际版微信开启代理后图片无法下载：直连时使用 App 自己连接的服务器地址，不再按域名重新解析。

### 0.9.0.2

- Steam 下载直连、BT Tracker 直连默认开启；英语界面保持中国直连，俄语界面改用俄罗斯网站直连；界面语言改为弹窗选择；分应用列表提示可点击选节点；日志最多保留半年。

### 0.9.0.1

- 切换界面语言后不再显示多余提示，页面不再跳动。

### 0.9.0

- 分应用代理可给每个应用单独指定节点或设为不代理；流媒体分流新增直连选项；Xray 内核加入分应用补丁（见 `xray-patches/`）。

### 0.8.9.1

- 节点页分组改为卡片内嵌节点面板，分组与节点更容易区分。

### 0.8.9

- 新版本红点提醒；分应用代理扩充到 95 个应用并分类；规则编辑支持快速添加、模板和检测链接；新增可选内置规则；修复 DNS 在不支持 UDP 的节点上失效；设置弹窗统一重新设计；MCP 增加到 37 个工具。

### 0.8.8

- 流媒体列表新增国家分类标签，新增 TikTok、BBC iPlayer、TVer、myTV SUPER 等 19 个服务（共 57 个）；未指定节点的服务不再强制走代理。

### 0.8.7.4

- 新增“允许 QUIC 走代理”开关（默认关闭），适合 Hysteria2、TUIC 等 UDP 节点。

### 0.8.7.3

- 发往国外的 QUIC 一律回退到 TCP，代理节点不再承载 QUIC；发往国内的 QUIC 照常直连。

### 0.8.7.2

- 修复规则分流下微信图片、视频加载不出来：发往国内的 QUIC 不再被丢弃，照常直连。

### 0.8.7.1

- 修复 AI 远程控制确认框等对话框跟随系统语言而非 App 语言；确认框只显示节点名称。

### 0.8.7

- 新增 AI 远程控制（MCP）：电脑上的 Codex、Claude Code 可以查询状态、切换节点、修改配置；局域网或 Tailnet 监听，令牌鉴权，修改需在手机上确认，凭据永不外泄。
- 界面、MCP 和后台同步共用同一份配置，电脑上的改动即时显示在手机上。

### 0.8.6.2

- 修复“添加节点”页面无法返回，并恢复“手动添加节点”入口。
- 补齐中、英、俄三语翻译：VPN 提示与通知、系统诊断、节点表单校验、导入错误等约 300 条提示现在跟随 App 语言显示。

### 0.8.6.1

- 节点头像按名称自动识别国家或地区并显示国旗（中英文地名、HK01 等代码），识别不了的仍显示首字；首页当前节点卡片与节点页显示一致。

### 0.8.6

- 修复 Clash / sing-box / Xray 配置格式的订阅或文件导入后只剩 1 个节点。
- 支持导入 `http://` 订阅链接（会提示链接未加密）。
- 节点页改版：分组与节点层级更清晰，分组操作收进“⋯”菜单。

### 0.8.5

- 修复开启 Tailscale 但控制服务器连不上时，每次连接 VPN 都要等约 47 秒；现在最多等 6 秒，Tailscale 之后连上会自动加载 Tailnet 分流。

### 0.8.4

- 兼容内核运行的节点（TUIC、AnyTLS、Snell 等）可作为前置代理，也可设置备用节点或被选为备用节点；作出口时前置代理改为灰显提示。
- 修复兼容内核刚启动时端口尚未就绪导致经它获取证书失败；补齐 Flow 等处的翻译。

### 0.8.3

- Tailscale 支持 MagicDNS，进程意外退出后自动恢复；修复控制服务器地址无法清空重填。
- 修复本地导入的节点可能重复 ID，导致打开、删除、前置代理指向错误节点。
- 修复跳过证书校验的出口节点挂在前置代理后无法连接。
- 补齐 Tailscale 页面、导入预览和节点编辑等处的英文与俄文翻译。

### 0.8.2

- 订阅兼容性大幅提升，新增 Surge / Loon / Quantumult X / Xray JSON 导入，新增 TUIC、AnyTLS、Snell 等协议（mihomo 兼容内核运行）。

### 0.8.1

- 修复在子页面点击当前高亮的导航标签时无法返回主页面的问题。
- 修复订阅中 v2rayN 格式的 VMess 节点名称丢失的问题。

### 0.8.0

- 全新界面设计，底部导航改为液态玻璃效果；新增“代理模式”切换、三页启动引导和更清晰的首页。
- Xray-core / libXray 升级到 v26.11.9，mihomo 升级到 v1.19.34，Tailscale 升级到 v1.104.7。
- 本地代理端口随机分配并强制认证；跳过证书校验的节点改为自动固定证书指纹。
- 修复重新连接后无法上网的问题；应用更新改为在应用内下载 APK。
- Tailscale 结束 beta。

完整记录见 [CHANGELOG.md](CHANGELOG.md)。

## 参与贡献

欢迎提交 Issue 和 Pull Request，参见 [CONTRIBUTING.md](CONTRIBUTING.md)。安全问题请按 [SECURITY.md](SECURITY.md) 私下报告。

## 致谢

- [Xray-core](https://github.com/XTLS/Xray-core) 与 [libXray](https://github.com/XTLS/libXray)：代理核心
- [mihomo](https://github.com/MetaCubeX/mihomo)：兼容内核，运行 Xray 不支持的协议（GPL-3.0）
- [Tailscale](https://github.com/tailscale/tailscale)：Tailnet 组网（BSD-3-Clause）
- [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)：液态玻璃效果（Apache-2.0）
- [v2fly geoip](https://github.com/v2fly/geoip) 与 [domain-list-community](https://github.com/v2fly/domain-list-community)：Geo 数据
- [blackmatrix7/ios_rule_script](https://github.com/blackmatrix7/ios_rule_script)：默认分流规则

## 许可证

PurpleBear 以 [MIT 许可证](LICENSE) 开源。第三方组件保留各自的许可证，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
