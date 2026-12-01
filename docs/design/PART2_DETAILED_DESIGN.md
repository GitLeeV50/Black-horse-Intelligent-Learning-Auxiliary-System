# 黑马智能学习辅助系统 — Part 2 详细设计方案

| 项目 | 内容 |
| :--- | :--- |
| **文档版本** | **v2.1**（已完成第一轮审核与第二轮轻量复审全部闭环：[PART2_DETAILED_DESIGN_REVIEW.md](../code_review/PART2_DETAILED_DESIGN_REVIEW.md)） |
| **适用阶段** | COMP603 / ENSE600 Project 2（Swing + FlatLaf GUI + Apache Derby Embedded + JUnit 4） |
| **基准仓库** | `SourceCode/Black-horse-Intelligent-Learning-Auxiliary-System/`（Java 21，`com.pdc.learning`） |
| **需求依据** | [PART2_REQUIREMENTS_DECISIONS.md](../requirements/PART2_REQUIREMENTS_DECISIONS.md)（`D-01` ～ `D-11` 全量锁版） |
| **文档状态** | `复审通过（待 M0 提交并启动 M1）` |
| **更新日期** | 2026-12-01 |

---

## 一、总体架构演进与设计模式

### 1.1 Part 1 → Part 2 重大扩展对比（回应 A-03）
| 维度 | Part 1（CUI 基线） | Part 2（GUI + Derby 扩展） | 扩展价值 |
| :--- | :--- | :--- | :--- |
| **交互方式** | 纯控制台数字菜单（`ConsoleIO` + `TablePrinter`） | Java Swing + FlatLaf 现代桌面端（`LoginFrame` → 左侧分组导航 + `CardLayout` 工作台） | 消除命令编号记忆负担，支持鼠标直选与可视化导航 |
| **数据校验与反馈** | 输入错一个字段抛出 `BusinessException` 并退回菜单（偏差 D-12） | 三级反馈：表单内联校验（`ValidationSupport`）+ 对话框提示条 + 系统弹窗 | 保留用户输入现场，提供专业桌面级防错体验 |
| **批量录入与分析** | 逐行输入 `学号=分数`、纯文本表格、无图表 | **可编辑 `JTable` 批量录分弹窗**、表头排序/实时筛选、统计卡片、Java2D 图表、R1–R6 预警色彩渲染、CSV 导出 | 核心高频教学场景效率显著提升 |
| **数据持久化** | 7 个本地 UTF-8 CSV 文件 + 内存索引全量重写 | **Apache Derby 嵌入式关系数据库**（纯 JDBC + DAO + 外键/CHECK 约束 + 事务控制） | 真正的关系约束、索引查询与原子事务 |
| **设计模式** | `Repository` + `MenuFactory` | **DAO / Repository** + **Factory**（角色工作区工厂）+ **Observer**（跨面板事件刷新） | 彻底解耦视图、业务、存储与跨面板状态同步 |
| **自动化测试** | 无（手工验收） | **JUnit 4 测试层**（14 个用例覆盖 DAO + Event + Service，内存 Derby 隔离） | 回归保障与缺陷 TDD 验证 |
| **启动入口** | `Main` 直接进入 CUI | 默认启动 GUI（可执行 Fat JAR），保留 `--cui` 可选旧入口 | 零配置运行，且支持 Part 1→Part 2 同库对比演示 |

### 1.2 分层架构、包图与 MVC 职责映射（回应 A-01、A-04）

```mermaid
flowchart TB
    Main["app: Main / ApplicationBootstrap\n(组合根: 路径固定 / 异常兜底 / 默认启动 GUI, --cui 可选)"]
    GUI["ui.gui: View + 轻量交互控制\n(LoginFrame / MainFrame / WorkspaceFactory / Panels / Dialogs)"]
    Event["ui.gui.event: Observer 事件总线\n(DataChangeNotifier / Listener / Topic, EDT 安全刷新)"]
    CUI["ui: Part 1 CUI (--cui 可选保留)"]
    Service["service: 10 个业务服务 + Session\n(权限校验 / 状态机 / R1-R6 预警 / 零 SQL)"]
    ModelDTO["model / dto / exception / util\n(7 领域实体 + 5 枚举 + 8 DTO record + 3 DTO 枚举 + 异常)"]
    Repo["persistence: 仓储契约 + 子接口 + TransactionRunner + CsvCodec\n(Repository<T> + 4 个专项子接口 + TransactionRunner)"]
    Derby["persistence.derby: 纯 JDBC DAO 层\n(DerbyDatabaseManager / SchemaInitializer / SeedImporter / AbstractJdbcDao / 7 Jdbc*Dao)"]
    DB[("Apache Derby Embedded\n运行期 db/learning_db | 测试期 memory:")]

    Main --> GUI
    Main --> CUI
    Main --> Derby
    GUI --> Event
    GUI --> Service
    GUI --> ModelDTO
    GUI -->|CSV 导出复用| Repo
    CUI --> Service
    Service --> Repo
    Service --> ModelDTO
    Derby -.->|实现| Repo
    Derby --> ModelDTO
    Derby --> DB
```

#### MVC 职责与 Observer 生命周期约定
1. **MVC 映射**：
   - **View（视图）**：`LoginFrame`、`MainFrame`、各 `*Panel` 与 `*Dialog` 的 Swing 组件树及渲染器（`WarningLevelCellRenderer`、`ScoreBarChartPanel`）。
   - **Controller（轻量控制）**：`Panel` / `Dialog` 内部事件监听器与 `ValidationSupport`。**严格禁止**在监听器内编写业务规则或 SQL，仅做字段格式采集、调用 `Service`、触发事件与刷新视图。
   - **Model（模型）**：`model` 实体、`dto` 只读统计/预警载体、`Session` 及 `service` 业务服务层。
2. **Observer 发布与注销边界**：
   - **发布方**：**仅由 GUI `Panel`/`Dialog` 在调用 `Service` 写方法成功返回后**调用 `DataChangeNotifier.publish(topic)`；`Service` 层绝不反向依赖 `ui.gui` 包，保持 CUI 与 JUnit 测试纯净。
   - **线程安全**：`DataChangeNotifier` 支持构造注入调度器（生产环境注入 `SwingUtilities::invokeLater` 确保刷新在 EDT 执行；单元测试注入 `Runnable::run` 实现同步无头测试）。
   - **注销机制**：`MainFrame` 持有本会话装配的 `List<Subscription>`（或统一在登出/关闭窗口时调用 `notifier.clearAll()` / 面板逐个 `unsubscribe`），确保切换账号重新登录后无悬空旧面板监听器造成内存泄漏或越权刷新。

### 1.3 完整包结构与核心类图（回应 A-04、D-02）

