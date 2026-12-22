# 健身课程预约管理系统（FCBS）

面向健身房/工作室的课程预约管理系统，采用 Spring Boot 服务端渲染架构，覆盖“教练—课程—预约—统计”主链路。管理员可维护教练与课程、处理上下架、查看预约与统计；学员可注册登录、浏览课程、预约与取消，并保留完整的预约历史。

本版本聚焦课程预约核心业务，**不包含支付、评论评价、积分功能**，这三项作为后续扩展方向。

## 功能概览

1. **账号与权限**：学员注册/登录、BCrypt 密码加密、ADMIN/STUDENT 角色隔离、CSRF 防护、403 无权访问提示。
2. **教练管理**：教练新增、编辑、头像上传、启停用；停用教练时同步下架名下已上架课程，已有预约保留。
3. **课程管理**：课程新增、编辑、上下架、删除校验、配图上传；上架时校验教练在职且课程未结束；前台只展示“已上架且未结束”的课程。
4. **课程预约**：名额防超卖、重复预约拦截、时间冲突校验、满员/已结束/已下架拦截；取消预约、取消后再次预约、历史记录保留。
5. **预约管理与统计**：后台按课程筛选预约、动态推导“已预约/已完成/已取消”状态；按课程统计容量、预约人次、剩余名额与预约率。

## 技术栈

| 技术 | 版本 | 用途 |
| --- | --- | --- |
| JDK | 17 | 编译与运行 |
| Spring Boot | 3.2.12 | 应用基础框架、自动配置、内嵌 Tomcat |
| Spring MVC | 由 Spring Boot 3.2.12 管理（Spring 6.1.x） | Web 层 |
| Spring Security | 由 Spring Boot 3.2.12 管理（6.2.x） | 登录、角色鉴权、CSRF |
| MyBatis-Plus | 3.5.5（`mybatis-plus-spring-boot3-starter`） | ORM、分页、条件更新 |
| Thymeleaf | 由 Spring Boot 3.2.12 管理（3.1.x） | 服务端页面渲染 |
| Thymeleaf Extras Spring Security 6 | 由 Spring Boot 管理 | 页面级权限与登录信息展示 |
| MySQL | 8.0.x（实测 8.0.34） | 业务数据存储 |
| HikariCP | 由 Spring Boot 管理 | 数据库连接池 |
| Lombok | 由 Spring Boot 管理 | 简化实体/DTO 代码 |
| Maven | 3.8+ | 依赖管理与构建 |
| Bootstrap | 5.3.3（CDN） | 前端布局与组件 |
| JUnit 5 + Mockito | 由 Spring Boot Test 管理 | 单元测试与并发测试 |

## 环境要求

| 项目 | 要求 |
| --- | --- |
| JDK | 17（`java -version` 确认） |
| Maven | 3.8 及以上 |
| MySQL | 8.0 及以上，已启动 |
| 端口 | 8080 未被占用 |
| 操作系统 | Windows / Linux / macOS 均可 |

## 快速启动

以下命令默认在**项目根目录**执行。项目路径包含空格或括号时，请保持引号完整。

### ① 初始化数据库

确保 MySQL 已启动，然后依次执行建表脚本与初始化数据：

```bash
mysql -u root -p -e "source db/schema.sql"
mysql -u root -p -e "source db/data.sql"
```

`source` 是 MySQL 客户端命令，在 Linux/macOS 的 bash/zsh、Windows PowerShell、Windows cmd 中都可执行；请先 `cd` 到项目根目录。

如果更习惯输入重定向：

```bash
# Linux / macOS
mysql -u root -p < db/schema.sql
mysql -u root -p < db/data.sql
```

```powershell
# Windows PowerShell 不支持 "<" 重定向，需借助 cmd
cmd /c "mysql -u root -p < db\schema.sql"
cmd /c "mysql -u root -p < db\data.sql"
```

### ② 修改数据库连接

