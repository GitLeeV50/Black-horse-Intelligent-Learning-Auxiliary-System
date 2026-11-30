# COMP603 / ENSE600 Project 2 — 需求明确与技术选型决策文档

> **项目名称**：黑马智能学习辅助系统（Black-horse Intelligent Learning Auxiliary System）  
> **组别与成员**：Group `P57` ｜ `` / ``  
> **目标源码仓库**：`SourceCode/Black-horse-Intelligent-Learning-Auxiliary-System/`（Java 21，`com.pdc.learning`）  
> **文档状态**：`全部已锁定（D-01～D-11 已确认，进入分阶段实施）`  
> **最后更新**：2026-11-30

---

## 文档维护约定

1. 本文档用于在编码前集中梳理并锁定 Part 2 的**技术选型、架构演进、GUI 范围、功能扩展、JUnit 4 测试与交付规范**。
2. 你可以直接按编号（如 `D-01 选 A，D-07 选 1/2/3/4...`）逐项回复，或对具体条款提出修改意见。
3. 每次你给出答复后，我会同步更新对应条目的**状态**（`待确认` → `已确认`）、**最终决策**与文末**决策变更日志（Decision Log）**。

---

## 一、硬性约束基线（不可妥协，来自评分准则与项目级 Skill）

以下条目由课程评分标准（[Projects1and2_translated.pdf](Projects1and2_translated.pdf)）及项目 Skill（[comp603-p2-guardrails](.agents/skills/comp603-p2-guardrails/SKILL.md)）强制锁定，**无需讨论、必须满足**：

- [x] **Maven 零配置运行**：标准 Maven 工程，执行 `mvn clean test` / `mvn clean package` 或 `java -jar` 即可开箱编译运行，无需手工安装 JAR、启动数据库服务或手动跑 SQL 脚本。
- [x] **Apache Derby 嵌入式模式**：仅允许使用 Apache Derby Embedded（`org.apache.derby:derby` + `derbytools`），严禁 MySQL / SQLite / H2 或 Derby 网络模式。
- [x] **严格 DAO 分层**：SQL 与 JDBC（`Connection` / `PreparedStatement` / `ResultSet`）只能存在于 DAO 持久层，**GUI 与 Service 层零 SQL**；所有 SQL 必须使用 `PreparedStatement` 并妥善关闭资源；业务中需真实用到 **3 种以上不同读操作** 和 **3 种以上不同写操作**。
- [x] **清晰分层与设计模式**：保持 `GUI (View) -> Service -> DAO (Repository) -> Model` 分层，真正落地 **至少 2 种非装饰性设计模式**。
- [x] **JUnit 4 测试**：仅使用 **JUnit 4**（`junit:junit:4.13.2`，禁止 JUnit 5），至少 **5 个**覆盖 DAO 与 Service 核心业务的 Normal / Boundary / Invalid 测试，测试隔离且有实质断言。
- [x] **Git 演进历史**：增量提交（含 AI 缺陷修复提交），最终提交包保留 `.git` 目录并提供 GitHub 仓库链接。
- [x] **学术诚信红线**：报告 **Section 1.2** 与 **Section 2.2** 必须 100% 由学生本人撰写；开发过程同步维护 [DEV_REPORT_LOG.md](DEV_REPORT_LOG.md)（仅记录客观事实，不代写反思正文）。

---

## 二、技术选型决策（`D-01` ～ `D-05`）

### `D-01`：GUI 框架选型
| 选项 | 方案 | 优点 | 缺点 / 风险 |
| :--- | :--- | :--- | :--- |
| **A（推荐）** | **Java Swing** + 可选 **FlatLaf** 现代外观 | JDK 内置，无平台原生库依赖；Fat JAR（Shade/Assembly）零配置跨 Windows/macOS/Linux 最稳；`JTable` / `JDialog` / `CardLayout` 开发成熟 | 原生 Metal 主题较朴素（引入轻量级 FlatLaf 可彻底解决） |
| B | **JavaFX** | 现代 CSS 样式、FXML 分离视图 | Java 21 下打包可执行 JAR 极易出现 `JavaFX runtime components are missing`（需额外启动器包装或平台 classifier，存在评分环境无法直接运行的扣分风险） |