```text
src/main/java/com/pdc/learning/
├── app/              Main, ApplicationBootstrap
├── model/            Identifiable, AbstractEntity, Person, 7 实体 + enums(5 个)
├── dto/              8 个统计/预警只读 record + 3 个状态/等级枚举（共 11 个类型）
├── exception/        BusinessException, DataAccessException
├── util/             PasswordHasher, Validators, Dates, CsvUtil
├── persistence/
│   ├── Repository.java, TransactionRunner.java,
│   │   EmployeeRepository.java, StudentRepository.java,
│   │   ClassCourseRepository.java, ScoreRepository.java   # [NEW] 事务抽象 + 带 default 回退的专项子接口
│   ├── CsvCodec.java, DataInitializer.java, DataLoader.java, LoadDiagnostics.java, csv/*
│   └── derby/        [NEW] DerbyDatabaseManager, DerbyTransactionRunner, DerbySchemaInitializer,
│                           DerbySeedImporter, AbstractJdbcDao, JdbcDepartmentDao, JdbcEmployeeDao,
│                           JdbcCourseDao, JdbcSchoolClassDao, JdbcClassCourseDao, JdbcStudentDao, JdbcScoreDao
├── service/          Session + 10 个业务 Service（零 SQL，StudentService 注入 TransactionRunner）
├── ui/               Part 1 CUI（仅 --cui 模式使用）
└── ui/gui/           [NEW] ThemeSupport, LoginFrame, MainFrame,
                            factory/*, event/*, component/*, panel/*, dialog/*
src/test/java/com/pdc/learning/
├── support/          DerbyTestSupport
├── persistence/derby/ 4 个 DAO JUnit 4 测试类（Student / Department / Score / SchemaInitializer，共 5 个测试）
├── ui/gui/event/     DataChangeNotifierTest（1 个测试）
└── service/          6 个 Service JUnit 4 测试类（Auth / SessionAndAccess / Student / Score / Warning / Employee，共 8 个测试）
```

```mermaid
classDiagram
    class Repository~T~ {
        <<interface>>
        +findAll() List~T~
        +findById(long id) Optional~T~
        +save(T entity) T
        +delete(long id) void
        +saveAll() void
        +findAll(Predicate~T~ filter) List~T~
        +findFirst(Predicate~T~ filter) Optional~T~
    }
    class TransactionRunner {
        <<interface>>
        +runInTransaction(Supplier~T~ work) T
        +runInTransaction(Runnable work) void
    }
    class StudentRepository {
        <<interface>>
        +findByClassId(long classId) List~Student~
        +countByClassId(long classId) int
    }
    class AbstractJdbcDao~T~ {
        <<abstract>>
        #DerbyDatabaseManager dbManager
        +findAll() List~T~
        +findById(long id) Optional~T~
        +save(T entity) T
        +delete(long id) void
        #queryList(String sql, RowMapper, Object...) List~T~
        #queryOne(String sql, RowMapper, Object...) Optional~T~
        #executeUpdate(String sql, Object...) int
    }
    class JdbcStudentDao {
        +findByClassId(long classId) List~Student~
        +countByClassId(long classId) int
    }
    class DerbyDatabaseManager {
        -String jdbcUrl
        -String shutdownUrl
        +getConnection() Connection
        +executeInTransaction(Supplier~T~ work) T
        +shutdown() void
    }
    class WorkspaceFactory {
        <<interface>>
        +buildWorkspace(MainFrame host, Session session) WorkspaceSpec
    }
    class AdminWorkspaceFactory
    class TeacherWorkspaceFactory
    class DataChangeNotifier {
        +subscribe(DataChangeTopic topic, DataChangeListener listener) AutoCloseable
        +publish(DataChangeTopic topic) void
        +clearAll() void
    }
    class DataChangeListener {
        <<interface>>
        +onDataChanged(DataChangeTopic topic) void
    }

    Repository~T~ <|-- StudentRepository
    Repository~T~ <|.. AbstractJdbcDao~T~
    AbstractJdbcDao~T~ <|-- JdbcStudentDao
    StudentRepository <|.. JdbcStudentDao
    AbstractJdbcDao~T~ --> DerbyDatabaseManager
    WorkspaceFactory <|.. AdminWorkspaceFactory
    WorkspaceFactory <|.. TeacherWorkspaceFactory
    DataChangeNotifier o-- DataChangeListener
```

### 1.4 三个真实设计模式映射表
| 设计模式 | 核心参与类 | 解决的实际问题（非装饰性） |
| :--- | :--- | :--- |
| **DAO / Repository** | `Repository<T>`、4 个专项子接口、`DerbyDatabaseManager`、`AbstractJdbcDao<T>`、7 个 `Jdbc*Dao` | 彻底隔离 Derby JDBC/SQL 与上层 Service/GUI，统一管理连接、事务、`PreparedStatement` 与 `SQLState` 映射 |
| **Factory** | `WorkspaceFactory`、`AdminWorkspaceFactory`、`TeacherWorkspaceFactory` | 按登录用户 `Role` 动态构建不同导航分组与面板列表，`MainFrame` 不含角色布局硬编码 |
| **Observer** | `DataChangeNotifier`、`DataChangeListener`、`DataChangeTopic` | 成绩修改/批量录分/学生转班后自动触发统计仪表盘、学习预警及班级名额面板刷新 |

### 1.5 AI 建议评审与修正记录（回应 A-02、N-03）
> 下表仅记录**已在 `DEV_REPORT_LOG.md` 与 Git 历史中真实发生并可核验**的评审与修正决策（常见 Derby/DDL 预判防错见 §3.3）：

| # | AI 初版提案 / 评审议题 | 审定发现的问题 | 最终修正决策 | 可核验证据 |
| :---: | :--- | :--- | :--- | :--- |
| 1 | 建议对 `EmployeeService.search()` 直接加 `session.requireAdmin()` 补权限漏洞 | 核查调用链发现 `ClassUI`/`ScoreUI`/`TeachingUI` 在**教师角色**下也调用 `search()` 解析教师姓名，强加 `requireAdmin()` 会破坏教师菜单 | 拒绝 `requireAdmin()`，改为 `session.requireLoggedIn()` 并补全 `Session.isActive()` 检查 | Commit `9de55d6`、`DEV_REPORT_LOG` A.2 #1 |
| 2 | 选型分析中列入 JavaFX、Hibernate/JPA 与“新增学生登录端”等扩展建议 | JavaFX 在 Java 21 Fat JAR 打包风险高；Hibernate 对已有非无参构造实体改造过大；学生端会膨胀范围并破坏已冻结权限模型 | 人工审定锁定 `D-01`～`D-09`：采用 Swing+FlatLaf、纯 JDBC DAO、3 种模式与 4 项核心升级，拒绝学生登录端 | Commit `becc4cc`、`DEV_REPORT_LOG` A.2 #2 |
| 3 | 一审建议在 `StudentService.transfer()` 与 `ScoreService.batchRecord()` 均开启跨表回滚事务；专项查询直接放在 `Jdbc*Dao` 上 | 核查源码确认：`transfer()` 为单行原子更新；`batchRecord()` 业务要求**部分成功**不能整批回滚；而仅在 `Jdbc*Dao` 新增方法但 Service 只持 `Repository<T>` 会导致死代码 | 事务精准用于 **`DerbySeedImporter` 整库导入** 与 **`StudentService.delete()` 级联删成绩**（经 `TransactionRunner` 抽象注入）；新增带 `default` 回退的 4 个 `Repository` 子接口供 Service 直接调用 | `DEV_REPORT_LOG` A.2 #3、本文 §3.1/§3.3 |

