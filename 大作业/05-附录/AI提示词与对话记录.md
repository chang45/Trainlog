# TrainLog 健身记录与教练协作平台｜AI 提示词与对话记录

s26051403 刘文杰 · 个人项目 · 2026-12-21 整理

第一部分收录三段本机可恢复的会话，共 10 条用户消息和 41 条助手消息，保留各会话内部顺序。省略附件、机器路径中的个人信息、工具输出及环境说明。第二部分补充其他会话中可核实的提示词和历史答复摘要。现有资料不足以还原全部历史逐字稿。开发过程中的方案曾多次调整，验收以提交源码和测试记录为准。

## 一、原始会话正文

### 1．前后端框架、训练打卡与后端分层

**用户 · 1**

你先帮我建立一个front 前端是关于训练记录的最好帮我建立的简约一点登录注册最好都有登录可以采用之前的登录模块的部分   后端帮我用springboot构建好项目的框架

**助手 · 2**

我先看一下 `TrainLog` 里现有的代码和“之前的登录模块”，再决定是复用还是重建。

**助手 · 3**

工作区目前是空的。我去本机找一下你提到的“之前的登录模块”，看看能不能直接复用。

**助手 · 4**

找到了 `E:\登录模块`，是一个 Vue + Spring Boot 的完整登录模块。我先把它的接口和鉴权约定读清楚，再在这个基础上做训练记录应用。

**助手 · 5**

登录模块的接口约定已经清楚了：JWT + 图形验证码 + 统一 `{code,message,data}` 返回。我现在确认本机 JDK / Maven / Node 的可用性，同时读完剩余几段后端代码。

**助手 · 6**

环境确认：本机有 JDK 22、Maven 和 Node 18，可以直接编译运行。我会沿用原登录模块的 JWT + 图形验证码 + BCrypt 那套鉴权，把训练记录做成一个独立的“训练日志”应用。

**助手 · 7**

开始搭建项目骨架。后端先把登录/注册/验证码/JWT 这套接口迁移过来，再在其上增加训练记录和统计接口。

**助手 · 8**

后端主要代码已就位，现在编译一次，先排掉语法和依赖问题，再做联调。

**助手 · 9**

后端已编译通过。接下来写前端：左侧导航 + 概览/记录/统计三个页面，登录注册沿用原模块的验证码流程，视觉上做成更轻的极简风格。

**用户 · 10**

继续操作

**助手 · 11**

继续：把统计页和登录/注册页补齐，然后直接构建、启动并跑通接口。

**助手 · 12**

前端页面写完了，现在安装依赖并做一次生产构建，检查模板或语法问题。

**助手 · 13**

构建时 Vite 与当前 Node 的运行时不兼容，我先定位并换一个可用的启动方式。

**助手 · 14**

构建通过（直接调用 Vite 的方式）。现在启动后端，验证登录、训练记录的增删改查和统计接口。

**助手 · 15**

接口联调全部通过：登录、鉴权、记录增删改查、搜索、统计、注册都正常。我再检查一下中文返回和页面实际渲染效果。

**用户 · 16**

向github每日提交代码模块一样设置方块绿色代表打开了

**用户 · 17**

打卡

**助手 · 18**

明白，你想要一个类似 GitHub 贡献图的“打卡”日历：每天一个方块，有训练就变绿。我加到概览页，点方块还能直接补记那天的训练。

**助手 · 19**

页面已经能正常渲染，我看一下截图，重点检查新加的打卡日历和整体排版。

**助手 · 20**

截图里发现打卡方块的颜色被基础样式覆盖了，全是灰色。我把等级色规则提到更高优先级，再看一次。

**助手 · 21**

打卡日历、记录页和统计页都渲染正常了。接下来补启动脚本、MySQL 建表脚本和项目说明，并做最后的移动端检查。

**用户 · 22**

后端我只需要给我把模块分开剩余代码我自己写 我想练习后端能力

**助手 · 23**

收到，后端到这里就停，不再继续写业务代码。我把现有后端按职责拆成 Maven 多模块，让训练模块成为你可以直接上手改写的独立部分。

**助手 · 24**

模块拆分时目录移动遇到同名冲突，我先检查当前文件位置再修正，代码内容不受影响。

**用户 · 25**

分成像苍穹外卖的那种代码模块controller serverice mapper分开的模块 还有config utils还有constant 这些

