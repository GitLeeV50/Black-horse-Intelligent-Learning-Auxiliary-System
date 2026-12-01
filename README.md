# 黑马智能学习辅助系统（Java Swing GUI + Apache Derby）

COMP603 / ENSE600 Project 2（Part 2）。本仓库在 Part 1（CUI + CSV 基线）的基础上完成了 **Swing + FlatLaf 桌面图形界面、Apache Derby Embedded 嵌入式数据库持久化与 JUnit 4 自动化测试** 升级，完整实现全部 **22 个业务用例**（`UC-01` ~ `UC-16`），并保留 `--cui` 控制台模式兼容运行。

---

## 一、运行环境与核心依赖

- **JDK**: Java 21
- **构建工具**: Maven 3.9+
- **嵌入式数据库**: Apache Derby `10.17.1.0`（`derby` + `derbytools`，零外置数据库安装）
- **桌面外观主题**: FlatLaf `3.5.4`
- **单元测试**: JUnit `4.13.2`
- **独立打包**: `maven-shade-plugin:3.6.0`（自动合并 SPI 驱动配置生成独立可执行 Fat JAR）

---

## 二、构建、测试与运行

### 1. 运行自动化测试（14 项 JUnit 4 用例）

所有测试均在独立隔离的内存 Derby 数据库（`jdbc:derby:memory:...`）运行，不读取也不污染工作区 `data/` 或运行期 `db/`：

```bash
mvn clean test
```

### 2. 打包独立可执行 Fat JAR

```bash
mvn clean package
```

打包产物为 `target/learning-assistant.jar`（已内嵌 Derby、FlatLaf 与全部编译字节码，可复制到任意空目录单独运行）。

### 3. 启动方式

```bash
# 默认启动 Swing + FlatLaf 桌面工作台（推荐）
java -jar target/learning-assistant.jar

# 保留 Part 1 兼容：传入 --cui 进入控制台模式（同样直连 Apache Derby）
java -jar target/learning-assistant.jar --cui
```

### 4. 一键启动（Windows）

项目根目录提供桌面快捷脚本，双击即可运行（自动探测 `JAVA_HOME`、`PATH` 与内置 Maven 位置；若 `target/learning-assistant.jar` 不存在则自动执行构建后启动）：

| 文件 | 用途 |
| :--- | :--- |
| `启动项目.lnk` | Windows 快捷方式（工作目录指向项目根目录） |
| `启动项目.cmd` | 可直接编辑或终端执行的启动脚本 |

> 注意：`target/`、`db/`、`derby.log` 与 `data/load-errors.log` 均已加入 `.gitignore`，运行期文件不会污染 Git 提交。

---

## 三、首次运行、嵌入式数据库与演示账号

### 1. Apache Derby 数据库与三级幂等初始化

- 数据库位置固定在**应用基准目录**下的 `db/learning_db`（可执行 JAR 模式取 JAR 所在目录，IDE 运行取工作目录），确保双击任意路径均读取同一份数据。
- 首次启动自动运行 `DerbySchemaInitializer` 与 `DerbySeedImporter`（运行在单事务内）：
  1. 幂等建立 7 张外键关联表（`DEPARTMENTS`、`EMPLOYEES`、`COURSES`、`SCHOOL_CLASSES`、`CLASS_COURSES`、`STUDENTS`、`SCORES`）；
  2. 空库时优先尝试从 `data/*.csv` 导入历史种子并自动同步 7 张表的 `IDENTITY` 自增起点；若 `data/` 缺失则回退至内置演示种子（3 个部门、5 名员工、5 门课程、3 个班级、8 条教学任务、21 名学生与覆盖 R1–R6 各预警级别的成绩）；
  3. 兜底保证至少存在 1 名启用态管理员账号（`admin / Admin@123`）。
- 重复开启程序会拦截 Derby 文件锁（`SQLState XSDB6`）并弹出友好提示，退出时幂等关闭数据库引擎。

### 2. 内置演示账号

为遵循安全演示习惯，`LoginFrame` 默认将演示账号卡片**折叠隐藏**，点击登录框左下角【查看演示账号 ▸】即可展开并一键填入：

| 账号 | 密码 | 角色 | 说明 |
| :--- | :--- | :--- | :--- |
| `admin` | `Admin@123` | 管理员 | 拥有全部教务、学籍、账号与分析权限 |
| `t01` | `Teach@123` | 教师（张伟） | 计科2601 班主任及任课教师 |
| `t02` | `Teach@123` | 教师（李娜） | 计科2602 班主任及任课教师 |
| `t03` | `Teach@123` | 教师（王强） | 任课教师 |
| `t04` | `Teach@123` | 教师（刘洋） | 任课教师 |

密码均使用 `PBKDF2WithHmacSHA256`（210,000 次迭代、16 字节随机盐、256 位密钥）哈希存储，所有界面、导出报表与日志均不展示明文、哈希值与盐值。

---

## 四、核心功能与 GUI 体验亮点（22 个用例全覆盖）