---

## 二、Maven 构建、运行环境与启动退出健壮性

### 2.1 依赖清单与版本依据（回应 M-03）
| 坐标 (`groupId:artifactId:version`) | 用途 | 版本/技术依据 |
| :--- | :--- | :--- |
| `org.apache.derby:derby:10.17.1.0` | Apache Derby 嵌入式核心引擎 | **Derby 10.17.x 官方最低要求 Java 19+**，与本项目 `maven.compiler.release=21` 完全匹配；严禁使用网络驱动 |
| `org.apache.derby:derbytools:10.17.1.0` | 提供 `org.apache.derby.jdbc.EmbeddedDriver`（Derby 10.15+ 模块化拆分后的驱动入口类位于 `derbytools`） | Java 21 JDBC SPI 加载与 `Class.forName("org.apache.derby.jdbc.EmbeddedDriver")` 必需（将于 M1 实际打包后以 `java -jar` 实测确认） |
| `com.formdev:flatlaf:3.5.4` | Swing 现代扁平化主题（`FlatLightLaf`） | 纯 Java 实现，无原生 DLL/so 依赖 |
| `junit:junit:4.13.2` (`scope=test`) | JUnit 4 单元测试框架 | 严格遵循 `org.junit.*`（禁用 JUnit 5） |

### 2.2 Fat JAR 打包与验证命令（回应 M-03、M-04）
- **打包机制**：保留现有 `maven-jar-plugin` 主类清单配置，在 `package` 阶段通过 **`maven-shade-plugin`（`3.6.0`）对 JAR 产物重打包**为包含全部依赖的可执行 Fat JAR（`target/learning-assistant.jar`）。
- **Shade 关键配置**：
  - `ManifestResourceTransformer`：指定 `mainClass = com.pdc.learning.app.Main`。
  - `ServicesResourceTransformer`：合并 `META-INF/services/java.sql.Driver` 等 SPI 描述文件，确保 `java -jar` 自动发现 Derby 嵌入式驱动。
  - `filters` 排除签名与模块描述符，防止多个依赖 JAR 冲突报错：
    - `<exclude>META-INF/*.SF</exclude>`、`<exclude>META-INF/*.DSA</exclude>`、`<exclude>META-INF/*.RSA</exclude>`
    - `<exclude>module-info.class</exclude>`、`<exclude>META-INF/versions/*/module-info.class</exclude>`
- **测试插件**：配置 `maven-surefire-plugin`（`3.5.2`）执行 `src/test/java` 下的 JUnit 4 用例。
- **构建与开箱验证命令**（M1 及 M4 交付前均在源码目录外新建空目录实测）：
  ```powershell
  mvn clean test
  mvn clean package
  # 复制到任意干净目录运行，验证零配置建库与驱动加载：
  java -jar target\learning-assistant.jar
  ```

### 2.3 运行环境路径约定与 `.gitignore`（回应 M-01）
1. **统一基准目录解析（`resolveAppHome()`）**：
   - 启动时通过 `Main.class.getProtectionDomain().getCodeSource().getLocation()` 判断：若从 `.jar` 文件运行，取 **JAR 文件所在父目录**（若父目录不可写则回退 `System.getProperty("user.dir")`）；若在 IDE 编译目录（`target/classes`）运行，取 `System.getProperty("user.dir")`。
2. **锁定 `derby.system.home`**：
   - 在任何 JDBC 调用之前执行 `System.setProperty("derby.system.home", appHome.toString())`，确保 **数据库目录 `db/learning_db`** 与 **`derby.log`** 均固定生成在 `appHome` 下，不随命令行当前工作目录漂移。
   - Derby JDBC 连接串统一使用相对系统主目录的名称：`jdbc:derby:db/learning_db;create=true`。
3. **种子数据三级查找策略**：
   - 启动空库初始化时优先检查 `appHome.resolve("data")` 下是否存在 7 个 CSV（或当前工作目录 `data/`）；若均不存在（例如把独立 Fat JAR 复制到全新空目录演示），自动回退到代码内置演示种子，确保在任何空目录都能开箱演示。
4. **`.gitignore` 核实**：已确认当前 `.gitignore` 包含 `target/`、`data/load-errors.log`、`db/`、`derby.log` 与 `_legacy_part1/`，运行期数据库与日志不会污染 Git。

### 2.4 启动、异常与优雅退出流程（回应 M-02、N-04、N-05）
1. **入口切换与同库策略（`Main` & `ApplicationBootstrap`）**：
   - 解析 `args`：默认启动 Swing GUI；若传入 `--cui`，则在同一 **Apache Derby 嵌入式数据库** 之上启动 Part 1 CUI（`ApplicationBootstrap` 重构为统一装配 Derby DAO 与 10 个 Service，仅按入口参数切换 GUI / CUI 表示层，移除对 `List<CsvRepository<?>>` 全量 CSV 落盘的依赖，实现真正的 Part 1→Part 2 同库对比演示）。
2. **GUI 启动与全局异常处理**：
   - 注册 `Thread.setDefaultUncaughtExceptionHandler`，任何未捕获的 UI 线程异常弹出友好错误对话框并打印至 `System.err`，杜绝静默白屏或无提示卡死。
   - 在启动引导阶段完成 `ThemeSupport.setup()`、`DerbyDatabaseManager` 连接检查、`DerbySchemaInitializer` 建表与 `DerbySeedImporter` 初始化；若发生致命异常：
     - 递归遍历完整异常链（`Throwable.getCause()` 与 `SQLException.getNextException()`），检测到 `SQLState = XSDB6`（外层常包装为 `XJ040`）或存在 `Another instance of Derby may have already booted the database` → `JOptionPane.showMessageDialog(..., "系统已在运行中，数据库被占用，请勿重复启动。", "启动提示", WARNING_MESSAGE)` 后安全退出（`System.exit(1)`）。
     - 其他初始化/磁盘只读失败 → 弹窗显示可读错误原因并安全退出（`System.exit(1)`）。
   - 初始化成功后通过 `SwingUtilities.invokeLater` 创建并显示 `LoginFrame`。
3. **退出与资源关闭接线**：
   - 统一封装 `shutdown()` 幂等方法（由 `AtomicBoolean` 保证只执行一次），执行 `dbManager.shutdown()`（识别并忽略 Derby 正常关闭抛出的 `SQLState 08006` / `XJ015`）。
   - **三处退出接线**：① 登录框/主窗口【退出系统】按钮；② `LoginFrame` 与 `MainFrame` 的 `WindowListener.windowClosing`（主窗口退出前弹出确认框）；③ `Runtime.getRuntime().addShutdownHook(...)` 兜底。

