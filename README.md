# 玩聚（第三方小黑盒社区客户端）

[![GitHub release](https://img.shields.io/github/v/release/lishuocoder/WanJu)](https://github.com/lishuocoder/WanJu/releases) [![Android CI](https://github.com/lishuocoder/WanJu/actions/workflows/ci.yml/badge.svg)](https://github.com/lishuocoder/WanJu/actions/workflows/ci.yml)

基于 [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) 实现的小黑盒网页端第三方 Android 社区客户端，应用名为「玩聚」。
应用图标为暖米白底 + 墨色对话气泡 + 琥珀播放三角，设计源文件见 `design/app-icon/icon.svg`。
界面全部使用 miuix（HyperOS / MIUI 风格 Compose Multiplatform 组件库），数据来自小黑盒网页端公开接口 `https://api.xiaoheihe.cn`。

- 仓库地址：<https://github.com/lishuocoder/WanJu>
- 最新安装包：[Releases](https://github.com/lishuocoder/WanJu/releases)（`WanJu-v1.0.0.apk`，Android 7.0+）
- 更新日志：[CHANGELOG.md](CHANGELOG.md)

> ⚠️ 本项目为**非官方**的个人学习项目，与小黑盒官方没有任何关联。所有内容版权归原作者与平台所有，请勿用于商业用途。

## 功能

底部四个主 Tab：**首页 / 热榜 / 搜索 / 我的**，切换时新页面按 Tab 顺序方向性滑动 + 淡入淡出；二级页面以覆盖层形式压在栈顶（入栈自右滑入、返回向右滑出），回退栈内的页面全部保留在组合中（仅栈顶可见可交互），**返回上一页不会重建刷新**；回退栈用 `rememberSaveable` 保存，进程被系统回收后重建仍能恢复原页面栈。**全应用标签栏统一为胶囊分组样式 `AppTabRow`**（基于 miuix `TabRow`，圆角胶囊 + 投影，选中加粗深色 / 未选中半透明灰，视觉对齐底部悬浮导航栏）。底部导航栏（普通与悬浮两种样式）使用**半透明磨砂背景**，滚动内容从导航栏下方穿过并被背景模糊（Haze 2.3.0，Android 12+ 为真实模糊，更低版本退化为高不透明度主题色）；**开启悬浮导航栏后，页面内容层底部叠加一层自下而上的主题色渐变遮罩**，滚动内容在胶囊附近柔和淡出。**折叠屏展开横屏 / 平板横屏（最短边 ≥ 580dp）自动切换为平行窗口**：左侧（约占 40%，320~420dp）为 Tab 列表，右侧为详情区，未打开内容时显示「选择左侧内容」占位；左侧点选新内容直接替换右侧详情（右侧同样播放进入 / 滑出动画），右侧详情内跳转（相关推荐、用户、话题等）仍按正常回退栈逐级返回。

| 模块 | 说明 |
| --- | --- |
| 首页信息流 | 综合推荐流（`/bbs/app/feeds`），miuix 大标题可折叠顶栏（收起时用顶栏底色遮住状态栏区域，标题不与系统状态栏重叠）+ 自研下拉刷新 + 触底分页，自动过滤广告（`content_type=18`）；**首屏加载展示扫光骨架屏**（分类行骨架 + 信息流卡片骨架，刷新时保留旧列表不闪骨架）；**悬浮刷新按钮（设置里开启「显示悬浮按钮」后）默认隐藏，列表累计向下滑动约两屏（2 × 列表视口高度）后淡入出现，点击刷新信息流并滚回顶部** |
| 首页分类行 | 顶栏下方一行横向滚动的「圆角图标 + 名称」话题入口（`/bbs/app/topic/categories`），点击进入话题详情；首项固定为「全部」进入全部分类二级页；**与顶栏共用同一滚动进度：列表下滑时分类行整块向上滑出并收起自身占位（不保留状态栏高度），上滑恢复；即使设置里关闭了顶栏，分类行也照常随滚动收起** |
| 全部分类 | 按分区网格展示全部话题，点击进入话题详情 |
| 话题详情 | 「最新」（`/bbs/app/topic/feeds`，offset 翻页）+「头条」（`/bbs/app/topic/feeds/news`，`lastval` 游标翻页）双 Tab |
| 帖子详情 | **顶栏左侧返回 + 居中胶囊标签 `AppTabRow`「正文 \| 评论」+ 右侧分享；正文与评论用 `HorizontalPager` 承载，可在两页之间左右滑动切换（滑动或点击标签均同步选中态）**；**正文排版读取「设置 → 阅读体验」的字号 / 行高 / 段落间距（实时生效）**；打开帖子时写入**本机浏览历史**（最近 30 条，去重置顶）；正文自动兼容 JSON 块数组与 HTML 两种形态：文本块（`text` / `html` / `rich_text` 或缺少 `type`）、图片块，以及被 `\u003c` 等 Unicode 转义二次编码的 HTML 均能解析；HTML 正文按结构化块渲染（`<blockquote>` 引用为左竖线灰字、`<h1>`~`<h6>` 为加粗标题、`<p>` 段落、`<ol>` / `<ul>` 列表自动编号、整段 `<b>` / `<strong>` 加粗）；**`<img>` 按原文顺序插入正文块实现图文混排**：`src` 优先 `data-original` → `data-src` → `src`，按宽高比自适应（比例限制 0.4~2.5，圆角 12dp），图片下方居中显示说明文字（优先 `data-description`，回退 `alt` / `title`，过滤「图片 / image / null」等占位词）；无内嵌图或纯图帖仍以底部九宫格展示全部图片；**图片加载支持 GIF / 动态 WebP 动图**（Coil 3 `coil-gif`：Android 9+ `AnimatedImageDecoder`、低版本 `GifDecoder`，在 `LittleBlackBoxApp` 全局注册）；楼层评论分页加载 + **评论区排序（热门 / 最新 / 最早）** + **只看楼主**；楼中楼预览可**展开全部回复并按游标加载更多**；点赞 / 收藏（**可选收藏夹，支持弹窗内新建**）/ 评论点赞（**发送 `support_type`：1 点赞、2 取消，可再次点击取消点赞**）/ 发表评论与回复（**无图时不发送 `imgs` 字段，避免服务端报「错误的图片链接」**）；**直接点击某条评论正文（或楼中楼）即可回复该评论**；自己的帖子可**编辑 / 删除**，自己的评论可**删除**（均有二次确认）；**视频帖支持应用内播放**（播放失败可跳浏览器）；分享面板支持**复制链接 / 系统分享 / 生成带二维码的分享海报**，链接统一为规范网页地址 `https://www.xiaoheihe.cn/app/bbs/link/{link_id}`（从接口 `share_url` 提取 hash `link_id`，不直接分享 api 域名，调起失败 toast 提示）；**图片全屏预览支持双击 / 双指缩放，放大后可单指拖动查看（底色与按钮跟随应用主题），右上角可保存图片到相册（Pictures/玩聚）**；**回复输入框弹出时内容区覆盖浅色遮罩，点击遮罩收起输入框**；评论右下角的回复按钮为纯图标（无文字）；加载 / 错误态也直接渲染在列表内（`LazyColumn` 常驻，进入页面即可滑动）；相关推荐 |
| 发布与编辑 | 发布图文帖子（标题、正文多行输入框初始至少 6 行、最多 9 张图片上传、最多 3 个社区；点击「选择社区」弹出可搜索的社区多选弹窗，已选社区以流式胶囊展示并可点 × 移除）；编辑已有帖子时回填原帖标题 / 正文 / 社区 / 已上传图片，可增删图片后保存 |
| 搜索 | **顶部为无返回箭头的全宽圆角搜索栏**（搜索栏底色 `surfaceContainerHigh`、16dp 圆角，左侧主题色搜索图标，有输入时右侧显示圆形一键清空，**图标槽已自行加内边距，放大镜与清空按钮不贴容器边缘**；无独立搜索按钮，输入法搜索键提交；占位词取接口 `default_q`，无则「搜索帖子、盒友、话题」）。发现页：**搜索历史**（圆角胶囊，**超过 6 条时默认只显示前 6 条，标题右侧显示「展开全部（N）/ 收起」切换**；标题右侧垃圾桶图标一键清空并复位折叠态，无单条删除）+ **搜索发现**（双列词条，标题右侧「刷新」重新拉取，工具类词条带小图标）+ **热榜分组标签**（胶囊标签栏 `AppTabRow`：黑盒热榜 / 热门游戏 / 黑盒热议 / 小程序）+ **榜单行**（彩色序号取接口 `index_color` 起始色、缺失时按 1 蓝 / 2 绿 / 3 橙 / 4+ 灰回退；36dp 缩略图按主题明暗选 `image/light` 或 `image/dark`，无图为灰底 `#` 占位；标题；右侧小标签「史低 / 热门」用接口渐变色，缺失按文字回退；小程序条目带 `desc` 副标题）；**输入联想（防抖 280ms，卡片化展示并高亮匹配关键词）**；提交后为分页搜索结果，结果类型用 `AppTabRow` 切换（综合 / 帖子 / 用户 / 话题，仅展示结果时出现）；热榜与搜索发现成功后缓存到本地，失败或离线回退上次缓存并标注 |
| 我的 | 登录资料卡片（等级、签名、关注/粉丝/发帖/**收藏**统计；点击头像进入个人主页，点击「关注」进入我的关注页，**点击「收藏」显示真实收藏数并进入收藏页**——总数优先取收藏夹接口顶层 `cy_fav_num`，无正数时按各收藏夹帖子数求和并跳过「全部」类伪收藏夹）；功能入口：**浏览历史（本机最近 30 条，可单条删除 / 一键清空）** / 发布帖子 / 消息中心 / 设置；**退出登录确认弹窗通过根 Scaffold 弹窗宿主渲染，不再被底部导航栏遮挡** |
| 浏览历史 | 接口不提供浏览历史，本机保存最近 **30** 条点开过的帖子（去重置顶，记录标题 / 作者 / 封面 / 浏览时间，展示相对时间）；点击重新打开帖子，单条可删除（×），右上角垃圾桶一键清空（二次确认）；持久化在 SharedPreferences（`xhh_browse`） |
| 用户主页 | 资料、勋章、关注 / 取关（取关二次确认）；**「动态」（`lastval` 游标分页）与「帖子」（`offset` 分页）双 Tab** 列表 |
| 热榜（主 Tab） | 社区话题热度榜（取 `/bbs/app/topic/categories` 的 `latest_hot_topics`，按热度值降序），顶栏随「显示顶栏」设置可折叠，点击话题进入话题详情 |
| 消息中心 | 评论回复 / 赞与收藏 / 关注 / @我的 四个 Tab（`/bbs/app/user/message`），条目含用户、正文、引用与关联帖子卡片，点击跳转帖子或用户主页 |
| 收藏夹 | 顶部为胶囊标签栏 `AppTabRow`：**内容**（全部收藏内容）/ **收藏夹**（收藏夹管理与新建、重命名入口）；内容以参考小黑盒样式的大卡片展示（作者行 + 等级、标题、摘要、图片拼图 / 视频封面、话题胶囊与日期、评论与点赞数，右上角「…」可取消收藏）；收藏帖子时可选择目标收藏夹并现场新建 |
| 我的关注 | 关注用户头像横排（按最近活跃排序）+ 聚合关注的人发布的动态流：按 `lastval` 游标并发拉取多用户动态、按 `linkid` 去重、按发布时间倒序，支持下拉刷新、触底加载与到底提示 |
| 登录 | 双 Tab：**手机验证码登录**（国家/地区区号选择、手机号 RSA 加密、图形倒计时重发、未注册手机号提示、错误 toast）与 **扫码登录**（`/account/get_qrcode_url/` 获取二维码，zxing 本地渲染 + 每 2 秒轮询 `/account/qr_state/`） |
| 设置 | **界面布局**：显示顶栏、显示底部导航栏、导航栏样式（图标和文字 / 仅图标 / 图标和选中文字，普通导航栏时显示）、显示导航角标、使用悬浮导航栏（关闭则为普通导航栏）、悬浮导航栏位置（居中 / 靠左 / 靠右）、显示悬浮工具栏（刷新信息流 / 我的关注 / 设置）、显示悬浮按钮及位置（靠左 / 居中 / 靠右）、显示 FPS 监视器；**外观**：主题模式（跟随系统 / 浅色 / 深色）；**阅读体验**：正文字号 14~26sp（默认 16）、行高 1.20~2.40 倍（默认 1.76）、段落间距 8~40dp（默认 20），**三个滑块上方有实时预览区**（按当前字号 / 行高 / 段间距渲染标题与两段示例文字），右上角「一键重置」恢复默认 16 / 1.76 / 20（已是默认值时置灰不可点）；滑块带刻度点，拖动松手即保存并即时作用于帖子正文（全局字体未实现，见已知限制）；**账号**：登录 / 切换账号、清除本地登录信息；**关于**：版本与免责声明 |

> 信息流卡片、帖子标题与正文、评论、消息中心、搜索结果与用户签名统一由 `EmojiText` 渲染小黑盒表情包：启动后拉取 `/bbs/app/api/emojis/list` 并建立表情查表（`[cube_xxx]` 归一化为 `[xxx]`、分组前缀、图片名等多类别名），`type == 2` 的大号表情按约 2.2 倍字号放大显示；接口失败或未命中时回退为纯文字（`[cube_xxx]` 显示为 `[xxx]`）。
>
> 网络层对 GET 请求响应做磁盘缓存（`ResponseCache`）：只缓存 `status == ok` 的响应，7 天过期、最多保留 300 个文件（按最近使用裁剪），缓存键为「路径 + 排序后的参数 + 当前账号 heyboxId」；请求优先走网络，失败（离线 / 超时等）时回退到最近一次缓存，写操作不缓存、也不回退缓存。登录 Cookie 使用 Android Keystore 的 AES-256-GCM 加密后写入 SharedPreferences（`SecretBox`，密文带 `enc1:` 前缀），旧版明文 Cookie 在启动时自动加密迁移，解密失败的脏数据会被清除。

## 技术栈

- Kotlin 2.5.0 / AGP 9.5.3 / Gradle 9.9.4，`compileSdk 37`（minor 2）、`minSdk 24`
- Compose Multiplatform 1.13.0
- [miuix](https://github.com/compose-miuix-ui/miuix) `0.9.5-rc06`：`miuix-ui`、`miuix-preference`、`miuix-icons-symbol`
- OkHttp 5 + kotlinx-serialization-json（网络与解析，手写解析层，不依赖业务 SDK）
- Coil 3（图片加载，含 `coil-gif`：Android 9+ 使用系统 `AnimatedImageDecoder`、低版本回退 `GifDecoder`，支持 GIF / 动态 WebP 动图）、zxing core（二维码生成）、Haze 2.3.0（`dev.chrisbanes.haze:haze` + `haze-blur`，导航栏背景模糊）
- 状态管理不依赖 ViewModel：`PagedList` 分页状态机 + Compose 状态提升；导航为自实现的轻量回退栈（`rememberSaveable` 保存），切换动画由 `NavTransitions`（`pushCount` / 正在退出的页面）驱动
- 凭据保护：Android Keystore AES-256-GCM；离线回退：GET 响应磁盘缓存；CI：GitHub Actions（`.github/workflows/ci.yml`，单测 + Debug 构建）

### 用到的 miuix 组件

`MiuixTheme`（`lightColorScheme` / `darkColorScheme`）、`Scaffold`、`TopAppBar` / `SmallTopAppBar`、`NavigationBar` / `NavigationBarItem`（`NavigationBarDisplayMode.IconAndText`）、`FloatingNavigationBar`、`FloatingToolbar`、`FloatingActionButton`、`BadgedBox` / `Badge`、`TabRow`（**全应用标签栏统一封装为 `AppTabRow`**——基于 miuix `TabRow` / `TabRowDefaults.tabRowColors` 的圆角胶囊样式，带投影、选中加粗深色、未选中半透明灰，视觉对齐底部悬浮导航栏；用于帖子详情、搜索结果类型、热榜分组、收藏页、登录、消息中心、话题详情、用户主页）、`Card`、`Button` / `TextButton`（**统一封装为 `PrimaryButton` / `ActionTextButton`**，固定圆角、最小高度、加粗文字与主 / 次配色，全项目业务页不再直接调用 `Button` / `TextButton`）/ `IconButton`、`TextField`（`TextFieldState` 新重载 + `InputTransformation` 长度限制；图标槽本身无内边距，搜索页与发布页的放大镜 / 清空图标均自行加 padding）、`OverlayDialog`、`SwitchPreference` / `OverlayDropdownPreference` / `ArrowPreference`、`VerticalScrollBar`（`ExperimentalScrollBarApi`）、`SmallTitle`、`HorizontalDivider`、`InfiniteProgressIndicator`、`MiuixIcons.Symbol.*` 符号图标等。

> 下拉刷新与顶栏滚动收起为自研实现（`PullRefresh` / `HeaderHide`）：miuix `PullToRefresh` 在刷新态会吞掉列表滚动导致页面卡住，`MiuixScrollBehavior` 也会与嵌套滚动冲突，因此均已移除，改用只观察/只在下拉手势消费滚动的 `NestedScrollConnection`。底部导航栏直接使用 miuix `NavigationBar` / `FloatingNavigationBar`。

> miuix `0.9.5-rc06` 的 `NavigationBar` / `FloatingNavigationBar` 只有纯色背景（`surfaceContainer` + 阴影），**本身不含模糊效果**；这里把导航栏背景设为透明、内容层铺到导航栏下方并挂 `Modifier.hazeSource`，导航栏节点挂 `Modifier.hazeBlur` 做背景模糊 + 主题容器色半透明着色（`HazeBlurStyle` 的 `colorEffects` 用 `HazeColorEffect.tint`，低版本 `fallbackColorEffect` 为高不透明度 tint）。悬浮导航栏的模糊层是矩形绘制，先按胶囊圆角 `clip` 再叠模糊。

## 项目结构

```
app/src/main/java/com/littleblackbox/app/
├── LittleBlackBoxApp.kt        # Application，初始化全局依赖
├── MainActivity.kt             # 单 Activity 入口（edge-to-edge）
├── data/
│   ├── XhhSigner.kt            # hkey / _rnd 签名算法（纯 Kotlin）
│   ├── XhhRsa.kt               # 手机号 RSA/ECB/PKCS1Padding 加密（公钥与登录页 JS 一致）
│   ├── XhhClient.kt            # OkHttp 客户端：公共参数、Cookie、签名重试、状态码解包
│   ├── XhhRepository.kt        # 所有接口封装（读接口 + 写操作）
│   ├── XhhModels.kt            # 数据模型
│   ├── XhhParsers.kt           # 响应解析（兼容多种字段形态）
│   ├── PublishForms.kt         # 发帖 / 编辑表单与图片上传表单
│   ├── SessionStore.kt         # Cookie（Keystore 加密）/ 账号资料 / 主题 / 设备标识 本地存储
│   ├── SecretBox.kt            # Cookie 凭据加密（Android Keystore AES-256-GCM，密文 enc1: 前缀）
│   ├── ResponseCache.kt        # GET 响应磁盘缓存（7 天过期 / 300 个上限 / LRU 裁剪）
│   ├── UiSettingsStore.kt      # 界面布局偏好（顶栏 / 底栏 / 悬浮组件 / FPS）本地存储
│   ├── Emoji.kt                # 表情包模型、接口解析、查表构建、文本切分与进程内缓存
│   ├── SearchHistoryStore.kt   # 搜索历史 + 搜索热榜（图文条目）/ 搜索发现 本地缓存
│   ├── BrowseHistoryStore.kt   # 本机浏览历史（最近 30 条，去重置顶）
│   ├── ImageSaver.kt           # 保存图片到系统相册（MediaStore / 旧版公共目录 + 媒体扫描）
│   ├── JsonExt.kt              # JSON 扩展工具
│   └── Graph.kt                # 全局依赖容器
└── ui/
    ├── AppRoot.kt              # 根界面：四个主 Tab（AnimatedContent 切换动画）+ 二级页栈（保活，入栈/返回动画）+
    │                           # 平行窗口双栏（折叠屏/平板横屏）+ 底部导航栏磨砂模糊 + 返回键处理 + FPS 监视器
    ├── Screen.kt               # 二级页面定义与导航器（clearStackOnPush 清栈入栈）+ 切换动画共享状态 NavTransitions
    ├── PagedList.kt            # 通用分页状态机
    ├── LoadState.kt            # 一次性加载状态
    ├── theme/AppTheme.kt       # miuix 主题（浅色/深色/跟随系统）
    ├── components/             # 通用组件：AppTabRow（胶囊标签栏，基于 miuix TabRow，视觉对齐底部悬浮导航栏）、EmojiText、PullRefresh（自研下拉刷新）、FavPostCard（收藏内容大卡片与图片拼图）、
    │                           # HeaderHide（顶栏滚动收起 + collapsibleSection 区块收起）、Skeleton（扫光骨架屏：分类行 / 信息流卡片 / 列表）、
    │                           # FeedCard、PagedFeedList、封面图、头像、等级徽标、二维码、
    │                           # 图片全屏预览（双击 / 双指缩放 / 放大拖动 / 保存到相册）、视频播放覆盖层（VideoPlayer）、分享海报绘制（SharePoster）、
    │                           # TextInputs（TextFieldState 输入长度 / 行数限制）
    └── pages/                  # Home / AllCategories / TopicDetail / PostDetail（拆分为 PostDetailPage 主页面、
                                # PostDetailComments 评论与楼层 / PostDetailBottomBar 底部操作栏）/ Publish / Search /
                                # Profile / Following / UserProfile / Login / Settings / FavPages /
                                # MessagesPage / HotPage / HistoryPage
```

## 下载安装

前往 [Releases](https://github.com/lishuocoder/WanJu/releases) 下载最新版 `WanJu-v1.0.0.apk`（已签名，约 15 MB），支持 Android 7.0（API 24）及以上设备；也可以下载源码后按下文自行构建。

## 构建

环境要求：JDK 17+、Android SDK（platform `android-37.2` 或更新、build-tools `37.0.0`）、Gradle 9.9.4。

1. 在项目根目录创建 `local.properties` 指向本机 Android SDK（该文件已被 `.gitignore` 忽略，不会入库）：
   ```properties
   sdk.dir=D\:\\AndroidSdk
   ```
2. 构建 Debug 包：
   ```bash
   ./gradlew :app:assembleDebug
   # 或已安装 Gradle 9.9.4 时：
   gradle :app:assembleDebug
   ```
3. 运行单元测试（`hkey` / `_rnd` 签名向量 `XhhSignerTest` 6 个、COS 签名 `XhhCosSignerTest` 1 个、响应解析与图片格式识别 `XhhParsersTest` 36 个（含搜索热榜图文条目 / 搜索发现 / 收藏总数 `cy_fav_num` 优先与回退 / 收藏夹 `has_next` 分页 / 正文内嵌 `<img>` 与图下说明解析）、评论发表与点赞表单 `XhhCommentFormTest` 5 个（无图不传 `imgs`、多图 `;` 连接、点赞 `support_type` 1 点赞 / 2 取消）、表情解析与切分 `EmojiTest` 11 个、回退栈编解码 `ScreenEncodingTest` 4 个、导航器与切换动画状态 `AppNavigatorTest` 13 个、GET 响应缓存 `ResponseCacheTest` 4 个、浏览历史合并去重 `BrowseHistoryTest` 3 个、分享链接 `PostShareUrlTest` 2 个（api 域名 share_url 提取 hash `link_id` / 回退数字 id），共 85 个用例）：
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Debug 产物位于 `app/build/outputs/apk/debug/app-debug.apk`（约 15 MB）。
5. 构建已签名的 Release 包：在项目根目录创建 `keystore.properties`（已被 `.gitignore` 忽略，**密钥与密码不要提交到仓库**）：
   ```properties
   storeFile=keystore/wanju-release.jks
   storePassword=<你的密钥库密码>
   keyAlias=wanju
   keyPassword=<你的密钥密码>
   ```
   然后执行 `./gradlew :app:assembleRelease`，产物位于 `app/build/outputs/apk/release/app-release.apk`。没有 `keystore.properties` 时仍可构建，但产物为未签名的 `app-release-unsigned.apk`（无法直接安装）。
6. 持续集成：`.github/workflows/ci.yml` 在 push 到 `main` / `master` 及 Pull Request 时，用 JDK 17 + Android SDK（`platforms;android-37.2`、`build-tools;37.0.0`）执行 `./gradlew :app:testDebugUnitTest :app:assembleDebug` 并上传单测报告。

> `gradlew` 默认从 `services.gradle.org` 下载 Gradle 9.9.4；网络受限时可直接用本机已安装的 Gradle 9.9.4 执行 `gradle :app:assembleDebug`，并设置 `JAVA_HOME` 指向 JDK 17+。

## 小黑盒接口与签名说明（仅供学习）

请求基址 `https://api.xiaoheihe.cn`，所有接口带公共查询参数（`os_type=web`、`app=web`、`version=999.0.4`、`device_id`、`_time`、`nonce`、`hkey` 等），登录后附加 `heybox_id`。
签名 `hkey` 由「路径 + 时间戳 + nonce」经字符表替换、交错混合、MD5、GF(2^8) 加权运算生成；评论创建接口另需 `_rnd`（HMAC-SHA256）。具体实现见 `data/XhhSigner.kt`。服务端对时间戳有 ±1 秒容忍，客户端在疑似签名错误时会用 `1 - offset` 自动重试一次。

认证依赖 Cookie：登录成功后服务端下发 `pkey`，客户端写入 `pkey` / `user_pkey` / `heybox_id` / `user_heybox_id`（验证码登录还会写 `nickname` / `avatar`），全部保存在本机 SharedPreferences，并用 Android Keystore 的 AES-256-GCM 加密（`enc1:` 前缀）；旧版明文会在启动时自动加密迁移。

**手机验证码登录**（与网页端登录页 JS 逐段核对）：

1. `POST /account/get_login_code/`：表单体 `phone_num = Base64(RSA/ECB/PKCS1Padding(区号 + 手机号))`，无查询参数；成功返回 `remain_time`（重发倒计时秒数）、`not_register`（是否未注册）。
2. `POST /account/login_code/?code=xxxxxx`：**查询参数 `code`，表单体 `phone_num`（同样 RSA 加密）**；成功条件为 `profile.heybox_id || account_detail.userid` 且 `pkey` 非空；`need_google_check` 表示该账号需要谷歌验证，不支持验证码登录。
3. 资料取值与 JS 一致：昵称优先 `profile.nickname` 再 `account_detail.username`，头像优先 `profile.avatar` 再 `account_detail.avatar / avartar`。

| 接口 | 登录 | 用途 |
| --- | --- | --- |
| `/bbs/app/feeds` | 否 | 首页推荐流（非确定性） |
| `/bbs/app/topic/categories` | 否 | 社区分类（首页分类行 + 全部分类页） |
| `/bbs/app/topic/feeds`、`/bbs/app/topic/feeds/news` | 否 | 话题帖子 / 话题头条 |
| `/bbs/app/api/general/search/v1`、`/bbs/app/api/search/found` | 否 | 搜索 / 搜索发现（`search_found.list[]`：`name`、`icon_url`、`report_extra.welcome_page_item_type`） |
| `/bbs/app/profile/user/profile` | 否 | 用户资料 |
| `/bbs/app/link/related/recommend_web` | 否 | 相关推荐 |
| `/account/get_login_code/` | — | 发送手机验证码（表单体 `phone_num` 为 RSA 密文） |
| `/account/login_code/` | — | 验证码登录（查询参数 `code` + 表单体 `phone_num`） |
| `/account/get_qrcode_url/`、`/account/qr_state/` | — | 扫码登录 |
| `/bbs/app/profile/following/list` | 是 | 关注列表：数据直接在顶层 `follow_list` / `follow_cnt`，**没有 `result` 包装**；`offset/limit` 参数被忽略，一次返回全量 |
| `/bbs/app/profile/events` | 是 | 用户动态：`list_type=moment`、`userid`、`dw=628`、`lastval` 游标（`秒.毫秒` 字符串）；`result.moments[]` 条目自带 `user` 字段，`result.user` 仅含 `post_article_count` |
| `/bbs/app/link/tree` | **是** | 帖子详情与楼层（匿名会触发 `show_captcha`） |
| `/account/restore_login`、`/account/logout` | 是 | 会话恢复 / 退出 |
| `/bbs/app/profile/fav/folders`、`/bbs/app/profile/fav/folder/v2/links`、`/bbs/app/profile/fav/folder/add` | 是 | 收藏夹列表（总数优先取顶层 `cy_fav_num`，无正数时按各收藏夹 `link_num` 求和并跳过「全部」伪收藏夹）/ 收藏夹内帖子（新版分页字段 `has_next`，同时兼容 `has_more` / `no_more`）/ 新建与重命名收藏夹（带 `folder_id`） |
| `/bbs/app/profile/award/link`、`/bbs/app/link/favour`、`/bbs/app/comment/support`、`/bbs/app/comment/create` | 是 | 点赞、收藏、评论点赞 / 取消（`comment_id`、可选 `link_id`、`support_type`：1 点赞 / 2 取消）、发表评论（无图不传 `imgs`，多图 `;` 连接；部分账号会被服务端提示「你的账号无法使用该功能…」，属账号级限制） |
| `/bbs/app/api/link/post`、`/bbs/app/link/edit/info`、`/bbs/app/link/delete`、`/bbs/app/comment/delete` | 是 | 发帖 / 编辑回填 / 编辑提交（`edit=1` + `link_id`）/ 删帖 / 删评论 |
| `/bbs/app/profile/follow/user`、`/bbs/app/profile/follow/user/cancel` | 是 | 关注 / 取关用户 |
| `/bbs/app/profile/user/link/list_v2` | 是（匿名可能触发验证码） | 用户主页投稿列表（`offset/limit`） |
| `/bbs/app/comment/sub/comments` | 是 | 楼中楼子评论（`root_comment_id` + `lastval/offset`） |
| `/bbs/app/user/message` | 是 | 消息中心（`list_type=0/1`、`message_type=4/16`） |
| `/bbs/app/topic/categories` 的 `latest_hot_topics` | 否 | 热榜（按 `hot.raw_hot_value` 降序） |
| `/bbs/app/api/search/welcome_page/v2`、`/bbs/app/api/search/suggestion/v2` | 否 | 搜索热榜 / 欢迎页（`Lists[]` 分组：`head_text`、`tab_type` = fusion / gamev2 / news / miniapp、`is_hot`；条目 `text`、`image { style, image }`（`image` 为普通 URL 或 `{"light","dark"}` JSON 字符串，`style == 1` 为方形图标）、`right_tag { text, background_color }`、`index_color`、`desc`、`report`；`default_q` 为默认搜索词）与输入联想词 |
| `/bbs/app/api/emojis/list` | 否 | 小黑盒表情包列表（cube / heygirl / grandemoji / bigemoji） |

响应 HTTP 状态码恒为 200，业务状态看响应体 `status`：`ok` / `failed` / `login` / `show_captcha` / `lack_token`。

## 已知限制

- 帖子详情接口匿名访问会被风控要求登录（`show_captcha`），因此未登录时只能浏览信息流，点开帖子会引导去登录（验证码或扫码）；
- 手机验证码登录的接口地址、参数位置（`code` 在查询串、`phone_num` 在表单体）与 RSA 公钥均按网页端登录页 JS 逐段核对，但**未用真实手机号实际收发短信验证**；`need_google_check` 账号（需谷歌验证）不支持验证码登录，请改用扫码；
- 我的关注页会为每个关注用户各请求一次动态接口（每轮最多 10 个请求、并发 4 个），关注人数很多时首屏加载需要多轮触底加载；若某用户动态缺作者资料，会用关注列表中的资料补齐；
- 关注列表接口忽略 `offset/limit`，一次返回全量；`profile/events` 的 `result.user` 不含用户资料（实测仅 `post_article_count`）；
- **收藏夹接口不提供删除收藏夹**（相关路径 404），因此只支持新建 / 重命名 / 查看，删除请到官方 App；**话题不支持关注 / 取关**（同样无公开接口），话题详情仅提供浏览与进入；
- 视频帖使用系统 `VideoView` 在应用内播放，能否播放取决于服务端视频编码与机型解码能力，失败时会显示错误码并提供「用浏览器打开」；视频暂时无法全屏横屏播放；
- 删评论接口 `POST /bbs/app/comment/delete` 仅见接口文档、网页端未引用，**未实测**，失败会 toast 提示；
- 消息中心各字段按网页端 JS 推断（评论回复 / 赞与收藏 / 关注 / @我的 四个 Tab），**未在真实登录态下逐条核对**；用户主页「动态」与「帖子」列表匿名访问可能触发验证码（`show_captcha`），页面内提供去登录与重试；
- 热榜取社区目录的 `latest_hot_topics` 按热度值降序，是**话题热度榜**而非帖子热榜，也没有单独的榜单分类页；
- 收藏夹内容与用户投稿列表的返回字段做了多字段兼容，如服务端调整可能需要适配；搜索发现接口失败时展示上次缓存并标注「缓存」；
- 写操作接口（点赞/收藏/评论/发帖/编辑/删帖/删评/关注/新建收藏夹）与登录接口按网页端实参实现，**未在真机上做完整回归验证**（构建环境中的模拟器无法上线），如遇失败会给出提示；
- 图片预览：双击在 1× 与 2.5× 间切换，双指捏合最大 5×；**放大状态下会暂停左右滑动翻页**（缩回 1× 后恢复，双击或手动捏合缩回均可），放大后的拖动范围按屏幕尺寸比例估算限位，未按图片实际宽高比精细适配；返回键与右上角按钮始终可关闭预览；预览底色、关闭按钮与页码配色跟随主题；
- 帖子详情「只看楼主」按楼层主评论的作者 `userId` 过滤，展开的楼中楼回复仍完整展示（不按作者二次过滤）；
- GET 响应缓存在请求失败时回退，不区分接口新鲜度（最长 7 天），写操作不缓存也不回退；缓存读写、Cookie 加密与明文迁移、回退栈恢复、`TextFieldState` 新输入框、图片查看器主题底色与无障碍描述（头像 / 封面 / 九宫格 / 勋章）均只经过编译、单测与代码走查，**未在真机上实测**；
- 推荐流为非确定性接口，下拉刷新后内容会变化属正常现象；
- 表情包查表按网页端规则做了多键兼容（`[cube_xxx]`、`[xxx]`、`分组_code`、图片名等），但表情接口字段与图片域名（`imgheybox.max-c.com` / `cdn.max-c.com`）**未在真机上逐一核对**；未命中或接口失败时回退为纯文字，不会崩溃；
- 自研下拉刷新与顶栏状态栏遮罩已通过编译与单测（状态机 / 解析层），**交互体验（下拉回弹、悬浮模式位置）未在真机上实测**；
- 二级页面覆盖层曾因在 `pointerInput` 中消费全部触摸事件，导致子级滚动组件（帖子详情等列表）在慢速起手时被判「手势被他人消费」而滑不动；现已改为只占位、不消费事件（防止触摸穿透到下层 Tab）。该修复依据 Compose 1.13 手势分发源码分析，**未在真机上实测**；
- 首页悬浮工具栏 / 悬浮按钮 / 导航角标 / FPS 监视器默认关闭，需在「我的 → 设置 → 界面布局」中手动开启；其中导航角标目前仅加在「首页」标签上；
- 图片保存到相册：Android 10+ 通过 MediaStore 写入 `Pictures/玩聚`（无需权限），Android 9 及以下写公共 `Pictures/玩聚` 目录并申请 `WRITE_EXTERNAL_STORAGE`（Manifest 已限制 `maxSdkVersion=28`）；**未在真机上实测保存结果与相册可见性**；
- 全局弹窗宿主：`AppRoot` 最外层放了一个无栏 `Scaffold`，miuix `OverlayDialog` 默认 `renderInRootScaffold = true` 会统一渲染到这一层，因此各页弹窗（包括退出登录、免责声明、文章页菜单 / 收藏夹 / 删除确认等）都盖在主 Tab 底部导航栏与二级页覆盖层之上，不再出现弹窗被遮挡或点击无反应；弹窗宿主依赖 miuix 默认行为，**未在真机上逐一核对每个弹窗**；
- 本轮排查并统一了主操作按钮配色（评论发送、搜索、发帖发送、登录、未登录引导等）：miuix `Button` 改用 `ButtonDefaults.buttonColorsPrimary()` 并去掉显式白色文字，避免主题色变化时文字与底色对比度不足；**实际对比度观感未在真机上核对**；
- 收藏页按参考图改版时做了两处取舍：右上角为「刷新」按钮（收藏接口无关键字搜索能力，未放搜索图标）；「我的」页统计项标签统一为两字「收藏」（与关注 / 粉丝 / 发帖对齐）；收藏总数**无独立计数接口**：优先取 `/bbs/app/profile/fav/folders` 顶层 `total` / `total_num` / `link_num` / `fav_num` / `count` / `num` 字段，都没有时按各收藏夹的 `link_num` / `count` / `total` 求和并跳过名称为「全部 / 全部收藏 / 全部收藏夹 / 所有收藏 / 全部内容」的伪收藏夹；若接口两处都不给数量则仍会显示 0，实际登录态的数值**未在真机上核对**；
- 阅读排版设置（字号 14~26sp / 行高 1.20~2.40× / 段间距 8~40dp）作用于帖子正文的段落、引用、标题、列表与纯文本块，**不改评论、标题栏与其它页面**；参考图里的「全局字体」需要打包字体资源，**未实现**；三个滑块带刻度点，松手时保存并实时生效，**未在真机上实测观感**；
- 浏览历史仅保存在本机（SharedPreferences `xhh_browse`，最近 30 条，去重置顶）：接口不提供浏览历史所以换设备 / 清数据不会同步，且只在帖子详情成功加载后写入；**未在真机上实测记录与列表展示**；
- 搜索页按参考图改版后的取舍与限制：搜索页是主 Tab 根页面，返回箭头在「有输入或正在看结果」时清空回到发现页，否则回退二级页或切回首页 Tab；搜索框无独立搜索按钮，靠输入法搜索键提交；热榜条目点击统一按条目文字发起搜索（游戏 / 新闻 / 小程序暂无对应落地页，接口 `report` 字段只解析保留）；序号颜色用接口 `index_color` 的起始色（接口给的是渐变色，未做文字渐变），缺失时回退 1 蓝 / 2 绿 / 3 橙 / 4+ 灰；条目缩略图按当前主题底色亮度选浅色图或深色图（`{"light","dark"}` 形式仅在接口以 JSON 字符串给出时生效）；标签底色优先接口渐变色，缺失时按「史低 / 热门」回退固定色；**新版搜索页与真实接口数据的渲染效果未在真机上实测**；
- 骨架屏（`Skeleton.kt`，1.2s 线性扫光）只在首屏「加载中且列表为空」时显示：已接入 `PagedFeedList`（首页信息流 / 话题页 / 收藏内容等）、首页分类行、热榜页、搜索结果页，以及搜索发现 / 热榜加载占位；下拉刷新与加载更多保留旧数据、不显示骨架；其它二级页仍用原有加载态；**扫光速度与配色未在真机上核对**；
- 帖子详情「正文 | 评论」切换：顶栏胶囊标签 `AppTabRow` + `HorizontalPager` 左右滑动（顶栏选中态随翻页同步，点击标签 `animateScrollToPage` 平滑滚动）；正文页滑到底部仍会自动进入评论区；图片横向预览等横向手势区域可能优先消费滑动；**左右滑动与胶囊标签已真机验证**；
- 发帖页改版（社区流式胶囊 + 正文多行输入）、收藏页新样式与搜索页旧版改版只经过编译、单测与代码走查，**未在真机上实测视觉效果与交互**；
- 二级页面栈保活：回退栈内所有页面都保留在组合中，非栈顶页面用 `drawWithContent { }`（不绘制）与 `clearAndSetSemantics { }`（无障碍隐藏）隐藏，因此从帖子 → 话题 → 用户这类深层跳转时多层页面同时在内存中，内存占用会高于只组合栈顶的方式；返回不刷新、滚动位置保留等表现**未在真机上实测**；
- 平行窗口：判定条件为 `smallestScreenWidthDp >= 580 && screenWidthDp > screenHeightDp`（手机横屏最短边 360~430dp 不触发；折叠屏展开横屏 / 平板横屏触发，合盖外屏不触发），左栏宽度为「窗口宽度 × 40%」并限制在 320~420dp；左侧列表使用 `clearStackOnPush` 导航器，点选新内容会清空右侧已有层级直接展示新内容，右侧详情内跳转仍按正常回退栈逐级返回；`MainActivity` 的 `configChanges` 已补 `smallestScreenSize`，折叠 / 展开时尽量不重建 Activity；**双栏布局、占位空态、折叠展开切换均未在折叠屏 / 平板上实测**；
- 帖子正文 HTML 只解析常见块级 / 内联标签（`blockquote`、`h1`~`h6`、`p`、`div`、`ol` / `ul` / `li`、`br`、`hr`、`b` / `strong`、`img`）：段落内混合样式（局部加粗 / 链接 / 颜色 / 字号）与表格、iframe、视频嵌入等会被抹平或忽略；**`<img>` 已按原 HTML 顺序插入正文块实现图文混排（`src` 优先 `data-original` → `data-src` → `src`，圆角自适应宽高比），下方展示 `data-description` / `alt` / `title` 说明**；无内嵌图的纯图帖仍走底部九宫格兜底；新版组件化文章（`use_concept_type` 的 `content` 组件树）暂未解析；**内嵌图与说明在真机上的显示效果尚未用含图文章逐条核对（解析逻辑已有单测覆盖）**；
- 首页悬浮刷新按钮：仅当「显示悬浮按钮」开启时存在，累计向下滚动距离达到列表视口高度 2 倍后淡入出现，滚回顶部（含上滑回滚使累计距离低于阈值）自动隐藏；点击刷新按钮（含悬浮工具栏里的刷新）都会重置累计距离并滚回列表顶部；「两屏」阈值按列表视口高度估算、淡入淡出动画**未在真机上实测**；隐藏的仅是悬浮按钮（FAB），设置里开启「悬浮工具栏」时工具栏内的刷新图标作为工具栏常驻动作不随滚动隐藏；
- 页面切换动画：主 Tab 切换用 `AnimatedContent`（按 Tab 序号方向水平平移 1/4 页宽 + 淡入淡出，260 ms）；二级页入栈 / replace 新栈顶从右侧滑入 + 淡入（300 ms），pop 时被弹出页面复用原槽位（保留页内状态）向右滑出 + 淡出（260 ms）后再从组合移除；从保存状态恢复（`pushCount == 0`）或折叠 / 展开切换布局重建页面时不重播入场动画；动画状态在共享的 `NavTransitions` 中，不进入 `ScreenStackSaver`；**动画观感、时长与缓动未在真机上实测**；
- 导航栏模糊：由 Haze 2.3.0 实现（新增第三方依赖），Android 12+ 为 `RenderEffect` 真实背景模糊（模糊半径 24dp，叠主题 `surfaceContainer` 半透明着色，悬浮胶囊先按圆角裁剪再模糊），Android 11 及以下退化为高不透明度主题色（深色 94% / 浅色 90%）；普通导航栏模式为了让模糊透出滚动内容，内容层会延伸到底部导航栏下方并按导航栏实测高度在底部留白（`LocalBottomContentInset` 改为两种导航栏都生效，各列表 / 滚动页均已按此留白）；**模糊效果、性能表现与低版本降级观感均未在真机上实测**；
- 第十五轮改造（全应用标签统一 miuix `TabRow`、搜索页去掉返回箭头并改为圆角搜索栏、搜索历史超过 6 条可折叠 / 展开全部、阅读体验实时预览与一键重置、全局统一 `PrimaryButton` / `ActionTextButton` 按钮）初版只经过编译、单测与代码走查，后续已在真机核对搜索页、标签栏与主按钮观感；
- 第十六轮改造（正文内嵌图片按原文位置显示并带图下说明、GIF / 动态 WebP 动图、正文与评论 `HorizontalPager` 左右滑动切换、分享链接统一为规范网页链接 `https://www.xiaoheihe.cn/app/bbs/link/{link_id}`、搜索 / 社区搜索框图标内边距、全应用标签栏 `AppTabRow` 胶囊样式、悬浮底栏底部渐变遮罩、评论点赞 `support_type`）：其中左右滑动切换、`AppTabRow` 胶囊标签、输入框内边距、底部渐变遮罩与分享面板弹出均**已真机验证**；内嵌图文章与 GIF 动图因未找到含对应内容的测试帖，仅完成解析单测与代码走查，**未在真机上逐项核对**；分享链接的新格式需重新分享后生效（旧版本无法远程更新）；
- 评论点赞：发送 `comment_id`、可选 `link_id` 与 `support_type`（1 点赞 / 2 取消），支持再次点击取消点赞；发表评论无图时不发送 `imgs` 字段，带图时用 `;` 连接并过滤空白项；**实测部分账号发表评论会被服务端直接拒绝「你的账号无法使用该功能，请前往官方 APP…」，网页端同样受限，属账号级风控限制，客户端无法绕过**；
- 收藏总数优先取 `/bbs/app/profile/fav/folders` 顶层 `cy_fav_num`，为 0 或缺失时回退到各收藏夹数量求和；**真实账号返回的 `cy_fav_num` 数值与「我的」页是否不再显示 0 未在真机上核对**；
- 阅读体验的实时预览只模拟正文排版（标题 + 两段示例文字），与真实帖子正文的细节（表情、图片、引用等）可能略有差异；「一键重置」恢复默认 16sp / 1.76× / 20dp，已是默认值时置灰不可点，**观感未在真机核对**。

## 免责声明

本项目仅用于学习 Compose / miuix 与网络协议分析，不提供任何内容存储或分发服务。请遵守小黑盒平台用户协议与相关法律法规，不要高频请求或滥用接口。因使用本项目产生的一切后果由使用者自行承担。
