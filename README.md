# 玩聚（第三方小黑盒社区客户端）

[![GitHub release](https://img.shields.io/github/v/release/lishuocoder/WanJu)](https://github.com/lishuocoder/WanJu/releases) [![Android CI](https://github.com/lishuocoder/WanJu/actions/workflows/ci.yml/badge.svg)](https://github.com/lishuocoder/WanJu/actions/workflows/ci.yml)

基于 [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) 实现的小黑盒网页端第三方 Android 社区客户端，应用名为「玩聚」。
应用图标为暖米白底 + 墨色对话气泡 + 琥珀播放三角，设计源文件见 `design/app-icon/icon.svg`。
界面全部使用 miuix（HyperOS / MIUI 风格 Compose Multiplatform 组件库），数据来自小黑盒网页端公开接口 `https://api.xiaoheihe.cn`。

- 仓库地址：<https://github.com/lishuocoder/WanJu>
- 最新安装包：[Releases](https://github.com/lishuocoder/WanJu/releases)（`WanJu-v1.2.1.apk`，Android 7.0+）
- 更新日志：[CHANGELOG.md](CHANGELOG.md)

> ⚠️ 本项目为**非官方**的个人学习项目，与小黑盒官方没有任何关联。所有内容版权归原作者与平台所有，请勿用于商业用途。

## 界面预览

以下截图来自真机（浅色主题，默认悬浮胶囊底栏；瀑布流包含手机端双列与平板横屏平行窗口两种形态）：

| 首页（列表） | 手机端 · 瀑布流 | 热榜 · 帖子榜 |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" width="240" alt="首页列表" /> | <img src="docs/screenshots/home_waterfall.png" width="240" alt="手机端瀑布流" /> | <img src="docs/screenshots/hot_posts.png" width="240" alt="热榜 · 帖子榜" /> |
| **热榜 · 板块榜** | **搜索** | **帖子详情** |
| <img src="docs/screenshots/hot.png" width="240" alt="热榜 · 板块榜" /> | <img src="docs/screenshots/search.png" width="240" alt="搜索" /> | <img src="docs/screenshots/detail.png" width="240" alt="帖子详情" /> |
| **评论** | **游戏库 · 心愿单** | **我的** |
| <img src="docs/screenshots/comments.png" width="240" alt="评论" /> | <img src="docs/screenshots/wishlist.png" width="240" alt="游戏库 · 心愿单" /> | <img src="docs/screenshots/profile.png" width="240" alt="我的" /> |
| **关于玩聚** | | |
| <img src="docs/screenshots/about.png" width="240" alt="关于玩聚" /> | | |
| **平板端 · 瀑布流（平行窗口）** | | |
| <img src="docs/screenshots/foldable.png" width="480" alt="平板端瀑布流（平行窗口）" /> | | |

## 功能

底部四个主 Tab：**首页 / 热榜 / 搜索 / 我的**，切换时新页面按 Tab 顺序方向性滑动 + 淡入淡出；二级页面以覆盖层形式压在栈顶（入栈自右滑入、返回向右滑出），回退栈内的页面全部保留在组合中（仅栈顶可见可交互），**返回上一页不会重建刷新**；回退栈用 `rememberSaveable` 保存，进程被系统回收后重建仍能恢复原页面栈。**全应用标签栏统一为胶囊分组样式 `AppTabRow`**（基于 miuix `TabRow`，圆角胶囊 + 投影，选中加粗深色 / 未选中半透明灰，视觉对齐底部悬浮导航栏）。底部导航栏支持**四种样式**（「设置 → 界面布局 → 底栏样式」切换）：**经典**（整条贴底）、**悬浮**（胶囊形浮在底部，默认样式，可切换靠左 / 居中 / 靠右）、**OS4 玻璃**（miuix 玻璃材质迷你胶囊）与**液体玻璃**（带折射模糊与重力高光的液态玻璃胶囊，可在底栏上左右滑动直接切换页面）；后三种悬浮样式背后能实时模糊 / 折射透出滚动内容（`miuix-blur` 实时采样内容层，Android 13 以下自动降级为不透明容器色）；**底栏排序**：设置里「底栏排序」可按住手柄上下拖动调整 首页 / 热榜 / 搜索 / 我的 的位置，松手自动保存，调整后当前页面不跳变、Tab 切换方向也按新顺序走；**点开列表卡片「一镜到底」**：单栏模式下点击帖子卡片（列表与瀑布流都支持）时，详情页先以卡片的底色对齐被点卡片的位置，再从该矩形（16dp 圆角）展开到全屏，展开过程中正文随后淡入、底色平滑过渡到页面底色；返回时正文先淡出，容器再收缩回卡片位置并渐隐交还卡片；转场中途返回会从当前进度直接折返，不会跳回起点；折叠屏 / 平板平行窗口双栏时回退为滑入滑出。**折叠屏展开横屏 / 平板横屏（最短边 ≥ 580dp）自动切换为平行窗口**：左侧（默认约占 40%，320~420dp）为 Tab 列表，右侧为详情区，未打开内容时显示「选择左侧内容」占位；**两栏之间是可拖动的分割线**（1dp 分割线 + 竖向把手，16dp 宽触摸区域，拖动时高亮为主题色），左右拖动实时调整两栏宽度（左栏 260dp ~ 窗口宽度 − 300dp，保证两栏都留得出最小宽度），调整后的宽度会保存，旋转 / 折叠展开后仍保持；**首页瀑布流会随左栏可用宽度在 2~4 列之间自动切换**，拖动分割线即可实时看到列数变化；左侧点选新内容直接替换右侧详情（右侧同样播放进入 / 滑出动画），右侧详情内跳转（相关推荐、用户、话题等）仍按正常回退栈逐级返回。

| 模块 | 说明 |
| --- | --- |
| 首页信息流 | 综合推荐流（`/bbs/app/feeds`）；**支持列表与瀑布流两种展示方式**（手机端默认双列瀑布流；折叠屏展开 / 平板横屏的平行窗口下按左栏可用宽度在 2~4 列之间自适应）：首页顶栏右上角点四宫格 / 列表图标即可切换，也可在「设置 → 界面布局 → 首页信息流样式」里选择，偏好自动记住；**列表与瀑布流里点击帖子的图片 / 封面直接全屏预览（多图可左右滑动、双击缩放、保存到相册），不用先点进帖子**（视频帖封面仍进入帖子播放）；瀑布流卡片按内容高度自然错落排布，下拉刷新、触底分页、回顶与悬浮刷新按钮均照常可用；**在首页再次点击底部「首页」Tab：单击回到顶部，500ms 内连点两次则回到顶部并刷新信息流**；miuix 大标题可折叠顶栏（向上滚动整块收起，内容从透明状态栏下方穿过，状态栏下方由根布局顶部的自上而下渐变遮罩柔和淡出）+ 自研下拉刷新 + 触底分页，自动过滤广告（`content_type=18`）；**首屏加载展示扫光骨架屏**（分类行骨架 + 信息流卡片骨架，刷新时保留旧列表不闪骨架）；**悬浮刷新按钮（设置里开启「显示悬浮按钮」后）默认隐藏，列表累计向下滑动约两屏（2 × 列表视口高度）后淡入出现，点击刷新信息流并滚回顶部**；**顶栏右上角的小信封图标（`MiuixIcons.Symbol.Email`，与大标题同一行、垂直居中对齐）点击进入消息中心** |
| 首页分类行 | 顶栏下方一行横向滚动的「圆角图标 + 名称」话题入口（`/bbs/app/topic/categories`），点击进入话题详情；**图标优先取接口 `small_pic_url`（部分社区的 `pic_url` 是横向纹理底图而非图标），缺失时回退 `pic_url`；图片加载失败时显示按名称取色的首字占位，不会出现空白方块**；首项固定为「全部」进入全部分类二级页；**作为信息流列表的第一项（`PagedFeedList` 的 `header` 插槽），和帖子一起滚动：上滑时随内容滚出屏幕、回滚时一起回来，不再单独收起 / 恢复；加载 / 错误 / 空态时仍显示在占位内容上方；设置里关闭顶栏时分类行自行避让状态栏** |
| 全部分类 | 按分区网格展示全部话题，点击进入话题详情 |
| 话题详情 | 「最新」（`/bbs/app/topic/feeds`，offset 翻页）+「头条」（`/bbs/app/topic/feeds/news`，`lastval` 游标翻页）双 Tab |
| 游戏详情 | 从帖子 / 帖子详情里带 `app_id` 的社区胶囊、搜索热榜的游戏条目、云浏览历史里的游戏记录、游戏库卡片与「相似游戏」进入：读取 `/game/get_game_detail/`（`console` 类型走 `/game/console/get_game_detail/`，`mobile` 走 `/game/mobile/get_game_detail/`），展示图标、中英文名、评分与评价说明、**心愿单人数与「加入心愿单 / 已在心愿单」按钮**、奖项、免费 / 平台 / 标签胶囊、发行时间 / 开发商 / 发行商 / 价格信息卡（**现价与折扣、原价划线、史低价格、优惠券**，免费游戏不显示价格卡、史低显示为「免费」）、**游戏数据卡（当前在线人数、全球销量排行等）与 15 日在线峰值走势柱状图、玩家评分分布（星级占比）与各维度评分、DLC 数量、游戏特性标签**、可展开的游戏简介、截图横滑（点击全屏预览，支持缩放与保存）与视频封面（点击应用内播放）、相似游戏横滑推荐、关联社区入口与页脚 AppID；右上角刷新；「加入心愿单 / 移出心愿单」会**同时保存到本机心愿单**并提交 `/account/follow_game/` 与 `/account/unfollow_game/`（表单 `steam_appid` + `source=link`），未登录先引导登录 |
| 帖子详情 | **顶栏左侧返回 + 水平居中的胶囊标签 `AppTabRow`「正文 \| 评论」（以整屏中线居中，宽度按两侧按钮中较宽一侧收窄、不遮挡右侧按钮）+ 右侧分享；正文与评论用 `HorizontalPager` 承载，可在两页之间左右滑动切换（滑动或点击标签均同步选中态）**；**正文排版读取「设置 → 阅读体验」的字号 / 行高 / 段落间距（实时生效）**；不再写入本机浏览历史（浏览历史已改为云端接口，见「浏览历史」）；正文自动兼容 JSON 块数组与 HTML 两种形态：文本块（`text` / `html` / `rich_text` 或缺少 `type`）、图片块，以及被 `\u003c` 等 Unicode 转义二次编码的 HTML 均能解析；HTML 正文按结构化块渲染（`<blockquote>` 引用为左竖线灰字、`<h1>`~`<h6>` 为加粗标题、`<p>` 段落、`<ol>` / `<ul>` 列表自动编号、整段 `<b>` / `<strong>` 加粗）；**`<img>` 按原文顺序插入正文块实现图文混排**：`src` 优先 `data-original` → `data-src` → `src`，按宽高比自适应（比例限制 0.4~2.5，圆角 12dp），图片下方居中显示说明文字（优先 `data-description`，回退 `alt` / `title`，过滤「图片 / image / null」等占位词）；无内嵌图或纯图帖仍以底部九宫格展示全部图片；**图片加载支持 GIF / 动态 WebP 动图**（Coil 3 `coil-gif`：Android 9+ `AnimatedImageDecoder`、低版本 `GifDecoder`，在 `LittleBlackBoxApp` 全局注册）；楼层评论分页加载 + **评论区排序（热门 / 最新 / 最早）** + **只看楼主**；楼中楼预览可**展开全部回复并按游标加载更多**；点赞 / 收藏（**可选收藏夹，支持弹窗内新建**）/ 评论点赞（**发送 `support_type`：1 点赞、2 取消，可再次点击取消点赞**）/ 发表评论与回复（**无图时不发送 `imgs` 字段，避免服务端报「错误的图片链接」**；**评论可上传图片（最多 9 张，多图以 `;` 连接 `imgs`）、通过表情面板选表情（光标处插入 `[cube_xxx]` token，失焦自动收起）与「插眼」（`is_cy=1` 的 CY 评论，未填文字默认 `CY`）**）；**直接点击某条评论正文（或楼中楼）即可回复该评论**；自己的帖子可**编辑 / 删除**，自己的评论可**删除**（均有二次确认；**删除评论成功后立即从列表移除该楼层或楼中楼回复，不再重新拉取第一页**）；**视频帖支持应用内播放**（点击画面显示控制条：播放 / 暂停、可拖动进度条、当前时间与总时长、倍速切换与横竖屏切换；加载失败可在原地重试或用浏览器打开兜底）；分享面板支持**复制链接 / 系统分享 / 生成带二维码的分享海报**，链接统一为规范网页地址 `https://www.xiaoheihe.cn/app/bbs/link/{link_id}`（从接口 `share_url` 提取 hash `link_id`，不直接分享 api 域名，调起失败 toast 提示）；**图片全屏预览：固定纯黑背景，打开时带缩放淡入动画；支持双击 / 双指缩放，放大后可单指拖动查看；保存按钮位于屏幕下方居中（保存到相册 Pictures/玩聚），右上角不再有关闭按钮，单击图片即可关闭预览**；**底部为两段式磨砂悬浮评论栏（`PostFloatingBar`：左右两段圆角胶囊，`surfaceContainer` 底色 + 柔和投影 + Haze 磨砂模糊——页面内容层挂 `hazeSource`、两段胶囊 clip 后 `hazeBlur`，磨砂样式由 `rememberFloatingBarBlurStyle` 与首页悬浮导航栏共用；浮在内容上方、列表内容从下方滚过、底部渐变遮罩淡出（高 132dp 与首页一致）；底部留白对齐首页悬浮导航栏：至少 24dp，三键导航时取系统导航栏高度；正文 / 评论列表底部多留 88dp，最后一条内容可完整滚到胶囊上方）**：收起态左段「说点什么…」输入入口，右段依次为点赞、收藏与**「转到评论区」按钮**（图标在上、数字在下；正文页点击滚动到评论区标题、评论页滚回评论列表顶部）；**展开评论编辑区（`PostComposerSheet`，由 `Scaffold` 的 `bottomBar` 承载并随键盘上移）时内容区覆盖浅色遮罩，点击遮罩收起输入框**；评论右下角的回复按钮为纯图标（无文字）；加载 / 错误态也直接渲染在列表内（`LazyColumn` 常驻，进入页面即可滑动）；**正文、评论里的外部网址链接点击后在应用内的网页页查看（支持刷新、用浏览器打开、加载失败重试）**；相关推荐；**举报**：非本人帖子的顶栏与每条评论操作行都有举报入口，弹窗读取 `/bbs/app/api/get/forbid_reason` 的原因列表（单选），可填写补充说明并可勾选「同时拉黑作者」（`POST /bbs/app/profile/build/relation`，`relation_type=-1`），提交走 `/bbs/app/link/report` 或 `/bbs/app/comment/report`（帖子只带 `link_id`、评论只带 `comment_id`，另一字段为空串）；**作者卡片**：点击帖子作者（头像 / 昵称）或评论、楼中楼作者弹出作者卡片，展示头像、昵称、等级、签名、关注 / 粉丝 / 帖子数与「已拉黑」标记，支持关注 / 取关、进入主页与拉黑作者（`/bbs/app/link/author_info` + 用户资料）；**@用户**：回复 / 评论输入 `@关键词` 时在输入框上方弹出候选用户面板（300ms 防抖调 `/bbs/app/api/at/search`），点击候选替换为 `@昵称 `，工具行新增「@」快捷按钮 |
| 发布与编辑 | 发布图文帖子（标题最多 30 字、正文多行输入框、最多 9 张图片上传、**最多 2 个社区**；「关联社区」与「关联话题」各自弹出可搜索的选择弹窗（同一接口 `topic_selection/*` 混排结果按类型拆分），已选以流式胶囊展示并可点 × 移除；**关联话题最多 5 个、活动话题最多 1 个，提交为纯话题名 JSON 数组**）；**正文支持表情面板**（「表情」按钮切换，点选在光标处插入 `[cube_xxx]` token，输入框获焦自动收起）；**正文输入 `@关键词` 时同样弹出候选用户面板（与评论输入框共用 `AtMentionPanel`），点击替换为 `@昵称 `**；**发布设置**：权限设置（所有人可见 / 仅粉丝可见 / 仅自己可见）、创作计划（未满足申请条件点击查看说明；可选计划来自登录态 `topic/index` 的 `post_pic_link_plan`，参与后提交 `post_type=2` + `post_plan` + 封面 `thumb`）、内容声明（原创 / 转载）、转载权限（原创时 未选择 / 未经授权禁止转载或摘编 / 转载请注明作者及出处）或转载声明（转载时 未选择 / 已授权 / 未授权，切换内容声明时重置）、转载来源（**转载必填**：站外填作者 / 原文链接写 `source`，站内选「站内内容」粘贴 `/app/bbs/link/<id>` 或 `link_id=<id>` 链接提取后写 `intrasite_source_link_id`，无法识别提示「请输入正确的站内内容链接」）、其他声明（选项来自 `extra_declaration_choice`，可清空为「无」）；底部「保存草稿 / 草稿箱 / 发布」三按钮；编辑已有帖子时回填原帖标题 / 正文 / 社区 / 话题标签 / 已上传图片及全部发布设置，可增删图片后保存 |
| 草稿箱 | 「我的 → 草稿箱」或发帖页底部「草稿箱」进入：分页列表（`/bbs/app/link/drafts`，每页 40 条、`offset` 为已加载数、按 `total_page` 判断是否还有更多，空页立即停止翻页）；条目显示缩略图（`thumbs` 回退 `imgs`）、标题（`title` 回退 `description` 再回退「未填写内容」）、类型（图文 / 视频 / 文章）与上次编辑时间；**点开图文草稿进入发帖页继续编辑**（视频 / 文章草稿提示暂不支持 App 内编辑）；保存草稿发 `draft=1`（不要求标题 / 社区 / 来源，图片照常上传，但正文与图片至少一项，否则提示「正文内容不能为空，无法保存空白草稿」），编辑草稿再存 `edit=1&link_id` 后返回草稿箱；点开草稿继续编辑后点「发布」即可正式发布（与网页端一致**不带 `draft` 字段**，仅保存草稿追加 `draft=1`）并跳转帖子详情；**保存草稿 / 发布接口 `POST /bbs/app/api/link/post` 必须携带 v16 `_rnd` 签名**（否则服务端返回「缺失参数」，已修复）；垃圾桶按钮二次确认后删除（先 `GET /bbs/app/link/change/status?status=0`，失败兜底 `POST /bbs/app/link/delete`）；保存 / 发布 / 删除后通过 `Graph.draftsVersion` 自动刷新列表；未登录、加载中、失败重试与空态均有对应界面 |
| 搜索 | **顶部为无返回箭头的全宽圆角搜索栏**（搜索栏底色 `surfaceContainerHigh`、16dp 圆角，左侧主题色搜索图标，有输入时右侧显示圆形一键清空，**图标槽已自行加内边距，放大镜与清空按钮不贴容器边缘**；无独立搜索按钮，输入法搜索键提交；占位词取接口 `default_q`，无则「搜索帖子、盒友、话题」）。发现页：**搜索历史**（圆角胶囊，**超过 6 条时默认只显示前 6 条，标题右侧显示「展开全部（N）/ 收起」切换**；标题右侧垃圾桶图标一键清空并复位折叠态，无单条删除）+ **搜索发现**（双列词条，标题右侧「刷新」重新拉取并给出加载状态与结果提示，工具类词条带小图标）+ **热榜分组标签**（胶囊标签栏 `AppTabRow`：黑盒热榜 / 热门游戏 / 黑盒热议 / 小程序）+ **榜单行**（彩色序号取接口 `index_color` 起始色、缺失时按 1 蓝 / 2 绿 / 3 橙 / 4+ 灰回退；36dp 缩略图按主题明暗选 `image/light` 或 `image/dark`，无图为灰底 `#` 占位；标题；右侧小标签「史低 / 热门」用接口渐变色，缺失按文字回退；小程序条目带 `desc` 副标题）；**输入联想（防抖 280ms，卡片化展示并高亮匹配关键词）**；提交后为分页搜索结果，结果类型用 `AppTabRow` 切换（综合 / 帖子 / 用户 / 话题，仅展示结果时出现）；热榜与搜索发现成功后缓存到本地，失败或离线回退上次缓存并标注；**热榜中的游戏条目（`report_type == "game"` 且有 `report_id`）点击进入游戏详情页** |
| 我的 | 登录资料卡片（等级、签名、关注/粉丝/发帖/**收藏**统计；点击头像进入个人主页，点击「关注」进入我的关注页，**点击「粉丝」进入我的粉丝列表页（头像 / 昵称 / 等级 / 关注时间，支持下拉刷新）**，**点击「收藏」显示真实收藏数并进入收藏页**——总数优先取收藏夹接口顶层 `cy_fav_num`，无正数时按各收藏夹帖子数求和并跳过「全部」类伪收藏夹）；**顶栏右上角并排放两个图标按钮（与大标题同一行、垂直居中对齐）：小信封（`MessageCenterIconButton`，`MiuixIcons.Symbol.Email`）进入消息中心，齿轮（`SettingsIconButton`，`MiuixIcons.Symbol.Settings`）直接进入设置**（功能卡片里的「消息中心」「设置」条目已移除，仅在设置里关闭「显示顶栏」时保留作为兜底入口）；功能入口：**浏览历史（云端同步的内容 / 游戏 / 数据库记录，需登录，见「浏览历史」）** / **游戏库（我拥有的 Steam 游戏与热门游戏，见「游戏库」）** / 发布帖子 / **草稿箱**；页面只保留日常使用相关的卡片：资料卡 → 功能卡 → 退出登录 → 页脚声明，**版本、检查更新、GitHub 仓库、更新日志、开源许可与免责声明统一收进「设置 → 关于玩聚」页（`AboutPage`）**；**退出登录确认弹窗通过根 Scaffold 弹窗宿主渲染，不再被底部导航栏遮挡** |
| 浏览历史 | 登录后读取云端浏览历史（`/bbs/app/profile/history/visit`，`dw=604`），按「全部 / 内容 / 游戏 / 数据库（wiki_article）」四个 Tab 分页（每页 30 条、`offset` 翻页、`PagedList` 触底加载）；列表按日期分组显示「今天 / 昨天 / M月d日 / yyyy年M月d日」标题（相邻同一天共用一个标题），条目显示缩略图、类型标签、标题、额外标签与时间；点击帖子进帖子详情、点击游戏进游戏详情页，数据库等暂不支持的条目 toast 提示；未登录显示登录引导；帖子详情不再写入本机历史（`BrowseHistoryStore` 保留但不再写入） |
| 游戏库 | 入口：「我的」页功能卡片的「游戏库」；顶部胶囊标签栏 `AppTabRow` 三个 Tab：**「拥有游戏」**（`/game/owned_game/game_list`，需登录且账号绑定 Steam，未登录显示登录引导，无拥有游戏时提示绑定 Steam 账号）/ **「心愿单」**（需登录；官方没有心愿单列表接口，加入心愿单的游戏按账号保存在本机，最多保留 200 款，列表可按游戏名搜索过滤，没找到时可「在全站搜索」游戏并一键加入心愿单，移出心愿单在游戏详情页操作）/ **「热门游戏」**（`/game/owned_game/hot_list`，匿名可读）；两个接口参数均为 `game_type=steam`、`offset` / `limit`（每页 40 条、`offset` 翻页，返回不足一页即到底，`PagedList` 触底加载 + 下拉刷新）；卡片展示封面、游戏名、评分、「xx 人在心愿单」与价格（免费 / 现价 / 原价划线 / 折扣标签），已拥有的游戏封面左上角标「已拥有」；点击卡片进入游戏详情页（加入 / 移出心愿单在详情页），返回后保留 Tab 与滚动位置 |
| 用户主页 | 资料、勋章、关注 / 取关（取关二次确认）；**「动态」（`lastval` 游标分页）与「帖子」（`offset` 分页）双 Tab** 列表 |
| 热榜（主 Tab） | 顶部胶囊标签栏 `AppTabRow` 两个 Tab，**默认展示「帖子热榜」**：**「帖子热榜」**——官方没有全站文章热榜接口，改为把板块热榜里最热的 10 个板块的官方热帖榜（`/bbs/app/topic/feeds` 带 `sort_filter=hot-rank`，匿名可读）并发拉取、按帖子去重后，用「板块热度开方 ÷ 板块内名次衰减」综合打分排序，每条显示序号、标题、来源板块胶囊、类型标记（文章 / 图文 / 视频 / 动态）、评论与点赞数和配图，点击进入帖子详情；**「板块热榜」**——社区话题热度榜（取 `/bbs/app/topic/categories` 的 `latest_hot_topics`，按热度值降序），每项显示热度值与名称，点击话题进入话题详情；两个分段都是首次展示 / 首次切到时才发起请求，加载过一次后在本页内保留结果，来回切换不重复加载；顶栏用与首页 / 「我的」相同的 `LargeTitleTopAppBar` 大标题顶栏（随「显示顶栏」设置可折叠） |
| 消息中心 | 入口：首页 / 「我的」页顶栏右上角的小信封图标；评论回复 / 赞与收藏 / 关注 / @我的 / **官方** 五个 Tab：前四个走 `/bbs/app/user/message`（需登录，条目含用户、正文、引用与关联帖子卡片，点击跳转帖子或用户主页）；**「官方」Tab 匿名可读**，走 `/bbs/notify/official_msg_v2/list`（`offset` + `lastval` 联合游标翻页，每页 20 条），卡片显示发送者头像 / 名称、标题、正文与缩略图（`thumb_size == 2` 时为大图模式：图片在上、文字在下，否则文字与缩略图左右排布），点击按 `protocol`（`heybox://{...}`）解析并跳转帖子、用户主页或应用内网页查看外部链接，无法解析时 toast 提示；未登录时仍可切到「官方」Tab 查看 |
| 更新日志 | 应用内直接查看更新日志（最新版本在最上面、当前安装版本标「当前版本」）：构建时由 Gradle 任务 `syncChangelogAssets` 把根目录 `CHANGELOG.md` 同步为 `app/src/main/assets/CHANGELOG.md` 并随 APK 打包，`Changelog.load` 读取后由 `parseChangelog` / `parseChangelogSpans` 解析为版本标题、小节、列表（含缩进子项与续行）、引用块与段落，行内支持 `**加粗**`、`` `行内代码` ``（等宽字体 + 底色）与 `[文字](链接)`（高亮主题色、只显示文字）；入口：「设置 → 关于玩聚 → 更新日志」 |
| 启动时自动检查更新 | 进入应用时在根组合静默请求 GitHub 最新正式版（`UpdateChecker.latestRelease`），只有比当前 `BuildConfig.VERSION_NAME` 新才弹窗（标题「发现新版本」，显示当前 / 最新版本号 + `releaseNotesSummary` 清洗后的更新说明纯文本摘要，过长截断到 160 字加 `…`），点「稍后再说」本次运行不再弹、「前往下载」打开 GitHub Releases；无新版本或网络失败静默忽略，每次启动只检查一次（切换 Tab / 返回不重复弹）；与「风控使用提醒」同时触发时等其确认后再弹，避免叠弹；「关于玩聚」页的「启动时自动检查更新」开关可关闭（默认开启，关闭后仍可在「关于玩聚」页手动检查）；自动检查与手动检查共用 `UpdateAvailableDialog`（`UpdateDialog.kt`） |
| 收藏夹 | 顶部为胶囊标签栏 `AppTabRow`：**内容**（全部收藏内容）/ **插眼**（我插眼过的帖子）/ **收藏夹**（收藏夹管理与新建、重命名入口）；内容以参考小黑盒样式的大卡片展示（作者行 + 等级、标题、摘要、图片拼图 / 视频封面、话题胶囊与日期、评论与点赞数，右上角「…」可取消收藏）；**「插眼」Tab 展示插眼过的帖子列表（走评论列表接口 `only_cy=1`），每条在卡片上方显示「插眼于 时间 · 留言」，支持下拉刷新与游标分页**；收藏帖子时可选择目标收藏夹并现场新建 |
| 我的关注 | 关注用户头像横排（按最近活跃排序）+ 聚合关注的人发布的动态流：按 `lastval` 游标并发拉取多用户动态、按 `linkid` 去重、按发布时间倒序，支持下拉刷新、触底加载与到底提示 |
| 登录 | **仅保留扫码登录**（`/account/get_qrcode_url/` 获取二维码，zxing 本地渲染 + 每 2 秒轮询 `/account/qr_state/`）；短信验证码登录依赖官方风控令牌、第三方客户端无法完成，入口与表单已从登录页隐藏 |
| 设置 | **界面布局**：首页信息流样式（列表 / 瀑布流）、显示顶栏、显示底部导航栏、**底栏样式**（经典 / 悬浮 / OS4 玻璃 / 液体玻璃，默认悬浮）、悬浮导航栏位置（仅悬浮样式时显示：居中 / 靠左 / 靠右）、导航栏样式（仅经典样式时显示：图标和文字 / 仅图标 / 图标和选中文字）、显示导航角标、**底栏排序**（按住右侧手柄上下拖动调整 首页 / 热榜 / 搜索 / 我的 的位置，松手自动保存，另有无障碍上移 / 下移）、显示悬浮工具栏（刷新信息流 / 我的关注 / 设置）、显示悬浮按钮及位置（靠左 / 居中 / 靠右）、显示 FPS 监视器；**外观**：主题模式（跟随系统 / 浅色 / 深色），**全应用沉浸式状态栏（edge-to-edge，可折叠顶栏收起后内容绘制到透明状态栏下方、顶部叠自上而下的主题色渐变遮罩，固定顶栏 / 搜索栏自行避让状态栏，状态栏 / 导航栏图标明暗随当前主题动态切换）**；**阅读体验**：正文字号 14~26sp（默认 16）、行高 1.20~2.40 倍（默认 1.76）、段落间距 8~40dp（默认 20），**三个滑块上方有实时预览区**（按当前字号 / 行高 / 段间距渲染标题与两段示例文字），右上角「一键重置」恢复默认 16 / 1.76 / 20（已是默认值时置灰不可点）；滑块带刻度点，拖动松手即保存并即时作用于帖子正文（全局字体未实现，见已知限制）；**账号**：登录 / 切换账号、清除本地登录信息；**关于**：一项「关于玩聚」，点击进入独立的 `AboutPage`：顶部是应用图标、名称与版本号，下方分「更新」（检查更新、启动时自动检查更新开关、更新日志）、「项目」（GitHub 仓库、版本发布、开源许可）与「其他」（免责声明）三组 |
| 风控使用提醒 | **每次安装 / 更新后的首次进入都会弹出一次**「风控使用提醒」弹窗：列出容易触发小黑盒服务端风控的高频 / 批量操作（评论 / 回复 / 插眼、点赞 / 收藏 / 关注、发帖 / 编辑 / 删除、举报 / 拉黑），并提醒失败时不要连续重试、不要用脚本或第三方工具批量操作、不要频繁切换账号或网络环境、登录请使用扫码登录，以及账号被限制（「你的账号无法使用该功能…」）后的官方申诉途径；判定基准是「版本组合（`versionName#versionCode`）+ 本次安装时间（`lastUpdateTime`）」，升级、覆盖安装或同版本重新打包安装都会弹出，点「我知道了」后记录本次安装（`RiskNoticeStore`），同一次安装内不再重复弹出 |

> 信息流卡片、帖子标题与正文、评论、消息中心、搜索结果与用户签名统一由 `EmojiText` 渲染小黑盒表情包：启动后拉取 `/bbs/app/api/emojis/list` 并建立表情查表（`[cube_xxx]` 归一化为 `[xxx]`、分组前缀、图片名等多类别名），`type == 2` 的大号表情按约 2.2 倍字号放大显示；接口失败或未命中时回退为纯文字（`[cube_xxx]` 显示为 `[xxx]`）。
>
> 网络层对 GET 请求响应做磁盘缓存（`ResponseCache`）：只缓存 `status == ok` 的响应，7 天过期、最多保留 300 个文件（按最近使用裁剪），缓存键为「路径 + 排序后的参数 + 当前账号 heyboxId」；请求优先走网络，失败（离线 / 超时等）时回退到最近一次缓存，写操作不缓存、也不回退缓存。登录 Cookie 使用 Android Keystore 的 AES-256-GCM 加密后写入 SharedPreferences（`SecretBox`，密文带 `enc1:` 前缀），旧版明文 Cookie 在启动时自动加密迁移，解密失败的脏数据会被清除。

## 技术栈

- Kotlin 2.5.0 / AGP 9.5.3 / Gradle 9.9.4，`compileSdk 37`（minor 2）、`minSdk 24`
- Compose Multiplatform 1.13.0
- 沉浸式状态栏：`MainActivity` 调用 `enableEdgeToEdge()`；可折叠顶栏（`collapsibleHeader`）收起时高度归 0，内容绘制到透明状态栏下方；`AppRoot` 根布局顶部叠一层**从屏幕最顶端开始**的自上而下渐变遮罩（高度 = 状态栏高度 + 24dp：顶部为不透明页面底色、向下连续渐变到透明，与底部悬浮导航栏的自下而上渐变镜像呼应；`StatusBarScrimController` 供评论编辑遮罩、全屏图片 / 视频临时隐藏它）；各页 `Scaffold` 使用 `nonTopWindowInsets()` 不再给状态栏留 top inset，固定顶栏 / 搜索栏用 `statusBarsPadding()` 自行避让；`AppTheme` 通过 `WindowCompat.getInsetsController` 按当前主题动态设置状态栏 / 导航栏图标明暗（`themes.xml` 不再写死浅色图标），全屏视频用 `ForceStatusBarIcons(false)` 强制白图标
- [miuix](https://github.com/compose-miuix-ui/miuix) `0.9.5-rc08`：`miuix-ui`、`miuix-preference`、`miuix-icons-symbol`、`miuix-blur`、`miuix-glass`、`miuix-material`
- OkHttp 5 + kotlinx-serialization-json（网络与解析，手写解析层，不依赖业务 SDK）
- Coil 3（图片加载，含 `coil-gif`：Android 9+ 使用系统 `AnimatedImageDecoder`、低版本回退 `GifDecoder`，支持 GIF / 动态 WebP 动图）、zxing core（二维码生成）、Haze 2.3.0（`dev.chrisbanes.haze:haze` + `haze-blur`，仅用于帖子详情页两段式悬浮评论栏的磨砂背景；主底栏已改用 miuix 自带的 `miuix-blur` / `miuix-glass`，顶部状态栏为纯渐变遮罩，不使用模糊）
- 状态管理不依赖 ViewModel：`PagedList` 分页状态机 + Compose 状态提升；导航为自实现的轻量回退栈（`rememberSaveable` 保存），切换动画由 `NavTransitions`（`pushCount` / 正在退出的页面）驱动
- 核心库脱糖：`com.android.tools:desugar_jdk_libs`（`isCoreLibraryDesugaringEnabled = true`），让 `java.time` 在 `minSdk 24` 的 Android 7.0 / 7.1 上可用（浏览历史、粉丝列表用到）
- 游戏库：`XhhRepository.ownedGames` / `hotGames` 调用 `/game/owned_game/game_list`（需登录）与 `/game/owned_game/hot_list`（匿名），响应统一由 `parseGameLibrary`（`XhhParsers.kt`）解析为 `GameLibraryItem` / `GameLibraryPage`（`XhhModels.kt`）；游戏详情由 `parseGameDetail` 解析（含价格 / 史低 / 在线人数 / 销量 / 趋势 / 评分分布 / DLC / 特性标签），`formatCoinYuan` 把服务端以「分」为单位的价格格式化为元；心愿单由 `WishlistStore.kt` 管理（本机 SharedPreferences 按账号隔离，序列化用 kotlinx-serialization，`mergeWishlist` / `filterWishlistGames` / `encodeWishlist` / `decodeWishlist` 为纯函数）；帖子热榜由 `HotRanking.kt` 的纯函数 `rankHotPosts` 聚合打分
- 凭据保护：Android Keystore AES-256-GCM；离线回退：GET 响应磁盘缓存；CI：GitHub Actions（`.github/workflows/ci.yml`，单测 + Debug 构建）
- 检查更新：`data/UpdateChecker.kt` 直接请求 GitHub `releases/latest`（匿名只读，跳过 draft / prerelease），解析 `tag_name` 后与 `BuildConfig.VERSION_NAME` 做语义化版本比较（支持 `v` 前缀、省略补丁号与预发布后缀）；发现新版本时弹出共用的 `UpdateAvailableDialog`（`ui/components/UpdateDialog.kt`：标题「发现新版本」、当前 / 最新版本号 + 更新说明摘要、「稍后再说」/「前往下载」打开 <https://github.com/lishuocoder/WanJu/releases>）。应用启动时在根组合 `LaunchedEffect` 里自动检查一次（受 `UiSettings.autoCheckUpdate` 控制，「设置 → 关于玩聚」的开关默认开启；无新版本或网络失败静默忽略），与「风控使用提醒」同时触发时等其确认后再弹；更新说明由 `Changelog.kt` 的 `releaseNotesSummary` 清洗 `releases/latest` 的 Markdown 正文（去版本号标题行、`**加粗**` / 反引号 / 链接标记，列表项转 `· `，超 160 字截断加 `…`）

### 用到的 miuix 组件

`MiuixTheme`（`lightColorScheme` / `darkColorScheme`）、`Scaffold`、`SmallTopAppBar`（二级页；主 Tab 大标题顶栏为自绘的 `LargeTitleTopAppBar`，不再使用 miuix `TopAppBar`）、`NavigationBar` / `NavigationBarItem`（`NavigationBarDisplayMode.IconAndText`）、`FloatingNavigationBar`、`GlassNavigationBar` / `GlassNavigationItem`（OS4 玻璃底栏）、`FloatingToolbar`、`FloatingActionButton`、`BadgedBox` / `Badge`、`TabRow`（**全应用标签栏统一封装为 `AppTabRow`**——基于 miuix `TabRow` / `TabRowDefaults.tabRowColors` 的圆角胶囊样式，带投影、选中加粗深色、未选中半透明灰，视觉对齐底部悬浮导航栏；用于帖子详情、搜索结果类型、热榜分组、收藏页、登录、消息中心、话题详情、用户主页）、`Card`、`Button` / `TextButton`（**统一封装为 `PrimaryButton` / `ActionTextButton`**，固定圆角、最小高度、加粗文字与主 / 次配色，全项目业务页不再直接调用 `Button` / `TextButton`）/ `IconButton`、`TextField`（`TextFieldState` 新重载 + `InputTransformation` 长度限制；图标槽本身无内边距，搜索页与发布页的放大镜 / 清空图标均自行加 padding）、`OverlayDialog`、`SwitchPreference` / `OverlayDropdownPreference` / `ArrowPreference`、`VerticalScrollBar`（`ExperimentalScrollBarApi`）、`SmallTitle`、`HorizontalDivider`、`InfiniteProgressIndicator`、`MiuixIcons.Symbol.*` 符号图标等。

> 下拉刷新与顶栏滚动收起为自研实现（`PullRefresh` / `HeaderHide`）：miuix `PullToRefresh` 在刷新态会吞掉列表滚动导致页面卡住，`MiuixScrollBehavior` 也会与嵌套滚动冲突，因此均已移除，改用只观察/只在下拉手势消费滚动的 `NestedScrollConnection`。主底栏封装为 `AppBottomBar`（`ui/components/BottomNavigationBars.kt`，参照 c001apk 移植），按「底栏样式」分派到经典（miuix `NavigationBar`）/ 悬浮（`FloatingNavigationBar`）/ OS4 玻璃（`GlassNavigationBar`）/ 液体玻璃（移植的 `LiquidGlassBottomBar`）四种实现。
>
> 首页 / 「我的」/ 热榜的大标题顶栏为 `LargeTitleTopAppBar`（`PageChrome.kt`），自绘而不套 miuix `TopAppBar`：一是 `TopAppBar` 的大标题模式会在标题上方固定预留 `CollapsedHeight`（52dp）给「折叠后的小标题」，而本应用顶栏由 `collapsibleHeader` 整块上滑收起、从不折叠成小标题，那一行永远空着，看起来标题上方一大片空白（在真机上量到状态栏下沿到标题字形约 61dp）；二是它的 `actions` 槽位固定在那 52dp 折叠行内，放进大标题行会明显高于大标题。现按 miuix 大标题的字号（`title1`）、颜色（`onSurface`）与左右内边距（标题 26dp / 操作区 16dp）直接排版：状态栏下沿只留 8dp 就开始画标题，副标题紧随其后（底部留 8dp，无副标题时 4dp），标题与右侧操作区（「我的」页为 `MessageCenterIconButton` 小信封 + `SettingsIconButton` 齿轮并排，其余页面为小信封或列表 / 瀑布流切换按钮）在同一个 `Row` 里垂直居中——操作区用零高度占位修饰符让 44dp 点击区上下溢出、不撑高标题行，也不改变标题行间距，系统字体缩放时仍自动对齐；外层 `collapsibleHeader` 的裁剪与上移照常生效。

> miuix `0.9.5-rc08` 的 `NavigationBar` / `FloatingNavigationBar` 只有纯色背景（`surfaceContainer` + 阴影），**本身不含模糊效果**；经典 / 悬浮两种带磨砂的样式把导航栏背景设为透明，内容层铺到导航栏下方并录制进 `miuix-blur` 的 `LayerBackdrop`（`BarBackdrop.kt`：`rememberBarBackdrop` 只在 Android 13+ 且支持 RuntimeShader 时启用，其余情况自动降级为不透明容器色），底栏节点再挂 `Modifier.barBlur`（`textureBlur`，模糊半径 25 + 主题容器色着色）对身后内容实时模糊；OS4 玻璃把 `GlassNavigationBar` 的 `backdrop` 直接接到同一个 `LayerBackdrop`；液体玻璃使用移植的 `ui/components/liquid/*`（`LiquidGlassBottomBar` + `Lens` / `Vibrancy` 等 RuntimeShader，支持横向拖动切换标签与重力高光），设备不支持 RuntimeShader 时降级为容器色 + 指示器胶囊。原来的 `rememberFloatingBarBlurStyle`（`ui/components/BlurStyle.kt`）现在只剩帖子详情页两段式悬浮评论栏 `PostFloatingBar` 在用（页面内容层自建 `hazeSource`）。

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
│   ├── HotRanking.kt          # 帖子热榜聚合打分（板块热度与板块内名次加权、跨板块去重，纯函数可单测）
│   ├── WishlistStore.kt       # 本机心愿单（按账号保存在 SharedPreferences，序列化与合并 / 筛选纯函数）
│   ├── PublishForms.kt         # 发帖 / 编辑 / 草稿表单、发布设置与站内转载链接提取
│   ├── SessionStore.kt         # Cookie（Keystore 加密）/ 账号资料 / 主题 / 设备标识 本地存储
│   ├── SecretBox.kt            # Cookie 凭据加密（Android Keystore AES-256-GCM，密文 enc1: 前缀）
│   ├── ResponseCache.kt        # GET 响应磁盘缓存（7 天过期 / 300 个上限 / LRU 裁剪）
│   ├── UiSettingsStore.kt      # 界面布局偏好（首页信息流样式 / 顶栏 / 底栏样式与排序 / 悬浮组件 / FPS）本地存储（默认列表 + 悬浮底栏；旧版「是否悬浮底栏」开关自动迁移）
│   ├── BottomNavOrder.kt       # 底栏排序：页面 ID（首页 / 热榜 / 搜索 / 我的）顺序的规范化、移动与编解码
│   ├── Emoji.kt                # 表情包模型、接口解析、查表构建、插入 token、文本切分与进程内缓存
│   ├── SearchHistoryStore.kt   # 搜索历史 + 搜索热榜（图文条目）/ 搜索发现 本地缓存
│   ├── BrowseHistoryStore.kt   # 本机浏览历史（最近 30 条，去重置顶）
│   ├── RiskNoticeStore.kt      # 「风控使用提醒」弹窗的已读记录（按版本组合 + 本次安装时间判定，每次安装 / 更新后弹一次）
│   ├── ImageSaver.kt           # 保存图片到系统相册（MediaStore / 旧版公共目录 + 媒体扫描）
│   ├── JsonExt.kt              # JSON 扩展工具
│   ├── UpdateChecker.kt        # GitHub Releases 检查更新（最新正式版解析 + 语义化版本比较）
│   ├── Changelog.kt            # 应用内更新日志：读取 assets 里的 CHANGELOG.md 并解析版本 / 小节 / 列表 / 引用 / 行内标记；releaseNotesSummary 把 Release 说明清洗为纯文本摘要
│   └── Graph.kt                # 全局依赖容器（登录态、收藏 / 草稿变更版本号）
└── ui/
    ├── AppRoot.kt              # 根界面：四个主 Tab（按底栏顺序方向性切换动画）+ 二级页栈（保活，入栈/返回动画，帖子详情「一镜到底」）+
    │                           # 平行窗口双栏（折叠屏/平板横屏，中间分割线可拖动调宽）+ 顶部渐变遮罩 + 底栏四种样式（AppBottomBar）+ 底栏排序 + 返回键处理 + FPS 监视器
    ├── Screen.kt               # 二级页面定义与导航器（clearStackOnPush 清栈入栈）+ 切换动画共享状态 NavTransitions（入栈来源矩形 enterOrigin）
    ├── PagedList.kt            # 通用分页状态机
    ├── LoadState.kt            # 一次性加载状态
    ├── theme/AppTheme.kt       # miuix 主题（浅色/深色/跟随系统）+ 状态栏 / 导航栏图标明暗自适应 + ForceStatusBarIcons
    ├── components/             # 通用组件：AppTabRow（胶囊标签栏，基于 miuix TabRow，视觉对齐底部悬浮导航栏）、BottomNavigationBars（主底栏 AppBottomBar：经典 / 悬浮 / OS4 玻璃 / 液体玻璃四样式）、BottomNavOrderEditor（设置页底栏排序拖拽编辑，含无障碍上移 / 下移）、BarBackdrop（miuix-blur 底栏磨砂：rememberBarBackdrop / Modifier.barBlur）、CardTransition（一镜到底转场控制器：卡片矩形登记与一次性取用）、liquid/（液体玻璃组件：LiquidGlassBottomBar、Lens / Vibrancy / InnerShadow 等 RuntimeShader 效果）、CapsuleNavigationBar（胶囊底栏内部实现）、BlurStyle（帖子详情悬浮评论栏的 Haze 磨砂样式）、EmojiText、EmojiPicker（表情选择面板 + TextFieldState 光标处插入）、PullRefresh（自研下拉刷新）、StatusBarScrim（顶部渐变遮罩的抑制控制）、ImagePreviewHost（全屏图片预览的根布局宿主，主 Tab 页面也能发起预览并盖住底部导航栏）、FavPostCard（收藏内容大卡片与图片拼图）、
    │                           # HeaderHide（顶栏滚动收起：顶栏整块收起 / 恢复，收起后高度归 0）、PageChrome（SubPageScaffold + nonTopWindowInsets + LargeTitleTopAppBar + MessageCenterIconButton）、Skeleton（扫光骨架屏：分类行 / 信息流卡片 / 列表）、
    │                           # FeedCard、WaterfallFeedCard（瀑布流卡片，均登记卡片位置供一镜到底使用）、PagedFeedList（支持列表 / 瀑布流与 header 头部插槽，瀑布流按容器宽度自适应 2~4 列，首页分类行挂在上面随列表滚动）、封面图、头像、等级徽标、二维码、
    │                           # 图片全屏预览（纯黑背景、打开淡入缩放动画、双击 / 双指缩放 / 放大拖动、底部保存按钮、单击关闭）、视频播放覆盖层（VideoPlayer：控制条 / 进度拖动 / 倍速 / 横竖屏 / 失败重试）、TextLinks（正文与评论里的网址识别与高亮点击）、分享海报绘制（SharePoster）、
    │                           # TextInputs（TextFieldState 输入长度 / 行数限制）、RiskNoticeDialog（新版本首次进入的风控使用提醒弹窗）、UpdateDialog（发现新版本的更新弹窗 UpdateAvailableDialog，启动自动检查与「关于玩聚」页手动检查共用）
    └── pages/                  # Home / AllCategories / TopicDetail / PostDetail（拆分为 PostDetailPage 主页面、
                                # PostDetailComments 评论与楼层 / PostDetailBottomBar 两段式磨砂悬浮评论栏 PostFloatingBar 与编辑区 PostComposerSheet）/ Publish / Drafts /
                                # Search / Profile / Following / Followers / UserProfile / Login / Settings / AboutPage（关于玩聚）/ FavPages /
                                # MessagesPage / HotPage（板块热榜 + 帖子热榜）/ HistoryPage / GameLibraryPage（游戏库：拥有游戏 / 心愿单 / 热门游戏）/
                                # GameDetailPage（游戏详情）/ WebPage（应用内网页页）/ ChangelogPage（应用内更新日志）
```

`app/src/main/assets/CHANGELOG.md` 是构建时由根目录 `CHANGELOG.md` 同步（Gradle 任务 `syncChangelogAssets`）的产物，随 APK 打包供应用内更新日志页读取，同时入库；单测 `ChangelogTest` 会校验两者一致。

## 下载安装

前往 [Releases](https://github.com/lishuocoder/WanJu/releases) 下载最新版 `WanJu-v1.2.1.apk`（已签名，约 12 MB），支持 Android 7.0（API 24）及以上设备；也可以下载源码后按下文自行构建。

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
3. 运行单元测试（`hkey` / `_rnd` 签名向量 `XhhSignerTest` 6 个、COS 签名 `XhhCosSignerTest` 1 个、响应解析与图片格式识别 `XhhParsersTest` 42 个（含搜索热榜图文条目 / 搜索发现 / 收藏总数 `cy_fav_num` 优先与回退 / 收藏夹 `has_next` 分页 / 正文内嵌 `<img>` 与图下说明解析 / 正文锚点链接保留为文字与无文字锚点回退 `href` / `link_tag=1` 但无视频不标为视频 / 分类图标 `small_pic_url` 优先与回退 / 粉丝列表容器与总数兼容 / 插眼列表解析与 `link.id` 归一）、发帖表单与站内转载链接 `XhhPublishFormTest` 12 个（默认字段基线、text / img 段与宽高、草稿 `draft=1` / 正式发布不带 `draft`、编辑 `edit=1&link_id`、发布设置全字段、转载来源站外 `source` / 站内 `intrasite_source_link_id` / 原创不带来源、`post_type=2` 才带计划与封面、话题名清洗去重、`extractIntrasiteLinkId` 路径与查询两种形态）、发帖编辑器与草稿箱解析 `XhhEditorParsersTest` 11 个（社区 / 话题标签混排拆分、`edit/info` 发布设置回填与非法值兜底、`topic/index` 发布设置能力、草稿条目字段与 `total_page` / `has_more` / `no_more` 分页）、评论发表与点赞表单 `XhhCommentFormTest` 5 个（无图不传 `imgs`、多图 `;` 连接、点赞 `support_type` 1 点赞 / 2 取消）、表情解析与切分 `EmojiTest` 14 个（新增 `emojiInsertToken` 分组前缀 / 回退 / 查表命中）、回退栈编解码 `ScreenEncodingTest` 4 个（含 `Screen.Game` / `Screen.GameLibrary` / `Screen.Web` 往返）、导航器与切换动画状态 `AppNavigatorTest` 19 个（含入栈来源矩形 `enterOrigin` 取用一次即清、无记录不消费、非帖子页不消费、`replace` 记录新页来源、新入栈覆盖旧值、`pop` 不清除）、底栏排序模型 `BottomNavOrderTest` 7 个（默认顺序、去重补全未知页面、移动、越界 / 非法输入回退、编解码往返与坏数据修复、下标查找回退 0、规范化后四页齐全）、一镜到底转场控制器 `CardTransitionTest` 6 个（来源矩形取用一次即清、未知帖子返回空、零尺寸忽略、同帖重复记录保留最新、清空、不同帖子互不影响）、底栏拖拽排序位置换算 `BottomNavDragTest` 7 个（小幅位移保持当前行并累计偏移、越过半行换位、上移换位、大幅位移跨多行、偏移夹在可移动范围、零位移、非法行高原样返回）、GET 响应缓存 `ResponseCacheTest` 4 个、浏览历史合并去重 `BrowseHistoryTest` 3 个、分享链接 `PostShareUrlTest` 2 个（api 域名 share_url 提取 hash `link_id` / 回退数字 id）、检查更新 `UpdateCheckerTest` 6 个（Release JSON 解析、忽略 draft / prerelease、语义化版本比较、Release 说明摘要清洗版本号标题行与 Markdown 标记、超长文本按上限截断并加省略号、空正文返回空串）、评论删除本地移除 `PostDetailCommentRemovalTest` 6 个（删除楼层 / 楼中楼回复、`totalFloorNum` 与 `childNum` 同步、边界不越界）、新功能解析 `NewFeaturesParsersTest` 10 个（举报原因字符串 / 对象数组、作者信息与拉黑状态、@用户候选去重、云浏览历史三类条目与 `hasMore`、官方消息入口与大图标记、官方消息 `protocol` 跳转解析、游戏详情字段 / 媒体 / 标签 / 奖项 / 相似游戏、`bind_follow` 关注兜底、话题 `app_id` 与 `game.app_id` 两种形态、举报表单字段互斥）、`@` 片段识别 `AtMentionTest` 4 个（开头或空白后的 `@`、光标位置、邮箱与已结束片段忽略、20 字上限）、浏览历史分组与跳转 `HistoryGroupingTest` 5 个（今天 / 昨天 / 当年 / 跨年标题、秒与毫秒时间戳、相邻同日分组、无时间戳跳过标题、点击目标映射）、平行窗口分栏宽度 `ParallelSplitTest` 4 个（默认 40% 夹在 320~420dp、自定义宽度夹在左 260dp / 右 300dp、窄窗口对半、范围边界）、风控提醒判定 `RiskNoticeTest` 8 个（全新安装 / 升级 / 只改 versionCode / 重新安装弹窗、同一次安装已确认不再弹、旧记录缺安装时间补弹、版本键为空不弹、版本组合键格式）、更新日志解析 `ChangelogTest` 10 个（版本 / 小节 / 列表解析、缩进子项与引用块、续行合并、非法标题忽略、行内加粗 / 代码 / 链接、加粗内嵌行内代码、未闭合标记按普通文字、无标记纯文本、assets 与根目录 `CHANGELOG.md` 一致、最新已发布版本与 `BuildConfig.VERSION_NAME` 一致）、游戏库解析 `GameLibraryTest` 3 个（免费与折扣游戏的 `price` 字段解析、`follow_state=owned` / `own_state=1` / `follow_state_v2` 与封面字段回退、`hasMore` 仅在满页时为真）、瀑布流卡片与列数 `WaterfallFeedCardTest` 7 个（同一帖子高度稳定、多档错落、负数编号不越界、列数保持 2~4 列、容器宽度与列数阈值、列数随宽度单调递增、列表与瀑布流来回切换）、信息流图片预览 `ImagePreviewHostTest` 5 个（过滤空图片地址并保留起始下标、下标越界回夹、无有效图片不打开、关闭清空请求、瀑布流仅纯图片帖封面走预览）、帖子热榜聚合 `HotRankingTest` 4 个（板块热度与板块内名次加权、跨板块去重保留最优来源、跳过无效链接与零热度板块、条数上限与同分按互动 / ID 兜底）、游戏详情扩展字段 `GameDetailExtraTest` 4 个（统计 / 趋势 / 价格 / 评分分布 / 维度评分 / 特性与 DLC 解析、免费游戏无价格且缺失分区返回空、`formatCoinYuan` 去尾零、`parseGameSearch` 游戏条目解析）、本机心愿单 `WishlistTest` 6 个（合并置顶去重、超出上限淘汰最旧、按账号隔离与名称搜索、序列化往返与坏数据跳过、`gameType` 区分主键、转游戏库条目字段）、正文网址识别 `TextLinksTest` 5 个（中英文混排里的 http / www 链接、末尾标点裁剪、成对括号保留、无链接返回空、`normalizeWebUrl` 补全协议与拒绝非 http）、视频播放器 `VideoPlayerTest` 3 个（时长格式化、倍速循环、倍速文案）、应用内网页 `WebPageTest` 2 个（识别客户端 scheme 唤起、普通弹窗与 http 链接不误判）、一镜到底转场透明度 `HeroTransitionTest` 4 个（入场正文在容器展开到 18%~65% 之间淡入、退场正文在前 45% 内淡出、透明度随进度单调、容器只在开头淡入 / 结尾淡出），共 239 个用例）：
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
签名 `hkey` 由「路径 + 时间戳 + nonce」经字符表替换、交错混合、MD5、GF(2^8) 加权运算生成；**网页端写接口（评论创建、发帖 / 保存草稿 `/bbs/app/api/link/post` 等 `rnd=16` 请求）另需 v16 `_rnd` 签名**：将 `[时间, nonce, 规范化路径 + "/"]` 用 AES-256-GCM（AAD `heybox-rnd:v16`）加密后输出 `16:` + base64url，参数集切换为网页端版本（`version=999.0.4`、`web_version=3.0`、`x_app=heybox_website`、`x_client_type=web`）；缺少 `_rnd` 时服务端直接返回「缺失参数」。旧版 HMAC-SHA256 `_rnd` 保留在 `XhhSigner.rndValue`，网页已停用。具体实现见 `data/XhhSigner.kt`。服务端对时间戳有 ±1 秒容忍，客户端在疑似签名错误时会用 `1 - offset` 自动重试一次。

认证依赖 Cookie：登录成功后服务端下发 `pkey`，客户端写入 `pkey` / `user_pkey` / `heybox_id` / `user_heybox_id`（验证码登录还会写 `nickname` / `avatar`），全部保存在本机 SharedPreferences，并用 Android Keystore 的 AES-256-GCM 加密（`enc1:` 前缀）；旧版明文会在启动时自动加密迁移。

**手机验证码登录**（界面已隐藏：接口依赖官方风控令牌，第三方客户端无法完成，详见「已知限制」；以下是保留的接口实现说明，与网页端登录页 JS 逐段核对）：

1. `POST /account/get_login_code/`：表单体 `phone_num = Base64(RSA/ECB/PKCS1Padding(区号 + 手机号))`，无查询参数；成功返回 `remain_time`（重发倒计时秒数）、`not_register`（是否未注册）。
2. `POST /account/login_code/?code=xxxxxx`：**查询参数 `code`，表单体 `phone_num`（同样 RSA 加密）**；成功条件为 `profile.heybox_id || account_detail.userid` 且 `pkey` 非空；`need_google_check` 表示该账号需要谷歌验证，不支持验证码登录。
3. 资料取值与 JS 一致：昵称优先 `profile.nickname` 再 `account_detail.username`，头像优先 `profile.avatar` 再 `account_detail.avatar / avartar`。

响应 HTTP 状态码恒为 200，业务状态看响应体 `status`：`ok` / `failed` / `login` / `show_captcha` / `lack_token`。

## 已知限制

- 帖子详情接口匿名访问会被风控要求登录（`show_captcha`），因此未登录时只能浏览信息流，点开帖子会引导去登录（扫码登录）；
- **降低被风控/被限制发表概率的约定**：客户端不伪造 `x_xhh_tokenid`（旧版本本地生成的伪造值会在升级启动时被清除），请求头与 Chrome 网页端保持一致（UA、`sec-ch-ua`、`sec-fetch-*` 等），写操作（评论/发帖/点赞等）按网页端实参发送；请勿用同一个账号高频批量操作或使用脚本直连接口探测，否则可能触发服务端账号级限制（表现为评论提示「你的账号无法使用该功能…」，网页端同样被拒，客户端无法绕过）；
- **手机验证码登录已禁用（官方风控限制，非待开发）**：`/account/get_login_code/` 必须携带有效的 `x_xhh_tokenid` 风控令牌。该令牌由网页端数美风控 SDK（`static.portal101.cn/dist/web/v3.0.0/fp.min.js`）采集浏览器设备指纹后，经 `POST /rc/box_data/callback` 换发，服务端只认这一来源，第三方客户端无法本地伪造。实测：不带令牌返回 `缺少必要参数[x_xhh_tokenid]`；本地伪造令牌返回误导性的 `手机号状态异常，无法获取验证码`（**并非手机号真的异常**）；携带官方 SDK 生成的真实令牌则返回 `show_captcha`（要求完成腾讯防水墙人机验证），同样不会下发短信。因此登录页已隐藏短信验证码登录的入口与表单，仅保留扫码登录；接口实现仍保留在代码中。目前请使用「扫码登录」（`need_google_check` 账号同样不支持验证码登录）；
- 检查更新通过 GitHub API `releases/latest` 匿名查询：网络不可达或 API 限流时会 toast「检查更新失败，请检查网络后重试」；仓库尚无正式 Release 时提示「暂未发布可用的正式版本」；只比较版本号，不下发也未实现应用内下载，统一跳转 Releases 页面下载安装包；启动时的自动检查失败静默忽略（不弹 toast），仅「关于玩聚」页手动检查才提示「检查更新失败，请检查网络后重试」或「暂未发布可用的正式版本」；
- 我的关注页会为每个关注用户各请求一次动态接口（每轮最多 10 个请求、并发 4 个），关注人数很多时首屏加载需要多轮触底加载；若某用户动态缺作者资料，会用关注列表中的资料补齐；
- 关注列表接口忽略 `offset/limit`，一次返回全量；`profile/events` 的 `result.user` 不含用户资料（实测仅 `post_article_count`）；
- **收藏夹接口不提供删除收藏夹**（相关路径 404），因此只支持新建 / 重命名 / 查看，删除请到官方 App；**插眼列表没有独立的「取消插眼」接口**（插眼本质是一条 `is_cy=1` 的评论，取消需删除该评论），因此「插眼」Tab 只支持查看与进入帖子；插眼接口的 `link.user` 只返回 `username`（无头像 / userid），该列表中的作者头像显示为首字占位且不可点击进入主页；**话题不支持关注 / 取关**（同样无公开接口），话题详情仅提供浏览与进入；
- 视频帖使用系统 `VideoView` 在应用内播放：点击画面显示 / 隐藏控制条（播放暂停、可拖动进度条、当前时间与总时长、倍速切换、横竖屏切换），加载失败可原地重试或用浏览器打开兜底；能否播放取决于服务端视频编码与机型解码能力，**真机已验证正常视频可以播放、控制条与进度正常显示**，倍速切换是否生效与横竖屏切换未逐一确认；
- 删评论接口 `POST /bbs/app/comment/delete` 已在真机登录态下验证可用，删除成功后本地立即移除；
- 消息中心各字段按网页端 JS 推断（评论回复 / 赞与收藏 / 关注 / @我的 / 官方 五个 Tab），**未在真实登录态下逐条核对**；
- **举报 / 作者卡片 / @用户 / 云浏览历史 / 官方消息 / 游戏详情的登录态接口尚未在真机回归**：`forbid_reason`、提交举报、拉黑、`author_info`、`at/search`、`history/visit` 匿名探测统一返回 `{"status":"login"}`，仅按网页端 JS 参数实现；游戏详情 `/game/get_game_detail/` 匿名可用（实测 AppID 730），**游戏详情页已在真机验证**：价格卡（现价 / 原价划线 / 折扣 / 史低 / 优惠券）、游戏数据卡（在线人数、销量排行）、15 日在线峰值柱状图、玩家评分分布与维度评分、DLC 数量、特性标签、免费游戏不显示价格卡，关注 / 取关 `/account/follow_game/`、`/account/unfollow_game/` 的参数放置（表单 `steam_appid` + `source=link`）待真机确认；`mobile` 类型游戏详情接口 `appid` 体系与 pc 不同（匿名探测返回「非法游戏id」），目前只有 pc 与 console 两种入口；用户主页「动态」与「帖子」列表匿名访问可能触发验证码（`show_captcha`），页面内提供去登录与重试；
- 热榜分为默认展示的「帖子热榜」与「板块热榜」：板块热榜取社区目录的 `latest_hot_topics` 按热度值降序；**官方没有全站文章 / 帖子热榜接口**，帖子热榜是把板块热榜前 10 个热门板块的官方热帖榜（`sort_filter=hot-rank`）聚合后，按「板块热度开方 ÷ 板块内名次 ^ 0.55」综合打分排序的近似榜单，同一帖子出现在多个板块时保留得分最高的一次；已在真机验证两个 Tab 切换、列表展示与点击进入帖子详情，榜单内容随官方热帖排序变化，不代表全站绝对热度；没有单独的榜单分类页；
- 收藏夹内容与用户投稿列表的返回字段做了多字段兼容，如服务端调整可能需要适配；搜索发现接口失败时展示上次缓存并标注「缓存」；
- 写操作接口（点赞/收藏/评论/发帖/编辑/删帖/删评/关注/新建收藏夹）与登录接口按网页端实参实现，**尚未全部在真机上回归**：发帖 / 保存草稿 / 编辑草稿 / 删除草稿 / 草稿发布已在真机验证，评论提交因测试账号被服务端限制（「你的账号无法使用该功能」）未能验证成功路径，其余按网页端实参实现、失败会透传服务端提示；
- 图片预览：背景固定纯黑（不随主题变化），打开时带缩放淡入动画，保存按钮位于屏幕下方居中，不设右上角关闭按钮（单击图片或按返回键关闭）；双击在 1× 与 2.5× 间切换，双指捏合最大 5×；**放大状态下会暂停左右滑动翻页**（缩回 1× 后恢复，双击或手动捏合缩回均可），放大后的拖动范围按屏幕尺寸比例估算限位，未按图片实际宽高比精细适配；动画、底部保存按钮、无关闭按钮与单击关闭已在真机验证；
- 帖子详情「只看楼主」按楼层主评论的作者 `userId` 过滤，展开的楼中楼回复仍完整展示（不按作者二次过滤）；
- GET 响应缓存在请求失败时回退，不区分接口新鲜度（最长 7 天），写操作不缓存也不回退；缓存读写、Cookie 加密与明文迁移、回退栈恢复、`TextFieldState` 新输入框、无障碍描述（头像 / 封面 / 九宫格 / 勋章）均只经过编译、单测与代码走查，**未在真机上实测**；
- 推荐流为非确定性接口，下拉刷新后内容会变化属正常现象；
- 表情包查表按网页端规则做了多键兼容（`[cube_xxx]`、`[xxx]`、`分组_code`、图片名等），但表情接口字段与图片域名（`imgheybox.max-c.com` / `cdn.max-c.com`）**未在真机上逐一核对**；未命中或接口失败时回退为纯文字，不会崩溃；
- 自研下拉刷新与沉浸式状态栏已通过编译、单测与**真机实测**（浅色 / 深色下首页、热榜、搜索、我的、帖子详情、二级页的顶栏收起与状态栏渐变遮罩，评论编辑遮罩 / 图片预览 / 全屏视频覆盖状态栏，关闭「显示顶栏」后的页面顶部避让，首页分类行随列表滚动与回滚、下拉刷新、滚动中点击分类入口）：顶部状态栏现为从屏幕最顶端开始的自上而下渐变遮罩（不再使用 Haze 模糊，底部导航栏的磨砂模糊保留），已在折叠屏展开（2364×1672）与竖屏单栏下截图核对滚动时内容在状态栏下方柔和淡出；**平行窗口分割线拖动调宽已在折叠屏展开状态下真机实测**（向右拖动后左栏变宽、右侧详情区相应收窄，拖动时高亮主题色）；**全屏视频覆盖层的白色状态栏图标未在真机截图核对**；下拉回弹手感与悬浮模式位置以真机实际操作感受为准；
- 二级页面覆盖层曾因在 `pointerInput` 中消费全部触摸事件，导致子级滚动组件（帖子详情等列表）在慢速起手时被判「手势被他人消费」而滑不动；现已改为只占位、不消费事件（防止触摸穿透到下层 Tab）。该修复依据 Compose 1.13 手势分发源码分析，**未在真机上实测**；
- 首页悬浮工具栏 / 悬浮按钮 / 导航角标 / FPS 监视器默认关闭，需在「我的 → 设置 → 界面布局」中手动开启；其中导航角标目前仅加在「首页」标签上；
- 图片保存到相册：Android 10+ 通过 MediaStore 写入 `Pictures/玩聚`（无需权限），Android 9 及以下写公共 `Pictures/玩聚` 目录并申请 `WRITE_EXTERNAL_STORAGE`（Manifest 已限制 `maxSdkVersion=28`）；**未在真机上实测保存结果与相册可见性**；
- 全局弹窗宿主：`AppRoot` 最外层放了一个无栏 `Scaffold`，miuix `OverlayDialog` 默认 `renderInRootScaffold = true` 会统一渲染到这一层，因此各页弹窗（包括退出登录、免责声明、文章页菜单 / 收藏夹 / 删除确认等）都盖在主 Tab 底部导航栏与二级页覆盖层之上，不再出现弹窗被遮挡或点击无反应；弹窗宿主依赖 miuix 默认行为，**未在真机上逐一核对每个弹窗**；
- 本轮排查并统一了主操作按钮配色（评论发送、搜索、发帖发送、登录、未登录引导等）：miuix `Button` 改用 `ButtonDefaults.buttonColorsPrimary()` 并去掉显式白色文字，避免主题色变化时文字与底色对比度不足；**实际对比度观感未在真机上核对**；
- 收藏页按参考图改版时做了两处取舍：右上角为「刷新」按钮（收藏接口无关键字搜索能力，未放搜索图标）；「我的」页统计项标签统一为两字「收藏」（与关注 / 粉丝 / 发帖对齐）；收藏总数**无独立计数接口**：优先取 `/bbs/app/profile/fav/folders` 顶层 `total` / `total_num` / `link_num` / `fav_num` / `count` / `num` 字段，都没有时按各收藏夹的 `link_num` / `count` / `total` 求和并跳过名称为「全部 / 全部收藏 / 全部收藏夹 / 所有收藏 / 全部内容」的伪收藏夹；若接口两处都不给数量则仍会显示 0，实际登录态的数值**未在真机上核对**；
- 阅读排版设置（字号 14~26sp / 行高 1.20~2.40× / 段间距 8~40dp）作用于帖子正文的段落、引用、标题、列表与纯文本块，**不改评论、标题栏与其它页面**；参考图里的「全局字体」需要打包字体资源，**未实现**；三个滑块带刻度点，松手时保存并实时生效，**未在真机上实测观感**；
- 游戏库：「热门游戏」已在真机验证（列表、免费 / 折后价 / 原价划线 / 折扣标签、滚动到底提示、点击卡片进入游戏详情页、返回后保留 Tab 与滚动位置）；「心愿单」Tab 已在真机验证（空态文案、本地搜索与无匹配提示、「在全站搜索并加入」、加入后列表显示与详情页移出后同步清空、强杀重启后心愿单仍在）；心愿单按账号保存在本机，**换设备或重装不会同步**，官方接口只有加入 / 移出、没有列表接口；「拥有游戏」`/game/owned_game/game_list` 匿名返回 `status=login`，测试账号未绑定 Steam、没有拥有游戏，因此仅验证了空态（「还没有拥有游戏」）——有数据时的列表与「已拥有」角标、未登录时的登录引导均未在真机验证；
- 浏览历史已改为云端接口（`/bbs/app/profile/history/visit`，需登录）：`wiki_article`（数据库）等类型的条目暂无落地页，点击提示暂不支持打开；云端接口的 `type` / `content` 字段按网页端 JS 与字段探测解析，**未在真机登录态逐条核对**；本机 `BrowseHistoryStore` 保留但不再写入；
- 搜索页按参考图改版后的取舍与限制：搜索页是主 Tab 根页面，返回箭头在「有输入或正在看结果」时清空回到发现页，否则回退二级页或切回首页 Tab；搜索框无独立搜索按钮，靠输入法搜索键提交；热榜条目点击统一按条目文字发起搜索（热榜中 `report_type == "game"` 且有 `report_id` 的游戏条目改为进入游戏详情页，搜索结果列表里的游戏条目仍按关键词搜索；新闻 / 小程序暂无对应落地页，接口 `report` 字段只解析保留）；序号颜色用接口 `index_color` 的起始色（接口给的是渐变色，未做文字渐变），缺失时回退 1 蓝 / 2 绿 / 3 橙 / 4+ 灰；条目缩略图按当前主题底色亮度选浅色图或深色图（`{"light","dark"}` 形式仅在接口以 JSON 字符串给出时生效）；标签底色优先接口渐变色，缺失时按「史低 / 热门」回退固定色；**新版搜索页与真实接口数据的渲染效果未在真机上实测**；
- 发帖页改版（社区流式胶囊 + 正文多行输入）、收藏页新样式与搜索页旧版改版只经过编译、单测与代码走查，**未在真机上实测视觉效果与交互**；
- 评论点赞：发送 `comment_id`、可选 `link_id` 与 `support_type`（1 点赞 / 2 取消），支持再次点击取消点赞；发表评论无图时不发送 `imgs` 字段，带图时用 `;` 连接并过滤空白项；**实测部分账号发表评论会被服务端直接拒绝「你的账号无法使用该功能，请前往官方 APP…」，网页端同样受限，属账号级风控限制，客户端无法绕过**；
- 收藏总数优先取 `/bbs/app/profile/fav/folders` 顶层 `cy_fav_num`，为 0 或缺失时回退到各收藏夹数量求和；**真实账号返回的 `cy_fav_num` 数值与「我的」页是否不再显示 0 未在真机上核对**；
- 阅读体验的实时预览只模拟正文排版（标题 + 两段示例文字），与真实帖子正文的细节（表情、图片、引用等）可能略有差异；「一键重置」恢复默认 16sp / 1.76× / 20dp，已是默认值时置灰不可点，**观感未在真机核对**；
- 关注功能：已支持关注 / 取关用户（用户主页按钮 + 取关二次确认）与「我的关注」聚合动态流（「我的」页关注统计可进入）；小黑盒接口**不提供独立的「好友（互关）列表」**，`UserProfile.friendNum` 仅解析保留，未做好友列表页面；
- 第十七轮改造（评论上传图片 / 表情面板 / 插眼、发帖表情与关联话题（上限 2 社区 / 5 话题 / 活动话题 1 个）、发帖发布设置（权限 / 创作计划 / 内容声明 / 转载权限与转载声明 / 转载来源站外与站内 / 其他声明）、草稿箱（列表 / 续编 / 删除）、沉浸式状态栏动态图标）：协议字段均按小黑盒网页端发帖 SPA 与线上接口实测实现，解析与表单有单测覆盖。**真机已验证**：保存草稿（含跳过标题 / 社区校验）、草稿箱列表 / 续编回填 / 修改再存 / 删除二次确认与刷新、草稿编辑页填标题选社区后发布进入帖子详情、空白草稿提示「正文内容不能为空，无法保存空白草稿」、评论编辑区与表情面板（点选插入 `[cube_xxx]` token）及服务端错误 toast 透传、沉浸式状态栏（浅色 / 深色多页面顶栏收起后内容进入状态栏下方、顶部状态栏遮罩（当时为 Haze 磨砂，v1.1.3 起改为自上而下渐变遮罩）、评论编辑遮罩与图片预览覆盖状态栏、关闭顶栏后各页顶部避让）、首页分类行随列表滚动 / 回滚 / 下拉刷新 / 点击跳转；**未能在真机端到端验证**：评论 / 带图评论 / 插眼的成功提交（当前测试账号被服务端限制「你的账号无法使用该功能，如有疑问请前往设置-帮助中心&问题反馈进行反馈」，脚本直连 `comment/create` 同样返回该消息，属账号级限制而非客户端问题）、发帖带图 / 话题 / 发布设置组合的线上提交、全屏视频覆盖层的状态栏图标；`schedule_ts`（定时发布）入口仅在网页端满足条件的账号出现，App 内只保留编辑回填不提供设置 UI；视频 / 文章草稿暂不支持 App 内编辑（提示到网页端编辑）；「我的插眼」独立列表页未做（插眼评论会正常展示在帖子评论区）；
- v1.2.0 底栏改造（真机已在折叠屏上逐一切换验证）：经典 / 悬浮 / OS4 玻璃 / 液体玻璃四种底栏样式、底栏磨砂实时模糊、悬浮底栏靠左 / 居中 / 靠右、拖拽调整底栏顺序与重启后保持均已实际核对；液体玻璃的折射模糊与拖动切换依赖 Android 13+ 的 RuntimeShader，低版本或设备不支持时自动降级为容器色 + 指示器胶囊（降级效果未在真机核对）；设置里旧的「使用悬浮导航栏」开关会自动迁移为「底栏样式 = 悬浮」；**一镜到底**在单栏列表（列表 / 瀑布流卡片、搜索、关注、用户主页列表）点开帖子时从卡片位置展开、返回收回卡片，已在真机用慢放抓帧核对，平行窗口双栏仍为滑入滑出；返回时若列表已经滚动，详情仍会收回到点击当时的卡片位置而不是新位置（未做实时追踪）；底栏磨砂模糊与液体玻璃的帧率 / 耗电未做量化测试。
- v1.2.1「我的」页精简与「关于玩聚」页已在真机核对：「我的」页顶栏右上角为小信封 + 齿轮两个图标，齿轮进入设置；设置底部「关于」分组只剩一项「关于玩聚」；关于页展示应用图标 / 名称 / 版本号、「更新」「项目」「其他」三组入口，检查更新可正常查询并 toast「当前已是最新版本」，自动检查更新开关默认开启并持久化，GitHub 仓库 / 版本发布走应用内网页页，免责声明与开源许可弹窗正常；「设置 → 关于」原内联的版本 / 开关 / 更新日志 / 免责声明已全部迁入关于页；未在真机核对的：关于页在折叠屏平行窗口下的截图、开源许可弹窗的实际渲染（仅编译与逻辑核对）、关闭顶栏时「我的」页功能卡里的「设置」兜底条目。
- v1.2.1 一镜到底衔接优化：入场改为 360ms 强调减速曲线（`CubicBezierEasing(0.05, 0.7, 0.1, 1)`），退场 280ms 柔和减速；入场 / 退场共用一条进度（`Animatable` 0↔1），中途返回直接从当前进度折返；正文透明度由 `heroContentAlpha`、容器透明度由 `heroContainerAlpha` 统一计算，容器在正文未显示时以列表卡片底色（`surfaceContainer`）起步并随正文淡入过渡到页面底色（`surface`）；已在真机以 10 倍慢速（`animator_duration_scale 10`）抓帧核对入退场起止（测完已恢复为 1），帧率与主观手感以正常速度下的实际观看为准。

## 免责声明

本项目仅用于学习 Compose / miuix 与网络协议分析，不提供任何内容存储或分发服务。请遵守小黑盒平台用户协议与相关法律法规，不要高频请求或滥用接口。因使用本项目产生的一切后果由使用者自行承担。

界面组件的第三方参考与许可说明见 [THIRD_PARTY_PORTS.md](THIRD_PARTY_PORTS.md)。