---

## 三、Apache Derby 嵌入式数据库与 DAO 详细设计

### 3.1 `DerbyDatabaseManager`、事务与异常映射（回应 D-05）
- **双模式支持**：
  - 生产构造：`DerbyDatabaseManager.forDirectory(Path dbDir)` → `jdbc:derby:db/learning_db;create=true`（相对 `derby.system.home`）。
  - 测试构造：`DerbyDatabaseManager.forInMemory(String dbName)` → `jdbc:derby:memory:<dbName>;create=true` 与关闭串 `jdbc:derby:memory:<dbName>;drop=true`。
- **连接与事务管理（`ThreadLocal<Connection>`）**：
  - 无事务时：`getConnection()` 返回新 `Connection`，由 `AbstractJdbcDao` 在 `try-with-resources` 中立即关闭；
  - 事务内：`executeInTransaction(Supplier<T> work)` 获取连接并设 `autoCommit = false`，存入 `ThreadLocal<Connection>`，同线程内所有 DAO 复用该连接（且不提前关闭）；`work` 成功则 `commit()`，抛出异常则 `rollback()`，最后恢复 `autoCommit = true` 并关闭连接、清理 `ThreadLocal`。
- **Service 事务边界抽象（`TransactionRunner`，回应 N-02）**：
  - 在 `com.pdc.learning.persistence` 新增无 JDBC 依赖的 `TransactionRunner` 接口（`<T> T runInTransaction(Supplier<T> work)` 与 `default void runInTransaction(Runnable work)`）：
    - Derby 实现（`DerbyTransactionRunner`）委托 `DerbyDatabaseManager.executeInTransaction(...)`；
    - 无事务/测试或 CSV 实现直接执行 `work.get()`。
  - `StudentService` 通过构造器注入 `TransactionRunner`，使 `Service` 层保持零 JDBC 依赖。
- **事务精准应用边界**：
  1. **`DerbySeedImporter.importAllIfEmpty()`**：7 张表与默认管理员初始化包裹在同一事务中，避免半途失败留下残缺库；
  2. **`StudentService.delete(long id)`**：在 `transactionRunner.runInTransaction(...)` 内调用 `scoreRepository.deleteByStudentId(id)` 与 `studentRepository.delete(id)`，保证级联删除原子性；
  - *说明*：`StudentService.transfer()` 仅更新单行 `STUDENTS.class_id`，天然原子；`ScoreService.batchRecord()` 业务明确要求单条失败继续处理其余合法行，因此保持逐条独立提交与错误汇总语义。
- **`SQLState` 到应用异常映射表（`JdbcExceptionTranslator`）**：

| Derby `SQLState` | 数据库语义 | 转换后的应用异常 |
| :--- | :--- | :--- |
| `23505` | 唯一约束冲突（如部门重名、重复学号/用户名/课程编码） | `BusinessException("数据已存在，违反唯一性约束，请检查编码/名称")` |
| `23503` | 外键约束冲突（引用不存在或仍被子表引用） | `BusinessException("存在关联数据或引用对象不存在，无法执行此操作")` |
| `23513` | `CHECK` 约束违例（如分数越界、容量 ≤ 0、日期倒挂） | `BusinessException("输入数据不符合业务取值约束")` |
| `XSDB6` | 嵌入式库已被另一进程锁定 | `DataAccessException("数据库已被另一个系统实例占用，请先关闭其他窗口")` |
| 其他 `SQLException` | I/O / 语法 / 连接异常 | `DataAccessException("数据库访问失败：" + e.getMessage(), e)` |

### 3.2 七张表 DDL、ER 关系与类型映射（回应 D-01、D-02、D-06）

#### 实体关系图（ER Diagram）
```mermaid
erDiagram
    DEPARTMENTS {
        BIGINT id PK
        VARCHAR name UK
        VARCHAR description
    }
    EMPLOYEES {
        BIGINT id PK
        VARCHAR username UK
        VARCHAR password_hash
        VARCHAR password_salt
        VARCHAR name
        VARCHAR gender
        VARCHAR phone
        VARCHAR email
        BIGINT department_id FK
        VARCHAR role
        VARCHAR status
        DATE hire_date
    }
    COURSES {
        BIGINT id PK
        VARCHAR code UK
        VARCHAR name
        VARCHAR description
    }
    SCHOOL_CLASSES {
        BIGINT id PK
        VARCHAR code UK
        VARCHAR name
        BIGINT head_teacher_id FK
        DATE start_date
        DATE end_date
        INT capacity
        VARCHAR status
    }
    CLASS_COURSES {
        BIGINT id PK
        BIGINT class_id FK
        BIGINT course_id FK
        BIGINT teacher_id FK
        TIMESTAMP created_at
    }
    STUDENTS {
        BIGINT id PK
        VARCHAR student_no UK
        VARCHAR name
        VARCHAR gender
        VARCHAR phone
        BIGINT class_id FK
        DATE enrollment_date
        VARCHAR status
    }
    SCORES {
        BIGINT id PK
        BIGINT student_id FK
        BIGINT class_course_id FK
        DOUBLE score
        TIMESTAMP updated_at
    }

    DEPARTMENTS ||--o{ EMPLOYEES : "has"
    EMPLOYEES ||--o{ SCHOOL_CLASSES : "headTeacher (0..1)"
    SCHOOL_CLASSES ||--o{ CLASS_COURSES : "offers"
    COURSES ||--o{ CLASS_COURSES : "assigned_in"
    EMPLOYEES ||--o{ CLASS_COURSES : "teaches (0..1)"
    SCHOOL_CLASSES ||--o{ STUDENTS : "enrolls"
    STUDENTS ||--o{ SCORES : "earns"
    CLASS_COURSES ||--o{ SCORES : "grades"
```

#### 建表顺序、字段 DDL、CHECK 约束与外键策略
**严格建表顺序**（按依赖拓扑，删表顺序相反）：
`1. DEPARTMENTS` → `2. EMPLOYEES` → `3. COURSES` → `4. SCHOOL_CLASSES` → `5. CLASS_COURSES` → `6. STUDENTS` → `7. SCORES`。

> 外键删除策略统一采用 Derby 默认 `ON DELETE RESTRICT`（`NO ACTION`），确保删除被引用记录时由数据库兜底拦截，并配合 Service 层前置友好校验提示；Derby 会自动为 `UNIQUE` 与 `FOREIGN KEY` 列创建内部索引。  
> **枚举同步规则（`N-01`）**：下表 `CHECK` 约束取值与 `com.pdc.learning.model.enums` 源码 **1:1 严格对齐**；后续若新增枚举值，必须同步更新 DDL `CHECK` 约束。