### 1. 双角色隔离工作台
- **管理员工作台（10 个导航模块）**：部门管理（`UC-04/04a`）、员工与权限管理（`UC-05/05a`，含末位启用管理员保护与重置密码）、课程目录（`UC-06`）、班级管理（`UC-07/07a`，支持 `PLANNED → ACTIVE → FINISHED` 状态流转）、教学任务（`UC-08`）、学生学籍与转班（`UC-09/09a`）、成绩管理与批量录分（`UC-10/10a`）、统计分析仪表盘（`UC-11/12`）、R1–R6 学习预警中心（`UC-13`）、我的资料（`UC-16`）。
- **教师工作台（7 个导航模块）**：我的任课班级与教学任务只读视图（`UC-14`）、我的学生名单只读视图（`UC-15`）、全校课程目录只读查询（`UC-06a`）、本人任课成绩管理与批量录分（`UC-10/10a`）、本范围统计分析（`UC-11/12`）、本范围学习预警（`UC-13`）、我的资料（`UC-16`）。
- 主窗口顶部固定高频工具栏：【修改密码（`UC-03`）】【我的资料】【注销登录（`UC-02`）】【退出系统】。

### 2. 四项交互与可视化升级
1. **三级统一异常与表单内联校验**：基于 `ValidationSupport` 在弹窗内实现必填/数字/日期/长度红框与焦点定位；`BusinessException` 在顶部红色横幅就地提示不丢表单内容；`DataAccessException` 弹出友好系统提示框。
2. **即时搜索、多条件组合筛选与列头排序**：`FilterableTablePanel` 支持关键字实时过滤、状态/部门/班级下拉联动筛选以及点击任意表头升降序排列。
3. **表格化批量录入成绩（`BatchScoreDialog`）**：选定教学任务后直接加载全班学生表格编辑分数；遵循教师录分防错约定——**允许留空跳过，只要存在任意非空非法分数即标红全部错行并阻止整批保存**。
4. **Java2D 统计可视化、R1–R6 五级高亮与 UTF-8 CSV 导出**：
   - `StatisticsPanel` 展示 5 张 KPI 指标卡、`ScoreBarChartPanel` 五档分数段分布柱状图、班级排名与学生个人成绩明细联动；
   - `WarningPanel` 展示班级风险横幅、`WarningLevelCellRenderer` 五级语义染色行、【仅看预警学生】勾选框以及底部“选中学生预警规则完整详情区”；
   - 成绩表、统计表与预警表均支持通过 `CsvExportHelper` 一键导出带 UTF-8 BOM 的 CSV 报表。

---

## 五、架构设计与核心设计模式

依赖方向严格自顶向下：`app → ui (gui / cui) → service → model / persistence`，所有依赖均由 `ApplicationBootstrap` 通过构造器显式注入，不使用全局单例：

- **DAO / Repository 模式**：`Repository<T>` 及其 4 个专项查询子接口（`EmployeeRepository`、`StudentRepository`、`ClassCourseRepository`、`ScoreRepository`）与 `AbstractJdbcDao<T>` + 7 个 `Jdbc*Dao` 隔离 SQL/JDBC 资源，`DerbyTransactionRunner` 抽象跨表事务（保障学生级联删成绩等操作的原子性），`JdbcExceptionTranslator` 统一翻译 `SQLState`（如 `23503` 外键、`23505` 唯一键、`XSDB6` 数据库占用锁）。
- **Factory 模式**：`WorkspaceFactory` 接口配合 `AdminWorkspaceFactory`、`TeacherWorkspaceFactory` 按 `Session` 角色动态生成 `WorkspaceSpec` 与 `NavItem` 列表，驱动 `MainFrame` 装配导航与面板。
- **Observer 模式**：`DataChangeNotifier` + `DataChangeTopic` + `DataChangeListener` 构成面板间变更通知总线（GUI 模式经 `SwingUtilities.invokeLater` 安全调度到 EDT），在成绩录入、学生转班、部门/教师调整后自动触发统计仪表盘与学习预警中心联动刷新。

---

## 六、项目目录结构

```text
├── docs/
│   ├── requirements/                Part 2 需求边界决策记录
│   ├── code_review/                 设计复审报告
│   └── design/
│       ├── PART2_DETAILED_DESIGN.md 详细设计方案（v2.1）
│       └── wireframes/              编码前 SVG 低保真线框图与 UI 修订记录
├── src/
│   ├── main/java/com/pdc/learning/
│   │   ├── app/                     Main、ApplicationBootstrap（组合根与 GUI/CUI 启动）
│   │   ├── dto/                     统计/排名/预警只读数据载体
│   │   ├── exception/               BusinessException、DataAccessException
│   │   ├── model/                   领域实体与枚举
│   │   ├── persistence/
│   │   │   ├── csv/                 Part 1 CSV 仓储与种子编解码（保留导入兼容）
│   │   │   └── derby/               DerbyDatabaseManager、SchemaInitializer、SeedImporter、7 个 Jdbc*Dao
│   │   ├── service/                 核心业务服务与 Session 权限隔离
│   │   ├── ui/
│   │   │   ├── gui/                 FlatLaf 主题、LoginFrame、MainFrame、component/、dialog/、panel/、factory/、event/
│   │   │   └── ...                  CUI 兼容视图（--cui 模式）
│   │   └── util/                    PBKDF2 密码哈希、CsvUtil、Dates、Validators
│   └── test/java/com/pdc/learning/
│       ├── persistence/derby/       5 个 Derby Schema/DAO JUnit 4 集成测试 + DerbyTestSupport
│       ├── service/                 8 个核心业务规则/权限/事务回滚 JUnit 4 测试
│       └── ui/gui/event/            1 个 Observer 事件总线单元测试
├── pom.xml                          Maven 与 Shade Fat JAR 构建配置
├── 启动项目.cmd / 启动项目.lnk        Windows 一键启动脚本与快捷方式
└── README.md
```