> **当前状态**：`已确认` ｜ **最终决定**：**选项 A（Java Swing + FlatLaf 现代主题）**

---

### `D-02`：Apache Derby 数据访问方式
| 选项 | 方案 | 优点 | 缺点 / 风险 |
| :--- | :--- | :--- | :--- |
| **A（推荐）** | **纯 JDBC + DAO 模式** | 零 ORM 魔法，直接对接现有 `Repository<T>`；完全透明展示 `PreparedStatement`、外键约束、`ResultSet` 映射与资源关闭（非常契合 2.2 评分点“审查修复 AI 生成的数据库代码”） | 需手写建表 DDL 与各表 `RowMapper` |
| B | **Hibernate / JPA** | 减少 CRUD 样板代码 | 需引入大量第三方依赖与 Jakarta/Hibernate 配置，且在 Java 21 + Derby Embedded 方言适配与现有非无参构造实体模型改造上容易踩坑 |

> **当前状态**：`已确认` ｜ **最终决定**：**选项 A（纯 JDBC + DAO 模式）**

---

### `D-03`：持久层架构与演示数据初始化策略
Part 1 已在 `Repository<T extends Identifiable>` 之上实现了完整的 11 个 Service 和 7 张表。需确认 Part 2 的数据库架构方式：
- **A（推荐）**：保留并扩展 `Repository<T>` 契约（或为 Derby DAO 补充必要的查询接口但保持 Service 业务规则零破坏），在 `ApplicationBootstrap` 中切换装配 **Derby Embedded DAO**。启动时自动检查表是否存在（`DatabaseMetaData` 或捕获 Derby `X0Y32`），若表为空则自动导入当前 `data/*.csv` 的 7 张干净种子数据（或等价内置种子），保证首次启动即有 `admin / Admin@123`、`t01–t04 / Teach@123` 及 21 名学生、61 条成绩。
- **B**：完全废弃 CSV 仅保留硬编码种子，不读取 `data/*.csv`。
- **附带子问题**：是否希望保留“一键导入/导出 CSV”菜单功能作为业务亮点？（在 GUI 中可把 Part 1 的 `CsvCodec` 复用为“成绩/报表导出”或“数据备份”，体现项目连续性）

> **当前状态**：`已确认` ｜ **最终决定**：**选项 A（Derby Embedded 主存储 + 保留 `Repository<T>` 契约 + 启动幂等建表并自动导入 `data/*.csv` 种子 + 保留 CSV 导出能力）**

---

### `D-04`：程序启动入口与 Part 1 CUI 的处理
| 选项 | 方案 | 说明 |
| :--- | :--- | :--- |
| **A（推荐）** | **默认启动 GUI，保留 `--cui` 可选模式** | 双击/运行 `java -jar ...` 默认直接启动 GUI 登录窗口（满足零配置要求）；传入 `--cui` 参数仍可启动 Part 1 CUI，不删除原有代码资产 |
| B | **仅保留 GUI，移除 CUI 代码** | 目录更精简，但无法在需要时对照演示 Part 1 到 Part 2 的演进 |

> **当前状态**：`已确认` ｜ **最终决定**：**选项 A（默认直接启动 GUI 登录窗口的 Fat JAR，传入 `--cui` 保留 Part 1 CUI）**

---

