# TrainLog 本机 Docker 部署

此方式只启动前端、后端、Redis 和 RabbitMQ，复用宿主机现有的 MySQL 数据库，不增加 MySQL 容器。请保持 Docker Desktop 和本机 MySQL 运行，确保数据库账号允许来自 Docker Desktop 虚拟网络的连接，不要将 MySQL 暴露到公网。

在项目根目录执行（需要现有 `backend1/TrainLog/.env`）：

```powershell
docker compose --env-file backend1/TrainLog/.env -f docker-compose.local.yml config --quiet
docker compose --env-file backend1/TrainLog/.env -f docker-compose.local.yml up -d --build
docker compose --env-file backend1/TrainLog/.env -f docker-compose.local.yml ps
```

如果本机已经存在 `trainlog-local-backend`、`trainlog-local-frontend` 镜像，仅需要重新启动而非修改代码后的重建，可使用 `up -d --no-build`，避免重新下载 Maven 和 Node 基础镜像。

- 前端：http://localhost:8088
- 后端：http://localhost:18081
- MySQL：由后端容器访问 `host.docker.internal`，数据库名、端口、账号仍来自原 `.env`。
- 使用已有 API Key，模型从 `ARK_MODEL` 读取，不写入镜像。
- 与开发环境共用数据库时，建议仅运行一套 TrainLog 后端，以免异步任务互相影响。

查看日志或停止本套容器：

```powershell
docker compose --env-file backend1/TrainLog/.env -f docker-compose.local.yml logs --tail=100 backend
docker compose --env-file backend1/TrainLog/.env -f docker-compose.local.yml stop
```

## AI 助手 SSE

`POST /api/assistant/chat` 创建并返回消息 ID；`GET /api/assistant/stream/{id}` 验证 JWT 和所有权后，通过 SSE 持续发送消息快照（`PENDING`、`DONE` 或 `FAILED`）。生成与连接独立，断线重新订阅同一条消息即可恢复已有内容。Nginx 已为流式路由关闭缓冲并延长读取超时。
