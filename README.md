# 智慧园区网络运维工单系统

基于 Spring Boot 3 + Vue 3 的园区网络设备监控与运维工单平台。覆盖设备台账、园区资源、告警监控、工单全流程、实时通知、RBAC 权限与 3D 可视化大屏。

> **数据来源说明**：当前告警/指标由内置 `MockMetricCollector` 模拟生成，所有告警、通知、大屏均显式标注 `MOCK`，**不是真实 SNMP 采集**。采集层已抽象为 `DeviceMetricCollector` 接口，预留 `SnmpMetricCollector` 扩展点，接入真实设备无需改动规则引擎与前端。详见「企业接入」。

## 界面预览

**登录页 · Three.js 3D 场景**

![登录页 3D 场景](docs/screenshots/gh-01-login-3d.png)

**监控大屏 · 3D 园区 + 实时图表**

![监控大屏](docs/screenshots/gh-03-screen.png)

**首页总览 / 工单总览**

![首页总览](docs/screenshots/gh-02-dashboard.png)
![工单总览](docs/screenshots/gh-08-order-dashboard.png)

**设备管理 / 园区资源**

![网络设备管理](docs/screenshots/gh-04-device-list.png)
![园区资源总览](docs/screenshots/gh-11-park-resource.png)

**告警总览 / 告警列表 / 告警规则**

![告警总览](docs/screenshots/gh-05-alarm-overview.png)
![故障告警列表](docs/screenshots/gh-06-alarm-list.png)
![告警规则](docs/screenshots/gh-07-alarm-rules.png)

**工单列表 / 审核派单 / 数据分析 / 消息中心**

![工单列表](docs/screenshots/gh-09-order-list.png)
![审核派单](docs/screenshots/gh-10-order-review.png)
![数据分析](docs/screenshots/gh-12-statistics.png)
![消息中心](docs/screenshots/gh-13-notification.png)

> 全部 13 张截图与索引见 [`docs/screenshots/`](docs/screenshots/README.md)。

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Spring Boot 3.3.4 / Java 17 / MyBatis-Plus 3.5.9 / MySQL 8 / Redis |
| 安全 | Spring Security + JJWT 0.12.6（无状态 JWT） + 方法级 `@PreAuthorize` |
| 实时 | Spring WebSocket（通知推送） |
| 接口文档 | springdoc 2.6（Swagger UI） |
| 前端 | Vue 3.5 / Vite 6 / Element Plus 2.9 / Pinia / ECharts 5.6 / Three.js 0.187 / GSAP |
| 构建 | Maven（后端）、npm（前端） |

## 快速启动

```bash
# 1. 数据库：库 park_om，账号 park_om_user；按顺序执行 sql/01 ~ sql/11
# 2. 后端
start-backend.bat          # http://localhost:8081/api  Swagger: /api/swagger-ui/index.html
# 3. 前端
start-frontend.bat         # http://localhost:5273
```

> 端口对齐：`vite.config.js` 的 `/api` 代理指向 8081，`application.yml` 默认也是 8081。`start-backend.bat` 内的 `--server.port=8080` 为历史遗留，若按脚本启动需同步把代理改为 8080，或删掉该参数。启动时注意环境变量 `SERVER__PORT` 会抢绑定端口。

JDK 固定 `F:\JDK\JDK17`（系统默认 23 不兼容）；Maven 不在 PATH，启动脚本内已写绝对路径。
密钥/数据库口令存于 `backend/src/main/resources/application-local.yml`（已 gitignore），模板见 `application-local.example.yml`。

**演示账号**（口令统一 `123456`）：`admin` / `manager` / `engineer` / `user`，另有 `engineer2`、`user2`、`user3`。

## 已实现模块

- **设备与园区资源**：楼宇 / 楼层 / 机房三级台账、设备类型与 40 台演示设备、状态与位置、地图定位。
- **告警监控**：`DeviceMetricCollector` 采集抽象 + `MonitorEngine` 规则引擎（连续 N 次触发 / M 次恢复、去重键唯一索引、合并与恢复状态机）、告警规则、定频检测 + 测试触发接口。
- **工单全流程**：创建 → 审核 → 派单 → 接单 → 处理 → 验收 → 完成，含驳回 / 退回 / 取消、SLA 超时自动重派、评价、并发派单与接单一致性。
- **实时通知**：落库为可靠来源 + WebSocket 尽力推送；断线 PULL 补拉，紧急告警全量广播。
- **权限体系**：4 角色（系统管理员 / 园区管理员 / 运维工程师 / 普通用户）、31 权限、动态菜单、操作日志与登录日志。
- **数据统计**：工单/告警多维统计，ECharts 图表。
- **3D 可视化**：Three.js 园区场景 + 登录页 3D 品牌场景，GSAP 动效，ECharts 大屏。
- **工程化**：统一响应与异常处理、分页与防全表更新、@OpLog 审计切面、批量测试脚本。

## 接口与测试

Swagger：`http://localhost:8080/api/swagger-ui/index.html`
自动化测试：`scripts/api-test.py`（基础）、`api-test-phase4.py`（园区/设备）、`api-test-phase5.py`（工单/权限）、`api-test-phase6.py`（告警/通知）。历史结果：30/30、48/48、111/111、112/112 全通过。
界面截图见 `docs/screenshots/`。

## 落地状态评估

| 项 | 状态 |
|---|---|
| 业务功能完整性（演示/毕设交付） | 已就绪 |
| 认证、鉴权、审计、接口文档、自动化测试 | 已就绪 |
| 配置外部化（`MYSQL_*` / `JWT_SECRET` / `REDIS_*`） | 已就绪 |
| 真实设备采集 | 未接入（SNMP 实现为空壳） |
| 企业统一身份、告警外发、对象存储、多实例调度 | 未接入 |

结论：**演示系统可交付；生产落地需补「真实采集」与「生产基础设施」。**

## 企业接入

1. **设备采集（核心）**：`NetworkDevice` 补 SNMP 字段 → `pom.xml` 加 snmp4j → 实现 `SnmpMetricCollector.collect()`（`source=2`、`isMock=false`，指标键对齐 `MetricSample.valueOf()`）→ 打开 `alarm.snmp.enabled=true`，并把 `MonitorEngine.status()` 里写死的 `mock=true` / `snmpConnected=false` 改为动态。若企业是 HTTP API / MQTT / 厂商 SDK，另写一个 `DeviceMetricCollector` 实现即可。
2. **统一身份**：`SecurityConfig` + `UserDetailsServiceImpl` 对接企业微信/钉钉 OAuth2 或 LDAP/AD，本地 `sys_role` 做角色映射，保留 JWT 无状态链路。
3. **告警外发**：`NotificationService.send()` 落库不变，增加企微/钉钉 webhook、短信网关渠道。
4. **生产化**：`FileUploadService` 本地磁盘改 MinIO/OSS；`MonitorEngine` 内存 `Counter` 与 `@Scheduled` 迁 Redis 分布式锁以支持多实例；补 actuator 健康检查、日志采集与备份。

## 目录结构

```
backend/    Spring Boot 后端（common/config/controller/dto/entity/mapper/security/service）
frontend/   Vue 3 前端（api/components/layout/router/stores/views）
sql/        建表与分阶段升级脚本 01~11
scripts/    接口测试与界面截图脚本
docs/       阶段文档与 screenshots/ 截图
```