### `D-05`：设计模式组合选择（Component 2.3.2 要求 >= 2 个真实模式）
结合现有代码与 Part 2 扩展，建议明确选定以下 **3～4 个真实落地的模式**（避免任何空壳类）：
1. **DAO / Repository 模式（必选，Component 2.2 明确点名）**：`JdbcDepartmentDao`、`JdbcEmployeeDao` … + `DerbyDatabaseManager`（集中管理嵌入式连接与事务/建表），彻底隔离 JDBC/SQL 与 Service/GUI。
2. **Factory 模式（延续并扩展 Part 1）**：`WorkspaceFactory`（如 `AdminWorkspaceFactory` / `TeacherWorkspaceFactory`，按登录 `Session` 角色动态装配不同导航菜单与功能面板，替代简单 `if/else` 硬拼界面）。
3. **Observer（观察者）模式（解决 GUI 多面板数据联动，极适合报告 2.1/2.2）**：例如定义 `DataChangeNotifier` / `DataChangeListener`（或事件总线），当在“成绩管理”修改成绩或“学生管理”转班后，自动通知“班级统计”、“学生统计”、“学习预警”面板刷新，避免切换标签页看到陈旧缓存数据。
4. **Strategy 模式（可选增强）**：保留/显式化持久化策略或预警规则评估策略（如 R1–R6 规则可拆分或保持现有策略表）。

> **当前状态**：`已确认` ｜ **最终决定**：**DAO + Factory（角色工作区工厂）+ Observer（数据变更自动刷新统计/预警面板）**（共 3 个真实模式）

---

## 三、GUI 界面与业务功能范围决策（`D-06` ～ `D-08`）

### `D-06`：基础功能范围与主界面布局结构
Part 1 已冻结 22 个用例（UC-01～UC-16 及扩展用例），覆盖：登录/登出/改密/本人资料、部门、员工（教师）、课程、班级、教学任务、学生（含转班）、成绩（含批量录入）、班级/学生统计、R1–R6 学习预警。

拟定 GUI 信息架构：
1. **登录窗口（`LoginFrame`）**：用户名 + 密码框（回车提交）、错误提示、演示账号提示折叠/说明、退出按钮。
2. **主工作台窗口（`MainFrame`，按角色由 `WorkspaceFactory` 装配）**：
   - **顶部栏**：系统标题、当前登录人姓名/角色/部门、快捷按钮【修改密码】、【个人资料（教师）】、【注销登录】、【退出系统】。
   - **左侧导航栏**：分组导航菜单（管理员：`基础数据` / `教学管理` / `成绩管理` / `统计与预警`；教师：`我的教学` / `成绩管理` / `统计与预警` / `个人中心`）。
   - **右侧主内容区（`CardLayout`）**：每个模块采用 **“顶部工具栏（搜索/筛选/新增/编辑/删除/状态流转） + 中部 `JTable` 数据列表 + 底部状态/分页信息”** 标准结构，弹窗表单使用模态 `JDialog`。

> **当前状态**：`已确认` ｜ **最终决定**：完整覆盖 Part 1 全部 22 个用例，采用「登录窗口 → 左侧导航 + 右侧 `CardLayout` 工作台 + 顶部状态栏」布局。

---

### `D-07`：Part 2 新增扩展功能与体验升级（相对于 Part 1 的“重大扩展”）
请勾选或增补你希望在 Part 2 重点实现的扩展项（评分标准 2.3.1 强调 Part 2 应是 Part 1 的“重大扩展”，而非仅仅给 CUI 套壳）：