| 表名 | 字段定义与默认值 | 约束 (`PK` / `UNIQUE` / `FOREIGN KEY` / `CHECK`) |
| :--- | :--- | :--- |
| `DEPARTMENTS` | `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`, `name VARCHAR(50) NOT NULL`, `description VARCHAR(200)` | `CONSTRAINT uq_dept_name UNIQUE (name)` |
| `EMPLOYEES` | `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`, `username VARCHAR(20) NOT NULL`, `password_hash VARCHAR(128) NOT NULL`, `password_salt VARCHAR(64) NOT NULL`, `name VARCHAR(50) NOT NULL`, `gender VARCHAR(10) NOT NULL`, `phone VARCHAR(20)`, `email VARCHAR(100)`, `department_id BIGINT NOT NULL`, `role VARCHAR(16) NOT NULL`, `status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'`, `hire_date DATE NOT NULL` | `UNIQUE (username)`, `FOREIGN KEY (department_id) REFERENCES DEPARTMENTS(id)`, `CHECK (gender IN ('MALE','FEMALE','OTHER','UNKNOWN'))`, `CHECK (role IN ('ADMIN','TEACHER'))`, `CHECK (status IN ('ACTIVE','DISABLED'))` |
| `COURSES` | `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`, `code VARCHAR(30) NOT NULL`, `name VARCHAR(50) NOT NULL`, `description VARCHAR(200)` | `UNIQUE (code)` |
| `SCHOOL_CLASSES` | `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`, `code VARCHAR(30) NOT NULL`, `name VARCHAR(50) NOT NULL`, `head_teacher_id BIGINT`, `start_date DATE NOT NULL`, `end_date DATE NOT NULL`, `capacity INT NOT NULL`, `status VARCHAR(16) NOT NULL DEFAULT 'PLANNED'` | `UNIQUE (code)`, `FOREIGN KEY (head_teacher_id) REFERENCES EMPLOYEES(id)`, `CHECK (capacity > 0)`, `CHECK (start_date <= end_date)`, `CHECK (status IN ('PLANNED','ACTIVE','FINISHED'))` |
| `CLASS_COURSES` | `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`, `class_id BIGINT NOT NULL`, `course_id BIGINT NOT NULL`, `teacher_id BIGINT`, `created_at TIMESTAMP NOT NULL` | `UNIQUE (class_id, course_id)`, `FOREIGN KEY (class_id) REFERENCES SCHOOL_CLASSES(id)`, `FOREIGN KEY (course_id) REFERENCES COURSES(id)`, `FOREIGN KEY (teacher_id) REFERENCES EMPLOYEES(id)` |
| `STUDENTS` | `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`, `student_no VARCHAR(30) NOT NULL`, `name VARCHAR(50) NOT NULL`, `gender VARCHAR(10) NOT NULL`, `phone VARCHAR(20)`, `class_id BIGINT NOT NULL`, `enrollment_date DATE NOT NULL`, `status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'` | `UNIQUE (student_no)`, `FOREIGN KEY (class_id) REFERENCES SCHOOL_CLASSES(id)`, `CHECK (gender IN ('MALE','FEMALE','OTHER','UNKNOWN'))`, `CHECK (status IN ('ACTIVE','SUSPENDED','GRADUATED'))` |
| `SCORES` | `id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`, `student_id BIGINT NOT NULL`, `class_course_id BIGINT NOT NULL`, `score DOUBLE NOT NULL`, `updated_at TIMESTAMP NOT NULL` | `UNIQUE (student_id, class_course_id)`, `FOREIGN KEY (student_id) REFERENCES STUDENTS(id)`, `FOREIGN KEY (class_course_id) REFERENCES CLASS_COURSES(id)`, `CHECK (score >= 0 AND score <= 100)` |

#### 类型映射与密码编码约定（回应 D-06）
- **日期时间**：`LocalDate` ↔ `java.sql.Date`（`Date.valueOf(localDate)` / `rs.getDate(...).toLocalDate()`）；`LocalDateTime` ↔ `java.sql.Timestamp`（`Timestamp.valueOf(ldt)` / `rs.getTimestamp(...).toLocalDateTime()`）。
- **枚举**：`Enum.name()` ↔ `VARCHAR`，`CHECK` 约束与 Java 枚举值保持一致。
- **分数字段**：与领域实体 `Score.score`（`double`）一致采用 `DOUBLE`（支持小数分如 `85.5`，且与 `Validators.requireScore` 范围 `0–100` 对齐）。
- **密码哈希与盐**：沿用 `PasswordHasher`（`PBKDF2WithHmacSHA256` Base64 编码：16 字节盐 → 24 字符，256-bit 哈希 → 44 字符，`VARCHAR(64)` 与 `VARCHAR(128)` 留有充足余量）。

### 3.3 `Repository` 子接口衔接与 3 读 / 3 写映射（回应 D-02、D-03、D-04）

#### 1) `Repository<T>` 扩展子接口（Service 真实调用 + 契约兼容）
`Repository<T>` 保留全部 7 个方法（`findAll(Predicate)` 与 `findFirst(Predicate)` 在 `AbstractJdbcDao` 中通过全表加载 + 内存过滤实现以兼容既有通用过滤调用；热点查询走下方子接口）。新增 4 个轻量子接口（继承 `Repository<T>`），提供 **`default` 回退实现**以保持 `CsvRepository` 兼容；对应 `Jdbc*Dao` 覆写为**带 `WHERE` 条件的专项 SQL**，并注入 Service 真实调用：

| 子接口 | 专项方法 | 对应 JDBC SQL 查询 / 更新 | 调用的 Service 业务点 |
| :--- | :--- | :--- | :--- |
| `EmployeeRepository` | `findByUsername(String username)` | `WHERE LOWER(username) = LOWER(?)` | `AuthService.login()` |
| `StudentRepository` | `findByClassId(long classId)`、`countByClassId(long classId)` | `WHERE class_id = ? ORDER BY student_no` / `SELECT COUNT(*) ... WHERE class_id = ?` | `StudentService.listByClass()`、`create()` / `transfer()` 容量校验、`StatisticsService` |
| `ClassCourseRepository` | `findByClassId(long classId)`、`findByTeacherId(long teacherId)` | `WHERE class_id = ?` / `WHERE teacher_id = ?` | `TeachingService`、`StudentService.teachesClass()`、`WarningService` |
| `ScoreRepository` | `findByStudentId(long studentId)`、`findByClassCourseId(long classCourseId)`、`deleteByStudentId(long studentId)` | `WHERE student_id = ?` / `WHERE class_course_id = ?` / `DELETE FROM SCORES WHERE student_id = ?` | `ScoreService.listByClassCourse()`、`findByStudentAndCourse()`、`StudentService.delete()` |

