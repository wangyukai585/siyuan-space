"""自动启动思源Space服务并用 Playwright 拍摄全套界面截图（docs/screenshots/*.png）。

用法：python3 scripts/take_screenshots.py
"""

import subprocess
import time
import urllib.request
from datetime import datetime, timedelta
from pathlib import Path

from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "screenshots"
BASE = "http://127.0.0.1:5050"


def wait_server(timeout=45):
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            with urllib.request.urlopen(BASE + "/login", timeout=2) as r:
                if r.status == 200:
                    return
        except Exception:
            time.sleep(0.5)
    raise RuntimeError("思源Space 启动超时")


def login(page, username, password):
    page.goto(BASE + "/logout")
    page.fill('input[name="username"]', username)
    page.fill('input[name="password"]', password)
    page.click('button[type="submit"], form button.btn')
    page.wait_for_load_state("networkidle")


def shoot(page, filename, full_page=False):
    OUT.mkdir(parents=True, exist_ok=True)
    page.screenshot(path=str(OUT / filename), full_page=full_page)
    print("已截图", filename)


def main():
    # 先打包可执行 jar，再带 --reset 启动，确保数据完全干净
    subprocess.run(
        ["conda", "run", "-n", "siyuan-space", "mvn", "-q", "package", "-DskipTests"],
        cwd=ROOT, check=True,
    )
    jar = next((ROOT / "target").glob("siyuan-space-*.jar"))
    proc = subprocess.Popen(
        ["conda", "run", "--no-capture-output", "-n", "siyuan-space",
         "java", "-jar", str(jar), "--reset"],
        cwd=ROOT, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
    )
    try:
        wait_server()
        # 选明天 14:00~16:00，保证任何时刻运行都在合法预约窗口内
        tomorrow = (datetime.now() + timedelta(days=1)).strftime("%Y-%m-%d")

        with sync_playwright() as p:
            browser = p.chromium.launch()
            ctx = browser.new_context(viewport={"width": 1280, "height": 820}, device_scale_factor=2)
            page = ctx.new_page()
            # 自动接受 confirm 弹窗
            page.on("dialog", lambda d: d.accept())

            # 01 登录页
            page.goto(BASE + "/login")
            shoot(page, "01-登录.png")

            # stu1 登录并预约研讨室 A（明天 14:00~16:00）
            login(page, "stu1", "123456")
            page.goto(f"{BASE}/?date={tomorrow}&start=14:00&end=16:00&people=2")
            page.locator("tr", has_text="研讨室 A").locator("button", has_text="预约").click()
            page.wait_for_load_state("networkidle")
            shoot(page, "03-个人中心-预约成功.png")

            # 管理员登录：给研讨室 B 设临时停用（明天 14:00~16:00），这样查询时能同时展示三种状态！
            login(page, "admin", "admin123")
            page.goto(BASE + "/admin/closures")
            room_b_val = page.locator('select[name="spaceId"] option', has_text="研讨室 B").get_attribute("value")
            page.select_option('select[name="spaceId"]', room_b_val)
            page.fill('input[name="date"]', tomorrow)
            page.select_option('select[name="start"]', "14:00")
            page.select_option('select[name="end"]', "16:00")
            page.fill('input[name="reason"]', "投影仪故障维修")
            page.click('button[value="confirm"]')
            page.wait_for_load_state("networkidle")

            # 10 管理端-空间管理
            page.goto(BASE + "/admin/spaces")
            shoot(page, "10-管理端-空间管理.png")

            # 11 管理端-停用影响预览（预览研讨室 A 明天 13:00~17:00，会显示 stu1 的预约）
            page.goto(BASE + "/admin/closures")
            room_a_val = page.locator('select[name="spaceId"] option', has_text="研讨室 A").get_attribute("value")
            page.select_option('select[name="spaceId"]', room_a_val)
            page.fill('input[name="date"]', tomorrow)
            page.select_option('select[name="start"]', "13:00")
            page.select_option('select[name="end"]', "17:00")
            page.fill('input[name="reason"]', "电路例行检修")
            page.click('button[value="preview"]')
            page.wait_for_load_state("networkidle")
            shoot(page, "11-管理端-停用影响预览.png")

            # 02 查询空间-三种状态（stu2 查询明天 14:00~16:00：研讨室 A 可候补、研讨室 B 不可用、其余可预约）
            login(page, "stu2", "123456")
            page.goto(f"{BASE}/?date={tomorrow}&start=14:00&end=16:00&people=2")
            shoot(page, "02-查询空间-三种状态.png")

            # 04 候补排队中（stu2 加入研讨室 A 候补）
            page.locator("tr", has_text="研讨室 A").locator("button", has_text="加入候补").click()
            page.wait_for_load_state("networkidle")
            shoot(page, "04-个人中心-候补排队中.png")

            # stu1 取消预约 → stu2 变为候补待确认
            login(page, "stu1", "123456")
            page.goto(BASE + "/me")
            page.locator("button", has_text="取消").first.click()
            page.wait_for_load_state("networkidle")

            # 05 候补待确认
            login(page, "stu2", "123456")
            page.goto(BASE + "/me")
            shoot(page, "05-个人中心-候补待确认.png")

            # stu2 确认机会转正，再让 stu3 订静音自习室 1 用于演示未签到记分
            page.locator("button", has_text="确认机会").first.click()
            page.wait_for_load_state("networkidle")

            login(page, "stu3", "123456")
            page.goto(f"{BASE}/?date={tomorrow}&start=14:00&end=16:00&people=2")
            page.locator("tr", has_text="静音自习室 1").locator("button", has_text="预约").click()
            page.wait_for_load_state("networkidle")

            # 09 管理端-预约总览（查看明天）
            login(page, "admin", "admin123")
            page.goto(f"{BASE}/admin/reservations?date={tomorrow}")
            shoot(page, "09-管理端-预约总览.png")

            # 管理员拨快时钟至明天 14:00（进入签到窗口）
            target_checkin = datetime.strptime(f"{tomorrow} 14:00", "%Y-%m-%d %H:%M")
            delta_min = max(1, int((target_checkin - datetime.now()).total_seconds() // 60) + 1)
            page.fill('.clockbar input[name="minutes"]', str(delta_min))
            page.click('.clockbar button[value="advance"]')
            page.wait_for_load_state("networkidle")

            # 06 签到窗口 & 07 使用中（stu2 签到研讨室 A，签到码 100001）
            login(page, "stu2", "123456")
            page.goto(BASE + "/me")
            shoot(page, "06-个人中心-签到窗口.png")

            page.fill('input[name="code"]', "100001")
            page.locator("button", has_text="签到").first.click()
            page.wait_for_load_state("networkidle")
            shoot(page, "07-个人中心-使用中.png")

            # 管理员再拨快 20 分钟（超过 14:15，stu3 的静音自习室 1 未签到释放并记 2 分）
            login(page, "admin", "admin123")
            page.fill('.clockbar input[name="minutes"]', "20")
            page.click('.clockbar button[value="advance"]')
            page.wait_for_load_state("networkidle")

            # 12 管理端-违约处理 & 13 操作日志
            page.goto(BASE + "/admin/penalties")
            shoot(page, "12-管理端-违约处理.png")
            page.goto(BASE + "/admin/logs")
            shoot(page, "13-管理端-操作日志.png")

            # 08 个人中心-未签到记分（stu3 查看）
            login(page, "stu3", "123456")
            page.goto(BASE + "/me")
            shoot(page, "08-个人中心-未签到记分.png", full_page=True)

            # 管理员恢复真实时间
            login(page, "admin", "admin123")
            page.click('.clockbar button[value="reset"]')
            page.wait_for_load_state("networkidle")

            # 14 手机端-查询空间（390x844）
            mobile_ctx = browser.new_context(viewport={"width": 390, "height": 844}, device_scale_factor=2)
            mpage = mobile_ctx.new_page()
            login(mpage, "stu1", "123456")
            mpage.goto(f"{BASE}/?date={tomorrow}&start=14:00&end=16:00&people=2")
            shoot(mpage, "14-手机端-查询空间.png")

            browser.close()
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=5)
        except subprocess.TimeoutExpired:
            proc.kill()
        print("全部 14 张思源Space 界面截图已更新完成。")


if __name__ == "__main__":
    main()