| 编号 | 拟议扩展项 | 价值说明 | 建议 |
| :---: | :--- | :--- | :--- |
| **1** | **表单内联校验与友好弹窗（解决 Part 1 偏差 D-12）** | 不再像 CUI 输入错一个字段就退回菜单；GUI 对话框内逐项提示（红字/边框/焦点定位），直接关闭不了直到修正或点取消 | **强烈推荐（必选）** |
| **2** | **表格实时搜索、多条件组合筛选与列排序** | 点击 `JTable` 表头排序；班级/学生/员工/成绩面板顶部提供下拉框 + 关键字即时筛选 | **强烈推荐（必选）** |
| **3** | **可视化表格批量录入成绩** | 替代 CUI 逐行输 `学号=分数`：选定班级与教学任务后，直接列出全班学生名单表格，直接在分数列批量编辑并一次性校验提交 | **强烈推荐（极佳的 GUI 工作流亮点，可写进报告 1.1 UI 修订对比）** |
| **4** | **统计仪表盘与 R1–R6 预警色彩高亮** | 预警等级（`NORMAL`/`MILD`/`MODERATE`/`SEVERE`/`INSUFFICIENT_DATA`）使用不同徽章/行底色高亮；统计页增加指标卡片（平均分/及格率/最高/最低）及简易柱状图/及格率进度条（纯 Java2D 绘制，零外部图表库风险） | **强烈推荐** |
| **5** | **统计/成绩报表导出为 CSV** | 在统计或成绩面板点击“导出 CSV”，调用 `JFileChooser` 保存报表 | **推荐** |
| **6** | **受控的“恢复演示数据”或“事务安全转班/开课向导”** | 管理员可在工具栏或确认弹窗中安全重置演示库，或提供分步式创建班级+排课向导 | **可选** |
| **7** | **是否新增“学生端”登录角色？** | 需修改 `Session`、权限体系并新增学生密码字段与菜单 | **不建议（范围膨胀风险大，易破坏 Part 1 已冻结的权限模型，且作业要求基于同一主题扩展，重点在于 GUI+DB+架构+测试）** |

> **当前状态**：`已确认` ｜ **最终决定**：选定 **1（表单内联校验与友好弹窗）、2（表格表头排序与多条件实时筛选）、3（可视化可编辑表格批量录入成绩）、4（统计仪表盘卡片 + R1–R6 预警色彩高亮与简易图表）**（另按 `D-03` 保留 CSV 导出能力；不新增学生端登录，不增设重置演示库按钮）。

---

### `D-08`：界面语言与文案风格
| 选项 | 方案 | 考虑因素 |
| :--- | :--- | :--- |
| **A** | **保持简体中文**（与 Part 1 CUI、业务异常提示、`Validators` 一致） | 开发最快、无翻译割裂、与现有代码异常消息天然统一 |
| **B** | **全英文界面**（连同异常/提示改为英文，或资源文件国际化） | 若外籍评阅老师需要直接看懂演示视频与界面截图，英文最直观；但需同步处理 Part 1 Service 层的中文 `BusinessException` 文案 |
| **C** | **中英双语资源切换（`ResourceBundle` / I18n）** | 界面标签支持切换，但工作量略增；Service 层异常消息仍需统一口径 |

> **当前状态**：`已确认` ｜ **最终决定**：**选项 A（保持简体中文，与 Part 1 代码、`Validators` 和业务异常提示一致）**

---

## 四、JUnit 4 测试规划决策（`D-09`）

Part 2（Component 2.3.4，占 10%）要求 **JUnit 4 + 至少 5 个有意义的测试，同时覆盖数据库操作（DAO）和关键业务逻辑（Service），并标明 Normal / Boundary / Invalid**。

我建议规划 **10 个高价值测试用例**（使用 Derby 内存模式 `jdbc:derby:memory:testdb;create=true` 保证测试绝对隔离、可重复运行）：