编辑 `src/main/resources/application.yml`，按本机情况修改：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/fitness_booking?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: 123456
```

- `username` / `password` 改为本机 MySQL 账号。
- 时区保持 `Asia/Shanghai`，避免 `LocalDateTime` 出现 8 小时偏移。
- 端口在 `server.port` 修改，默认 8080。

### ③ 构建

```bash
mvn clean package
```

如只需快速运行、不执行测试：

```bash
mvn clean package -DskipTests
```

构建产物：`target/fitness-booking-1.0.0.jar`。

### ④ 启动

方式一，运行 jar：

```bash
java -jar target/fitness-booking-1.0.0.jar
```

Windows 也可使用反斜杠：

```powershell
java -jar target\fitness-booking-1.0.0.jar
```

方式二，Maven 直接运行：

```bash
mvn spring-boot:run
```

### ⑤ 访问系统

浏览器打开：

```text
http://localhost:8080
```

未登录可浏览课程列表与详情；预约、取消、我的预约需要登录；后台仅管理员可访问。

## 默认账号

| 角色 | 用户名 | 密码 | 登录后入口 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `123456` | `/admin/courses` |
| 学员 | `student01` | `123456` | `/portal/courses` |

> 密码在数据库中以 BCrypt 密文存储，`123456` 仅用于初始化演示。

### 可选：更丰富的演示数据

执行 `db/demo_courses.sql` 可在基础数据上增加 12 门课程、9 个学员（`student02`~`student10`，密码均为 `123456`）及预约记录：

```bash
mysql -u root -p -e "source db/demo_courses.sql"
```

该脚本会按有效预约重算 `course.booked_count`，并把 1–6 号课程封面更新为本地封面、为 7–18 号课程补齐封面，可直接用于答辩演示。若不需要，跳过即可。

> 基础 `data.sql` 中的图片为占位路径，文件缺失时页面会显示统一“暂无配图”占位，不影响业务；执行 `demo_courses.sql` 后封面完整。

## 功能截图位

建议将截图统一放在 `docs/images/`，按下列文件名保存，再在答辩 PPT 或 README 中引用。截图分辨率建议 1366×900，移动端补充 390×844。

| 序号 | 建议文件名 | 应展示的页面与要点 |
| --- | --- | --- |
| 1 | `docs/images/01-login.png` | 登录页：品牌区、用户名/密码输入框、登录/注册入口；首次打开输入框为空 |
| 2 | `docs/images/02-course-list.png` | 前台课程列表：搜索框、课程卡片、封面、教练、时间、预约进度、分页 |
| 3 | `docs/images/03-course-detail.png` | 课程详情：课程信息、容量进度条、课程介绍、立即预约/登录后预约按钮 |
| 4 | `docs/images/04-my-reservations.png` | 我的预约：全部/已预约/已完成/已取消筛选、状态徽标、取消按钮、已下架警告 |
| 5 | `docs/images/05-admin-courses.png` | 后台课程管理：筛选栏、已约/容量、状态、上架/下架/编辑/删除操作、分页 |
| 6 | `docs/images/06-admin-statistics.png` | 预约统计：汇总卡片（总课程、总容量、总预约、平均预约率）、明细表与预约率进度条 |

## 目录结构

```text
FCBS(Fitness Course Booking System)/
├── pom.xml                         Maven 构建与依赖
├── README.md                       项目说明（本文件）
├── 数据库设计文档.md                表结构、索引与设计取舍
├── 部署与答辩说明.md                部署架构、备份还原、答辩脚本与问答
├── db/
│   ├── schema.sql                  建库建表 DDL、索引、外键、CHECK 约束
│   ├── data.sql                    基础初始化数据（2 账号、3 教练、6 课程、8 预约）
│   └── demo_courses.sql            可选演示数据（12 课程、9 学员、预约记录）
├── docs/
│   ├── 测试用例与答辩脚本.md         测试用例与 8 步演示脚本
│   ├── 前端专项优化说明.md           页面样式与响应式优化记录
│   └── images/                     功能截图目录（按上表命名）
├── src/main/java/com/yuhao/fitness/
│   ├── FitnessApplication.java     启动类，@MapperScan
│   ├── common/                     统一响应 Result、分页 PageResult、错误码、业务异常、全局异常处理
│   ├── config/                     MyBatis-Plus 分页、静态资源映射、时间转换、字段自动填充
│   ├── controller/
│   │   ├── AuthController.java     注册、登录页
│   │   ├── HomeController.java     首页跳转
│   │   ├── admin/                  后台教练、课程、预约与统计接口
│   │   └── portal/                 前台课程、预约接口
│   ├── dto/                        注册、教练、课程表单对象与校验注解
│   ├── entity/                     SysUser、Coach、Course、Reservation 实体
│   ├── mapper/                     MyBatis-Plus Mapper 接口
│   ├── security/                   Security 配置、登录用户、UserDetailsService
│   ├── service/                    业务接口
│   │   └── impl/                   业务实现（预约并发控制、状态推导、上下架校验）
│   └── vo/                         页面展示对象（课程、教练、预约、统计）
├── src/main/resources/
│   ├── application.yml             端口、数据源、上传大小、MyBatis-Plus 配置
│   ├── mapper/                     CourseMapper.xml、CoachMapper.xml、ReservationMapper.xml
│   ├── static/upload/
│   │   ├── coach/                  教练头像
│   │   └── course/                课程封面
│   └── templates/
│       ├── fragments/              layout、前台/后台导航、分页、消息提示
│       ├── portal/                 登录、注册、课程列表/详情、我的预约
│       ├── admin/                  教练、课程、预约、统计页面
│       └── error/                  400/403/404/500 错误页
└── src/test/java/com/yuhao/fitness/
    ├── service/impl/               Service 单元测试与预约并发测试
    └── ...                         Result/PageResult/BizException/上下文加载测试
