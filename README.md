# 思源Space· 校园学习空间预约与候补系统

上海交通大学 SE3331 软件工程课程大作业。面向校内自习室与研讨室的整间预约系统，重点解决三个现实痛点：**预约了不来**（门口码签到与违约约束）、**想要的房间被占**（先来后到候补递补）、**房间临时故障**（带影响预览的临时停用）。

![项目全景概览](docs/diagrams/00-项目全景概览图.png)

![技术栈与工程质量全景](docs/diagrams/20-技术栈与工程质量全景图.png)

## 核心技术与设计亮点

* **技术栈**：Java 21 (LTS) · Spring Boot 3.4.5 · Spring Data JPA · H2（兼容 PostgreSQL）· Thymeleaf · JUnit 5 · JaCoCo
* **按房间粒度的数据库行级锁**：通过 `SpaceRepository.findByIdForUpdate`（底层执行 `SELECT ... FOR UPDATE`）锁定目标房间行，同一间房并发抢订严格仅 1 人成功，不同房间互不阻塞，且修改三行配置即可零代码切换到生产 PostgreSQL。
* **清晰的单向三层架构**：`web（控制层）→ service（服务层）→ repository / domain（持久与领域层）`，服务之间无循环依赖，所有状态均采用强类型枚举，避免拼写错误。
* **可调系统时钟 `AppClock`**：全系统统一通过 `AppClock` 获取时间——测试时可精确固定到某一秒校验边界条件，演示时管理员可在页面顶部拨快时间立即触发“未签到释放”。
* **高覆盖自动化测试**：22 项 JUnit 5 / 模拟网页 / 10 线程并发抢房测试全部通过，**JaCoCo 语句行覆盖率 92.0%**（核心业务服务层 93.8%）。

## 功能概览

| 学生端 | 管理端 | 系统自动机制 |
|:--|:--|:--|
| 按时段、人数、校区、设备筛选空间（可预约/可候补/不可用） | 新增、修改、长期停用、逻辑删除空间 | 超过签到截止自动释放并记 2 分违约 |
| 提交预约（自动确认）、取消预约（距开始不足 2 小时记 1 分） | 设置临时停用（先预览受影响预约，不扣学生分） | 到点自动结束“使用中”预约 |
| 输入门口 6 位签到码签到、提前签退释放剩余时段 | 填写依据撤销误记违约并自动恢复资格 | 候补 10 分钟确认超时自动顺延下一位 |
| 加入/退出候补、10 分钟内确认候补转正 | 查看每日预约总览与只增不改的操作日志 | 近 30 天累计满 4 分自动暂停预约 7 天 |
| 个人中心：预约、候补、违约记录、站内通知 | 演示时钟：拨快系统时间或恢复真实时间 | |

全部业务规则集中配置在 [application.yml](src/main/resources/application.yml) 与 [BookingProperties.java](src/main/java/com/siyuan/config/BookingProperties.java)。

## 快速开始（Conda 独立环境）

```bash
# 1. 创建独立隔离环境（不污染宿主机全局环境）
conda create -n siyuan-space -c conda-forge openjdk=21 maven -y
conda activate siyuan-space

# 2. 启动系统（--reset 表示清空并重置为演示初始数据，可省略）
mvn spring-boot:run -Dspring-boot.run.arguments=--reset
```

浏览器打开 <http://127.0.0.1:5050>。

| 角色 | 账号 | 密码 |
|:--|:--|:--|
| 学生甲 / 乙 / 丙 | `stu1` / `stu2` / `stu3` | `123456` |
| 管理员丁 | `admin` | `admin123` |

演示数据中研讨室 A 的门口签到码为 `100001`（其余空间签到码在管理端“空间管理”页查看）。账号与空间均为虚构演示数据。

## 运行测试与覆盖率统计

```bash
conda activate siyuan-space
mvn test
```

测试通过后，JaCoCo 覆盖率网页报告位于 `target/site/jacoco/index.html`。详见 [测试报告](docs/测试报告.md)。

## 代码结构

```
src/main/java/com/siyuan/
├── SiyuanApplication.java          程序入口
├── config/                         BookingProperties、AppClock、PasswordUtil、DemoDataSeeder、WebConfig
├── exception/BizException.java     业务规则异常
├── domain/
│   ├── enums/                      Role、ReservationStatus、WaitlistStatus、SpaceState
│   └── entity/                     9 个 JPA 实体（User、Space、Reservation、WaitlistEntry 等）
├── repository/                     9 个 Spring Data JPA 接口（SpaceRepository 含数据库行锁）
├── service/                        9 个服务类（Booking、Waitlist、Credit、Closure、Space、Task、Auth 等）
└── web/                            AppInterceptor、GlobalModelAdvice、Auth/Student/AdminController
src/main/resources/
├── application.yml                 数据库与业务规则配置
├── static/style.css                电脑与手机自适应页面样式
└── templates/                      9 个 Thymeleaf 中文网页模板
src/test/java/com/siyuan/           5 个 JUnit 5 测试类（22 项自动化测试）
```

![系统架构](docs/diagrams/12-系统架构图.png)

## 文档索引

| 文档 | 说明 |
|:--|:--|
| [软件需求规约](docs/软件需求规约.md) | 功能需求、业务规则、用例模型、界面展示与验收场景 |
| [软件设计模型](docs/软件设计模型.md) | 三层架构、数据库行锁并发设计、完整 UML 图与数据字典 |
| [测试报告](docs/测试报告.md) | 四层测试体系、并发抢房实测与 JaCoCo 覆盖率分析 |
| [人机协作开发经验报告](docs/人机协作开发经验报告.md) | 三阶段人机协作方法、问题处理与本人审阅记录 |
| [演示与讲解指南](docs/演示与讲解指南.md) | 现场演示步骤、核心类讲解要点与答辩高频问答 |
| [项目代码与设计精读指南](docs/项目代码与设计精读指南.md) | 从零读懂全项目代码结构与设计动机的个人学习手册 |
| [开发总结（博客）](docs/博客_开发总结.md) | 对照软件工程知识的复盘文章 |

Word 版正式报告位于 `docs/word/`。