**助手 · 26**

明白，改成“苍穹外卖”那种单工程分层结构：controller / service / service.impl / mapper / entity / dto / vo，再加 config、utils、constant、exception、handler、interceptor。前面拆的 Maven 多模块我撤掉。

**助手 · 27**

现在按新的目录结构重写后端骨架：单工程、分层清晰，训练接口保留可运行的参考实现，方便你直接在 `service/impl` 和 `mapper` 里改。

**助手 · 28**

分层目录已经生成并编译通过。现在启动一次，确认迁移后的登录、训练记录和统计接口都正常。

**助手 · 29**

脚本本身没问题，是 Windows PowerShell 按 GBK 读取 UTF-8 中文导致的解析错误。我给启动和测试脚本加上 UTF-8 BOM，再重新跑测试。

**助手 · 30**

重构后的后端已通过 12 项冒烟测试。我再用新后端启动前端，确认页面联调没有受影响。

**助手 · 31**

我先确认一下后端当前的分层结构和运行状态，然后给你完整说明。

**助手 · 32**

结构确认无误。我再确认一下前后端服务和测试结果。

**助手 · 33**

后端已经按苍穹外卖那套分层方式拆好了，单工程分层（不是 Maven 多模块），前端那块功能和打卡日历不受影响。

## 后端目录结构

```text
com.trainlog
├── controller      接收请求、参数校验、返回 Result
├── service         业务接口
│   └── impl        业务实现
├── mapper          数据访问
├── entity          数据库实体
├── dto             前端传入的参数
├── vo              返回给前端的对象
├── config          BCrypt、MVC、初始化数据
├── interceptor     JWT 登录拦截
├── context         BaseContext，存当前用户 id
├── utils           JWT、验证码、IP 工具
├── constant        训练类型、JWT 常量
├── exception       BizException
├── handler         全局异常处理
├── properties      application.yml 的配置映射
└── result          Result、PageResult
```

实际文件都在这：[backend/src/main/java/com/trainlog](TrainLog/backend/src/main/java/com/trainlog)

## 你的练手入口

训练模块我保留了一份能跑通的参考实现，方便你对照接口和调试，你可以直接重写中间几层：

[TrainingController.java](TrainLog/backend/src/main/java/com/trainlog/controller/TrainingController.java) → [TrainingService.java](TrainLog/backend/src/main/java/com/trainlog/service/TrainingService.java) → [TrainingServiceImpl.java](TrainLog/backend/src/main/java/com/trainlog/service/impl/TrainingServiceImpl.java) → [TrainingRecordMapper.java](TrainLog/backend/src/main/java/com/trainlog/mapper/TrainingRecordMapper.java)

一次新增记录是怎么走的：

```text
POST /api/training/records
  → JwtTokenInterceptor 校验 token，把 userId 放进 BaseContext
  → TrainingController 接收 TrainingRecordDTO
  → TrainingService（接口）
  → TrainingServiceImpl 校验类型、日期，组装 TrainingRecord
  → TrainingRecordMapper 保存
  → 返回 TrainingRecordVO，包成 Result
```

Controller 不碰数据库，ServiceImpl 不碰 HTTP，Mapper 只管持久化，跟苍穹外卖的职责划分是一致的。

两点说明：

- `mapper` 现在用的是 Spring Data JPA 接口。如果你想练 MyBatis，只需要替换 `mapper` 这一层和加对应的 XML 映射，上层代码不用动。
- 登录注册是从你本机那个登录模块搬过来的：BCrypt 密码、图形验证码、JWT、IP 限流、失败锁定都在，属于能直接用的部分。

## 验证情况

刚才重新跑了一遍：

- 后端冒烟测试 **12 项全部通过**：登录、当前用户、训练类型、分页、新增、修改、统计、删除、未登录 401、注册自动登录、账号之间数据隔离。
- 前端构建通过，页面没有控制台报错。

## 现在就能打开

- 前端：`http://127.0.0.1:5173`
- 后端：`http://127.0.0.1:8081`
- 演示账号：`admin / 123456`

启动和 MySQL 切换写在 [README.md](TrainLog/README.md) 里，分层职责、加新业务模块的步骤、常见坑整理在 [backend-guide.md](TrainLog/docs/backend-guide.md)。