```

### 包职责速览

| 包 | 一句话职责 |
| --- | --- |
| `common` | 统一返回结构、分页、错误码、业务异常与全局异常处理 |
| `config` | MyBatis-Plus 分页、`/upload/**` 静态映射、时间转换、审计字段填充 |
| `controller` | 接收页面/表单请求，做参数绑定与视图跳转，不写核心业务 |
| `dto` | 接收表单并承载 Bean Validation 校验 |
| `entity` | 与四张表一一对应的持久化实体 |
| `mapper` | 数据访问接口，复杂 SQL 放在 `resources/mapper/*.xml` |
| `security` | 登录用户、角色权限、BCrypt、CSRF、登录成功分流 |
| `service` | 业务规则、事务边界、并发控制与状态推导 |
| `vo` | 面向页面的展示字段，避免实体直接暴露 |
| `templates` | Thymeleaf 页面与公共片段 |
| `db` | 可重复执行的建表、基础数据与演示数据脚本 |

## 常见问题

### 1. 端口 8080 被占用

启动日志出现 `Port 8080 was already in use` 时，先找到并结束占用进程：

```powershell
# Windows PowerShell
Get-NetTCPConnection -LocalPort 8080 -State Listen |
    ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

```bash
# Linux / macOS
lsof -i :8080
kill -9 12345
```

将 `12345` 替换为 `lsof` 查到的实际 PID。

也可以临时换端口：

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
```

```bash
java -jar target/fitness-booking-1.0.0.jar --server.port=8081
```

### 2. 时区报错或时间偏移 8 小时

典型报错：`The server time zone value '...' is unrecognized or represents more than one time zone`。

- 确认 JDBC URL 包含 `serverTimezone=Asia/Shanghai`。
- 检查 MySQL 时区：

```sql
SELECT @@global.time_zone, @@session.time_zone;
```

- 如服务器时区不是东八区，可在 MySQL 配置文件设置 `default-time-zone='+08:00'` 并重启；临时设置可执行：

```sql
SET GLOBAL time_zone = '+08:00';
```

Windows 配置文件通常为 `my.ini`，Linux/macOS 通常为 `my.cnf`。

### 3. 上传图片 404

- 数据库中的路径必须以 `/upload/` 开头，例如 `/upload/course/course_01.jpg`；`/uploads/...` 是错误前缀。
- 文件应位于 `src/main/resources/static/upload/course/` 或 `coach/`。
- `WebMvcConfig` 同时映射 `classpath:/static/upload/` 与 `file:./src/main/resources/static/upload/`；开发阶段上传后无需重启即可访问。
- 执行 `mvn clean package` 后，确认图片被复制到 `target/classes/static/upload/`。
- 上传大小限制在 `application.yml`：单文件 5MB、单请求 10MB；业务层还会限制图片 2MB 与 jpg/jpeg/png/webp 格式。

### 4. 403 无权限

- `/admin/**` 仅允许 `ADMIN`；使用 `student01` 访问会返回 403，这是预期行为。
- `/portal/reservations/**`（预约、取消、我的预约）仅允许 `STUDENT`；管理员可只读浏览 `/portal/courses/**`，但点击预约、直接 POST 预约或访问 `/portal/reservations` 均返回 403。
- 所有 POST 表单必须由 Thymeleaf 的 `th:action` 渲染，以自动注入 CSRF Token；手写 `<form action="...">` 缺少 `_csrf` 会返回 403。
- 退出登录是 POST 请求；直接用 GET 访问 `/logout` 不会生效。
- 若修改了数据库角色，请重新登录，确保 `LoginUser` 重新加载权限。
