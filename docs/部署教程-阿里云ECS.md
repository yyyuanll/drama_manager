# 剧本杀门店管理平台 — 阿里云 ECS 部署教程

> **适用版本**：v1.0.0 MVP  
> **最后更新**：2026-07-12  
> **预计耗时**：初次部署约 30–45 分钟

---

## 目录

- [1. 服务器选购与配置](#1-服务器选购与配置)
- [2. 环境准备（Docker + Docker Compose）](#2-环境准备docker--docker-compose)
- [3. 安全组配置（重要）](#3-安全组配置重要)
- [4. 代码上传到服务器](#4-代码上传到服务器)
- [5. 生产环境配置修改](#5-生产环境配置修改)
- [6. 构建并启动服务](#6-构建并启动服务)
- [7. 数据库初始化](#7-数据库初始化)
- [8. 验证部署](#8-验证部署)
- [9. 域名与 HTTPS（可选）](#9-域名与-https可选)
- [10. 日常运维命令速查](#10-日常运维命令速查)
- [11. 备份与监控](#11-备份与监控)
- [12. 常见问题排查](#12-常见问题排查)

---

## 1. 服务器选购与配置

### 1.1 推荐配置

| 项目 | 推荐 | 最低 |
|------|------|------|
| **实例规格** | ecs.c7.large（2 vCPU + 4 GiB） | ecs.c7.large（2 vCPU + 2 GiB） |
| **操作系统** | Alibaba Cloud Linux 3 / Ubuntu 22.04 LTS | Ubuntu 20.04 LTS |
| **系统盘** | 40 GiB ESSD PL0 | 40 GiB 高效云盘 |
| **带宽** | 按量计费 5 Mbps（或包月） | 按量计费 3 Mbps |

> **建议**：MVP 阶段选择 2 vCPU + 4 GiB 内存的实例即可。项目需要同时运行 MySQL、Redis、Java 后端和 Nginx 共 4 个容器，2 GiB 内存偏紧。

### 1.2 购买建议

1. 登录 [阿里云 ECS 控制台](https://ecs.console.aliyun.com/)
2. 地域选择离目标用户最近的（如上海、北京）
3. 操作系统选择 **Ubuntu 22.04 LTS**（后续教程基于此）
4. 登录凭证选择**密钥对**（更安全，建议提前创建）或**自定义密码**
5. 公网 IP 选择**分配公网 IPv4 地址**

### 1.3 连接服务器

```bash
# 使用密码登录
ssh root@<你的服务器公网IP>

# 使用密钥对登录
ssh -i ~/.ssh/你的密钥.pem root@<你的服务器公网IP>
```

---

## 2. 环境准备（Docker + Docker Compose）

服务器仅需安装 **Docker** 和 **Docker Compose**，无需安装 Java、Node.js、MySQL、Redis。

### 2.1 一键安装（Ubuntu 22.04）

```bash
# 1. 更新系统包
apt update && apt upgrade -y

# 2. 安装必要工具
apt install -y curl wget git vim unzip

# 3. 安装 Docker（官方脚本）
curl -fsSL https://get.docker.com | bash

# 4. 启动 Docker 并设置开机自启
systemctl enable docker
systemctl start docker

# 5. 验证安装
docker --version
docker compose version
```

> Docker Compose v2 已内置在 Docker Engine 中，命令为 `docker compose`（注意中间没有横杆 `-`，与旧版 `docker-compose` 不同）。

### 2.2 配置 Docker 镜像加速（国内服务器必做）

```bash
mkdir -p /etc/docker

cat > /etc/docker/daemon.json <<'EOF'
{
  "registry-mirrors": [
    "https://docker.1ms.run",
    "https://docker.xuanyuan.me"
  ],
  "log-driver": "json-file",
  "log-opts": {
    "max-size": "50m",
    "max-file": "3"
  }
}
EOF

systemctl daemon-reload
systemctl restart docker
```

---

## 3. 安全组配置（重要）

在阿里云 ECS 控制台 **安全组** 中添加入方向规则：

| 端口 | 协议 | 来源 | 说明 |
|------|------|------|------|
| **80** | TCP | 0.0.0.0/0 | HTTP 前端（必须开放） |
| **443** | TCP | 0.0.0.0/0 | HTTPS（配置 SSL 后开放） |
| **22** | TCP | 你的本机IP/32 | SSH 远程连接 |
| **8080** | TCP | 127.0.0.1/32 | 后端 API（仅本地，不对外开放） |
| **3306** | TCP | 127.0.0.1/32 | MySQL（仅本地，不对外开放） |

> ⚠️ **安全提醒**：请不要将 3306（MySQL）和 8080（后端 API）对公网开放。如果需要远程调试，请使用 SSH 隧道：
> ```bash
> ssh -L 3306:localhost:3306 root@<服务器IP>
> ```

---

## 4. 代码上传到服务器

### 方式一：Git 克隆（推荐）

```bash
# 在服务器上 clone 项目
cd /opt
git clone https://github.com/你的用户名/drama-manager.git
cd drama-manager
```

### 方式二：scp 上传

```bash
# 在本地 Mac 上执行，将项目文件夹上传到服务器
cd ~/Desktop/project
tar czf drama-manager.tar.gz --exclude='target' --exclude='node_modules' --exclude='dist' drama-manager/
scp drama-manager.tar.gz root@<服务器IP>:/opt/
ssh root@<服务器IP> "cd /opt && tar xzf drama-manager.tar.gz"
```

---

## 5. 生产环境配置修改

**必须在上传后、构建前**修改以下敏感配置。

### 5.1 修改生产环境配置

**生产环境使用独立的 `docker-compose.prod.yml`**（开发环境仍用 `docker-compose.yml`）。

编辑生产配置文件：

```bash
cd /opt/drama-manager
vim docker-compose.prod.yml
```

需要修改的敏感配置项：

```yaml
# ⚠️ 以下三项必须修改，不要使用默认值
services:
  mysql:
    environment:
      MYSQL_ROOT_PASSWORD: DmStoreDleid@2024     # ⚠️ 改成强密码
      MYSQL_PASSWORD: DmStoreDleid@2024          # ⚠️ 改成强密码

  dm-store-api:
    environment:
      MYSQL_PASSWORD: DmStoreDleid@2024          # ⚠️ 与上面保持一致
      JWT_SECRET: 2lYDjtQ3pWFAAMvd...            # ⚠️ 改成随机字符串
      AES_KEY: dmstoreaeskey123                  # ⚠️ 改成随机16位密钥
```

> **生成随机密钥**：`openssl rand -base64 32` 用于 JWT secret，`openssl rand -base64 16` 用于 AES key。

### 5.2 内存限制说明

`docker-compose.prod.yml` 已为 2GB 服务器预设了内存上限：

| 服务 | 容器限制 | 说明 |
|------|----------|------|
| MySQL | 512MB | InnoDB buffer pool 128MB，最大连接数 100 |
| Redis | 64MB | maxmemory 64MB，LRU 淘汰 |
| Java 后端 | 640MB | JVM 堆 -Xmx384m + MaxRAMPercentage 75% |
| Nginx | 32MB | 静态文件 + 反向代理 |
| **合计** | **~1.25GB** | 留给 OS ~750MB |

> 如果你的服务器内存大于 2GB，可适当调高 `JAVA_OPTS` 中的 `-Xmx` 和 MySQL 的 `--innodb-buffer-pool-size`。

### 5.3 查看生产环境 Spring 配置

生产环境的 `application-prod.yml` 已内置在项目中，无需修改。它覆盖了：

- 后端端口：`8080`
- 上下文路径：`/api`
- 日志级别：`WARN`（框架） / `INFO`（业务），不输出 SQL

### 5.4 完整环境变量参考（`dm-store-api` 部分）

```yaml
    environment:
      SPRING_PROFILES_ACTIVE: prod
      MYSQL_HOST: mysql
      MYSQL_PORT: 3306
      MYSQL_DB: dm_store
      MYSQL_USER: dmstore
      MYSQL_PASSWORD: 改成你的强密码
      REDIS_HOST: redis
      REDIS_PORT: 6379
      REDIS_PASSWORD:
      AES_KEY: 改成你的16位密钥
      JWT_SECRET: 改成你的JWT密钥
      JAVA_OPTS: "-Xms256m -Xmx384m -XX:+UseG1GC -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
```

---

## 6. 构建并启动服务

### 6.1 完整构建（首次部署，约 5-10 分钟）

```bash
cd /opt/drama-manager

# ⚠️ 生产环境务必使用 docker-compose.prod.yml
docker compose -f docker-compose.prod.yml up -d --build
```

> **开发环境**（本地测试）用 `docker compose up -d --build`（默认读取 `docker-compose.yml`）。

构建过程说明：
1. **MySQL/Redis**：直接拉取官方镜像，约 1-2 分钟
2. **dm-store-api**：多阶段构建，`./mvnw` 会下载依赖并编译 Spring Boot 项目，约 3-5 分钟
3. **dm-store-web**：多阶段构建，`npm ci` 安装依赖 + `npm run build` 编译前端，约 2-3 分钟

### 6.2 查看构建状态

```bash
# 查看各容器启动状态
docker compose -f docker-compose.prod.yml ps

# 实时查看所有日志
docker compose -f docker-compose.prod.yml logs -f

# 仅查看某个服务的日志
docker compose -f docker-compose.prod.yml logs -f dm-store-api
docker compose -f docker-compose.prod.yml logs -f dm-store-web
```

### 6.3 预期结果

所有服务 `STATUS` 都是 `Up`（healthy），如：

```
NAME               STATUS
dm-store-mysql     Up (healthy)
dm-store-redis     Up (healthy)
dm-store-api       Up (healthy)
dm-store-web       Up
```

---

## 7. 数据库初始化

### 7.1 方式一：自动初始化（重启 MySQL 容器时执行）

`docker-compose.prod.yml` 已挂载 `init.sql` 到 MySQL 容器的 `/docker-entrypoint-initdb.d/` 目录。
**但是**，如果 MySQL 的 data volume 已经存在（非首次启动），初始化脚本**不会**执行。

```bash
# 首次部署：如果 volume 是新的，init.sql 会随 MySQL 首次启动自动执行，无需手动操作
# 你可以在 MySQL 启动后验证：
docker exec -it dm-store-mysql mysql -u root -p -e "USE dm_store; SHOW TABLES;"
```

### 7.2 方式二：手动初始化

```bash
# 复制 init.sql 到容器中执行
docker cp /opt/drama-manager/dm-store-admin/src/main/resources/db/init.sql dm-store-mysql:/tmp/init.sql
docker exec -it dm-store-mysql mysql -u root -p -e "source /tmp/init.sql"
```

输入 MySQL root 密码即可。执行完通过 `SHOW TABLES;` 确认表已创建。

### 7.3 数据库初始表结构

`init.sql` 会自动创建数据库 `dm_store` 和以下业务表：

| 表名 | 说明 |
|------|------|
| `store` | 门店信息 |
| `sys_user` | 系统用户（管理员账号） |
| `member` | 会员 |
| `transaction_record` | 交易记录（充值/消费） |
| `member_level_config` | 会员等级配置 |
| `seat_activity` / `seat_grant_record` / `seat_lock_record` | 免费场次活动 |
| `script` | 剧本 |
| `night_shift_config` / `night_shift_override` | 夜班加价 |
| `schedule` | 排班表 |
| `shift` | 班次 |
| `dm_staff` | DM 员工 |
| `dm_skill` | DM 技能 |
| `leave_record` | 请假记录 |
| `payslip` / `payslip_detail` / `payslip_adjustment` | 工资单 |
| `expense` | 支出记录 |

---

## 8. 验证部署

### 8.1 基础连通性检查

```bash
# 1. 前端页面（本地访问）
curl -I http://<服务器公网IP>

# 预期返回 HTTP/1.1 200 OK
```

### 8.2 后端 API 健康检查

```bash
# 2. 后端健康检查
curl http://<服务器公网IP>/api/health

# 预期返回类似：
# { "status": "UP", "timestamp": "..." }
```

> 注意：项目已配置 `HealthController`，但确保返回格式是 `ApiResult` 包装的。如果 `/api/health` 不可用，Docker 容器的 HEALTHCHECK 可能持续失败但服务正常运行 — 不影响使用，可后续补充该接口。

### 8.3 浏览器验证

在浏览器中访问：`http://<服务器公网IP>`

你应该看到：
- 登录页面（Element Plus 风格界面）
- 可以正常登录并使用系统

### 8.4 容器状态检查

```bash
docker compose -f docker-compose.prod.yml ps            # 所有容器应为 Up
docker stats --no-stream     # 查看 CPU/内存占用
```

---

## 9. 域名与 HTTPS（可选）

### 9.1 配置域名解析

在域名 DNS 解析中添加 A 记录：

| 记录类型 | 主机记录 | 记录值 |
|----------|----------|--------|
| A | @ | 服务器公网 IP |
| A | www | 服务器公网 IP |

### 9.2 使用 Certbot + Let's Encrypt 配置免费 SSL

由于前端使用 Nginx，我们创建一个新的 Nginx 配置来支持 HTTPS。

**第一步：在服务器上安装 Certbot**

```bash
apt install -y certbot
```

**第二步：首次获取证书（standalone 模式）**

```bash
# 先停止 Web 容器以释放 80 端口
docker stop dm-store-web

# 获取证书
certbot certonly --standalone -d your-domain.com -d www.your-domain.com

# 重启 Web 容器
docker start dm-store-web
```

证书位置：`/etc/letsencrypt/live/your-domain.com/`

**第三步：创建 HTTPS 版 Nginx 配置**

在项目 `dm-store-web/` 目录下新建 `nginx-prod.conf`：

```nginx
server {
    listen 80;
    server_name your-domain.com www.your-domain.com;
    return 301 https://$host$request_uri;
}

server {
    listen 443 ssl http2;
    server_name your-domain.com www.your-domain.com;
    
    ssl_certificate     /etc/letsencrypt/live/your-domain.com/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/your-domain.com/privkey.pem;
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_ciphers HIGH:!aNULL:!MD5;
    
    root /usr/share/nginx/html;
    index index.html;
    charset utf-8;
    
    gzip on;
    gzip_vary on;
    gzip_min_length 1024;
    gzip_types text/plain text/css application/javascript application/json;
    
    location ~* \.(js|css|png|jpg|jpeg|gif|ico|svg|woff|woff2|ttf|eot)$ {
        expires 30d;
        add_header Cache-Control "public, immutable";
    }
    
    location /api/ {
        proxy_pass http://dm-store-api:8080/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_connect_timeout 30s;
        proxy_send_timeout 30s;
        proxy_read_timeout 30s;
    }
    
    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

**第四步：更新 Docker 挂载**

修改 `docker-compose.prod.yml` 中 `dm-store-web` 服务的 volumes 和 ports：

```yaml
  dm-store-web:
    build:
      context: ./dm-store-web
      dockerfile: Dockerfile
    container_name: dm-store-web
    restart: unless-stopped
    depends_on:
      - dm-store-api
    ports:
      - "80:80"
      - "443:443"
    volumes:
      - ./dm-store-web/nginx-prod.conf:/etc/nginx/conf.d/default.conf:ro
      - /etc/letsencrypt:/etc/letsencrypt:ro
    networks:
      - dm-store-network
```

**第五步：重建前端容器**

```bash
docker compose -f docker-compose.prod.yml up -d --build dm-store-web
```

**第六步：设置自动续期**

```bash
# 添加 crontab 定时任务（每天凌晨 3 点检查续期）
echo "0 3 * * * root certbot renew --quiet --pre-hook 'docker stop dm-store-web' --post-hook 'docker start dm-store-web'" >> /etc/crontab
```

---

## 10. 日常运维命令速查

```bash
# ========= 服务管理 =========
cd /opt/drama-manager

# 开发环境（默认 docker-compose.yml）
docker compose up -d              # 启动所有服务
docker compose down               # 停止并删除所有容器

# 生产环境（指定 docker-compose.prod.yml）
docker compose -f docker-compose.prod.yml up -d              # 启动所有服务
docker compose -f docker-compose.prod.yml down               # 停止并删除所有容器
docker compose -f docker-compose.prod.yml restart            # 重启所有服务
docker compose -f docker-compose.prod.yml restart dm-store-api  # 仅重启后端

# ========= 日志查看 =========
docker compose -f docker-compose.prod.yml logs -f --tail=100          # 查看最近 100 行并持续输出
docker compose -f docker-compose.prod.yml logs -f dm-store-api        # 仅查看后端日志
docker compose -f docker-compose.prod.yml logs --tail=50 dm-store-web # 查看前端 Nginx 日志

# ========= 更新部署（生产环境） =========
git pull                                                          # 拉取最新代码
docker compose -f docker-compose.prod.yml up -d --build           # 重新构建并启动

# 或仅重建有变更的服务
docker compose -f docker-compose.prod.yml up -d --build dm-store-api
docker compose -f docker-compose.prod.yml up -d --build dm-store-web

# ========= 数据库 =========
docker exec -it dm-store-mysql mysql -u root -p    # 进入 MySQL
docker exec dm-store-mysql mysqldump -u root -p密码 dm_store > backup.sql  # 导出备份

# ========= 清理 =========
docker system prune -a   # 清理未使用的镜像/容器/网络（谨慎）
```

---

## 11. 备份与监控

### 11.1 数据库自动备份脚本

在服务器上创建 `/opt/backup-db.sh`：

```bash
#!/bin/bash
BACKUP_DIR="/opt/backups"
RETENTION_DAYS=30
mkdir -p "$BACKUP_DIR"

FILENAME="dm_store_$(date +%Y%m%d_%H%M%S).sql"
docker exec dm-store-mysql mysqldump \
  -u root -p'你的密码' \
  --single-transaction \
  --routines \
  --triggers \
  dm_store > "$BACKUP_DIR/$FILENAME"

gzip "$BACKUP_DIR/$FILENAME"

# 删除 30 天前的备份
find "$BACKUP_DIR" -name "*.sql.gz" -mtime +$RETENTION_DAYS -delete

echo "[$(date)] Backup done: $FILENAME.gz"
```

添加 crontab 定时任务（每天凌晨 2 点）：

```bash
chmod +x /opt/backup-db.sh
echo "0 2 * * * root /opt/backup-db.sh >> /var/log/db-backup.log 2>&1" >> /etc/crontab
```

### 11.2 容器资源监控

```bash
# 实时查看资源占用
docker stats

# 一次性输出
docker stats --no-stream
```

### 11.3 磁盘空间

```bash
# 查看磁盘使用
df -h

# Docker 占用
du -sh /var/lib/docker

# 定期清理旧的 Docker 镜像（保留最近使用的）
docker image prune -a --filter "until=72h"
```

---

## 12. 常见问题排查

### Q1: 构建后端时报错 `Could not resolve dependencies`

```bash
# 原因：Maven 下载慢或超时
# 解决：在 dm-store-admin/pom.xml 中添加阿里云 Maven 镜像加速

# 或者直接在 Dockerfile 中配置（已在 Dockerfile 中通过 pom.xml 引入）
# 可以进入容器手动执行：
docker run --rm -v /opt/drama-manager/dm-store-admin:/build \
  -w /build eclipse-temurin:17-jdk-alpine \
  ./mvnw dependency:resolve -B
```

### Q2: 前端构建时 npm install 超时/失败

前端 Dockerfile 已配置 npmmirror.com 镜像。如果仍然失败：

```bash
# 手动验证
docker run --rm -v /opt/drama-manager/dm-store-web:/build \
  -w /build node:20-alpine \
  sh -c "npm config set registry https://registry.npmmirror.com && npm ci --legacy-peer-deps"
```

### Q3: 启动后访问页面但 API 请求 502

检查 nginx 能否解析 `dm-store-api` 容器名：

```bash
docker exec dm-store-web ping dm-store-api
# 应能 ping 通，如果不通检查 docker-compose 中的 networks 配置
```

### Q4: MySQL 连接拒绝

```bash
# 检查 MySQL 是否 healthy
docker compose -f docker-compose.prod.yml ps mysql

# 查看 MySQL 日志
docker compose -f docker-compose.prod.yml logs mysql

# 检查端口是否被占用
ss -tlnp | grep 3306
```

### Q5: 端口 80 被占用

```bash
# 检查是谁占用了 80 端口
ss -tlnp | grep :80

# 如果是系统自带的 Apache/Nginx，先停掉
systemctl stop nginx
systemctl stop apache2
```

### Q6: 重置数据库（完全清空重建）

```bash
docker compose -f docker-compose.prod.yml down -v   # -v 会删除 volumes（包括数据库数据）
docker compose -f docker-compose.prod.yml up -d     # 重新创建，MySQL 会自动执行 init.sql
```

### Q7: 内存不足导致容器 OOM

`docker-compose.prod.yml` 已为 2GB 服务器预设了内存限制，正常情况下不会 OOM。

如果仍有问题，检查当前内存占用：

```bash
docker stats --no-stream
free -h
```

如需要进一步降低内存，可在 `docker-compose.prod.yml` 中调整：

```yaml
# 降低 JVM 堆内存
JAVA_OPTS: "-Xms128m -Xmx256m -XX:+UseG1GC -XX:+UseContainerSupport"

# 降低 MySQL InnoDB buffer pool
--innodb-buffer-pool-size=64M

# 降低 Redis maxmemory
--maxmemory 32mb
```

---

## 架构总览（生产部署）

```
┌──────────────────────────────────────────────┐
│              阿里云 ECS                       │
│                                              │
│  ┌────────────────┐  ┌────────────────┐     │
│  │  dm-store-web  │  │ dm-store-api   │     │
│  │  Nginx :80     │──│ Spring Boot    │     │
│  │  静态文件 +     │  │ :8080 (内部)   │     │
│  │  反向代理       │  └───────┬────────┘     │
│  └────────────────┘          │              │
│                              │              │
│              ┌───────────────┼──────┐       │
│              │               │      │       │
│       ┌──────▼──────┐ ┌─────▼──────▼──┐    │
│       │   MySQL 8.0 │ │   Redis 7     │    │
│       │   :3306     │ │   :6379      │    │
│       └─────────────┘ └──────────────┘    │
│              Docker Network               │
└──────────────────────────────────────────────┘
```

公网用户 → `http://<IP>:80` → Nginx → `/api/*` 代理到 Spring Boot 8080，其余返回 Vue 静态页面

---

> 📝 **部署检查清单**
>
> - [ ] 服务器安全组已开放 80 端口
> - [ ] `docker-compose.prod.yml` 中密码已修改为强密码
> - [ ] JWT Secret 和 AES Key 已修改为随机字符串
> - [ ] `docker compose -f docker-compose.prod.yml up -d --build` 构建成功
> - [ ] `docker compose -f docker-compose.prod.yml ps` 所有服务状态为 Up
> - [ ] `docker stats --no-stream` 确认内存未超限
> - [ ] 浏览器访问 `http://<公网IP>` 能正常打开登录页面
> - [ ] 数据库表已初始化完成
> - [ ] （可选）域名已解析到服务器 IP
> - [ ] （可选）SSL 证书已配置且自动续期已设置

---

如有问题，请检查日志：`docker compose -f docker-compose.prod.yml logs -f dm-store-api`，或联系开发团队。
