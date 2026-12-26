# 餐饮商家后台管理系统（Java 后端 · 多模块）

基于课程项目骨架进行二次开发与重构实践的商家端后台服务，围绕 **鉴权上下文、跨表事务、缓存一致性与缺陷排查** 做了具体改造，并提供可复现的接口验证记录。

## 技术栈

Java 17 · Spring Boot 2.7（多模块）· MyBatis · MySQL · Redis · JWT · Nginx · Maven

## 模块结构

```
canteen-merchant
├─ merchant-common   通用结果、异常、常量、JWT/OSS/支付工具、上下文
├─ merchant-pojo     DTO / Entity / VO
├─ merchant-server   Controller / Service / Mapper / AOP / Interceptor / Config / Task / WebSocket
├─ deploy/nginx.conf  Nginx 反向代理配置（/api、/user、/ws）
├─ docs/             开发流程规范、二次开发改动记录
├─ canteen_merchant.sql  数据库初始化脚本（11 张表）
└─ AGENTS.md         Agent 协作与开发工作流约定
```

## 核心改动

- **鉴权与上下文**：沿用管理端/用户端 JWT 拦截、ThreadLocal 与 AOP 公共字段填充；补充 `afterCompletion` 统一释放上下文，修复上下文提前清理导致新增记录创建人为空的问题。
- **事务管理**：补全菜品修改事务并统一 `rollbackFor`；套餐新增回填主表主键后批量写入关联表。
- **缓存管理**：按菜品分类缓存列表（Cache-Aside，TTL 30 分钟），写后删除对应缓存；用 SCAN 替代 `keys("dish_*")`。
- **问题排查**：定位 MyBatis Map 动态 SQL 参数名不一致导致营业额日期过滤失效；修复 Redis 缓存缺键时 Integer 拆箱空指针。
- **报表聚合**：营业额、用户、订单三个统计接口由逐天循环查询改为按日 `GROUP BY` 一次聚合，缺失日期在内存补 0。
- **管理端订单与工程加固**：补管理端订单条件分页查询、状态统计、接单/派送/完成接口（状态流转前置校验）；全局异常处理补充请求解析、参数校验、上传超限与兜底；登录和下单接入 Bean Validation；上传接口校验大小与图片后缀；WebSocket 会话容器并发安全并清理失效连接；配置定时任务线程池。

详细记录见 [docs/改动记录.md](docs/改动记录.md)。

## 单元测试

```bash
mvn test
```

覆盖报表聚合与缺失日期补零、拦截器上下文设置与清理、WebSocket 失效会话清理、订单定时任务、购物车扣减、上传参数校验、全局异常处理、管理端订单状态流转，共 32 个用例。

## 本地启动

1. 准备 MySQL（数据库名默认 `canteen_merchant`）并导入 `canteen_merchant.sql`；
2. 启动 Redis；
3. 复制 `merchant-server/src/main/resources/application-dev-example.yml` 为 `application-dev.yml` 并填写本机配置（该文件不提交）；
4. 启动 `com.canteen.CanteenApplication`，默认端口 `8080`；
5. 完整接口可通过 Knife4j 文档页 `/doc.html` 查看。

## 工程规范

- [开发流程规范](docs/开发流程规范.md)
- [Agent 协作约定](AGENTS.md)
- CI：`.github/workflows/ci.yml`（JDK 17，Maven 编译校验）