如果你想让训练模块彻底变成空壳（接口留着、`TrainingServiceImpl` 里只留 TODO），我可以直接清空，你从零写一遍会更有练习效果。

### 2．动作库内嵌演示（初期方案，首条消息附有参考图）

**用户 · 1**

我现在需要你给我的动作库中生成一些 3D健身动画 例如这种 我现在需要用户打开能直接看的模式而不是跳转到b站

**助手 · 2**

我先看一下项目里现有的动作库页面和数据结构，再确定 3D 动画应该接在哪里、用什么方式展示。

**助手 · 3**

项目里已经有一个 2D 示意人体，我会把它升级成真正的 3D 演示：可旋转、带肌肉高亮，并覆盖动作库里每个动作的一套动画。我先把 3D 渲染库装好。

**助手 · 4**

现在开始实现 3D 角色和动画引擎。先写可重复使用的人体模型构建模块。

**助手 · 5**

3D 模型和器械都写好了。接下来把动作库详情改成直接在页面里播放 3D 演示，视频作为可切换的备选。

**助手 · 6**

我先做一个临时的姿态检查页，把 21 个动作的关键帧一次性渲染出来，逐张检查姿势是否自然。

**用户 · 7**

[https://www.bilibili.com/video/BV1pio3B2EhT/?spm_id_from=333.337.search-card.all.click](https://www.bilibili.com/video/BV1pio3B2EhT/?spm_id_from=333.337.search-card.all.click)  结合这个视频给我生成动画

**助手 · 8**

我先看一下这个视频演示的是哪个动作，再按视频里的姿势来调整动画。

**助手 · 9**

视频是「3D 动画：杠铃深蹲」，讲的是杠铃深蹲的不同做法。我会把深蹲按视频里的标准动作重做：杠铃稳稳压在斜方肌上、髋部后坐、下蹲到大腿平行以下，然后再看其他动作的姿势。

**助手 · 10**

桌面端效果已经不错了。我把手机端改成先显示动画，再放动作要点，避免用户还要往下滑才能看到 3D。

**助手 · 11**

主要流程都通了。现在清理临时调试页、删掉不再使用的旧 2D 组件，并做最后一次构建检查。

**助手 · 12**

3D 动作演示已经接进动作库：点开任意动作卡片，就会直接在页面里播放 3D 动画，可以拖动旋转、滚轮缩放，不再跳转 B 站。

**做了什么**

- 用可动的 3D 人体模型替换了原来的平面示意图，带肌肉高亮（红色主肌群、浅橙辅助肌群）、器械、阴影和地面光圈。
- 为动作库 21 个动作分别写了动画，包括杠铃卧推、引体向上、硬拉、深蹲、腿举、箭步蹲、侧平举、面拉、卷腹、跑步、跳绳等。
- 深蹲按你发的「3D 动画：杠铃深蹲」重做：杠铃压在斜方肌上，髋部后坐、躯干前倾、下蹲到大腿平行以下，脚掌保持贴地。
- 播放器有播放/暂停、重播、0.5×/1×/1.5× 速度、自动旋转、全屏，并显示当前阶段（如下蹲/站起）和次数。
- 动作详情改成「3D 演示 + 要点」的布局；如果后台配过视频，会多出「视频教学」标签页，3D 仍是默认打开的。没配视频的动作不再出现「去 B 站」按钮。
- 手机端调整为标题 → 3D 演示 → 动作要点，打开就能看。

**实现位置**

- [Exercise3DPlayer.vue](TrainLog/frontend/src/components/Exercise3DPlayer.vue)：播放器、灯光、相机控制、UI
- [mannequin.js](TrainLog/frontend/src/three/mannequin.js)：人体模型与骨架
- [exercises.js](TrainLog/frontend/src/three/exercises.js)：21 套动作关键帧
- [props.js](TrainLog/frontend/src/three/props.js)：杠铃、哑铃、卧推凳、引体架、绳索器械
- [ExercisesView.vue](TrainLog/frontend/src/views/ExercisesView.vue)：动作库详情页改造

**验证情况**

- `npm run build` 通过；3D 代码单独打包，只在打开动作详情时加载（主包 320 KB，3D 分包 531 KB），不影响其他页面首屏。
- 用浏览器实际打开并截图检查了桌面端和手机端；连续打开深蹲、引体向上、杠铃卧推并关闭，控制台无报错。
- 后台新增的动作会先按名称关键词匹配动画，匹配不到时按肌群兜底，因此不会出现空白演示。

需要说明的是，模型是程序化生成的风格化人体，手部抓握杆位属于近似对齐，细看不像真人视频那样精确；如果想把某个动作改成更严格的轨迹（比如保加利亚分腿蹲、硬拉的不同变式），可以继续按动作名单独调关键帧。本地预览服务现在运行在 `http://127.0.0.1:5173`，打开「动作库」即可查看。

### 3．聊天气泡和头像上传

**用户 · 1**

你在给我的对话模块气泡 给我优化一下写的漂亮点

**助手 · 2**

我先查看项目中对话模块的前端文件，确认当前气泡的结构和样式。

**助手 · 3**

ChatView 现在用的是旧的暖米色和橙色风格，跟应用里新的蓝色设计系统不一致。我会按现有设计变量重做气泡层次、间距和输入区，并顺手补上日期分组和连续消息的处理。

**助手 · 4**

气泡样式已经改完并通过生产构建。接下来我在浏览器里实际打开聊天页，检查间距、分组和移动端宽度下的效果。

**助手 · 5**

对话页的气泡已经整体重做，改为与应用一致的蓝色设计系统，不再是原来的橙色气泡。

主要变化：

- **气泡层次**：自己的消息使用蓝色渐变、右下角收角；对方消息是白色浮层、左下角收角，并加了更柔和的光晕和阴影。
- **连续消息合并**：同一个人 3 分钟内的消息会自动收紧间距、隐藏重复头像，只在每组末尾显示时间。
- **日期分隔**：跨天消息自动显示「今天 / 昨天 / 12月13日」。
- **聊天头部**：渐变头像、连接状态胶囊、返回按钮悬停效果。
- **输入区**：胶囊形输入框和圆形发送按钮，聚焦时有蓝色光圈，发送禁用状态更清楚。
- **图片消息**：改成圆角图片卡片。
- **空状态**：加入了图标和引导文案。
- **AI 助手**：同步把旧橙色气泡改成相同蓝色渐变，两个对话页面风格保持一致。

改动文件：[ChatView.vue](TrainLog/frontend/src/views/ChatView.vue)、[AssistantView.vue](TrainLog/frontend/src/views/AssistantView.vue)。

已用 Node 20 跑通 `npm run build`。刷新 `localhost:5173` 的聊天页即可查看。浏览器截图检查没能完成，因为环境无法确认当前 Edge 页面地址是否允许访问，因此本次以构建验证为准。

**用户 · 6**

可以设置个人头像模块 有一个通用的updateController 上传到oss上

最后一条头像请求的后续答复见第二部分摘要。

## 二、主题摘录与应用提示词

**记录范围**　收录可查到的 TrainLog 开发对话，依主题排列。同一主题中的多轮反馈按先后合并展示。引文保留原有措辞和错别字，省略图片、格式标记和冗长日志。标为“需求摘要”或“AI 回复摘要”的内容由历史记录归纳，不能用作逐字引文。未取得完整导出，无法核对的回复留缺。文末附应用运行时的提示词代码，未收录用户业务聊天数据。

### 01　界面与登录

**用户原文节选**

> 给我的ui改好看一点
>
> 你帮我重新设计一下ui  这个ui太烂了
>
> 你直接给我在fronted前端页面改好
>
> 能把左边的小人动起来吗
>
> 这个太抽象了  这个看着不太合理
>
> 优化一下页面内的卡片特效   用这个当作主页 做成动态的把图刻画的清晰
>
> 可以给我项目中的卡片改的好看一点吗
>
> 侧边栏修改一下让项目更加美观一点  而且主页面浮现的时候加上一点特效

**AI 回复摘要**　登录和注册共用布局，验证码支持刷新，移除明文演示密码。首页封面、人物、训练数据卡和图表依次出现，并兼顾系统减少动画的设置。

**用户追问原文**

> 侧边在修改一下  太花里胡哨了  要简约大气的
>
> 优化一下侧边栏  改为别的样式 这个样式太丑了
>
> 优化一下fronted的侧边栏  改为别的样式 这个样式太丑了
>
> 你看看页面中那些地方的ui还可以继续优化 帮我优化一下尽量符合健身的主题

**AI 回复摘要**　初版深色浮动导航改为白色底、浅蓝选中区域和蓝色指示条。支持折叠并记住状态。早期一次调整因工作区无法访问中断，后续回复记录了构建和交互测试。

### 02　主页权限与训练任务匹配

**需求摘要**　移除登录页热身区，避免用户跳过登录直接进入卡片预览。主页可操作卡片应能跳转或筛选，只读卡片保留毛玻璃效果。

**AI 回复摘要**　受保护页面先请求 `/api/auth/me` 校验身份。首页指标卡支持跳转，训练类型卡打开筛选结果，今日训练提供快捷入口。

**用户原文节选**

> 做完这些工作帮我上传一下git
>
> 现在有一个逻辑问题  比如我现在完成一个爬坡任务 只能算是 我本周计划完成一项
>
> 成就这边现在的样式很乱帮我再调整一下

**AI 回复摘要**　当计划同时含有“爬坡”和“任意有氧”时，先将爬坡训练分配给类型明确的项目。该训练的编号不再参与第二次匹配。早期回复记录了本地提交，未据此认定远端推送成功。

**核对位置**　`frontend/src/utils/planMatches.js` 与 `frontend/tests/planMatches.test.js`，测试覆盖一次爬坡、两次爬坡和重复项目。

### 03　识别状态、成就与聊天

**用户原文节选**

> 现在还有个问题  你再识别图片的时候  比如现在用户再识别中  你切换别的页面再切回来 不会显示正在识别中 很影响用户体验
>
> http://localhost:5173/achievements   现在这个路由下的页面很乱帮我
>
> 现在能布恩那个我完成成就后 弹出一个成就呢
>
> 好的   现在这个对话部分有点问题 我想让他可以下拉  的 输入框要显示给用户
>
> 这个聊天气泡可以换一些好看的

**AI 回复摘要**　成就弹窗显示徽章名和达成条件，同时解锁多枚时合并提醒，提供继续训练和查看成就两个入口。其余几项的逐轮答复未取得。

**核对位置**　运行截图 06、07、09、10。静态截图不能证明跨页面状态恢复，复测时应在识别结束前离开并返回页面。

### 04　教学素材、姿态识别与对象存储

**需求摘要**　动作库改用动画类教学视频，去除边缘留白，教练和管理员通过 OSS 访问素材。姿态识别页面需要更清楚地展示关键点与指标解释。用户还询问过如何下载相关资源。

**AI 回复摘要**　管理员教学素材采用私有 OSS，保存稳定地址，播放时取得临时签名。历史回复记录了 42 个动作的视频和封面迁移。姿态识别页面的完整答复未取得。

**用户原文节选**

> `frontend-public`   这些资源是上传到oss上了 吗
>
> 也可以把他存在oss中

**AI 回复摘要**　按文件核验了 43 个视频、43 张封面和首页背景图，随后清理本地副本。动作条数和媒体文件数是两个统计口径。此次整理没有重新访问私有存储。

**核对位置**　`TrainingExerciseMediaTests` 验证上传失败、签名范围、稳定地址和本地路径限制。

### 05　饮食识别与 RabbitMQ

**用户原文节选**

> 假设 AI 识别成功，饮食记录已经写入数据库，但是更新任务成功状态之前服务突然宕机。消息重新消费时，就存在重复生成饮食记录的风险。
>
> 消费者幂等性设计。
>
> 数据库唯一约束防止重复写入。
>
> 条件更新实现任务抢占。
>
> 饮食记录写入与任务成功状态更新放在同一个数据库事务中。
>
> 超时任务恢复与有限次数重试。
>
> 管理员死信消息管理和手动重试。

**用户后续原文**

> 待会写完你告诉我改了什么
>
> 你帮我检查一下现在的rabbitmq有没有问题
>
> 你帮我检查一下现在的rabbitmq有没有问题
>
> 或者说有没有哪里不合理的地方
>
> 你现在帮我改代码吧  看看哪里有不合理  不合理的进行修改
>
> 你帮我执行这个sql吧

**AI 回复摘要**　消费者按条件抢占任务，有效租约期间续期。饮食记录与成功状态在同一事务写入，数据库唯一索引提供第二层保护。增加超时恢复、重试次数上限、管理员重放、启动时结构检查和消息转换测试。早期只通过编译及单测，随后执行了可靠性迁移。

**核对位置**　`backend/sql/diet_recognition_reliability.sql`、`DietRecognitionIntegrationTests`。后续测试记录包含写入中间失败回滚、失效消费者回写和真实死信队列验证。

### 06　个人头像与接口文案

**用户原文节选**

> 可以设置个人头像模块 有一个通用的updateController 上传到oss上
>
> 你帮我执行sql吧
>
> 登录成功  把这些字放到constant里面吧  规范一点
>
> 扫描一下这些Controller 吧这些return Result.success("图片已上传", aliOssUtil.upload(file.getBytes(), objectName));消息放在constant
>
> 我是否应该再加入一个教练角色呢   他应该多一些什么功能

**AI 回复摘要**　复用 `/admin/common/upload` 上传头像，资料接口校验地址并保存至 `sys_user.avatar_url`。侧边栏、聊天和 AI 助手展示头像。后续记录显示头像迁移已执行。控制器文案调整的逐条回复未取得。

### 07　教练权限与周计划

**需求摘要**　新增教练角色。教练发出邀请，学员接受后建立关系，解除后停止访问。先讨论训练点评，随后明确删除点评入口。

**用户原文节选**

> 你再自检一下
>
> 在帮我优化一下界面 界面太难看了
>
> 点评这个部分没必要了吧
>
> 样式太丑了  在修改 吧丑的地方都修改一下
>
> 你有没有觉得这个很奇怪呢
>
> 你调整吧
>
> 再换个吧  换之前的那种多个图标的一个图标吧
>
> 我想的是教练给用户新建一个计划表
>
> 默认的是本周的计划
>
> 教练可选择学员的计划并更改
>
> 可以  改吧
>
> 有点小bug你自测一下
>
> 自测一下问题

**AI 回复摘要**　教练可以查看并修改已绑定学员的自建计划和教练计划。只同步本周及将来的待完成任务，保留已完成项目与历史周。早期回归报告记录了权限测试和数据库集成测试。后一次复测因工作区断开而中止。

**核对位置**　`CoachAccessTests` 与 `CoachMapperIntegrationTests` 相关用例，重点核验越权编辑、历史保护和解绑后访问。

### 08　课程交付与工程清理

**用户原文节选**

> 这个是作业要求得分高的都要满足  吧这个文件中没用的东西都给我删除 留下有用的 把内容规整一下

**AI 提问原文**　你希望我整理的是哪一部分？

**用户回答原文**　整个 TrainLog 工程（包含开发源码和临时文件）

**用户原文**　继续执行  里面的内容需要全部满足

**AI 提问原文**　作业最终提交的身份信息（学号、姓名、是否组队及组员分工）是什么？如暂时不方便提供，我先保留待填写项。

**用户回答原文**　就我一个s26051403 刘文杰 没有组队

**AI 提问原文**　在线演示环境准备采用哪一种？

**用户回答原文**　使用现有本机环境验证，之后由我提供云端或校园网部署地址

**AI 回复摘要**　交付材料包括五视图说明、架构图、决策记录、开发工具、源码、演示与测试证据。提交副本排除本地配置、依赖和构建缓存。后续待确认事项包括正式演示、线上地址和本人 AI 使用声明。

**用户追问原文**　这个文件中没有可以删除的吗

**核对位置**　原提问附带工程目录截图，随后转入第 04 节所述的静态素材迁移。

### 09　并发问题排查与两阶段改造

**用户原文**

> 然后你看看我的内容哪里还需要处理并发

**AI 回复摘要**　排查覆盖好友申请、AI 助手、训练计划、教练管理、饮食识别、WebSocket、登录、资料、日志及重复提交。

**用户原文**

> 那把前五点给我改改把
>
> 继续把别的并发需求给我做了

**第一阶段核对**　测试记录包括双向好友操作、同一用户的 AI 任务占用、计划激活和旧版本冲突、教练绑定竞争、识别任务去重及配额限制。此段依据测试材料整理。

**用户原文，保留表格内容**

| 模块 | 需求 |
| --- | --- |
| WebSocket 聊天 | 多设备连接管理、消息发送幂等、异步发送队列、断线重连、已读状态竞争 |
| 登录注册 | 分布式锁过期保护、登录次数原子更新、账号锁定状态一致性 |
| 个人资料 | 并发修改的数据覆盖和事务一致性 |
| 操作日志 | 线程池过载保护、日志丢弃监控 |
| 全局接口 | 重复提交防护、并发异常处理 |

> 给这些更新一下
>
> 执行完在自测一下
>
> 你看这些并发需求都执行完了吗

**AI 回复摘要**　第二阶段加入消息编号去重、连接级发送队列、增量补拉和已读游标，登录使用原子计数和带归属校验的锁。个人资料采用版本冲突检测，日志增加拒绝与写入失败计数，接口增加重复请求防护。2026-12-18 回归记录为后端 42 项、前端 3 项通过，生产构建成功。完整多浏览器和跨实例压测未覆盖。

**核对位置**　`backend/sql/concurrency_upgrade.sql`、`backend/sql/concurrency_upgrade_phase2.sql`、`docs/test-results.md`、`docs/verification.md`。

### 10　缺陷审查与开发环境

**用户原文**　现在不需要完善了 你看看我的项目还有什么bug吗

**AI 回复摘要**　排查指出账号切换后的 AI 会话和饮食任务隔离、聊天已读与滚动、计划同步与清空、网络错误引起登录状态变化、CSV 筛选等风险。这些是当时的审查意见，尚不能据此断定在当前版本都可复现或均已修复。

**用户所附日志节选**

```text
There is insufficient memory for the Java Runtime Environment to continue.
Native memory allocation (mmap) failed to map 65536 bytes. Error detail: Failed to commit metaspace.
```

**AI 回复摘要**　IDEA 构建进程无法提交新的元空间内存，当时诊断指向 Windows 虚拟内存不足。日志里的本机目录、进程信息及完整启动参数已省略。

### 11　本次材料整理

**用户原文**

> 提交完整设计报告，需包含五视图设计全部内容
>
> 运行流程截图及相关测试案例
>
> 全部源码及数据库建表sql
>
> 所有与ai提示词的聊天记录    这个给我单独写一个文件里关于这个项目的

**AI 回复原文节选**　我会先核对 TrainLog 的作业要求、源码、数据库脚本和已有截图，再把能找到的项目 AI 对话单独整理成文件，标清原文和摘要。

**整理说明**　归档按原有设计报告、提交源码、测试结果、截图以及可核对的项目对话编排。本人签字和 AI 参与比例仍需本人按实际情况填写。

### 附录　应用运行时的 AI 提示词

下列内容由提交副本的 Java 源文件直接提取。保留动态拼接变量，以便区分固定指令与每次请求传入的内容。源码位置为 `backend/src/main/java/org/examplexxx/trainlog/service/impl/`。

### 健身助手「小练」 · AssistantServiceImpl.java

```java
return "你是 TrainLog 应用的健身 AI 助手，名叫「小练」，帮助用户解答健身、营养、恢复、训练计划相关的问题。\n"
                + "回答要求：\n"
                + "1. 用中文，口语化、简洁，分点作答；\n"
                + "2. 涉及用户数据时说明来源（如「最近 7 天」），不要编造；\n"
                + "3. 不确定的医学问题建议咨询专业人士；\n"
                + "4. 单次回答控制在 300 字以内。\n\n"
                + "【用户数据】\n"
                + buildDataSummary(userId);
```

### 图片饮食识别 · DietRecognitionServiceImpl.java

固定指令　`.instructions("你是营养师，只输出 JSON。")`

```java
String prompt = "你是营养师。请识别这张图片里的食物，估算这一餐的总热量和三大营养素。\n"
                + "餐次：" + mealLabel(mealType) + "。\n"
                + "只返回 JSON，不要 markdown，不要多余文字。格式："
                + "{\"foodName\":\"食物名\",\"calories\":整数,\"protein\":数字,"
                + "\"carbs\":数字,\"fat\":数字,\"reason\":\"不超过 40 字的中文说明\"}\n"
                + "单位：热量千卡，蛋白质/碳水/脂肪克。";
```

### 训练热量消耗 · CaloriesServiceImpl.java

固定指令　`.instructions("你是专业运动科学教练，擅长估算训练能量消耗。你只输出 JSON，不输出任何解释性文字。")`

```java
private String buildPrompt(CaloriesDTO request, TrainingType type,
                               BigDecimal height, BigDecimal weight, SysUser user) {
        StringBuilder sb = new StringBuilder();
        sb.append("请根据以下训练数据估算消耗的热量。\n");
        sb.append("用户：身高 ").append(height == null ? "未知" : height + " cm")
                .append("，体重 ").append(weight == null ? "未知" : weight + " kg").append("。\n");
        if (user != null && user.getAge() != null) {
            sb.append("年龄：").append(user.getAge()).append(" 岁。\n");
        }
        if (user != null && user.getGender() != null) {
            sb.append("性别：").append(genderLabel(user.getGender())).append("。\n");
        }
        sb.append("训练项目：").append(type.getLabel())
                .append("（").append("STRENGTH".equals(type.getCategory()) ? "力量训练" : "有氧训练")
                .append("）。\n");
        sb.append("训练时长：").append(request.getDurationMinutes()).append(" 分钟。\n");
        if (request.getDistanceKm() != null) {
            sb.append("距离：").append(request.getDistanceKm()).append(" 公里。\n");
        }
        if (request.getSets() != null || request.getReps() != null || request.getWeightKg() != null) {
            sb.append("力量参数：");
            if (request.getSets() != null) {
                sb.append(request.getSets()).append(" 组");
            }
            if (request.getReps() != null) {
                sb.append(" × ").append(request.getReps()).append(" 次");
            }
            if (request.getWeightKg() != null) {
                sb.append("，负重 ").append(request.getWeightKg()).append(" kg");
            }
            sb.append("。\n");
        }
        if (request.getIntensity() != null) {
            sb.append("主观强度 RPE（用户自己感受，1-10）：")
                    .append(request.getIntensity()).append("/10。\n");
        }
        sb.append("估算时请结合体重、项目、时长与强度，给出一个合理整数。\n");
        sb.append("只返回 JSON，不要 markdown，不要多余文字。格式：")
                .append("{\"calories\": 整数, \"reason\": \"不超过 40 字的中文说明\"}");
        return sb.toString();
    }
```

### 每日能量需求 · DailyCaloriesServiceImpl.java

固定指令　`.instructions("你是运动营养师，只输出 JSON，不输出任何解释性文字。")`

```java
private String buildPrompt(BigDecimal height, BigDecimal weight, Integer age, String gender) {
        return "用户：" + age + " 岁，" + genderLabel(gender)
                + "，身高 " + height + " cm，体重 " + weight + " kg。\n"
                + "请按轻度活动（每周 1-3 次训练）估算每日总消耗（TDEE），"
                + "并给出基础代谢率（BMR）。\n"
                + "只返回 JSON，不要 markdown，不要多余文字。格式："
                + "{\"bmr\": 整数, \"tdee\": 整数, \"reason\": \"不超过 40 字的中文说明\"}";
    }
```

### 蛋白质需求 · ProteinServiceImpl.java

固定指令　`.instructions("你是运动营养师，只输出 JSON，不输出任何解释性文字。")`

```java
private String buildPrompt(BigDecimal height, BigDecimal weight, Integer age, String gender) {
        StringBuilder sb = new StringBuilder("用户：");
        if (age != null) {
            sb.append(age).append(" 岁，");
        }
        if (gender != null) {
            sb.append("MALE".equals(gender) ? "男" : "女").append("，");
        }
        sb.append("体重 ").append(weight).append(" kg");
        if (height != null) {
            sb.append("，身高 ").append(height).append(" cm");
        }
        sb.append("。\n")
                .append("请给出每日蛋白质推荐量，单位克/天：\n")
                .append("1. normal：正常维持（普通活动）\n")
                .append("2. bulk：增肌（力量训练）\n")
                .append("只返回 JSON，不要 markdown，不要多余文字。格式：")
                .append("{\"normal\": 整数, \"bulk\": 整数, \"reason\": \"不超过 40 字的中文说明\"}");
        return sb.toString();
    }
```


## 三、核对材料

- [开发工具使用日志](../02-开发Skill/usage-log.md)记录具体场景和修正。
- [测试明细](../03-源码/docs/test-results.md)列出用例与结果。[验证说明](../03-源码/docs/verification.md)给出环境与范围。
- [AI 使用说明](AI%20使用说明.md)另列修改案例和待本人确认的声明。

