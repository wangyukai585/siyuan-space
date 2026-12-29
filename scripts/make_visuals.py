"""生成思源Space高颜值、色彩鲜艳、通俗易懂的项目全局图与工程示意图。

设计规范：
  - 高饱和现代渐变色板（科技蓝 / 翡翠绿 / 活力紫 / 琥珀橙 / 珊瑚红 / 青碧 / 深炭灰）
  - 表达清晰直白：拒绝晦涩缩写，让第一次了解本项目的人也能一眼看懂每张图
  - 自动导出至 docs/diagrams/*.drawio 和同名 *.png

用法：python3 scripts/make_visuals.py
"""

import subprocess
from html import escape
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "docs" / "diagrams"
DRAWIO = "/Applications/draw.io.app/Contents/MacOS/draw.io"

# 鲜艳渐变卡片样式（白字）
S_NAVY = "rounded=1;arcSize=16;fillColor=#1E293B;gradientColor=#0F172A;strokeColor=#0F172A;fontColor=#FFFFFF;html=1;whiteSpace=wrap;"
S_BLUE = "rounded=1;arcSize=16;fillColor=#3B82F6;gradientColor=#1D4ED8;strokeColor=#1E40AF;fontColor=#FFFFFF;html=1;whiteSpace=wrap;"
S_CYAN = "rounded=1;arcSize=16;fillColor=#06B6D4;gradientColor=#0891B2;strokeColor=#0E7490;fontColor=#FFFFFF;html=1;whiteSpace=wrap;"
S_GREEN = "rounded=1;arcSize=16;fillColor=#10B981;gradientColor=#059669;strokeColor=#047857;fontColor=#FFFFFF;html=1;whiteSpace=wrap;"
S_PURPLE = "rounded=1;arcSize=16;fillColor=#8B5CF6;gradientColor=#6D28D9;strokeColor=#5B21B6;fontColor=#FFFFFF;html=1;whiteSpace=wrap;"
S_AMBER = "rounded=1;arcSize=16;fillColor=#F59E0B;gradientColor=#D97706;strokeColor=#B45309;fontColor=#FFFFFF;html=1;whiteSpace=wrap;"
S_RED = "rounded=1;arcSize=16;fillColor=#EF4444;gradientColor=#DC2626;strokeColor=#B91C1C;fontColor=#FFFFFF;html=1;whiteSpace=wrap;"

# 浅色柔和分组容器（彩色粗边框）
C_BLUE = "rounded=1;arcSize=10;fillColor=#EFF6FF;strokeColor=#3B82F6;strokeWidth=2;verticalAlign=top;align=left;spacingLeft=14;spacingTop=8;fontStyle=1;fontSize=13;fontColor=#1E3A8A;html=1;"
C_GREEN = "rounded=1;arcSize=10;fillColor=#ECFDF5;strokeColor=#10B981;strokeWidth=2;verticalAlign=top;align=left;spacingLeft=14;spacingTop=8;fontStyle=1;fontSize=13;fontColor=#065F46;html=1;"
C_PURPLE = "rounded=1;arcSize=10;fillColor=#F5F3FF;strokeColor=#8B5CF6;strokeWidth=2;verticalAlign=top;align=left;spacingLeft=14;spacingTop=8;fontStyle=1;fontSize=13;fontColor=#4C1D95;html=1;"
C_AMBER = "rounded=1;arcSize=10;fillColor=#FFFBEB;strokeColor=#F59E0B;strokeWidth=2;verticalAlign=top;align=left;spacingLeft=14;spacingTop=8;fontStyle=1;fontSize=13;fontColor=#92400E;html=1;"
C_SLATE = "rounded=1;arcSize=10;fillColor=#F8FAFC;strokeColor=#94A3B8;strokeWidth=2;verticalAlign=top;align=left;spacingLeft=14;spacingTop=8;fontStyle=1;fontSize=13;fontColor=#334155;html=1;"

