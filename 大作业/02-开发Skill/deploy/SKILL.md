---
name: deploy
description: 使用 docker-compose 启动 TrainLog 全栈环境（MySQL/Redis/RabbitMQ/后端/Nginx）。当用户要求“部署”“一键启动”“演示环境准备”时使用。提供健康检查与排错提示。
---

## 适用场景

- 课程演示前 10 分钟内拉起全套环境
- 本地联调不想逐个安装中间件

## 前置条件

- 已安装 Docker 与 docker-compose
- 已在项目根目录准备 `.env`（数据库密码、OSS、Ark 密钥）

## 执行步骤

1. 复制 `.env.example` 为 `.env` 并填写密钥
2. 运行 `scripts/deploy.sh`（等价于 `docker compose up -d --build`）
3. 等待健康检查通过：MySQL/Redis/RabbitMQ/后端
4. 浏览器访问 `http://localhost`（Nginx）

## 强制约束

- 镜像/容器中不得写入明文密钥
- 数据库初始化脚本放 `backend1/TrainLog/sql/`
- 生产环境需替换默认密码与 JWT Secret

## 输出物

- 运行中的容器列表
- 健康检查结果

## 自检清单

- [ ] 5 个服务均为 healthy/running
- [ ] 前端可访问
- [ ] `/api/auth/me` 返回 401（未登录）而非 500
- [ ] 后端日志无连接错误

## 常见错误与反例

- 反例：复制开发机 application-dev.yml 或 .env 到镜像；正确：从公开示例构建并注入运行环境变量。
- 反例：仅下达 docker compose up 就声称已经上线；正确：检查容器状态、接口与三角色实际登录，验证公网/校园网可达性。
