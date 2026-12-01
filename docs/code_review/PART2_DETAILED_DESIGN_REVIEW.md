# 黑马智能学习辅助系统 — Part 2 详细设计方案审核报告（第二轮 · 轻量复审）

> 本报告**覆盖**第一轮审核报告（v1）。第一轮问题的关闭情况见第 5 章，复审新发现的问题见第 6 章。

---

## 1. 文档信息

| 项目 | 内容 |
| :--- | :--- |
| 审查对象 | [PART2_DETAILED_DESIGN.md](../design/PART2_DETAILED_DESIGN.md)（v2.0，486 行）；[DEV_REPORT_LOG.md](../../../../DEV_REPORT_LOG.md)（A.2 第 3 行及相关章节） |
| 审查轮次 | 第二轮（轻量复审），针对第一轮 25 项问题的闭环验证，外加对修订内容的新增检查 |
| 审查日期 | 2026-12-01 |
| 审查人 | Agent（资深 Java 架构评审专家角色） |
| 审查依据 | ① 第一轮报告问题清单；② 课程 Part 2 硬性要求；③ 事实核对：`git log`/`git status`、`.gitignore`、`Repository.java`、`service/`、`model/enums/`、`PasswordHasher`、`StudentService.delete()`、`ApplicationBootstrap` 当前代码 |

## 2. 审查范围与方法

- **范围**：第一轮 25 项问题逐项核对；对修订新增内容（事务设计、子接口、SQLState 映射、CHECK 约束、14 用例矩阵、16+ 提交计划）做针对性检查。
- **方法**：问题 → 修订位置的对应检查；把设计文档中的事实性陈述与仓库源码和 Git 记录逐一核对；对新增设计做可实现性判断。
- **边界**：未对第一轮已明确“建议”级且已处理的措辞做重复审查；不要求企业级特性。

## 3. 总体结论

**通过（附 3 项“重要”修正，无阻塞项）。**

第一轮的 3 个阻塞问题中，M-01（路径方案，§2.3）与 M-02（启动/锁冲突/三处退出接线，§2.4）已关闭，A-02（AI 评审记录，§1.5）部分关闭。其余 22 个重要/建议问题全部已关闭。因此不再有阻塞项，A-02 的未尽部分降为“重要”（N-03）。此外，修订过程中有一处很有质量的“核对源码后拒绝盲目加事务”的判断（`batchRecord` 要求部分成功，`transfer` 只更新单行），可直接用于答辩。

复审也发现了修订引入或遗漏的 3 个重要问题，需在 M0 提交前修正（预计半小时内可完成）：

1. **DDL 的 CHECK 约束与源码枚举不一致**：`Gender` 含 `UNKNOWN`，`StudentStatus` 没有 `DROPPED`，会导致合法数据被拒绝。
2. **事务设计未说明 Service 如何触发**：Service 只依赖 `Repository<T>`，无法直接调用 `DerbyDatabaseManager.executeInTransaction`。
3. **§1.5 的 AI 评审记录有 2 条无法佐证**：第 2、3 行与 `DEV_REPORT_LOG` 及 Git 记录不对应。

建议修正后即可进入 M0/M1，不需要再次整体复审。

---

## 4. 课程硬性要求符合性检查表