# 白底彩色描边轻卡片
W_CARD = "rounded=1;arcSize=14;fillColor=#FFFFFF;strokeWidth=2;fontColor=#1E293B;html=1;whiteSpace=wrap;"

ARR = "endArrow=block;endFill=1;endSize=7;strokeWidth=2;strokeColor=#475569;labelBackgroundColor=#FFFFFF;fontColor=#334155;fontStyle=1;fontSize=11;"
ARR_BLUE = "endArrow=block;endFill=1;endSize=7;strokeWidth=2;strokeColor=#2563EB;labelBackgroundColor=#FFFFFF;fontColor=#1D4ED8;fontStyle=1;fontSize=11;"
ARR_GREEN = "endArrow=block;endFill=1;endSize=7;strokeWidth=2;strokeColor=#059669;labelBackgroundColor=#FFFFFF;fontColor=#047857;fontStyle=1;fontSize=11;"
ARR_AMBER = "endArrow=block;endFill=1;endSize=7;strokeWidth=2;strokeColor=#D97706;labelBackgroundColor=#FFFFFF;fontColor=#B45309;fontStyle=1;fontSize=11;"
ARR_DASH = "dashed=1;endArrow=open;endSize=8;strokeWidth=2;strokeColor=#64748B;labelBackgroundColor=#FFFFFF;fontColor=#475569;fontStyle=1;fontSize=11;"


def card_html(title, sub="", title_size=14, sub_size=11):
    if not sub:
        return f'<span style="font-size:{title_size}px;"><b>{escape(title)}</b></span>'
    return (f'<span style="font-size:{title_size}px;"><b>{escape(title)}</b></span><br>'
            f'<span style="font-size:{sub_size}px;">{escape(sub)}</span>')


