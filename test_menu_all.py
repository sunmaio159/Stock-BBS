#!/usr/bin/env python3
"""自动化遍历 Stock-BBS 所有菜单并截图"""
import time, json, os
from playwright.sync_api import sync_playwright

BASE = "http://localhost:5173"
OUT = r"F:\codeX\Stock-BBS\test_screenshots"
os.makedirs(OUT, exist_ok=True)

MENU_ITEMS = [
    "监控总览", "股票池", "行情总览", "任务中心", "指标排行",
    "数据质量", "平台地基", "系统运维", "选股器", "投研中心",
    "增强中心", "Agent 分析", "股票画像", "采集看板",
    "情感分析", "告警中心", "系统设置"
]

with sync_playwright() as p:
    browser = p.chromium.launch(headless=False, args=["--disable-blink-features=AutomationControlled"])
    ctx = browser.new_context(viewport={"width": 1440, "height": 900})
    page = ctx.new_page()
    page.goto(BASE, timeout=30000)
    page.wait_for_load_state("networkidle", timeout=15000)
    time.sleep(1)
    page.screenshot(path=os.path.join(OUT, "01_登录页.png"))

    # 登录
    page.fill('input[placeholder="用户名"]', "admin")
    page.fill('input[placeholder="密码"]', "admin123")
    page.click('button:has-text("登录")')
    time.sleep(3)
    page.screenshot(path=os.path.join(OUT, "02_登录后主页.png"))

    results = []
    for i, name in enumerate(MENU_ITEMS, 3):
        try:
            # 点击菜单（通过文本精确匹配）
            menu = page.locator(f'.ant-menu-item, [class*="menu"]').filter(has_text=name).first
            if menu.count() == 0:
                # 尝试更宽泛的选择器
                menu = page.get_by_text(name, exact=True).first
            menu.click()
            time.sleep(1.5)
            fname = f"{i:02d}_{name}.png"
            page.screenshot(path=os.path.join(OUT, fname))
            # 检查页面标题或内容
            title = page.title()
            body_text = page.inner_text("body")[:80].replace("\n", " ")
            results.append({"menu": name, "status": "OK", "title": title, "preview": body_text})
            print(f"✅ {name} → {title}")
        except Exception as e:
            fname = f"{i:02d}_{name}_ERROR.png"
            page.screenshot(path=os.path.join(OUT, fname))
            results.append({"menu": name, "status": f"ERROR: {e}"})
            print(f"❌ {name} → {e}")

    with open(os.path.join(OUT, "test_report.json"), "w", encoding="utf-8") as f:
        json.dump(results, f, ensure_ascii=False, indent=2)

    print(f"\n截图保存在: {OUT}")
    print(f"报告: {os.path.join(OUT, 'test_report.json')}")
    # 保持浏览器打开一会儿方便查看
    time.sleep(5)
    browser.close()