| 序号 | 课程要求 | 是否满足 | 文档依据 / 存在问题 | 严重程度 |
| :---: | :--- | :---: | :--- | :---: |
| 1 | Swing / JavaFX GUI | ✅ | §四、D-01：Swing + FlatLaf | — |
| 2 | Derby 嵌入式 | ✅ | §2.1、§2.3、§3.1：嵌入式 URL，`derby.system.home` 固定路径 | — |
| 3 | JDBC / Hibernate | ✅ | §3.3：纯 JDBC，含 `?` 占位符与 try-with-resources | — |
| 4 | 独立 DAO 层 | ✅ | §1.3、§3.3：`persistence.derby` + 4 个专项子接口，且每个专项方法列出 Service 调用点，解决了第一轮“死代码”风险 | — |
| 5 | MVC / 分层 | ✅ | §1.2 明确 View / Controller / Model 归属与 Observer 发布边界 | — |
| 6 | 设计模式 | ✅ | §1.4：DAO、Factory、Observer，各有实际问题；Observer 有同步调度器可测 | — |
| 7 | Maven 零配置 | ✅（待 M1 实测） | §2.2：Shade + SPI 合并 + 签名/模块描述符过滤 + 验证命令；`derbytools` 驱动类归属的说法尚待实测确认（见 N-04） | 建议 |
| 8 | JUnit 4 ≥ 5 个有意义用例 | ✅ | §5：14 个用例（DAO 5 + Event 1 + Service 8），隔离口径统一；个别描述与用例名不符（见 N-02） | 重要（仅 #10） |
| 9 | Git 增量提交 + GitHub | ✅（计划） | §6：16+ 次 Commit、缺陷“先失败测试后修复”、终验清单含 `.git` 与 GitHub。当前 Part 2 设计文档仍未提交（见 N-05） | 建议 |
| 10 | GenAI 批判性评估 | ⚠️ 部分满足 | §1.5 与 DEV_REPORT_LOG A.2 已有记录，第 1、4 行可核实；第 2、3 行无法佐证（见 N-03） | 重要 |
| 11 | ≥ 3 读 / ≥ 3 写 | ✅ | §3.3 明确列出 6 种读、5 种写及业务场景 | — |
| 12 | 7 张表 DDL 完整 | ⚠️ 基本满足 | ER 图、建表顺序、CHECK、DEFAULT、类型映射均已补全；CHECK 取值与枚举不一致（见 N-01） | 重要 |

---

## 5. 分项审查结果

### 5.1 第一轮问题关闭情况（25 项）

| 编号 | 原严重程度 | 状态 | 复核结论 |
| :---: | :---: | :---: | :--- |
| A-02 | 阻塞 | ⚠️ 部分关闭 | §1.5 已有 4 行记录，第 1 行经核对属实（`9de55d6` 确实改了 `Session` / `StudentService` / `EmployeeService`）；第 2、3 行见 N-03 |
| M-01 | 阻塞 | ✅ 已关闭 | §2.3 的 `resolveAppHome()`、`derby.system.home`、三级种子查找均已说明；`.gitignore` 已核实包含 `db/`、`derby.log`、`target/`、`data/load-errors.log` |
| M-02 | 阻塞 | ✅ 已关闭 | §2.4 包含全局异常处理、XSDB6 提示、幂等 `shutdown()`、三处退出接线（见 N-05 补充） |
| A-01 | 重要 | ✅ 已关闭 | §1.2 的 MVC 映射与 Observer 的发布/注销/线程约定清晰 |
| A-04 | 重要 | ✅ 已关闭 | §1.3 补全包树与类图（见 N-04 的细节出入） |
| M-03 | 重要 | ✅ 已关闭 | 版本依据（Derby 10.17 需 Java 19+）与 Shade `filters` 已写入 |
| D-01 | 重要 | ✅ 已关闭 | 补全 CHECK / DEFAULT / RESTRICT / 建表顺序（见 N-01 的取值问题） |
| D-02 | 重要 | ✅ 已关闭 | ER 图已补；4 个带 `default` 回退的子接口保证 `CsvRepository` 无需修改，思路合理 |
| D-04 | 重要 | ✅ 已关闭 | §3.3 的 5 条 AI-SQL 审查清单，且每条对应验证方式 |
| D-05 | 重要 | ✅ 已关闭 | SQLState 映射表（23505 / 23503 / 23513 / XSDB6）与事务范围已定义（见 N-02 的衔接问题） |
| G-01 | 重要 | ✅ 已关闭 | §4.2 状态图覆盖登录 / 登出 / 退出 / 弹窗取消，无死胡同 |
| G-02 | 重要 | ✅ 已关闭 | §4.3 三级异常呈现 |
| G-05 | 重要 | ✅ 已关闭（流程性） | §4.5 约定 M3 前先出 ASCII 线框并记录 2 处真实修订；证据将在 M3/M4 产生 |
| T-01 | 重要 | ✅ 已关闭 | 新增外键、唯一约束 DAO 用例 |
| T-02 | 重要 | ✅ 已关闭 | §5.1 统一为 `AtomicInteger + UUID`、不读 `data/`、Service 测试用内存 Derby |
| T-03 | 重要 | ✅ 已关闭 | §6.1 16+ 次 Commit，缺陷采用“失败测试 → 修复”两次提交 |
| A-03 | 建议 | ✅ 已关闭 | §1.1 对比表 |
| A-05 | 建议 | ✅ 已关闭 | §6.1 说明 `Section x.x` 指报告模板，`本文 §x` 指设计文档 |
| M-04 | 建议 | ✅ 已关闭 | “对 JAR 产物重打包”表述准确，并列出验证命令 |
| D-03 | 建议 | ✅ 已关闭 | §3.3 读写映射 |
| D-06 | 建议 | ✅ 已关闭 | 类型映射已补；Base64 长度（盐 24、哈希 44 字符）与 `PasswordHasher`（16 字节盐、256 位密钥）核对一致 |
| G-03 | 建议 | ✅ 已关闭 | §4.4 升级表含痛点 / 面板 / UC / 验收标准，并含 CSV 导出 |
| G-04 | 建议 | ✅ 已关闭 | §4.1 共 22 行，含用例名称与合计 |
| T-04 | 建议 | ✅ 已关闭 | §6.2 终验清单含 `.git`、GitHub、双人贡献 |
| T-05 | 建议 | ✅ 已关闭 | 新增 `DataChangeNotifierTest`（#6） |