class Canvas:
    def __init__(self, name):
        self.name = name
        self.cells = []
        self.seq = 2

    def _id(self):
        self.seq += 1
        return f"v{self.seq}"

    def box(self, html_text, x, y, w, h, style):
        cid = self._id()
        val = escape(html_text, quote=True)
        self.cells.append(
            f'<mxCell id="{cid}" value="{val}" style="{style}" vertex="1" parent="1">'
            f'<mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        return cid

    def edge(self, src, dst, text="", style=ARR):
        cid = self._id()
        val = escape(text, quote=True)
        self.cells.append(
            f'<mxCell id="{cid}" value="{val}" style="html=1;{style}" edge="1" '
            f'parent="1" source="{src}" target="{dst}"><mxGeometry relative="1" as="geometry"/></mxCell>')
        return cid

    def save(self):
        OUT.mkdir(parents=True, exist_ok=True)
        xml = ('<mxfile host="app.diagrams.net"><diagram name="' + escape(self.name, quote=True) + '"><mxGraphModel dx="1200" dy="800" '
               'grid="1" gridSize="10" page="0" math="0" shadow="0"><root><mxCell id="0"/><mxCell id="1" parent="0"/>'
               + "".join(self.cells) + "</root></mxGraphModel></diagram></mxfile>")
        path = OUT / f"{self.name}.drawio"
        path.write_text(xml, encoding="utf-8")
        res = subprocess.run([DRAWIO, "-x", "-f", "png", "-s", "2", "-b", "18",
                              "-o", str(OUT / f"{self.name}.png"), str(path)],
                             check=True, capture_output=True, text=True)
        if not (OUT / f"{self.name}.png").exists():
            raise RuntimeError(f"PNG export failed for {self.name}: {res.stderr} {res.stdout}")
        print("已生成", self.name)


# ======================================================================
# 00. 项目全景概览图
# ======================================================================
def draw_00_project_overview():
    c = Canvas("00-项目全景概览图")
    c.box(card_html("思源Space", "校园学习空间预约与候补系统 · 上海交通大学 SE3331 软件工程", 18, 12),
          30, 20, 960, 68, S_NAVY)

    kpis = [
        ("17 个核心用例", "覆盖查询、预约、候补与管理", S_BLUE),
        ("92.0% 代码覆盖率", "22 项自动化测试全部通过", S_GREEN),
        ("数据库行锁防重复预约", "10 人同时抢房仅 1 人成功", S_PURPLE),
        ("Java 21 + Spring Boot", "标准三层架构 · 零外部依赖", S_AMBER),
    ]
    for i, (t, s, st) in enumerate(kpis):
        c.box(card_html(t, s, 15, 11), 30 + i * 245, 108, 225, 68, st)

    c.box("学生端功能", 30, 198, 305, 185, C_BLUE)
    for idx, (t, s) in enumerate([
        ("按条件查空间", "明确显示可预约 / 可候补 / 不可用"),
        ("预约与取消", "提前 2 小时免费取消，不足记 1 分"),
        ("候补与签到", "候补 10 分钟内确认 · 门口签到码签到"),
    ]):
        c.box(card_html(t, s, 13, 10), 48, 236 + idx * 46, 269, 38, W_CARD + "strokeColor=#3B82F6;")

    c.box("管理端功能", 358, 198, 305, 185, C_PURPLE)
    for idx, (t, s) in enumerate([
        ("空间资料维护", "新增、修改、长期停用与逻辑删除"),
        ("临时停用（带预览）", "先看受影响预约，取消不记学生违约"),
        ("违约撤销与日志", "误记违约可撤销，关键操作留痕可查"),
    ]):
        c.box(card_html(t, s, 13, 10), 376, 236 + idx * 46, 269, 38, W_CARD + "strokeColor=#8B5CF6;")

    c.box("系统自动机制", 685, 198, 305, 185, C_GREEN)
    for idx, (t, s) in enumerate([
        ("候补按序自动递补", "房间释放后按排队顺序发出机会"),
        ("超时未签到自动释放", "超 15 分钟释放房间并记 2 分违约"),
        ("可调演示时钟", "管理员可拨快时间，方便测试与演示"),
    ]):
        c.box(card_html(t, s, 13, 10), 703, 236 + idx * 46, 269, 38, W_CARD + "strokeColor=#10B981;")

    c.box("底层技术与质量保障", 30, 402, 960, 88, C_SLATE)
    techs = [
        ("Spring MVC + Thymeleaf", S_BLUE),
        ("事务 + 数据库行级锁", S_PURPLE),
        ("H2（PostgreSQL 模式）", S_CYAN),
        ("密码加盐哈希 + 权限拦截", S_AMBER),
        ("JUnit 5 + JaCoCo 覆盖率", S_GREEN),
    ]
    for i, (t, st) in enumerate(techs):
        c.box(card_html(t, "", 12), 48 + i * 187, 438, 173, 38, st)
    c.save()


# ======================================================================
# 12. 系统架构图
# ======================================================================
def draw_12_architecture():
    c = Canvas("12-系统架构图")
    browser = c.box(card_html("浏览器端（学生 / 管理员）", "电脑端与手机端自适应中文网页", 14, 11), 310, 15, 360, 56, S_NAVY)

    l1 = c.box("控制层 com.siyuan.web · 接收网页请求、检查登录权限、返回中文页面", 30, 112, 920, 106, C_BLUE)
    for i, (t, s) in enumerate([
        ("AuthController", "处理登录与退出"),
        ("StudentController", "查询、预约、候补、签到"),
        ("AdminController", "空间、停用、违约、时钟"),
        ("AppInterceptor & Advice", "超时清理、权限拦截、公共数据"),
    ]):
        c.box(card_html(t, s, 12, 10), 50 + i * 225, 152, 205, 50, W_CARD + "strokeColor=#3B82F6;")

    l2 = c.box("服务层 com.siyuan.service · 实现全部业务规则与事务控制（模块单向依赖，无循环）", 30, 258, 920, 170, C_GREEN)
    svcs = [
        ("BookingService", "预约、取消、签到与签退"),
        ("WaitlistService", "候补排队、递补与超时顺延"),
        ("CreditService", "违约记分、暂停与撤销"),
        ("ClosureService", "临时停用预览与生效"),
        ("SpaceService", "按条件查房与空间维护"),
        ("TaskService", "自动清理超时与到期预约"),
        ("RuleChecker", "共用规则检查（只读）"),
        ("AuthService & Helper", "密码校验、发通知、写日志"),
    ]
    for i, (t, s) in enumerate(svcs):
        c.box(card_html(t, s, 12, 10), 50 + (i % 4) * 225, 298 + (i // 4) * 62, 205, 48, W_CARD + "strokeColor=#10B981;")

    l3 = c.box("持久与领域层 com.siyuan.repository & domain · 数据库读写与实体定义", 30, 468, 920, 106, C_PURPLE)
    for i, (t, s) in enumerate([
        ("SpaceRepository", "数据库行锁：防同时抢订"),
        ("9 个数据实体类", "用户、空间、预约、候补等"),
        ("4 个强类型状态枚举", "明确限定合法状态流转"),
        ("基础设施 config", "规则配置、可调时钟、加密工具"),
    ]):
        c.box(card_html(t, s, 12, 10), 50 + i * 225, 508, 205, 50, W_CARD + "strokeColor=#8B5CF6;")

    db = c.box(card_html("H2 关系型数据库（兼容 PostgreSQL 语法）", "单文件持久化存储 · 支持行级锁，改配置即可切换 PostgreSQL", 13, 10),
               250, 616, 480, 58, S_AMBER)

    c.edge(browser, l1, "HTTP 请求与页面响应", ARR_BLUE)
    c.edge(l1, l2, "调用业务服务，捕获规则错误并提示", ARR_GREEN)
    c.edge(l2, l3, "通过 JPA 接口读写数据与加行锁", ARR)
    c.edge(l3, db, "执行 SQL 语句", ARR_AMBER)
    c.save()


# ======================================================================
# 13. 核心业务闭环流程图（大白话一看就懂）
# ======================================================================
def draw_13_business_flow():
    c = Canvas("13-核心业务闭环流程图")
    q = c.box(card_html("1. 查询可用空间", "按时间、人数与设备筛选", 14, 11), 25, 160, 175, 64, S_BLUE)
    bk = c.box(card_html("2. 提交预约", "无需审批，提交即生效", 14, 11), 295, 48, 175, 64, S_GREEN)
    ci = c.box(card_html("3. 到场签到", "输入房间门口 6 位签到码", 14, 11), 570, 48, 180, 64, S_CYAN)
    co = c.box(card_html("4. 正常结束", "提前签退或到点自动结束", 14, 11), 845, 48, 175, 64, S_NAVY)

    wl = c.box(card_html("加入候补排队", "按入队先后顺序等待空房", 14, 11), 295, 270, 175, 64, S_PURPLE)
    rel = c.box(card_html("房间释放", "学生取消或超时未签到", 14, 11), 570, 270, 180, 64, S_AMBER)
    pen = c.box(card_html("违约记分与暂停", "满 4 分暂停预约资格 7 天", 14, 11), 845, 270, 175, 64, S_RED)

    cl = c.box(card_html("管理员临时停用", "取消相关预约且不记违约", 13, 10), 570, 395, 180, 56, S_NAVY)
    rv = c.box(card_html("管理员撤销误记", "核实故障后撤销并恢复资格", 13, 10), 845, 395, 175, 56, S_BLUE)

    c.edge(q, bk, "房间空闲", ARR_GREEN)
    c.edge(q, wl, "已被占用", ARR)
    c.edge(bk, ci, "按时到场", ARR_GREEN)
    c.edge(ci, co, "使用完毕", ARR)
    c.edge(bk, rel, "取消 / 未签到", ARR_AMBER)
    c.edge(rel, wl, "自动通知下一位", ARR)
    c.edge(wl, bk, "10 分钟内确认转正", ARR_BLUE)
    c.edge(rel, pen, "迟取消 1 分 / 未签 2 分", ARR_AMBER)
    c.edge(cl, rel, "停用清理占用", ARR_DASH)
    c.edge(rv, pen, "重算分数与资格", ARR_DASH)
    c.save()


# ======================================================================
# 14. 并发悲观锁对比图（通俗讲清为什么不会一房两订）
# ======================================================================
def draw_14_pessimistic_lock():
    c = Canvas("14-并发悲观锁对比图")
    c.box("场景 A：10 名学生在同一瞬间抢订“研讨室 A”的同一时段（数据库行锁防止一房两订）", 30, 20, 940, 200, C_BLUE)
    t1 = c.box(card_html("学生 1 的请求", "最先到达并获得行锁", 13, 10), 55, 72, 155, 54, S_GREEN)
    t2 = c.box(card_html("学生 2 ~ 10 的请求", "在数据库锁外排队等待", 13, 10), 55, 146, 155, 54, S_AMBER)
    lk = c.box(card_html("数据库行级锁", "只锁定研讨室 A 这一行记录\n(SELECT ... FOR UPDATE)", 13, 10), 315, 98, 225, 72, S_PURPLE)
    ok = c.box(card_html("严格仅 1 人预约成功", "检查空闲 → 写入预约 → 提交并释放锁", 13, 10), 655, 70, 290, 56, S_GREEN)
    no = c.box(card_html("其余 9 人被安全拒绝", "锁释放后依次检查，发现已被占用并提示候补", 13, 10), 655, 146, 290, 56, S_RED)

    c.edge(t1, lk, "先拿到锁", ARR_GREEN)
    c.edge(t2, lk, "排队等待", ARR_AMBER)
    c.edge(lk, ok, "执行写入", ARR_GREEN)
    c.edge(lk, no, "锁释放后进入", ARR)

    c.box("场景 B：学生同时预约不同房间（只锁目标房间，不同房间互不干扰）", 30, 245, 940, 168, C_GREEN)
    a1 = c.box(card_html("学生甲", "预约研讨室 A", 13, 10), 55, 290, 155, 48, S_BLUE)
    a2 = c.box(card_html("锁定研讨室 A 行", "", 13), 325, 290, 205, 48, S_CYAN)
    a3 = c.box(card_html("立即预约成功", "", 13), 655, 290, 290, 48, S_GREEN)

    b1 = c.box(card_html("学生乙", "预约研讨室 B", 13, 10), 55, 350, 155, 48, S_BLUE)
    b2 = c.box(card_html("锁定研讨室 B 行", "", 13), 325, 350, 205, 48, S_CYAN)
    b3 = c.box(card_html("同时预约成功（互不排队阻塞）", "", 13), 655, 350, 290, 48, S_GREEN)

    c.edge(a1, a2, "", ARR_BLUE)
    c.edge(a2, a3, "", ARR_GREEN)
    c.edge(b1, b2, "", ARR_BLUE)
    c.edge(b2, b3, "", ARR_GREEN)
    c.save()


# ======================================================================
# 15. 请求处理链路图（去除 PRG 等晦涩缩写）
# ======================================================================
def draw_15_request_pipeline():
    c = Canvas("15-请求处理链路图")
    n1 = c.box(card_html("1. 浏览器", "发起网页请求", 13, 11), 25, 55, 130, 72, S_NAVY)
    n2 = c.box(card_html("2. 前置拦截器", "先清理超时记录\n再检查登录与权限", 13, 10), 200, 55, 165, 72, S_BLUE)
    n3 = c.box(card_html("3. 控制器", "读取表单参数\n调用业务服务", 13, 10), 410, 55, 150, 72, S_CYAN)
    n4 = c.box(card_html("4. 业务服务层", "开启事务与行锁\n校验全部规则", 13, 10), 605, 55, 155, 72, S_GREEN)
    n5 = c.box(card_html("5. 数据库", "写入数据并提交\n出错则自动回滚", 13, 10), 805, 55, 150, 72, S_AMBER)

    n6 = c.box(card_html("6. 页面渲染与防重复提交", "自动注入系统时间与未读消息数 → 渲染中文页面，或提交后跳转防止刷新重复下单", 13, 11),
               200, 190, 580, 62, S_PURPLE)

    c.edge(n1, n2, "", ARR_BLUE)
    c.edge(n2, n3, "校验通过", ARR_BLUE)
    c.edge(n3, n4, "", ARR_GREEN)
    c.edge(n4, n5, "", ARR_AMBER)
    c.edge(n3, n6, "返回页面数据", ARR)
    c.edge(n6, n1, "返回 HTML 页面", ARR_DASH)
    c.save()


# ======================================================================
# 16. 自动化测试方案全景图（2x2 大字体清晰四宫格，适配 Word 阅读）
# ======================================================================
def draw_16_test_pyramid():
    c = Canvas("16-测试分层与验证体系图")
    c.box(card_html("思源Space 自动化测试方案全景", "22 项测试全部通过 · 语句行覆盖率 92.0%", 20, 14),
          20, 16, 840, 74, S_NAVY)

    g_green = C_GREEN.replace("fontSize=13;", "fontSize=16;")
    g_blue = C_BLUE.replace("fontSize=13;", "fontSize=16;")
    g_purple = C_PURPLE.replace("fontSize=13;", "fontSize=16;")
    g_amber = C_AMBER.replace("fontSize=13;", "fontSize=16;")

    # 左上：基础规则测试
    c.box("① 基础规则与边界测试（8 项）", 20, 110, 410, 158, g_green)
    c.box(card_html("验证时间、人数、取消扣分与签到窗口",
                    "例：提前满 2 小时取消 0 分，晚 1 秒记 1 分", 15, 13),
          36, 158, 378, 94, W_CARD + "strokeColor=#10B981;")

    # 右上：业务联动测试
    c.box("② 业务联动测试（9 项）", 450, 110, 410, 158, g_blue)
    c.box(card_html("验证候补、违约暂停与临时停用联动",
                    "例：取消后自动递补候补；满 4 分停 7 天", 15, 13),
          466, 158, 378, 94, W_CARD + "strokeColor=#3B82F6;")

    # 左下：多人抢房并发测试
    c.box("③ 多人抢房并发测试（1 项）", 20, 286, 410, 158, g_purple)
    c.box(card_html("验证多人同一秒抢订同一间房不重复",
                    "例：10 线程抢研讨室 A，仅 1 人成功、9 人拒", 15, 13),
          36, 334, 378, 94, W_CARD + "strokeColor=#8B5CF6;")

    # 右下：网页操作与权限测试
    c.box("④ 网页操作与权限测试（4 项）", 450, 286, 410, 158, g_amber)
    c.box(card_html("模拟真实用户点网页并拦截越权访问",
                    "例：学生进管理端被拦；全量表单流程走通", 15, 13),
          466, 334, 378, 94, W_CARD + "strokeColor=#F59E0B;")

    # 底部运行保障
    c.box(card_html("测试保障：每用例前重置内存数据库并固定模拟时钟  |  JaCoCo 自动统计覆盖率", "", 14),
          20, 464, 840, 52, S_NAVY)
    c.save()


# ======================================================================
# 17. JaCoCo 覆盖率统计图
# ======================================================================
def draw_17_jacoco_chart():
    c = Canvas("17-JaCoCo覆盖率统计图")
    c.box(card_html("思源Space· 代码测试行覆盖率统计", "22 项自动化测试全部通过 · 总语句行覆盖率 92.0%", 15, 12),
          35, 18, 810, 56, S_NAVY)

    bars = [
        ("domain.enums（状态枚举）", 100.0, "40 / 40", S_GREEN),
        ("exception（业务异常）", 100.0, "2 / 2", S_GREEN),
        ("service（核心业务逻辑）", 93.8, "495 / 528", S_BLUE),
        ("config（配置与时钟）", 92.5, "123 / 133", S_CYAN),
        ("domain.entity（数据实体）", 91.6, "174 / 190", S_PURPLE),
        ("web（网页控制与拦截）", 88.2, "240 / 272", S_AMBER),
        ("全项目总计", 92.0, "1075 / 1168", S_NAVY),
    ]
    max_w = 430
    for i, (name, pct, ratio, st) in enumerate(bars):
        y = 96 + i * 46
        c.box(f'<b>{escape(name)}</b>', 35, y, 230, 32,
              "text;align=right;verticalAlign=middle;fontSize=12;fontColor=#1E293B;html=1;")
        c.box("", 280, y + 4, max_w, 26, "rounded=1;arcSize=50;fillColor=#E2E8F0;strokeColor=none;")
        bw = max(56, int(max_w * pct / 100.0))
        c.box(f'<b>{pct:.1f}%</b>', 280, y + 4, bw, 26, st + "arcSize=50;fontSize=11;")
        c.box(f'{escape(ratio)} 行', 725, y, 115, 32,
              "text;align=left;verticalAlign=middle;fontSize=11;fontColor=#475569;fontStyle=1;html=1;")
    c.save()


# ======================================================================
# 18. 人机协作分工与开发阶段图（彻底去除 Python / 重构字样）
# ======================================================================
def draw_18_collaboration():
    c = Canvas("18-人机协作分工与演进图")
    s1 = c.box(card_html("阶段一 · 需求分析与规约", "梳理 19 个初始用例与边界反例", 14, 11), 30, 30, 270, 76, S_BLUE)
    s2 = c.box(card_html("阶段二 · 范围收敛与架构设计", "聚焦 17 个核心用例，确立分层与行锁", 14, 11), 360, 30, 270, 76, S_AMBER)
    s3 = c.box(card_html("阶段三 · 编码实现与测试验收", "完成 Java 实现、并发测试与文档交付", 14, 11), 690, 30, 270, 76, S_GREEN)
    c.edge(s1, s2, "收敛范围", ARR_BLUE)
    c.edge(s2, s3, "落地实现", ARR_GREEN)

    h = c.box("开发者核心职责（决策与质量把关）", 30, 155, 445, 145, C_BLUE)
    for idx, t in enumerate([
        "决定功能边界与“不做哪些复杂外围机制”",
        "拍板技术选型（Java 21、行级锁、独立隔离环境）",
        "核验测试输出、覆盖率盲区与文档准确性",
    ]):
        c.box(card_html(t, "", 12), 50, 196 + idx * 34, 405, 28, W_CARD + "strokeColor=#3B82F6;")

    a = c.box("AI 辅助职责（高效实现与同步）", 515, 155, 445, 145, C_PURPLE)
    for idx, t in enumerate([
        "按三层架构编写简洁代码与详细中文注释",
        "生成边界值、多线程并发与页面全流程测试",
        "同步维护 20 张工程图表、Word 报告与提交包",
    ]):
        c.box(card_html(t, "", 12), 535, 196 + idx * 34, 405, 28, W_CARD + "strokeColor=#8B5CF6;")

    c.edge(h, a, "目标与评审意见", ARR_BLUE)
    c.edge(a, h, "代码与实测证据", ARR_DASH)
    c.save()


# ======================================================================
# 19. 领域模型全景关系图
# ======================================================================
def draw_19_domain_map():
    c = Canvas("19-领域模型全景关系图")
    c.box(card_html("思源Space· 数据库核心表关系全景图", "共 9 张关系表，覆盖用户、空间、预约、候补信用与系统审计", 15, 11),
          30, 18, 920, 56, S_NAVY)

    u = c.box(card_html("users（用户表）", "存账号、角色与暂停截止时间", 13, 10), 40, 165, 195, 68, S_BLUE)
    r = c.box(card_html("reservations（预约表）", "记录谁在何时占用哪间房", 13, 10), 375, 105, 225, 72, S_GREEN)
    w = c.box(card_html("waitlist_entries（候补表）", "记录排队顺序与 10 分钟确认截止", 13, 10), 375, 232, 225, 72, S_PURPLE)
    s = c.box(card_html("spaces（空间表）", "存位置、容量、签到码与行锁对象", 13, 10), 735, 165, 215, 68, S_CYAN)

    p = c.box(card_html("penalties（违约表）", "记 1/2 分，支持标记撤销", 13, 10), 40, 352, 195, 58, S_RED)
    n = c.box(card_html("notifications（通知表）", "预约/候补/违约站内消息", 13, 10), 265, 352, 200, 58, S_AMBER)
    lg = c.box(card_html("audit_logs & settings", "只增不改操作日志 · 演示时钟", 13, 10), 495, 352, 210, 58, S_NAVY)
    cl = c.box(card_html("closures（临时停用表）", "记录维修停用时段与原因", 13, 10), 735, 352, 215, 58, S_AMBER)

    c.edge(r, u, "多对一", ARR_BLUE)
    c.edge(r, s, "多对一", ARR_GREEN)
    c.edge(w, u, "多对一", ARR)
    c.edge(w, s, "多对一", ARR)
    c.edge(p, u, "多对一", ARR)
    c.edge(p, r, "多对一", ARR)
    c.edge(n, u, "多对一", ARR_AMBER)
    c.edge(cl, s, "多对一", ARR_AMBER)
    c.save()


# ======================================================================
# 20. 技术栈与工程质量全景图
# ======================================================================
def draw_20_tech_quality():
    c = Canvas("20-技术栈与工程质量全景图")
    c.box(card_html("思源Space· 技术栈与工程质量全景", "独立环境隔离 · 清晰分层架构 · 完整测试与文档自动化", 15, 11),
          30, 18, 920, 56, S_NAVY)

    cols = [
        ("运行与构建环境", C_BLUE, S_BLUE, ["Conda 独立隔离环境", "OpenJDK 21 长期支持版", "Apache Maven 构建管理"]),
        ("后端与数据存储", C_GREEN, S_GREEN, ["Spring Boot 3.4 框架", "Spring Data JPA 持久层", "H2（兼容 PostgreSQL）"]),
        ("并发与安全保障", C_PURPLE, S_PURPLE, ["数据库行锁防并发重复预约", "PBKDF2 密码加盐哈希", "服务端统一权限拦截"]),
        ("测试与交付体系", C_AMBER, S_AMBER, ["JUnit 5 + 模拟网页测试", "JaCoCo 92.0% 行覆盖率", "Draw.io 建模 + 自动出文档"]),
    ]
    for i, (title, c_style, b_style, items) in enumerate(cols):
        x = 30 + i * 235
        c.box(title, x, 96, 215, 232, c_style)
        for j, item in enumerate(items):
            c.box(card_html(item, "", 12), x + 15, 138 + j * 58, 185, 44, b_style)
    c.save()


if __name__ == "__main__":
    draw_00_project_overview()
    draw_12_architecture()
    draw_13_business_flow()
    draw_14_pessimistic_lock()
    draw_15_request_pipeline()
    draw_16_test_pyramid()
    draw_17_jacoco_chart()
    draw_18_collaboration()
    draw_19_domain_map()
    draw_20_tech_quality()