#### 2) 显式“≥ 3 种读 / ≥ 3 种写”数据库操作映射（Component 2.2）
- **读操作（6 种以上）**：① 按用户名查员工登录（`findByUsername`）；② 主键单条详情查询（`findById`）；③ 按班级查学生名单（`findByClassId`）；④ 按班级统计在读人数校验容量（`countByClassId`）；⑤ 按教学任务查成绩列表（`findByClassCourseId`）；⑥ 按学生查个人全部课程成绩用于统计与 R1–R6 预警（`findByStudentId`）。
- **写操作（5 种以上）**：① 新增实体与自增主键回填（`INSERT` 7 张表）；② 修改实体资料/成绩（`UPDATE` 部门/员工/课程/班级/成绩）；③ 学生转班更新所属班级（`UPDATE STUDENTS SET class_id = ?`）；④ 班级/员工/学生状态机流转与密码更新（`UPDATE ... SET status/password_hash = ?`）；⑤ 删除实体与学生级联删成绩（`DELETE FROM SCORES WHERE student_id = ?` + `DELETE FROM <table> WHERE id = ?`）。

#### 3) GenAI SQL / DAO 代码审查防错清单（回应 D-04）
| # | 高频 AI 生成隐患 | 本设计采取的审查与修正措施 | 对应验证方式 |
| :---: | :--- | :--- | :--- |
| 1 | SQL 字符串拼接引发注入与引号崩溃 | 所有 DAO 100% 使用 `?` 占位符 `PreparedStatement` | 代码检查 + 含特殊字符名称测试 |
| 2 | 忘记关闭 `Connection` / `Statement` / `ResultSet` | `AbstractJdbcDao` 强制全部 JDBC 资源放入 `try-with-resources`（仅事务态复用 `ThreadLocal` 连接由外层统一关闭） | 连续多测试建删库无锁泄漏 |
| 3 | Derby 不支持 `IF NOT EXISTS` 导致重启崩溃 | `DerbySchemaInitializer` 先查 `DatabaseMetaData.getTables` 并捕获 `X0Y32` | `DerbySchemaInitializerTest` 连续执行两次初始化 |
| 4 | 导入带 ID 种子后未重置 `IDENTITY` 导致主键冲突 | `GENERATED BY DEFAULT AS IDENTITY` + 导数后执行 `ALTER COLUMN id RESTART WITH <max+1>` | `DerbySeedImporter` 导入后立即测试新增写入 |
| 5 | `save()` 中先 `UPDATE` 0 行再 `INSERT` 缺少事务/异常处理 | 明确：`id == 0` 直接 `INSERT`；显式指定 `id > 0` 仅用于种子导入内部方法 `insertWithExplicitId`，普通业务 `save(id > 0)` 直接 `UPDATE` | DAO 单元测试覆盖 |

### 3.4 幂等种子初始化（`DerbySeedImporter`）
1. 启动执行 `DerbySchemaInitializer.initialize()`。
2. 在 `dbManager.executeInTransaction(...)` 内检查 `DEPARTMENTS` 与 `EMPLOYEES` 是否均为空：
   - 若为空：优先从 `data/*.csv` 按依赖顺序导入（通过已有 `CsvCodec` 解析并调用 `insertWithExplicitId`）；若 `data/` 目录缺失，调用**内置种子生成逻辑**（与 Part 1 一致的 3 部门/5 员工/5 课程/3 班级/8 教学任务/21 学生/61 成绩）并重设 7 张表自增起点。
   - 若已有数据但无启用态管理员：自动补充兜底管理员 `admin / Admin@123`。

---

## 四、Swing + FlatLaf GUI 架构与交互设计

### 4.1 全 22 个用例与 GUI 面板完整映射（回应 G-04）

| # | 用例编号 | 用例名称 | Actor | 对应 GUI 承载组件 | 交互与升级要点 |
| :---: | :--- | :--- | :--- | :--- | :--- |
| 1 | `UC-01` | 登录 | 管理员、教师 | `LoginFrame` | 回车登录、明暗状态反馈、演示账号参考栏 |
| 2 | `UC-02` | 登出 | 管理员、教师 | `MainFrame` 顶部栏【注销登录】 | 清除 `Session`、注销 Observer、返回 `LoginFrame` |
| 3 | `UC-03` | 修改密码 | 管理员、教师 | `MainFrame` 顶部栏 → `ChangePasswordDialog` | 内联密码强度与一致性校验 |
| 4 | `UC-04` | 管理部门 | 管理员 | `DepartmentPanel` + `DepartmentDialog` | 工具栏增删改、列表展示 |
| 5 | `UC-04a` | 搜索部门 | 管理员 | `DepartmentPanel`（`FilterableTablePanel`） | 顶部关键字即时搜索 + 列排序 |
| 6 | `UC-05` | 管理员工 | 管理员 | `EmployeePanel` + `EmployeeDialog` | CRUD、启停状态切换、角色变更、最后一个管理员保护 |
| 7 | `UC-05a` | 重置员工密码 | 管理员 | `EmployeePanel` → `ResetPasswordDialog` | 选中员工直接弹出新密码重置框 |
| 8 | `UC-06` | 管理课程 | 管理员 | `CoursePanel` + `CourseDialog` | 管理员完整 CRUD |
| 9 | `UC-06a` | 查看课程目录 | 管理员、教师 | `CoursePanel`（教师只读模式） | 隐藏增删改按钮，仅保留搜索与排序 |
| 10 | `UC-07` | 管理班级 | 管理员 | `ClassPanel` + `ClassDialog` | CRUD、容量与日期内联校验、状态流转（`PLANNED→ACTIVE→FINISHED`） |
| 11 | `UC-07a` | 筛选班级 | 管理员 | `ClassPanel`（顶部状态下拉 + 搜索框） | 按关键字与 `ClassStatus` 实时筛选 |
| 12 | `UC-08` | 管理教学任务 | 管理员 | `TeachingPanel` + `AssignTeacherDialog` | 班级开课绑定、指派/改派任课教师 |
| 13 | `UC-09` | 管理学生 | 管理员 | `StudentPanel` + `StudentDialog` | 学籍 CRUD、状态变更、多条件组合筛选 |
| 14 | `UC-09a` | 学生转班 | 管理员 | `StudentPanel` → `TransferStudentDialog` | 展示目标班级剩余名额并校验容量 |
| 15 | `UC-10` | 管理成绩 | 管理员、教师 | `ScorePanel` + `ScoreDialog` | 单条录入/改删（教师按本人任课任务隔离）+ CSV 导出 |
| 16 | `UC-10a` | 批量录入成绩 | 管理员、教师 | `ScorePanel` → `BatchScoreDialog` | **可编辑 `JTable` 批量录分表格** + 逐行校验汇总 |
| 17 | `UC-11` | 查看班级统计 | 管理员、教师 | `StatisticsPanel`（班级视图） | 指标卡片 + Java2D 分数分布图 + 排名表 + CSV 导出 |
| 18 | `UC-12` | 查看学生统计 | 管理员、教师 | `StatisticsPanel`（学生视图） | 按学生展示各科明细、平均分与不及格统计 |
| 19 | `UC-13` | 查看学习预警 | 管理员、教师 | `WarningPanel` | 班级预警横幅 + 学生 R1–R6 命中规则 + 色彩高亮渲染 |
| 20 | `UC-14` | 查看我的教学 | 教师 | `ClassPanel` / `TeachingPanel`（教师过滤） | 自动仅显示本人任课班级与任务 |
| 21 | `UC-15` | 查看我的学生 | 教师 | `StudentPanel`（教师只读过滤） | 自动仅显示本人任课班级学生，隐藏写按钮 |
| 22 | `UC-16` | 查看本人资料 | 教师 | `MainFrame` 顶部栏/左侧导航 → `ProfilePanel` | 只读资料卡片，不含密码哈希/盐 |
| **合计** | **22 个** | **全覆盖 `use-case-model.md`** | **2 类角色** | **10 个功能视图 + 弹窗** | **100% 对齐 `Session` 权限与范围** |

