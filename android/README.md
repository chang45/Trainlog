# TrainLog 原生安卓客户端

适用于 Android 8.0 及以上。应用使用 Java 17、Android SDK 35 和原生 View。手机端直接调用现有 Spring Boot 接口，不需要移动端数据库服务或 WebView。

## 安装与登录

1. 将当前版本 `android/docker/download/TrainLog-1.4.0.apk` 传到手机安装（执行构建脚本后生成）。可覆盖同签名、版本号更低的安装包。首次使用须登录或注册，之前的访客记录保留在应用数据中，不会自动上传或显示在账号下。
2. 使用网页版账号登录。局域网包预填 Docker 网关地址，可在登录页底部的「服务地址设置」查看。手机需要能访问电脑的局域网 IP 和 8443 端口。访客 Wi-Fi 或校园网可能隔离设备。
3. 已部署公网服务时，可把服务地址改为自己的 HTTPS 站点根地址。应用自动补上 `/api`。局域网测试证书仅用于该次构建指定的 IP，公网域名需要系统信任的证书。
4. 重启应用后自动向服务器验证加密保存的会话。凭证失效会回到登录页，服务器不可达时可重试或切换账号。训练草稿和识别任务按服务地址和用户编号隔离。点击「我的」右上角可同步。
5. 动作库的文案来自项目中的 116 项动作定义。74 个动作共用前端视频和封面，另外 42 个提供文字要点。公开分发前应确认现有素材授权。

## 与 Web 前端同步的功能

安卓端继续使用适配手机的原生 View，与 frontend 共用 Spring Boot 接口、账号及训练数据。

- 训练记录：按关键词、类型和日期筛选、分页、导出 CSV；独立快速新增、修改和删除记录，自动刷新热量估算状态。
- 完整训练：逐组重量、次数、休息秒数，计时与训练草稿；可以复制完整历史训练或指定日期的历史动作。
- 训练计划：查看不同计划、切换周次、明确设为当前、设置训练目标和查看年度任务完成率。
- 动作库：同步服务器动作，支持肌群、难度与器械筛选，播放线上教学视频；内置素材作为网络不可用时的备用。
- 饮食：三餐手动记录、拍照或相册识别、营养汇总、蛋白质参考值与当日训练热量。
- 3D 训练：细分肌群、旋转缩放、近 7/14/30 天训练日热力图、多选动作加入训练草稿。
- 其他模块：训练统计、日历、个人纪录和趋势、成就、通知分类与跳转、好友私信、AI 多会话、个人资料、修改密码、教练学员和管理员管理。

原生界面适配手机，不逐像素复制 Web 布局；网页版的个别高级渲染、鼠标悬浮交互及姿态分析仍需要单独验证或实现。

## 拍照识别饮食

进入「饮食」选择「拍照识别」或「从相册选择」，也可从底部加号进入拍照。预览照片后核对用餐日期和早、午、晚餐，点「确认并识别」。应用使用系统相机和图片选择器，确认时发送去掉元数据的压缩图。后台任务由现有 RabbitMQ 消费者处理，需要配置视觉模型。

手机端调用 `POST /api/diet/recognize/async`，网络超时重试沿用同一请求编号。返回任务编号后，应用在前台用 `GET /api/diet/tasks/{taskId}` 查询进度，切页或重新登录同一账号后可继续查看。后端成功时自动写入一次饮食记录。点击食物名称可更正估算值。

## 命令行构建

本机无需 Android Studio。Gradle 8.11.1、SDK Platform 35、Build Tools 35.0.0 和 JDK 17 即可。保留仓库中的 `frontend/src/assets/sprint.jpg` 和 `frontend/public/exercise-demos`，Gradle 在编译时复制素材。

在项目根目录执行以下 PowerShell 命令。已有当前 IP 的证书时，可直接执行构建脚本，不需要重新生成证书。

```powershell
# 需要新的局域网地址或证书时，先替换为本机实际 IPv4。
./android/docker/prepare.ps1 -Address 192.168.1.23
docker compose --project-directory android/docker -f android/docker/compose.yml up -d --force-recreate
./android/build-local.ps1
```

网关使用现有 trainlog-local-frontend 镜像和 trainlog-local_default 网络，转发到 trainlog-local-backend-1。启动前确保原 TrainLog 本机容器正在运行。证书有效期一年。更换 IP、更新证书时需要重建手机包并重新安装。不要把局域网证书安装为手机系统根证书。

构建脚本优先使用本仓库 `.tools/android` 下的工具，未找到时使用已配置的 JAVA_HOME、ANDROID_HOME 和 Gradle Wrapper。签名并检查 APK 后会同步到 `android/docker/download`。请单独安全备份 `android/.signing` 中的签名密钥与口令文件，后续覆盖安装需要相同签名。不要提交或分享该目录、`android/docker/tls` 和本地环境文件。

```powershell
# 只关闭新增网关，保留原 TrainLog 服务
docker compose --project-directory android/docker -f android/docker/compose.yml stop
```

## 本机连不上时

- 首先检查 Docker Desktop 和 TrainLog 后端。电脑访问 `http://127.0.0.1:8088/api/captcha` 应返回验证码 JSON。手机不能使用此回环地址连接电脑。
- 这台电脑有 MySQL 和 MySQL57 两个 Windows 服务，均使用 3306。项目的完整数据目录属于 MySQL57。如果重启后页面报 502，先检查端口占用和后端启动日志。确认其他应用没有在使用旧实例，再切换服务。不要在旧库重新执行初始化 SQL。
- 局域网证书绑定的是打包时的 IP。电脑换网后，按上面的命令更新证书、重新部署网关并覆盖安装新版。若仍显示旧地址，退出账号后在登录页更新服务地址。改用稳定的公网 HTTPS 域名时无需重新打包。
- 网关的自签名证书仅供应用使用。安装时优先直接把 APK 文件传到手机，避免在浏览器安装或信任额外的证书。

## 测试

配置 JDK 17 和 SDK 后，在 android 目录运行 `.\gradlew.bat testDebugUnitTest lintDebug`。验证已运行的本机网关时，先设置 `$env:TRAINLOG_GATEWAY_TEST='1'`。该测试仅使用验证码和无效登录凭证，验证识别等接口的鉴权。页面渲染测试的截图位于 `app/build/screens`，其中 example、meal 和合成预览使用测试数据。识别流程测试通过模拟相机回传和模拟任务响应完成，不消耗视觉模型额度。



