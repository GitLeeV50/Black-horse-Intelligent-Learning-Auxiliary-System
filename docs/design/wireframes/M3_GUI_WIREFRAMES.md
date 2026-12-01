# M3 编码前 UI 低保真线框图与评审清单（v1 初版）

> **格式说明**：采用 **SVG 矢量线框图 + Markdown 说明**（SVG 无损缩放，可直接插入 Word/PDF 报告作为 Section 1.1 Before 对比图，且文本化便于 Git 追踪与精确评审）。

---

## 一、三张初版线框图

### 1. 登录窗口与主工作台（`LoginFrame` + `MainFrame`）
![登录窗口与主工作台线框图](01_login_and_mainframe_v1.svg)

### 2. 批量录入成绩弹窗（`BatchScoreDialog`，UC-10a）
![批量录入成绩弹窗线框图](02_batch_score_dialog_v1.svg)

### 3. 统计仪表盘与 R1–R6 学习预警（`StatisticsPanel` + `WarningPanel`，UC-11/12/13）
![统计仪表盘与学习预警线框图](03_statistics_and_warning_v1.svg)

---

## 二、请重点审阅的 4 个交互细节（欢迎直接挑刺，修订后写入报告 Section 1.1 / 1.2）

1. **批量录分提交策略（`BatchScoreDialog`）**：
   - 初版设想是：如果表格里有一两行输入了非法分数（如 `105`），点【保存全部】是**阻止整批提交、先要求全部标红改对再保存**，还是像 Part 1 `ScoreService.batchRecord()` 那样**只保存合法行、跳过并高亮非法行**？（从真实教师录分习惯来看，前者更防漏改，后者更兼容单条失败汇总，你想选哪种？）
2. **登录界面的演示账号提示**：
   - 在 `LoginFrame` 直接显式摆出 `admin / Admin@123` 和 `t01 ~ t04` 密码卡片，方便课程演示；但从软件工程安全习惯来说，是否应改成**可点击展开/收起的“演示凭证提示”**或仅放一行小字提示？（可作为 UI 安全性修订案例）
3. **顶部栏按钮 vs 左侧导航职责**：
   - 目前顶部栏放了【修改密码】【我的资料】【注销登录】【退出系统】4 个按钮；其中【我的资料】目前仅 `UC-16` 教师用例需要（管理员也可查看或只看基础信息），是否需要调整顶部栏按钮数量避免拥挤？
4. **学习预警规则详情查看**：
   - 当某位高危学生同时命中 R1、R2、R4、R6 四条规则时，表格单列宽度可能放不下全部规则文本——除了在表格列显示摘要，底部是否需要加一个**“选中学生预警规则详情区”**（或双击弹窗），以及是否需要默认勾选“只看需关注/预警学生”过滤开关？

---

## 三、评审结论与 v2 修订约定（2026-12-01 已确认）

| # | 界面 / 类 | v1 初版设计 | 人工评审结论与 v2 修订规则 |
| :---: | :--- | :--- | :--- |
| **1** | `BatchScoreDialog`（线框图 02） | 允许局部保存、跳过错误行 | **改为“全对才保存”**：允许单元格留空跳过；但只要任意非空分数非法（非数字或不在 0–100），点击【保存全部】即阻止整批提交，标红全部出错单元格并在顶部提示条定位首错行，全部修正后再一次性写入并发布 `SCORE` 事件 |
| **2** | `LoginFrame`（线框图 01 左） | 始终明文展开展示演示账号密码卡片 | **改为默认折叠**：登录界面默认隐藏演示账号卡片，提供【查看演示账号 ▸】切换按钮，按需展开 |
| **3** | `MainFrame` 顶部栏（线框图 01 右） | 顶部放置【修改密码】【我的资料】【注销登录】【退出系统】4 个高频入口 | **保持不变**：高频入口集中在顶部栏简洁直观、操作方便 |
| **4** | `WarningPanel`（线框图 03 右） | 仅靠下拉筛选与表格单列展示规则文本 | **补充详情与快捷过滤**：顶部增加【仅看预警学生】快速勾选框（过滤掉 `NORMAL` / `INSUFFICIENT_DATA`），底部固定【选中学生预警规则完整详情区】展示全量命中规则文本与均分/挂科汇总 |

---

## 四、三张线框图之间的跳转与数据联动说明

```mermaid
flowchart LR
    Login["线框图 01 左: LoginFrame\n(默认折叠演示账号)"] -->|"登录成功 (WorkspaceFactory)"| Main["线框图 01 右: MainFrame\n(顶部栏 + 左侧分组导航 + CardLayout)"]
    Main -->|"顶部【注销登录】"| Login
    Main -->|"左侧【成绩管理】→【批量录分】"| Batch["线框图 02: BatchScoreDialog\n(模态弹窗: 留空跳过, 错行拦截)"]
    Batch -->|"取消 / ESC (不改库)"| Main
    Batch -->|"全量校验通过并保存\nDataChangeNotifier.publish(SCORE)"| StatsWarn["线框图 03: StatisticsPanel & WarningPanel\n(自动联动刷新)"]
    Main <-->|"左侧导航切换卡片"| StatsWarn
    StatsWarn -->|"点击排名行学生"| Detail["StudentStatistics 个人明细视图"]
```

1. **线框图 01 左（`LoginFrame`） ↔ 线框图 01 右（`MainFrame`）**：
   - 登录验证通过后，关闭 `LoginFrame`，由 `WorkspaceFactory` 按 `Session` 角色（管理员 / 教师）创建对应的 `MainFrame`；
   - 点击 `MainFrame` 顶部【注销登录】，先清空 `DataChangeNotifier` 监听器并 `authService.logout()`，销毁主窗口并重新打开 `LoginFrame`。
2. **线框图 01 右（`MainFrame` → `ScorePanel`） ↔ 线框图 02（`BatchScoreDialog`）**：
   - 在主工作台左侧点击【成绩管理】，右侧 `CardLayout` 切换到 `ScorePanel`，点击工具栏【批量录入成绩】弹出模态窗 `BatchScoreDialog`（带入当前选中的班级与教学任务）；
   - 点击【取消】或按 `ESC` 直接关闭弹窗返回 `ScorePanel`；点击【保存全部】且所有非空分数合法后，持久化并发布 `DataChangeTopic.SCORE`，随后自动关闭弹窗回到 `ScorePanel`。
3. **线框图 02 / 01 右 → 线框图 03（`StatisticsPanel` & `WarningPanel`）**：
   - `MainFrame` 左侧点击【统计分析】或【学习预警】即可切换至线框图 03 的两个主卡片；
   - 当线框图 02 批量录分（或线框图 01 右学生转班/单条改分）成功并发布事件后，线框图 03 中已订阅 `SCORE` / `STUDENT` 的 `StatisticsPanel`（指标卡片 + Java2D 柱状图 + 排名表）和 `WarningPanel`（班级横幅 + 预警表 + 底部详情区）会通过 Swing EDT 自动刷新，切换过去即可看到最新数据。

