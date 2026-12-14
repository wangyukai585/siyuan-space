"""生成 Java 重构版设计文档中的 12 张 UML 图（draw.io 格式），并导出为 PNG。

图中的类名、方法名、枚举名与 Spring Boot / JPA 代码严格一致。
生成的 .drawio 文件可用 draw.io 桌面版打开继续手工调整。

用法：python3 scripts/make_diagrams.py
输出：docs/diagrams/*.drawio 和同名 *.png
"""

import subprocess
from html import escape
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "docs" / "diagrams"
DRAWIO = "/Applications/draw.io.app/Contents/MacOS/draw.io"

BLUE = "fillColor=#E8F1F8;strokeColor=#1D5C8F;"
GREY = "fillColor=#F5F6F8;strokeColor=#6B7684;"
GREEN = "fillColor=#E6F4EC;strokeColor=#1F7A4D;"
ORANGE = "fillColor=#FDF3E1;strokeColor=#A8610B;"
FONT = "fontSize=12;fontColor=#1F2A37;html=1;whiteSpace=wrap;"


class Diagram:
    def __init__(self, name):
        self.name = name
        self.cells = []
        self.next_id = 2

    @staticmethod
    def _text(text):
        return escape(text).replace("\n", "&lt;br&gt;")

    def _id(self):
        self.next_id += 1
        return f"c{self.next_id}"

    def node(self, text, x, y, w, h, style):
        cid = self._id()
        self.cells.append(
            f'<mxCell id="{cid}" value="{self._text(text)}" style="{style}" vertex="1" parent="1">'
            f'<mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        return cid

    def link(self, src, dst, text="", style=""):
        cid = self._id()
        self.cells.append(
            f'<mxCell id="{cid}" value="{self._text(text)}" style="html=1;fontSize=11;{style}" edge="1" '
            f'parent="1" source="{src}" target="{dst}"><mxGeometry relative="1" as="geometry"/></mxCell>')
        return cid

    def link_label(self, edge, text, position):
        cid = self._id()
        self.cells.append(
            f'<mxCell id="{cid}" value="{self._text(text)}" style="edgeLabel;html=1;fontSize=11;'
            f'labelBackgroundColor=#FFFFFF;" vertex="1" connectable="0" parent="{edge}">'
            f'<mxGeometry x="{position}" relative="1" as="geometry"><mxPoint y="-10" as="offset"/>'
            f'</mxGeometry></mxCell>')

    def line(self, x1, y1, x2, y2, text="", style="", points=()):
        cid = self._id()
        waypoints = "".join(f'<mxPoint x="{px}" y="{py}"/>' for px, py in points)
        waypoints = f'<Array as="points">{waypoints}</Array>' if waypoints else ""
        self.cells.append(
            f'<mxCell id="{cid}" value="{self._text(text)}" style="html=1;fontSize=11;{style}" edge="1" parent="1">'
            f'<mxGeometry relative="1" as="geometry"><mxPoint x="{x1}" y="{y1}" as="sourcePoint"/>'
            f'<mxPoint x="{x2}" y="{y2}" as="targetPoint"/>{waypoints}</mxGeometry></mxCell>')

    def save(self):
        OUT.mkdir(parents=True, exist_ok=True)
        xml = ('<mxfile host="app.diagrams.net"><diagram name="' + self.name + '"><mxGraphModel dx="1000" dy="600" '
               'grid="1" gridSize="10" page="0" math="0" shadow="0"><root><mxCell id="0"/>'
               '<mxCell id="1" parent="0"/>' + "".join(self.cells) + "</root></mxGraphModel></diagram></mxfile>")
        path = OUT / f"{self.name}.drawio"
        path.write_text(xml, encoding="utf-8")
        subprocess.run([DRAWIO, "-x", "-f", "png", "-s", "2", "-b", "12",
                        "-o", str(OUT / f"{self.name}.png"), str(path)],
                       check=True, capture_output=True)
        print("已生成", self.name)


def use_case_diagram():
    d = Diagram("01-用例图")
    actor = "shape=umlActor;verticalLabelPosition=bottom;verticalAlign=top;html=1;fontSize=13;" + BLUE
    oval = "ellipse;" + FONT + BLUE
    d.node("思源Space· 校园学习空间预约与候补系统", 200, 20, 640, 800,
           "rounded=0;verticalAlign=top;fontStyle=1;fontSize=14;html=1;fillColor=none;strokeColor=#6B7684;spacingTop=6;")

    student = d.node("学生", -140, 300, 40, 80, actor)
    admin = d.node("管理员", 940, 200, 40, 80, actor)
    timer = d.node("系统时钟\n（AppClock 触发）", 940, 620, 40, 80, actor)

    left = ["UC-02 查询空间", "UC-03 创建预约", "UC-04 取消预约", "UC-05 加入候补", "UC-06 退出候补",
            "UC-07 确认候补机会", "UC-08 预约签到", "UC-09 提前签退", "UC-15 查看个人中心"]
    right_admin = ["UC-12 维护空间资料", "UC-13 设置临时停用", "UC-14 撤销违约记录", "UC-16 查看预约总览与日志"]
    right_timer = ["UC-10 处理未签到", "UC-11 自动结束预约", "UC-18 处理候补超时"]

    login = d.node("UC-01 登录系统", 240, 56, 180, 46, oval)
    d.link(student, login, style="endArrow=none;")
    d.link(admin, login, style="endArrow=none;")
    for i, name in enumerate(left):
        uc = d.node(name, 240, 130 + i * 74, 180, 46, oval)
        d.link(student, uc, style="endArrow=none;")
    for i, name in enumerate(right_admin):
        uc = d.node(name, 620, 220 + i * 74, 190, 46, oval)
        d.link(admin, uc, style="endArrow=none;")
    for i, name in enumerate(right_timer):
        uc = d.node(name, 620, 560 + i * 74, 190, 46, "ellipse;" + FONT + ORANGE)
        d.link(timer, uc, style="endArrow=none;")
    d.save()


def class_box(d, name, attrs, methods, x, y, w, color=BLUE, stereotype=""):
    def rows(items):
        return "".join(f'<p style="margin:0 0 0 6px;">{escape(i)}</p>' for i in items)

    head = '<p style="margin:4px 0 0 0;text-align:center;">'
    if stereotype:
        head += f"<i>«{stereotype}»</i><br>"
    head += f"<b>{name}</b></p>"
    html = head + '<hr size="1" style="border-style:solid;">' + rows(attrs)
    html += '<hr size="1" style="border-style:solid;">' + rows(methods)
    lines = len(attrs) + len(methods) + (2 if stereotype else 1)
    h = 26 + lines * 16
    return d.node(html, x, y, w, h, "verticalAlign=top;align=left;overflow=fill;fontSize=11;html=1;whiteSpace=wrap;" + color)


def entity_class_diagram():
    d = Diagram("02-类图-实体")
    user = class_box(d, "User 用户", [
        "- id: Long", "- username: String", "- passwordHash: String", "- name: String",
        "- role: Role", "- suspendedUntil: LocalDateTime"],
        ["+ isAdmin(): boolean", "+ isSuspended(now): boolean"], 40, 300, 240, BLUE, "Entity")
    res = class_box(d, "Reservation 预约", [
        "- id: Long", "- startTime: LocalDateTime", "- endTime: LocalDateTime", "- people: int",
        "- status: ReservationStatus", "- createdAt: LocalDateTime", "- checkinAt: LocalDateTime",
        "- checkoutAt: LocalDateTime"],
        ["+ checkinOpen(min): LocalDateTime", "+ checkinDeadline(min): LocalDateTime"], 400, 300, 250, BLUE, "Entity")
    space = class_box(d, "Space 空间", [
        "- id: Long", "- name: String", "- campus: String", "- building: String", "- roomNo: String",
        "- capacity: int", "- hasProjector: boolean", "- allowDiscussion: boolean",
        "- openTime: String", "- closeTime: String", "- rules: String", "- checkinCode: String",
        "- active: boolean", "- deleted: boolean"],
        ["+ getLocation(): String"], 760, 280, 230, BLUE, "Entity")
    closure = class_box(d, "Closure 临时停用", [
        "- id: Long", "- startTime: LocalDateTime", "- endTime: LocalDateTime", "- reason: String",
        "- createdBy: String", "- createdAt: LocalDateTime"], [], 1100, 320, 220, BLUE, "Entity")
    notification = class_box(d, "Notification 通知", [
        "- id: Long", "- userId: Long", "- content: String", "- createdAt: LocalDateTime",
        "- read: boolean"], [], 40, 50, 240, BLUE, "Entity")
    penalty = class_box(d, "Penalty 违约记录", [
        "- id: Long", "- reason: String", "- points: int", "- createdAt: LocalDateTime",
        "- revoked: boolean", "- revokeNote: String"], [], 400, 50, 250, BLUE, "Entity")
    wait = class_box(d, "WaitlistEntry 候补", [
        "- id: Long", "- startTime: LocalDateTime", "- endTime: LocalDateTime", "- people: int",
        "- status: WaitlistStatus", "- joinedAt: LocalDateTime", "- offerUntil: LocalDateTime"], [], 400, 640, 250, BLUE, "Entity")
    class_box(d, "AuditLog 操作日志", [
        "- id: Long", "- actor: String", "- action: String", "- detail: String",
        "- createdAt: LocalDateTime"], [], 760, 50, 230, GREY, "Entity")
    class_box(d, "Setting 系统设置", ["- key: String", "- value: String"], [], 1100, 50, 220, GREY, "Entity")
    class_box(d, "ReservationStatus", [
        "CONFIRMED / IN_USE / COMPLETED", "CANCELLED / ADMIN_CANCELLED", "NO_SHOW"],
        ["+ isActive(): boolean"], 760, 640, 230, GREEN, "enumeration")
    class_box(d, "WaitlistStatus", [
        "WAITING / OFFERED / CONVERTED", "WITHDRAWN / EXPIRED"],
        ["+ isPending(): boolean"], 1100, 640, 220, GREEN, "enumeration")

    assoc = "endArrow=open;endSize=8;"
    for many, one in [(res, user), (res, space), (wait, user), (wait, space),
                      (penalty, user), (penalty, res), (closure, space), (notification, user)]:
        edge = d.link(many, one, style=assoc)
        d.link_label(edge, "*", -0.75)
        d.link_label(edge, "1", 0.75)
    d.save()


def service_class_diagram():
    d = Diagram("03-类图-服务")
    space = class_box(d, "SpaceService", [], [
        "+ search(start, end, people, ...): List", "+ listCampuses(): List",
        "+ save(admin, form, spaceId): Space", "+ toggleActive(admin, spaceId)",
        "+ delete(admin, spaceId)"], 40, 60, 260, BLUE, "Service")
    booking = class_box(d, "BookingService", [], [
        "+ create(userId, spaceId, start, end, p): Reservation",
        "+ cancel(userId, reservationId): int",
        "+ checkIn(userId, reservationId, code)",
        "+ checkOut(userId, reservationId)"], 370, 60, 310, BLUE, "Service")
    task = class_box(d, "TaskService", [], [
        "+ runDueTasks()", "- releaseNoShows()", "- finishEnded()"], 750, 60, 220, BLUE, "Service")
    closure = class_box(d, "ClosureService", [], [
        "+ preview(spaceId, start, end): List",
        "+ create(admin, spaceId, start, end, reason): int",
        "+ remove(admin, closureId)"], 1040, 60, 290, BLUE, "Service")
    rules = class_box(d, "RuleChecker", [], [
        "+ validateTime(start, end, now)", "+ validateSpaceFit(space, start, end, p)",
        "+ findClosure(spaceId, start, end): Optional",
        "+ roomIsOccupied(spaceId, start, end): boolean",
        "+ userHasConflict(userId, start, end): boolean",
        "+ quotaIsFull(userId, now): boolean"], 40, 330, 280, GREEN, "Component")
    wait = class_box(d, "WaitlistService", [], [
        "+ join(userId, spaceId, start, end, p): WaitlistEntry",
        "+ leave(userId, entryId)", "+ confirm(userId, entryId): Reservation",
        "+ allocate(spaceId)", "+ expireDue()"], 370, 330, 310, BLUE, "Service")
    credit = class_box(d, "CreditService", [], [
        "+ currentPoints(userId): int",
        "+ addPenalty(user, res, reason, pts)",
        "+ revokePenalty(admin, penaltyId, note)"], 750, 330, 260, BLUE, "Service")
    class_box(d, "AuthService", [], ["+ login(username, password): User"], 1040, 210, 290, BLUE, "Service")
    class_box(d, "AppClock", [], ["+ now(): LocalDateTime", "+ advance(minutes)", "+ reset()"], 1060, 320, 210, GREY, "Component")
    class_box(d, "BizException", ["- message: String"], [], 1060, 445, 210, ORANGE, "exception")
    d.node("说明：全部服务由 Spring 容器管理并通过构造器注入依赖（有向无环图，无循环依赖）。\n写操作标注 @Transactional，并通过 SpaceRepository.findByIdForUpdate 对目标空间加悲观写锁。",
           40, 525, 650, 56, "shape=note;size=12;align=left;spacingLeft=8;verticalAlign=middle;" + FONT + ORANGE)

    dep = "dashed=1;endArrow=open;endSize=8;"
    for src, dst in [(space, rules), (booking, rules), (booking, wait), (booking, credit),
                     (wait, rules), (credit, wait), (task, credit), (task, wait)]:
        d.link(src, dst, style=dep)
    d.save()


def sequence_diagram(name, lifelines, steps, spacing=195):
    d = Diagram(name)
    x_of = {key: 80 + i * spacing for i, (key, _) in enumerate(lifelines)}
    row_h, y = 42, 110
    frames, pending, drawn = [], [], []

    for step in steps:
        kind = step[0]
        if kind == "frame":
            pending.append({"kind": step[1], "guard": step[2], "y": y - 14, "dividers": []})
            y += 26
        elif kind == "else":
            pending[-1]["dividers"].append((y - 14, step[1]))
            y += 26
        elif kind == "end":
            frame = pending.pop()
            frame["bottom"] = y - 18
            frames.append(frame)
            y += 12
        else:
            drawn.append((step, y))
            y += row_h + (14 if kind == "self" else 0)
    bottom = y + 10

    for i, (key, label) in enumerate(lifelines):
        x = x_of[key]
        if i == 0:
            d.node(label, x - 18, 14, 36, 56, "shape=umlActor;verticalLabelPosition=bottom;verticalAlign=top;"
                                               "html=1;fontSize=12;" + BLUE)
        else:
            d.node(label, x - 75, 30, 150, 40, "rounded=0;fontStyle=1;" + FONT + BLUE)
        d.line(x, 92 if i == 0 else 70, x, bottom, style="dashed=1;endArrow=none;strokeColor=#6B7684;")

    left, right = min(x_of.values()) - 60, max(x_of.values()) + 90
    for frame in frames:
        d.node(frame["kind"], left, frame["y"], right - left, frame["bottom"] - frame["y"],
               "shape=umlFrame;width=44;height=20;fontSize=11;html=1;fillColor=#F5F6F8;strokeColor=#6B7684;")
        d.node(f"[{frame['guard']}]", left + 50, frame["y"], 420, 20,
               "text;align=left;verticalAlign=middle;fontSize=11;fontStyle=2;html=1;fontColor=#A8610B;")
        for dy, guard in frame["dividers"]:
            d.line(left, dy, right, dy, style="dashed=1;endArrow=none;strokeColor=#6B7684;")
            d.node(f"[{guard}]", left + 8, dy + 1, 420, 20,
                   "text;align=left;verticalAlign=middle;fontSize=11;fontStyle=2;html=1;fontColor=#A8610B;")

    for step, my in drawn:
        if step[0] == "self":
            x = x_of[step[1]]
            d.line(x, my, x, my + 22, style="endArrow=block;endSize=6;rounded=0;",
                   points=[(x + 36, my), (x + 36, my + 22)])
            d.node(step[2], x + 42, my - 2, 260, 26, "text;align=left;verticalAlign=middle;fontSize=11;html=1;")
        else:
            arrow = "endArrow=block;endSize=6;" if step[0] == "call" else "dashed=1;endArrow=open;endSize=7;"
            d.line(x_of[step[1]], my, x_of[step[2]], my, step[3],
                   style=arrow + "verticalAlign=bottom;labelBackgroundColor=none;")
    d.save()


def sequence_diagrams():
    sequence_diagram("04-顺序图-UC03创建预约", [
        ("u", "学生"), ("r", "StudentController"), ("b", "BookingService"), ("ru", "RuleChecker"), ("db", "Repository / DB"),
    ], [
        ("call", "u", "r", "POST /reserve（空间、时段、人数）"),
        ("call", "r", "b", "create(userId, spaceId, start, end, people)"),
        ("call", "b", "db", "findByIdForUpdate(spaceId)  悲观写锁"),
        ("call", "b", "ru", "validateSlot()  时段与人数合法？"),
        ("call", "b", "ru", "quotaIsFull() / userHasConflict()"),
        ("call", "ru", "db", "查询本人的有效预约与候补"),
        ("call", "b", "ru", "findClosure() / roomIsOccupied()"),
        ("call", "ru", "db", "查询该房间相交的停用、预约、占位"),
        ("frame", "alt", "全部检查通过"),
        ("call", "b", "db", "保存 Reservation（已确认）、通知、日志并提交"),
        ("ret", "b", "r", "reservation"),
        ("ret", "r", "u", "重定向 /me，提示“预约成功”"),
        ("else", "任一检查失败"),
        ("ret", "b", "r", "抛出 BizException，事务自动回滚并释放锁"),
        ("ret", "r", "u", "回到查询页，显示失败原因"),
        ("end",),
    ])

    sequence_diagram("05-顺序图-UC04取消预约与候补递补", [
        ("u", "学生"), ("r", "StudentController"), ("b", "BookingService"), ("c", "CreditService"),
        ("w", "WaitlistService"), ("db", "Repository / DB"),
    ], [
        ("call", "u", "r", "POST /reservations/{id}/cancel"),
        ("call", "r", "b", "cancel(userId, reservationId)"),
        ("call", "b", "db", "读取预约并 findByIdForUpdate(spaceId)"),
        ("self", "b", "校验：本人、CONFIRMED、未开始"),
        ("call", "b", "db", "状态改为 CANCELLED 并 flush"),
        ("frame", "opt", "距开始不足 2 小时"),
        ("call", "b", "c", "addPenalty(迟取消, 1 分)"),
        ("call", "c", "db", "新增 Penalty；近 30 天累计 ≥ 4 分则暂停资格"),
        ("end",),
        ("call", "b", "w", "allocate(spaceId)  候补递补"),
        ("call", "w", "db", "按 joinedAt 读取 WAITING 队列"),
        ("frame", "loop", "对每条候补"),
        ("self", "w", "资格合格且目标时段完全空闲？（确认期 10 分钟）"),
        ("call", "w", "db", "可满足：改为 OFFERED、flush 并通知"),
        ("end",),
        ("call", "b", "db", "事务提交（取消、记分、递补原子生效）"),
        ("ret", "b", "r", "本次违约分（0 或 1）"),
        ("ret", "r", "u", "提示取消结果"),
    ], spacing=205)

    sequence_diagram("06-顺序图-UC07确认候补机会", [
        ("u", "学生"), ("r", "StudentController"), ("w", "WaitlistService"), ("ru", "RuleChecker"), ("db", "Repository / DB"),
    ], [
        ("call", "u", "r", "POST /waitlist/{id}/confirm"),
        ("call", "r", "w", "confirm(userId, entryId)"),
        ("call", "w", "db", "读取候补并 findByIdForUpdate(spaceId)"),
        ("self", "w", "校验：本人、OFFERED、未过确认截止"),
        ("call", "w", "ru", "quotaIsFull() / userHasConflict(忽略自身)"),
        ("call", "ru", "db", "查询本人的有效预约与候补"),
        ("frame", "alt", "检查通过"),
        ("call", "w", "db", "新增 Reservation（CONFIRMED）；候补改 CONVERTED"),
        ("ret", "w", "r", "reservation"),
        ("ret", "r", "u", "提示“候补转正成功”"),
        ("else", "机会已过期或资格不满足"),
        ("ret", "w", "r", "抛出 BizException（原因）"),
        ("ret", "r", "u", "显示失败原因"),
        ("end",),
    ])

    sequence_diagram("07-顺序图-UC08预约签到", [
        ("u", "学生"), ("r", "StudentController"), ("b", "BookingService"), ("ck", "AppClock"), ("db", "Repository / DB"),
    ], [
        ("call", "u", "r", "POST /reservations/{id}/checkin（签到码）"),
        ("call", "r", "b", "checkIn(userId, reservationId, code)"),
        ("call", "b", "ck", "now()"),
        ("ret", "ck", "b", "系统当前时间"),
        ("call", "b", "db", "读取预约及其空间"),
        ("self", "b", "校验：本人、CONFIRMED、签到码匹配"),
        ("self", "b", "校验：开始前 10 分钟 ≤ 现在 ≤ 开始后 15 分钟"),
        ("frame", "alt", "校验通过"),
        ("call", "b", "db", "状态改为 IN_USE，记录 checkinAt 并提交"),
        ("ret", "r", "u", "提示“签到成功”"),
        ("else", "签到码错误或不在签到窗口"),
        ("ret", "b", "r", "抛出 BizException（原因）"),
        ("ret", "r", "u", "显示失败原因，预约状态不变"),
        ("end",),
    ])

    sequence_diagram("08-顺序图-UC10处理未签到", [
        ("u", "任意用户"), ("a", "AppInterceptor"), ("t", "TaskService"), ("c", "CreditService"),
        ("w", "WaitlistService"), ("db", "Repository / DB"),
    ], [
        ("call", "u", "a", "访问任意页面"),
        ("call", "a", "t", "runDueTasks()"),
        ("call", "t", "db", "查询 CONFIRMED 且已过签到截止的预约"),
        ("frame", "loop", "对每条未签到的预约"),
        ("call", "t", "db", "加空间悲观锁，状态改 NO_SHOW，通知本人"),
        ("call", "t", "c", "addPenalty(未签到, 2 分)"),
        ("call", "c", "db", "新增 Penalty；累计 ≥ 4 分则暂停资格 7 天"),
        ("call", "t", "w", "allocate(spaceId)  将释放时段递补给候补"),
        ("end",),
        ("self", "t", "finishEnded()  到点的 IN_USE 改为 COMPLETED"),
        ("call", "t", "w", "expireDue()  处理超时 OFFERED 并顺延"),
        ("call", "t", "db", "提交事务"),
        ("ret", "a", "u", "放行请求，页面展示最新状态"),
    ], spacing=205)

    sequence_diagram("09-顺序图-UC13设置临时停用", [
        ("u", "管理员"), ("r", "AdminController"), ("s", "ClosureService"), ("db", "Repository / DB"),
    ], [
        ("call", "u", "r", "填写空间、时段、原因，点击“预览影响”"),
        ("call", "r", "s", "preview(spaceId, start, end)"),
        ("call", "s", "db", "查询相交的有效预约"),
        ("ret", "r", "u", "展示将被取消的预约清单"),
        ("call", "u", "r", "点击“确认停用”"),
        ("call", "r", "s", "create(admin, spaceId, start, end, reason)"),
        ("call", "s", "db", "findByIdForUpdate(spaceId) 并保存 Closure"),
        ("call", "s", "db", "锁内重查相交的有效预约与候补"),
        ("frame", "loop", "对每个受影响的预约 / 候补"),
        ("call", "s", "db", "预约改 ADMIN_CANCELLED（不扣分）；候补改 EXPIRED；通知本人"),
        ("end",),
        ("call", "s", "db", "写操作日志并提交事务"),
        ("ret", "s", "r", "被取消的预约数量"),
        ("ret", "r", "u", "提示“停用已生效，共取消 N 个预约”"),
    ], spacing=250)


def state_diagrams():
    state = "rounded=1;arcSize=40;" + FONT
    start = "ellipse;fillColor=#1F2A37;strokeColor=#1F2A37;"
    arrow = "endArrow=block;endSize=6;labelBackgroundColor=#FFFFFF;"

    d = Diagram("10-状态图-预约")
    s0 = d.node("", -40, 150, 20, 20, start)
    confirmed = d.node("CONFIRMED\n已确认", 160, 135, 120, 48, state + BLUE)
    in_use = d.node("IN_USE\n使用中", 500, 135, 120, 48, state + GREEN)
    completed = d.node("COMPLETED\n已完成", 810, 135, 120, 48, state + GREY)
    cancelled = d.node("CANCELLED\n已取消", 20, 330, 120, 48, state + GREY)
    no_show = d.node("NO_SHOW\n未签到释放", 400, 330, 120, 48, state + ORANGE)
    admin_cancel = d.node("ADMIN_CANCELLED\n管理员取消", 500, -35, 145, 48, state + ORANGE)
    d.link(s0, confirmed, "创建预约\n或候补转正", arrow)
    d.link(confirmed, in_use, "签到\n[签到窗口内且签到码正确]", arrow)
    d.link(in_use, completed, "提前签退\n或到达结束时间", arrow)
    d.link(confirmed, cancelled, "学生取消 [开始之前]\n不足 2 小时记 1 分", arrow)
    d.link(confirmed, no_show, "超过签到截止\n记 2 分", arrow)
    d.link(confirmed, admin_cancel, "临时停用（不记分）", arrow)
    d.link(in_use, admin_cancel, "临时停用", arrow)
    d.save()

    d = Diagram("11-状态图-候补")
    s0 = d.node("", -20, 150, 20, 20, start)
    waiting = d.node("WAITING\n排队中", 120, 135, 120, 48, state + BLUE)
    offered = d.node("OFFERED\n待确认（占房 10 分钟）", 490, 132, 155, 54, state + ORANGE)
    converted = d.node("CONVERTED\n已转正", 860, 135, 120, 48, state + GREEN)
    withdrawn = d.node("WITHDRAWN\n已退出", 320, -40, 120, 48, state + GREY)
    expired = d.node("EXPIRED\n已失效", 320, 350, 120, 48, state + GREY)
    d.link(s0, waiting, "加入候补", arrow)
    d.link(waiting, offered, "房间释放且轮到本人\n[距开始 ≥ 10 分钟]", arrow)
    d.link(offered, converted, "确认机会\n[截止时间之前]", arrow)
    d.link(waiting, withdrawn, "主动退出", arrow)
    d.link(offered, withdrawn, "主动退出", arrow)
    d.link(waiting, expired, "时段已开始 / 资格暂停\n/ 空间停用", arrow)
    d.link(offered, expired, "超时未确认 / 空间停用", arrow)
    d.save()


def architecture_diagram():
    d = Diagram("12-系统架构图")
    layer = "rounded=0;verticalAlign=top;align=left;spacingLeft=10;spacingTop=4;fontStyle=1;fontSize=13;html=1;"
    box = "rounded=1;" + FONT
    arrow = "endArrow=block;endSize=6;labelBackgroundColor=#FFFFFF;"

    browser = d.node("浏览器（学生 / 管理员）\nHTML 页面 + CSS（Thymeleaf 服务端渲染）", 300, 10, 360, 50, box + GREY)
    l1 = d.node("控制层 web（Spring MVC）：拦截器鉴权与惰性清理、参数绑定、视图渲染", 40, 110, 880, 115, layer + BLUE)
    l2 = d.node("服务层 service：全部业务规则、@Transactional 事务边界与行级悲观锁编排", 40, 275, 880, 200, layer + GREEN)
    l3 = d.node("持久层 repository + 领域层 domain（Spring Data JPA / Hibernate）", 40, 525, 880, 115, layer + ORANGE)
    database = d.node("H2 关系型数据库（PostgreSQL 兼容模式）\ndata/yanwei.mv.db · 支持 SELECT FOR UPDATE", 280, 690, 400, 54,
                      "shape=cylinder3;boundedLbl=1;size=10;" + FONT + GREY)

    for i, text in enumerate(["AuthController\n登录 / 退出", "StudentController\n查询、预约、候补、签到、个人中心",
                              "AdminController\n空间、停用、违约、日志、演示时钟", "AppInterceptor & Advice\n惰性清理、权限拦截、全局模型"]):
        d.node(text, 60 + i * 215, 152, 195, 56, box + "fillColor=#FFFFFF;strokeColor=#1D5C8F;")
    names = ["AuthService", "SpaceService", "BookingService", "WaitlistService",
             "CreditService", "ClosureService", "TaskService", "RuleChecker（规则检查）"]
    for i, text in enumerate(names):
        d.node(text, 60 + (i % 4) * 215, 315 + (i // 4) * 62, 195, 44, box + "fillColor=#FFFFFF;strokeColor=#1F7A4D;")
    d.node("基础设施 config/exception：BookingProperties（强类型配置）、AppClock（可调时钟）、PasswordUtil、BizException",
           60, 442, 840, 24, "text;html=1;fontSize=11;align=left;verticalAlign=middle;")
    for i, text in enumerate(["User / Role", "Space（悲观锁粒度）", "Reservation / Status", "WaitlistEntry / Status",
                              "Penalty", "Closure", "Notification", "AuditLog / Setting"]):
        d.node(text, 60 + (i % 4) * 215, 562 + (i // 4) * 36, 195, 28, box + "fillColor=#FFFFFF;strokeColor=#A8610B;")

    d.link(browser, l1, "HTTP 请求 / 响应", arrow)
    d.link(l1, l2, "调用 Service；捕获 BizException 展示提示", arrow)
    d.link(l2, l3, "调用 JpaRepository（含 @Lock 悲观写锁）", arrow)
    d.link(l3, database, "JDBC / SQL", arrow)
    d.save()


def extra_engineering_diagrams():
    box = "rounded=1;" + FONT
    arrow = "endArrow=block;endSize=6;labelBackgroundColor=#FFFFFF;"
    dash = "dashed=1;endArrow=open;endSize=7;labelBackgroundColor=#FFFFFF;"

    # 13. 核心业务闭环流程图（需求规约）
    d = Diagram("13-核心业务闭环流程图")
    q = d.node("1. 条件查询空间\n（UC-02）", 40, 140, 150, 56, box + BLUE)
    bk = d.node("2. 创建预约\n（UC-03 · 自动确认）", 260, 60, 170, 56, box + GREEN)
    wl = d.node("加入候补队列\n（UC-05 · 按入队排序）", 260, 220, 170, 56, box + ORANGE)
    ci = d.node("3. 门口签到码签到\n（UC-08 · 前10~后15分）", 510, 60, 180, 56, box + GREEN)
    co = d.node("4. 提前签退 / 到点结束\n（UC-09 / UC-11）", 770, 60, 175, 56, box + GREY)
    ns = d.node("取消 / 未签到释放\n（UC-04 / UC-10）", 510, 220, 180, 56, box + ORANGE)
    cr = d.node("违约记分与暂停\n（迟取消1分 / 未签2分\n30天满4分暂停7天）", 770, 220, 175, 72, box + "fillColor=#FDECEC;strokeColor=#B42318;")
    cl = d.node("管理员临时停用\n（UC-13 · 取消预约不扣分）", 510, 340, 210, 52, box + GREY)
    rv = d.node("管理员撤销误记违约\n（UC-14 · 重算资格）", 770, 340, 175, 52, box + BLUE)

    d.link(q, bk, "可预约", arrow)
    d.link(q, wl, "已被占用\n(距开始≥10分)", arrow)
    d.link(bk, ci, "按时到场", arrow)
    d.link(ci, co, "正常使用", arrow)
    d.link(bk, ns, "主动取消 / 超时未签", arrow)
    d.link(ns, cr, "触发记分", arrow)
    d.link(ns, wl, "同事务递补\n(10分钟确认期)", arrow)
    d.link(wl, bk, "确认转正\n(UC-07)", dash)
    d.link(cl, ns, "停用清理占用", dash)
    d.link(rv, cr, "撤销并恢复", dash)
    d.save()

    # 14. 并发悲观锁对比图（设计模型）
    d = Diagram("14-并发悲观锁对比图")
    d.node("场景 A：10 名学生同时抢订同一间房（研讨室 A · 14:00~16:00）", 40, 20, 860, 30,
           "rounded=0;fontStyle=1;align=left;spacingLeft=10;" + FONT + BLUE)
    t1 = d.node("线程 1（学生 1）", 50, 75, 130, 38, box + GREEN)
    t2 = d.node("线程 2..10（学生 2..10）", 50, 150, 155, 38, box + ORANGE)
    lock = d.node("数据库行级悲观写锁\nSELECT * FROM spaces\nWHERE id = A FOR UPDATE", 260, 95, 220, 68, box + BLUE)
    ok = d.node("查空闲 → 通过 → 写入预约\n事务提交并释放行锁\n（严格 1 人成功）", 550, 65, 290, 58, box + GREEN)
    rej = d.node("阻塞等待锁释放 → 重新查空闲\n发现已被占用 → 抛 BizException\n（其余 9 人安全拒绝，无重复预约）", 550, 145, 290, 58, box + "fillColor=#FDECEC;strokeColor=#B42318;")
    d.link(t1, lock, "先获得行锁", arrow)
    d.link(t2, lock, "排队等待", dash)
    d.link(lock, ok, "执行", arrow)
    d.link(lock, rej, "锁释放后进入", arrow)

    d.node("场景 B：不同房间并发预约（细粒度锁优势：相比单进程全局锁不互堵）", 40, 240, 860, 30,
           "rounded=0;fontStyle=1;align=left;spacingLeft=10;" + FONT + GREEN)
    ra = d.node("线程 A 预约研讨室 A", 50, 295, 160, 38, box + BLUE)
    la = d.node("锁定 spaces.id = A", 280, 295, 180, 38, box + BLUE)
    da = d.node("并行提交成功", 550, 295, 160, 38, box + GREEN)
    rb = d.node("线程 B 预约研讨室 B", 50, 355, 160, 38, box + BLUE)
    lb = d.node("锁定 spaces.id = B", 280, 355, 180, 38, box + BLUE)
    db_ = d.node("并行提交成功（互不阻塞）", 550, 355, 200, 38, box + GREEN)
    d.link(ra, la, "", arrow)
    d.link(la, da, "", arrow)
    d.link(rb, lb, "", arrow)
    d.link(lb, db_, "", arrow)
    d.save()

    # 15. 请求处理链路图（设计模型 + 代码精读指南）
    d = Diagram("15-请求处理链路图")
    n1 = d.node("1. 浏览器\n发起 HTTP 请求", 30, 80, 130, 56, box + GREY)
    n2 = d.node("2. AppInterceptor\n① 惰性清理到期任务\n② 加载 Session 用户\n③ 拦截未登录与越权", 200, 62, 175, 92, box + BLUE)
    n3 = d.node("3. Controller\n解析表单参数\n调用 Service\n捕获 BizException", 415, 62, 160, 92, box + BLUE)
    n4 = d.node("4. Service\n@Transactional 事务\nfindByIdForUpdate 加锁\nRuleChecker 规则校验", 615, 62, 185, 92, box + GREEN)
    n5 = d.node("5. Repository / H2\n执行 SQL 读写\n提交或回滚事务", 840, 62, 150, 92, box + ORANGE)
    n6 = d.node("6. GlobalModelAdvice + Thymeleaf\n注入系统时间 / 未读通知数 → 渲染中文 HTML 或重定向", 260, 210, 520, 52, box + GREY)
    d.link(n1, n2, "请求进入", arrow)
    d.link(n2, n3, "放行", arrow)
    d.link(n3, n4, "业务调用", arrow)
    d.link(n4, n5, "持久化", arrow)
    d.link(n3, n6, "返回视图名 / Redirect", arrow)
    d.link(n6, n1, "HTML 响应", dash)
    d.save()

    # 16. 测试分层与验证体系图（测试报告）
    d = Diagram("16-测试分层与验证体系图")
    l1 = d.node("L4 · Web 端到端测试（MockMvc）\nConcurrencyAndWebTest + WebControllerFlowTest：覆盖登录、越权拦截、学生与管理端全量表单流、演示时钟",
                80, 30, 760, 58, box + BLUE)
    l2 = d.node("L3 · 多线程并发压测（ExecutorService + CountDownLatch）\n10 线程同一瞬间抢订研讨室 A，验证数据库悲观锁严格保证 1 人成功、9 人冲突",
                80, 115, 760, 58, box + ORANGE)
    l3 = d.node("L2 · 跨服务状态联动集成测试（SpringBootTest）\nWaitlistServiceTest + CreditClosureSpaceTest：递补、超时顺延、满 4 分暂停与撤销、临时停用",
                80, 200, 760, 58, box + GREEN)
    l4 = d.node("L1 · 核心业务规则与边界值测试（AppClock.fixAt）\nBookingServiceTest：半点粒度、7 天上限、恰好 2 小时免费/晚 1 秒迟取消、签到窗口闭区间",
                80, 285, 760, 58, box + GREEN)
    base = d.node("测试基础设施：BaseIntegrationTest（每用例重置 H2 内存库 + 固定时钟）  |  JaCoCo 0.8.12（自动采集行与分支覆盖率）",
                  80, 370, 760, 44, box + GREY)
    d.link(l1, base, "", "endArrow=none;strokeColor=#CBD5E1;")
    d.save()

    # 17. JaCoCo 覆盖率统计图（测试报告）
    d = Diagram("17-JaCoCo覆盖率统计图")
    d.node("JaCoCo 自动化测试行覆盖率统计（22/22 测试通过 · 总行覆盖率 92.0%）", 40, 15, 760, 34,
           "rounded=0;fontStyle=1;fontSize=13;align=center;" + FONT + BLUE)
    bars = [
        ("com.yanwei.domain.enums", 100.0, "40 / 40", GREEN),
        ("com.yanwei.exception", 100.0, "2 / 2", GREEN),
        ("com.yanwei.service（核心业务）", 93.8, "495 / 528", GREEN),
        ("com.yanwei.config", 92.5, "123 / 133", BLUE),
        ("com.yanwei.domain.entity", 91.6, "174 / 190", BLUE),
        ("com.yanwei.web（控制器与拦截器）", 88.2, "240 / 272", BLUE),
        ("总计（含启动入口）", 92.0, "1075 / 1168", ORANGE),
    ]
    max_w = 420
    for i, (label, pct, detail, color) in enumerate(bars):
        y = 70 + i * 44
        d.node(label, 40, y, 240, 30, "text;align=right;verticalAlign=middle;fontSize=12;html=1;fontStyle=1;")
        d.node("", 295, y + 3, max_w, 24, "rounded=1;fillColor=#F1F5F9;strokeColor=#CBD5E1;")
        bw = int(max_w * pct / 100.0)
        d.node(f"{pct:.1f}%", 295, y + 3, bw, 24,
               "rounded=1;fontSize=11;fontStyle=1;fontColor=#1F2A37;html=1;" + color)
        d.node(detail + " 行", 725, y, 90, 30, "text;align=left;verticalAlign=middle;fontSize=11;html=1;fontColor=#475569;")
    d.save()

    # 18. 人机协作分工与演进图（人机协作开发经验报告）
    d = Diagram("18-人机协作分工与演进图")
    s1 = d.node("阶段一：需求启发与建模\n（V1.0 · 19 用例）\n人：选题、提示策略设计、定稿\nAI：追问边界、反例校验、起草", 30, 40, 245, 110, box + GREY)
    s2 = d.node("阶段二：范围收敛与原型验证\n（V2.0 原型 · 17 用例）\n人：提出降复杂度与可解释约束\nAI：Flask 快速原型与规则验证", 335, 40, 245, 110, box + ORANGE)
    s3 = d.node("阶段三：Java 工程化重构\n（V2.0-Java · 最终交付）\n人：定 Java 栈、隔离环境、审阅\nAI：Spring Boot/JPA 编码、压测、文档", 640, 40, 260, 110, box + GREEN)
    d.link(s1, s2, "收敛范围", arrow)
    d.link(s2, s3, "工程升级", arrow)

    human = d.node("人的核心职责（决策与把关）\n• 明确目标、范围与“不要什么”\n• 决策架构取舍（如行级悲观锁、免 Vue）\n• 逐项核验测试、覆盖率与文档一致性", 30, 195, 415, 100, box + BLUE)
    ai = d.node("AI 的核心职责（执行与同步）\n• 在隔离环境内完成分层编码与中文注释\n• 编写边界、并发与 MockMvc 自动化测试\n• 同步维护 18 张 UML/示意图与 4 份报告", 485, 195, 415, 100, box + GREEN)
    d.link(human, ai, "约束与评审意见", arrow)
    d.link(ai, human, "可运行代码与实测证据", dash)
    d.save()


if __name__ == "__main__":
    use_case_diagram()
    entity_class_diagram()
    service_class_diagram()
    sequence_diagrams()
    state_diagrams()
    architecture_diagram()
    extra_engineering_diagrams()