### 5.2 修订中做得好的地方

- **有依据地拒绝建议**：核对源码后，只对 `DerbySeedImporter` 与 `StudentService.delete` 使用事务；`transfer` 单行更新、`batchRecord` 要求部分成功，因此不加事务。我核实了 `StudentService.delete()` 当前确实是“循环删成绩再删学生”，不是原子的，该事务点选得对。
- **接口衔接方案**：4 个带 `default` 回退的子接口，让 Part 1 `CsvRepository` 与 `--cui` 保持零改动，同时 Jdbc DAO 覆写为 `WHERE` 查询，既不改 Service 契约，也不会留下无调用方的专项方法。
- **测试可行性**：`DataChangeNotifier` 构造注入调度器，生产用 `invokeLater`、测试用同步执行，是很好的可测性设计。
- **Derby 路径方案**：`resolveAppHome()` + `derby.system.home` 解决了“工作目录漂移”这一最大的演示风险。

### 5.3 复审新发现的问题

**N-01（重要）DDL 的 CHECK 约束与源码枚举不一致**
- `Gender` 枚举实际为 `MALE / FEMALE / OTHER / UNKNOWN`，而 `EMPLOYEES` 与 `STUDENTS` 的 `CHECK (gender IN ('MALE','FEMALE','OTHER'))` 缺少 `UNKNOWN`，一旦出现该值会触发 `23513` 被拒绝。
- `StudentStatus` 实际为 `ACTIVE / SUSPENDED / GRADUATED`，而 `STUDENTS` 的 CHECK 含不存在的 `'DROPPED'`。
- 建议：CHECK 值与枚举 1:1 对齐，并在 §3.2 注明“取值来自 `model.enums`，新增枚举值须同步 DDL”。

**N-02（重要）事务入口、级联删除与测试描述未衔接**
- Service 只依赖 `Repository<T>`，文档未说明 `StudentService.delete` 如何调用 `DerbyDatabaseManager.executeInTransaction`；直接依赖 `persistence.derby` 会破坏“Service 零 JDBC 依赖”与 `--cui` 的 CSV 模式。
- §3.3 写操作 ⑤ 提到 `DELETE FROM SCORES WHERE student_id = ?`，但 `ScoreRepository` 子接口只有 `findBy*`，没有 `deleteByStudentId`；现有 `StudentService.delete` 是逐条 `scoreRepository.delete(id)`。
- 测试 #10 名为 `deletesStudentAndScoresAtomically`，但只验证“成功后都被删除”，并未验证原子性（回滚）。
- 建议：① 在 `persistence` 包新增 `TransactionRunner`（或 `UnitOfWork`）接口，Derby 实现委托 `executeInTransaction`，CSV 实现直接执行；`StudentService` 通过构造器注入。② 为 `ScoreRepository` 增 `deleteByStudentId`（带 `default` 回退），或在文档里改为“循环 `delete(id)`”。③ #10 要么改名为 `deletesStudentAndHisScores`，要么补一个失败注入断言（回滚后成绩仍在）。

**N-03（重要）§1.5 AI 评审记录部分条目无法佐证**
- 第 2 行（`DBManager` 全局单例）与第 3 行（`GENERATED ALWAYS` / `IF NOT EXISTS` 初版 DDL）被表述为“真实发生”，但 `DEV_REPORT_LOG` A.2 和 Git 历史中没有对应记录；这两项在第一轮报告里只是作为“示例写法”出现，而不是已发生的事实。
- 影响：该章节是报告 2.2 的素材，且有学术诚信要求；记录不实会成为风险。
- 建议：只保留真实发生的条目（第 1、4 行，以及 `DEV_REPORT_LOG` 已记录的第 2、3 条流程）。第 2、3 行若确有当时的 AI 输出，请补充可追溯来源（对话 / 文件 / Commit）；否则改写为“设计阶段识别的常见 AI 隐患”并移到 §3.3 的防错清单，不要写成 AI 的既往提案。并使 §1.5 与 `DEV_REPORT_LOG` A.2 保持一致。