| # | 建议测试类与方法 | 覆盖层 | 用例类型 | 验证核心规则 |
| :---: | :--- | :---: | :---: | :--- |
| 1 | `JdbcStudentDaoTest.savesAndFindsStudentByClass` | DAO | Normal | 验证学生插入 Derby、自增 ID 回填、按 `classId` 查询及持久化读取正确性 |
| 2 | `JdbcScoreDaoTest.updatesExistingScoreWithoutDuplicatingRow` | DAO | Normal | 验证成绩写入、更新 `score` 与 `updatedAt` 且同一 `(studentId, classCourseId)` 不产生重复行 |
| 3 | `JdbcDepartmentDaoTest.rejectsDuplicateDepartmentNameConstraint` / `DerbyInitializerTest.initializesSchemaIdempotentlyOnRepeatedStartup` | DAO | Boundary | 验证重复启动幂等建表/不覆盖已有数据，以及数据库唯一约束处理 |
| 4 | `AuthServiceTest.logsInWithValidCredentialsAndRejectsDisabledUser` | Service | Normal / Invalid | 正常 PBKDF2 登录成功；禁用用户登录抛出 `BusinessException` |
| 5 | `SessionAndAccessTest.revokesPermissionImmediatelyWhenCurrentAdminDisabled` | Service | Invalid（缺陷回归） | **回归本次修复的权限漏洞**：管理员自我禁用后，当前 `Session` 立刻丧失操作权限 |
| 6 | `StudentServiceTest.rejectsTransferWhenTargetClassAtFullCapacity` | Service | Boundary | 目标班级当前人数 `== capacity` 时拒绝转班；`< capacity` 时转班成功并保留历史成绩 |
| 7 | `ScoreServiceTest.acceptsBoundaryScoresZeroAndHundredAndRejectsOutOfRange` | Service | Boundary / Invalid | `0.0` 和 `100.0` 合法录入；`-0.1`、`100.1`、`NaN` 拒绝抛出 `BusinessException` |
| 8 | `ScoreServiceTest.forbidsTeacherEditingUnassignedClassCourseScore` | Service | Invalid | 教师尝试录入/修改非本人任课 `ClassCourse` 成绩时被权限拦截 |
| 9 | `WarningServiceTest.evaluatesBoundaryAverageAndMultipleRulesToHighestLevel` | Service | Boundary | 验证 R1–R6 边界（如平均分 `59.9` vs `60.0`、`49.9` vs `50.0`）及多规则叠加取最高预警等级 |
| 10 | `EmployeeServiceTest.protectsLastActiveAdminFromDisableAndDelete` | Service | Boundary / Invalid | 仅剩 1 个启用管理员时拒绝禁用/删除/降级，存在 2 个时允许 |

> **当前状态**：`已确认` ｜ **最终决定**：采纳上述 **10 个 JUnit 4 测试用例矩阵**，并使用 Derby 内存模式 `jdbc:derby:memory:...;create=true` 隔离测试。

---

## 五、Git / GitHub 协作与交付对齐决策（`D-10` ～ `D-11`）

### `D-10`：GitHub 远程仓库与双人分工
- 当前本地 Git 仓库已初始化在 `SourceCode/Black-horse-Intelligent-Learning-Auxiliary-System/`（已有 2 个 commit：`702917e`、`9de55d6`）。
- 报告模板首页与 Component 2.3.3 要求填写 **GitHub repository URL**，且小组两名成员（``、``）在 Git 提交历史与 Appendix B 贡献表中均应有真实贡献（每人 `>= 40%`）。
- **已确认配置**：
  1. GitHub 远程仓库已绑定为 `origin`：`https://github.com/GitLeeV50/Black-horse-Intelligent-Learning-Auxiliary-System.git`
  2. 双人分工与贡献度说明由组员自行填写维护。

> **当前状态**：`已确认` ｜ **最终决定**：**GitHub 仓库：`https://github.com/GitLeeV50/Black-horse-Intelligent-Learning-Auxiliary-System.git`（双人分工与贡献度由组员自行维护）**

---

### `D-11`：演示视频口径与“AI 缺陷发现与修复”选题预留
- 模板 `Assignment2_Report_Template_CJLU2026 FINAL.docx`（Appendix C）写明视频 `<= 10 分钟` 且每位成员均需发言；而 `Projects1and2.pdf` 原文写 `<= 5 分钟`。建议控制在 **5 分钟以内（或按讲师最新通知不超过 10 分钟）**，确保稳妥。
- 报告 1.1、2.2 及视频 Item (4) 明确要求展示 **至少 2 处对 AI 生成 UI 的修订**，以及 **1 个发现并修复的 AI 生成缺陷（附真实 Git commit hash + JUnit 测试）**。
- **需确认**：开发过程中我们有意按“先输出初版设计/原型 → 结合真实业务审查并修订 → 独立 Commit 记录”的节奏推进，并在每个节点同步记录进 `DEV_REPORT_LOG.md`，你是否认同这种工作流？