### 4.2 导航与状态流转闭环（回应 G-01）
```mermaid
stateDiagram-v2
    [*] --> LoginFrame : 应用启动成功
    LoginFrame --> MainFrame : 登录成功 (WorkspaceFactory 按 Role 装配)
    LoginFrame --> [*] : 点击退出或关闭窗口 (shutdown)
    MainFrame --> SubDialog : 点击新增/编辑/转班/批量录分/改密
    SubDialog --> MainFrame : 保存成功 (publish 事件并关闭) 或 取消/关闭 (不改状态)
    MainFrame --> LoginFrame : 点击注销登录 (clearListeners + logout)
    MainFrame --> [*] : 点击退出系统或关闭窗口 (确认后 shutdown)
```
- **无死胡同保障**：任何弹窗均有明确的【保存】与【取消/关闭】按钮（按 `ESC` 或点 `X` 等同取消，绝不污染底层模型）；`ChangePasswordDialog` 修改成功后提示“密码已修改，下次登录生效”并可继续当前工作或主动注销重登。

### 4.3 三级统一异常呈现约定（回应 G-02）
1. **一级 — 字段格式校验（`ValidationSupport`）**：弹窗提交前同步校验必填/数字/日期/长度，失败字段边框变红、下方显示红色原因、焦点自动定位到首个出错框，**不关闭弹窗**。
2. **二级 — 业务规则异常（`BusinessException`）**：调用 `Service` 抛出的业务异常（如名额已满、末位管理员、无权限）在对话框顶部醒目红色提示条（或面板顶部状态条）显示，允许用户调整后重试或取消。
3. **三级 — 系统/存储异常（`DataAccessException` / 未预期异常）**：通过 `JOptionPane.showMessageDialog(..., ERROR_MESSAGE)` 弹出友好说明并记录错误到 `System.err`，不暴露原始堆栈给终端用户。

### 4.4 四项体验升级与 CSV 导出明细表（回应 G-03）
| 升级项 | 解决的 Part 1 痛点 | 影响面板 / 新建组件 | 涉及 UC | 验收标准 |
| :--- | :--- | :--- | :--- | :--- |
| **1. 表单内联校验与弹窗** | 偏差 D-12（输错一个字段直接退回菜单） | 所有 `*Dialog`、`ValidationSupport` | UC-03～10 | 任意非法字段就地红字提示且保留其余已填内容 |
| **2. 表头排序与多条件筛选** | 控制台翻页查看不便、筛选条件分散 | `Department/Employee/Course/Class/Student/ScorePanel`、`FilterableTablePanel` | UC-04a, 05, 06a, 07a, 09, 10 | 关键字/下拉实时过滤 + 点击任意列头升降序 |
| **3. 可视化批量录分表格** | 逐行敲 `学号=分数` 效率低、易错配 | `BatchScoreDialog` | UC-10, UC-10a | 选定任务即加载全班学生表，支持直接编辑分数列并汇总成功/失败明细 |
| **4. 统计可视化与预警高亮** | 纯字符表格无法直观辨识高危学生 | `StatisticsPanel`、`WarningPanel`、`StatCardPanel`、`ScoreBarChartPanel`、`WarningLevelCellRenderer` | UC-11, 12, 13 | 预警行按等级（红/橙/黄/绿/灰）高亮并附文字标签；Java2D 柱状图与及格率进度条正确渲染 |
| **5. 报表 CSV 导出（D-03）** | 成绩与统计仅终端可见，无法留存导出 | `ScorePanel`、`StatisticsPanel`、`CsvExportHelper`（复用 `CsvUtil`） | UC-10, 11, 12 | 通过 `JFileChooser` 导出 UTF-8 CSV 文件且内容与当前视图一致 |

### 4.5 M3 前低保真 UI 线框评审关口（回应 G-05）
为确保报告 Section 1.1/1.2 拥有真实、一手的人机协作（HAI）UI 修订证据，约定：**在 M3 编写任何 Swing 代码前，先产出一页 ASCII 低保真线框图（含 `MainFrame` 与 `BatchScoreDialog`）交由你审阅**；由你指出不符合真实教师/管理员操作习惯之处并修订后，再正式编码并在 M3/M4 留存至少 **2 处**真实 UI 修订记录与 Commit。

---

## 五、JUnit 4 隔离测试设计（14 个测试用例矩阵）（回应 T-01、T-02、T-05）

### 5.1 测试隔离规范（统一口径）
- **统一命名策略**：`DerbyTestSupport` 内部维护 `AtomicInteger` + `UUID` 生成唯一内存库名（`jdbc:derby:memory:pdc_test_<seq>_<shortUuid>;create=true`），`@Before` 执行 `DerbySchemaInitializer.initialize()`，`@After` 执行 `drop=true` 彻底销毁。
- **零环境污染**：所有测试**不读取也不修改**工作区 `data/*.csv` 与运行期 `db/`；测试 #5 使用内置种子或 `src/test/resources` 固定测试夹具。
- **Service 测试方式**：所有 Service 测试均直连隔离的内存 Derby DAO（轻量集成式），同步验证 Service 业务规则与真实 JDBC 持久化协同。