**N-04（建议）细节一致性**
- `Service` 数量：§1.2 图写“11 个业务服务 + Session”，§1.3 包树写“Session + 10 个业务 Service”；源码为 10 个 Service + `Session`。
- 测试类数量：§1.3 写“5 个 DAO 测试类 / 5 个 Service 测试类”；按 §5.2 矩阵实际为 4 个 DAO 类（Student / Department / Score / SchemaInitializer）与 6 个 Service 类（Auth / SessionAndAccess / Student / Score / Warning / Employee）。
- `Repository<T>` 类图只画了 5 个方法，源码还有 `findAll(Predicate)` 与 `findFirst(Predicate)`；`AbstractJdbcDao` 需要明确这两个方法为全表加载 + 内存过滤。
- DTO 写“11 个 record”，实际 11 个文件中含 3 个枚举（`WarningLevel`、`ClassWarningLevel`、`DataStatus`）。
- `--cui` 的数据源：§1.1 写“Part 1→Part 2 同库对比演示”，§2.4 写“CSV 模式或后续可选保持”，两者矛盾；`ApplicationBootstrap` 目前持有 `List<CsvRepository<?>>`，M1 第 6 个提交需说明如何重构。
- `derbytools` 中 `EmbeddedDriver` 的归属：文档已写“M1 实测确认”，请在 M1 第 2 个提交（pom）后以实测结果更正措辞。

**N-05（建议）流程小项**
- XSDB6 检测应遍历异常链（`getNextException()` / `getCause()`），因为外层 `SQLState` 可能是其他值（例如 `XJ040`）；文档括号里已有“异常链”，实现时落实即可。
- `PART2_DETAILED_DESIGN.md` 与 `docs/code_review/` 目前仍是未跟踪文件，M0 提交需包含它们；`DEV_REPORT_LOG` Section 3 的提交表在 M0 提交后补记。

---

## 6. 问题清单（分级）

| 编号 | 严重程度 | 所在章节 / 位置 | 问题描述 | 修改建议 | 建议优先级 |
| :---: | :---: | :--- | :--- | :--- | :---: |
| N-01 | 重要 | §3.2 DDL | `gender` CHECK 缺 `UNKNOWN`，`students.status` CHECK 多出不存在的 `DROPPED`。合法数据会被拒绝。 | CHECK 取值与 `Gender`、`StudentStatus` 枚举 1:1 对齐，并注明同步规则。 | P1 |
| N-02 | 重要 | §3.1、§3.3、§5.2 #10 | Service 如何发起事务未设计，`deleteByStudentId` 不在接口中，#10 名称与断言不符。 | 新增 `TransactionRunner`（Derby / CSV 两种实现）并注入 `StudentService`；补 `deleteByStudentId`；#10 改名或增回滚断言。 | P1 |
| N-03 | 重要 | §1.5 第 2、3 行 | 两条“真实发生”的 AI 提案在 `DEV_REPORT_LOG` 与 Git 中无对应。 | 仅保留可核实条目；其余改为“预判隐患”，并与 DEV_REPORT_LOG A.2 保持一致。 | P1 |
| N-04 | 建议 | §1.2、§1.3、§2.1、§2.4、§3.3 | Service / 测试类 / DTO 数量、`Repository` 方法数、`--cui` 数据源、`derbytools` 归属表述不一致。 | 按 5.3 中的 N-04 列表逐条校正；`--cui` 数据源明确为 CSV 或 Derby。 | P2 |
| N-05 | 建议 | §2.4、§6.1 | XSDB6 需遍历异常链；M0 文档尚未提交。 | 实现时遍历异常链；M0 提交包含设计文档与审核报告。 | P2 |

> 第一轮问题（A-01～T-05）已在 5.1 全部关闭或部分关闭，不再重复列入本清单；其中 A-02 的未尽部分已并入 N-03。

---

## 7. 设计亮点（答辩可用）

