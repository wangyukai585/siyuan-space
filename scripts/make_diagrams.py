"""生成思源Space 设计文档中的 11 张标准 UML 图（draw.io 格式），并导出为 PNG。

图中的类名、方法名、枚举名与源码严格一致。
生成的 .drawio 文件可用 draw.io 桌面版打开继续手工调整。

用法：python3 scripts/make_diagrams.py
输出：docs/diagrams/01~11*.drawio 和同名 *.png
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
    d.node("思源Space · 校园学习空间预约与候补系统", 200, 20, 640, 800,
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

    left, right = min(x_of.values()) - 60, max(x_of.values()) + 125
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
        ("self", "w", "资格合格且时段空闲？（确认期 10 分钟）"),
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
        ("ret", "b", "r", "签到成功"),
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


if __name__ == "__main__":
    use_case_diagram()
    entity_class_diagram()
    service_class_diagram()
    sequence_diagrams()
    state_diagrams()