### 5.2 14 个 JUnit 4 测试用例矩阵
| # | 测试类 . 方法 | 层级 | 类型 | 验证内容与关键断言 |
| :---: | :--- | :---: | :---: | :--- |
| 1 | `JdbcStudentDaoTest.savesAndFindsStudentByClass` | DAO | Normal | 插入学生后 `id > 0`、`findById` / `findByClassId` / `countByClassId` 返回一致数据 |
| 2 | `JdbcStudentDaoTest.rejectsStudentWithUnknownClassId` | DAO | Invalid | 插入不存在 `classId` 的学生触发外键约束并被翻译为 `BusinessException`（`SQLState 23503`） |
| 3 | `JdbcDepartmentDaoTest.rejectsDuplicateDepartmentName` | DAO | Invalid | 重复插入同名部门触发唯一约束并被翻译为 `BusinessException`（`SQLState 23505`） |
| 4 | `JdbcScoreDaoTest.updatesExistingScoreWithoutDuplicatingRow` | DAO | Normal | 更新分数与时间后，`findByStudentId` 仍仅 1 条且分值为新值 |
| 5 | `DerbySchemaInitializerTest.initializesSchemaIdempotentlyOnRepeatedStartup` | DAO | Boundary | 连续两次执行建表与内置种子初始化不抛异常，且行数保持不变、自增 ID 正确接续 |
| 6 | `DataChangeNotifierTest.notifiesSubscribedListenersAndStopsAfterUnsubscribe` | Event | Normal | 注入同步调度器（脱离 EDT）验证发布主题仅触发对应订阅者，注销后不再收到通知 |
| 7 | `AuthServiceTest.logsInWithValidCredentialsAndRejectsDisabledUser` | Service | Normal / Invalid | 正确密码返回员工并写入 `Session`；禁用员工登录抛出 `BusinessException` |
| 8 | `SessionAndAccessTest.revokesPermissionImmediatelyWhenCurrentAdminDisabled` | Service | Invalid | 管理员自我禁用后，紧接着调用 `session.requireAdmin()` 抛出权限异常（缺陷回归） |
| 9 | `StudentServiceTest.rejectsTransferWhenTargetClassAtFullCapacity` | Service | Boundary | 目标班级人数 `== capacity` 拒绝转班；空余 1 名额时转班成功且历史成绩保留 |
| 10 | `StudentServiceTest.deletesStudentAndScoresAtomically` | Service | Normal / Boundary | ① 正常级联删学生及其全部成绩；② 注入失败模拟学生删除异常时，断言事务回滚使已删成绩完整恢复 |
| 11 | `ScoreServiceTest.acceptsBoundaryScoresZeroAndHundredAndRejectsOutOfRange` | Service | Boundary / Invalid | `0.0`、`100.0` 保存成功；`-0.1`、`100.1`、`Double.NaN` 抛出 `BusinessException` |
| 12 | `ScoreServiceTest.forbidsTeacherEditingUnassignedClassCourseScore` | Service | Invalid | 教师尝试录入/修改非本人任课 `ClassCourse` 成绩被权限拦截 |
| 13 | `WarningServiceTest.evaluatesBoundaryAverageAndMultipleRulesToHighestLevel` | Service | Boundary | 均分 `59.9` 命中 R4/R6 取 `MODERATE`，`60.0` 不命中 R4；多规则叠加取最高 `SEVERE` |
| 14 | `EmployeeServiceTest.protectsLastActiveAdminFromDisableAndDelete` | Service | Boundary / Invalid | 仅剩 1 名启用管理员时禁止禁用/删除/降级；存在 2 名时允许禁用 |

---

## 六、细粒度增量提交计划与终验交付清单（回应 A-05、T-03、T-04）

### 6.1 细粒度 Commit 拆分路线（预计 16+ 次增量 Commit）
> 交叉引用说明：下表“报告/视频关联”中的 `Section x.x` 均指官方报告模板 `Assignment2_Report_Template_CJLU2026 FINAL.docx` 对应章节；`本文 §x` 指本设计文档章节。

| 里程碑 | 细分 Commit 序列（每步独立编译/测试后提交） | 报告 / 视频关联素材 |
| :---: | :--- | :--- |
| **M0（设计锁版）** | `1. docs: add Part 2 detailed design v2.1 and review reports`（含 `PART2_DETAILED_DESIGN.md`、`PART2_DETAILED_DESIGN_REVIEW.md` 并同步更新 `DEV_REPORT_LOG.md` §3） | 记录设计审阅迭代闭环 |
| **M1（Build & Derby DAO）** | `2. build(maven): add Derby 10.17, FlatLaf, JUnit 4, and Shade packaging`<br>`3. feat(db): add DerbyDatabaseManager with transaction support and SQLState mapping`<br>`4. feat(db): add DerbySchemaInitializer and 4 Repository query sub-interfaces`<br>`5. feat(db): implement AbstractJdbcDao and 7 JDBC DAO repositories`<br>`6. feat(db): add DerbySeedImporter and wire Derby mode into ApplicationBootstrap`<br>`7. test(db): add 5 JUnit 4 DAO & schema tests with isolated memory Derby` | 报告 Section 2.1（DAO）、Appendix A.2（Derby DDL & 事务审查修正） |
| **M2（Observer & Service 测试）** | `8. feat(event): add DataChangeNotifier Observer bus and unit test`<br>`9. test(service): add JUnit 4 tests for Auth, Session, Employee, Student, Score, Warning` | 报告 Section 2.1（Observer）、Section 4（测试矩阵） |
| **M3（线框评审 & GUI 骨架）** | *(先出 ASCII 线框评审并记录)*<br>`10. feat(gui): add ThemeSupport, LoginFrame, ValidationSupport, and MainFrame shell`<br>`11. feat(gui): implement WorkspaceFactory for Admin and Teacher workspaces`<br>`12. feat(gui): add Department, Employee, and Course management panels`<br>`13. feat(gui): add Class, Teaching, and Profile panels with filterable table` | 报告 Section 1.1/1.2 **UI 修订 #1**、Section 2.1（Factory） |
| **M4（扩展功能 & TDD 修复 & 终验）** | `14. feat(gui): add Student management and TransferStudentDialog`<br>`15. feat(gui): add ScorePanel, BatchScoreDialog editable grid, and CSV export`<br>`16. feat(gui): add StatisticsPanel with Java2D charts and WarningPanel color highlights`<br>`17. test(ui/service): add failing regression test for <真实发现的缺陷>`<br>`18. fix(...): resolve <真实缺陷> and complete final verification` | 报告 Section 1.1/1.2 **UI 修订 #2**、Video Item (4) **AI 缺陷 + Commit Hash + JUnit 测试** |

### 6.2 最终交付检查清单（M4 完成后执行）
- [ ] **全新目录零配置验证**：从项目根目录执行 `mvn clean test`（全绿通过）与 `mvn clean package`；将 `target/learning-assistant.jar` 复制到全新空目录执行 `java -jar learning-assistant.jar`，确认自动建表、内置种子导入、登录、增删改查、重启数据保留全部正常。
- [ ] **Derby 纯洁性核查**：确认 `pom.xml` 与源码仅使用 `org.apache.derby:derby` 嵌入式模式，GUI 与 Service 零 SQL。
- [ ] **Git 与 GitHub 核查**：`SourceCode/Black-horse-Intelligent-Learning-Auxiliary-System/.git` 完整随提交包保留；多阶段增量 Commit 已推送至 `https://github.com/GitLeeV50/Black-horse-Intelligent-Learning-Auxiliary-System.git`；双人贡献与提交记录核对完成。
- [ ] **报告与视频核查**：依据 [DEV_REPORT_LOG.md](../../../../DEV_REPORT_LOG.md) 完成报告正文，删除全部蓝色 GUIDANCE 框与灰色示例行，确认 Section 1.2 与 Section 2.2 全人工撰写；最终打包为 `P57_<student IDs>.zip`。