1. **以源码为依据的取舍**：对事务范围的决策基于对 `transfer`、`batchRecord`、`delete` 的实际代码核查，体现真实的批判性评估。
2. **`default` 回退子接口**：Part 1 与 Part 2 的 Repository 实现并存，Service 无需改动。
3. **路径与退出治理**：`derby.system.home` 固定、三级种子查找、XSDB6 友好提示、幂等 `shutdown()` 与三处退出接线。
4. **三层异常呈现 + SQLState 映射表**：数据库约束 → 业务异常 → UI 提示形成闭环。
5. **可测性设计**：调度器注入、内存库唯一命名、`DerbyTestSupport` 隔离，且不读写 `data/`、`db/`。
6. **缺陷回归与 TDD 提交序列**：“失败测试 → 修复”两次提交，便于展示 commit hash + JUnit 测试。
7. **UC → 面板 → 升级 → 验收标准的可追溯链**：§4.1 与 §4.4 一一对应。

## 8. 风险提示

| 编号 | 风险 | 可能后果 | 规避建议 |
| :---: | :--- | :--- | :--- |
| R-1 | CHECK 与枚举不一致（N-01） | 种子导入或保存 `UNKNOWN` 性别时失败，首启动即崩 | 按枚举对齐；M1 种子导入测试覆盖全部枚举值 |
| R-2 | Service 绕过抽象直接用 Derby 事务（N-02） | 破坏分层，`--cui` 无法运行 | 引入 `TransactionRunner` |
| R-3 | AI 记录与事实不符（N-03） | 学术诚信 / 评分风险 | 只写可追溯事实 |
| R-4 | `derbytools` / Shade 实测未做 | `java -jar` 驱动加载失败 | M1 第 2 个提交即在空目录实测 |
| R-5 | M0 之后大量编码才提交 | 回到“集中提交” | 按 §6.1 每步独立提交并推送 |
| R-6 | 视频 Item (4) 缺陷尚未选定 | 缺少真实 defect + hash | 开发过程中发现真实缺陷即补“失败测试”提交，并记录 hash |

## 9. 复审建议

- **是否需要再次整体复审**：不需要。
- **修订范围**：N-01、N-02、N-03 在 M0 提交前修改设计文档（预计只涉及 §1.5、§3.1–3.3、§3.2 DDL、§5.2 #10）；N-04、N-05 可在 M1 提交过程中顺手处理。
- **核对方式**：由项目组自查并在 `DEV_REPORT_LOG` 注明；如需，可让我对 N-01～N-03 做一次点对点确认。
- **后续审查节点**：M3 开始前审阅 ASCII 线框（§4.5）；M4 终验按 §6.2 清单核对。

## 10. 附录：审查依据清单

**A. 课程 Part 2 要求**：Swing / JavaFX；Derby 嵌入式；JDBC / Hibernate + 独立 DAO；MVC / 分层与设计模式；JUnit 4 ≥ 5 用例；`.git`、多次提交、GitHub；Java 21 + Maven 零配置；GenAI 批判性评估。

**B. 本轮核对材料**

| 核对项 | 结果 |
| :--- | :--- |
| `git log` / `git status` | 3 次提交（`702917e`、`9de55d6`、`becc4cc`）；`PART2_DETAILED_DESIGN.md` 与 `docs/code_review/` 未跟踪 |
| `9de55d6` 变更内容 | `DataLoader`、`EmployeeService`、`Session`、`StudentService`、启动脚本，与 §1.5 第 1 行及 DEV_REPORT_LOG 一致 |
| `.gitignore` | 含 `target/`、`data/load-errors.log`、`db/`、`derby.log`、`_legacy_part1/` |
| `Repository.java` | 7 个方法（含 `findAll(Predicate)`、`findFirst(Predicate)`） |
| `service/` | 10 个 Service + `Session` |
| `model/enums` | `Gender`（4 值，含 `UNKNOWN`）、`StudentStatus`（`ACTIVE/SUSPENDED/GRADUATED`）、`EmployeeStatus`、`ClassStatus`、`Role` |
| `PasswordHasher` | 16 字节盐、256 位密钥、Base64，与 §3.2 长度推算一致 |
| `StudentService.delete()` | 逐条删成绩再删学生，非原子 |
| `ApplicationBootstrap` | 当前仅装配 `CsvRepository`，需 M1 重构 |

**C. 本轮结论对应关系**：第 3 章结论 ← 第 4 章检查表 ← 第 5 章 5.1 / 5.3 ← 第 6 章问题清单（N-01～N-05），编号一一对应。