> **当前状态**：`已确认` ｜ **最终决定**：**按“设计提案 → 人工评审/修订 → 独立 Commit → 简明标注关键素材至 `DEV_REPORT_LOG.md`”节奏推进；视频控制精炼并覆盖 4 项要求**

---

## 六、待确认清单汇总表（可直接对照逐项回复）

| 编号 | 议题 | 推荐方案 | 当前状态 | 你的最终决定 |
| :---: | :--- | :--- | :---: | :--- |
| `D-01` | GUI 框架 | **A：Java Swing + FlatLaf** | **已确认** | **A：Java Swing + FlatLaf 现代主题** |
| `D-02` | Derby 访问方式 | **A：纯 JDBC + DAO** | **已确认** | **A：纯 JDBC + DAO** |
| `D-03` | 持久化与种子数据 | **A：Derby 主存储 + 自动导入种子 + 保留 CSV 导出** | **已确认** | **A：Derby 主存储 + 启动自动导入 CSV 种子 + 保留 CSV 导出** |
| `D-04` | 启动入口与 CUI 策略 | **A：默认 GUI（Fat JAR），`--cui` 保留旧入口** | **已确认** | **A：默认 GUI（可执行 Fat JAR），`--cui` 保留旧入口** |
| `D-05` | 设计模式组合 | **DAO + Factory + Observer（3 个真实模式）** | **已确认** | **DAO + Factory + Observer（3 个真实模式）** |
| `D-06` | GUI 范围与布局 | **覆盖全 22 用例；登录框 → 左侧导航 + 右侧卡片工作台** | **已确认** | **覆盖全 22 用例；登录框 → 左侧导航 + 右侧卡片工作台** |
| `D-07` | Part 2 扩展功能 | **1、2、3、4、5（不加学生端）** | **已确认** | **选定 1、2、3、4**（另按 `D-03` 保留 CSV 导出） |
| `D-08` | 界面语言 | **A：简体中文** | **已确认** | **A：保持简体中文** |
| `D-09` | JUnit 4 测试计划 | **10 个 DAO + Service 测试（Derby 内存库隔离）** | **已确认** | **采纳 10 个 DAO + Service 测试（Derby 内存库隔离）** |
| `D-10` | GitHub 与双人分工 | **补充仓库 URL 与 0328 / 0329 分工安排** | **已确认** | **GitHub 仓库：`https://github.com/GitLeeV50/Black-horse-Intelligent-Learning-Auxiliary-System.git`（双人分工自维护）** |
| `D-11` | 视频时长与 HAI 评审节奏 | **控制 <= 5 分钟（双人出声），按步留存 UI/缺陷修订 Commit** | **已确认** | **按“设计提案 → 人工评审/修订 → 独立 Commit → 简明标注关键素材”节奏推进** |

---

## 决策变更日志（Decision Log）

| 日期 | 变更编号 | 变更内容 | 决策依据 / 备注 |
| :--- | :--- | :--- | :--- |
| 2026-11-30 | 初始化 | 创建需求明确与技术选型决策文档 | 对齐 Part 1 遗留基线、Assignment 2 评分细则与工作区 Skill |
| 2026-11-30 | `D-01`～`D-09` | 锁定 GUI、Derby DAO、启动策略、3 种设计模式、4 项体验升级、中文界面及 10 个 JUnit 4 测试方案 | 用户明确确认技术栈与功能边界；剩余 `D-10`/`D-11` 待定 |
| 2026-11-30 | `D-10`～`D-11` | 绑定 GitHub 远程仓库 URL（分工由组员自维护），确认“设计提案 → 人工修订 → 独立 Commit → 简明标注关键素材”协作节奏 | 全部 11 项决策已锁定，进入 Part 2 分阶段实施 |
