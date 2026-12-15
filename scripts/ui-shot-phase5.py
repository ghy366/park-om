#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
第五阶段界面验证脚本：工单中心 12 类页面/弹窗截图
覆盖：工单总览、工单列表、报修页、工单详情（含流转时间轴）、审核弹窗、派单弹窗、
      审核派单页、工程师工作台、维修处理弹窗、退回弹窗、验收弹窗、评价弹窗、角色差异。

运行前需启动前端(5273)与后端(8080)
用法：python scripts/ui-shot-phase5.py
说明：只打开弹窗并截图，不提交，避免改动演示数据。
"""
import base64
import json
import os
import subprocess
import time
import urllib.request

import websocket

CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
PORT = 9225
BASE = "http://localhost:5273"
OUT_DIR = r"E:\基于 Spring Boot 的智慧园区网络运维工单系统\docs\screenshots"
PROFILE_DIR = r"E:\buyyd数据缓存\chrome-profile-parkom-p5"

os.makedirs(OUT_DIR, exist_ok=True)

_counter = {"id": 0}


def cdp_call(ws, method, **params):
    _counter["id"] += 1
    msg_id = _counter["id"]
    ws.send(json.dumps({"id": msg_id, "method": method, "params": params}))
    while True:
        raw = ws.recv()
        data = json.loads(raw)
        if data.get("id") == msg_id:
            if "error" in data:
                raise RuntimeError(f"{method} -> {data['error']}")
            return data.get("result", {})


def evaluate(ws, expression, await_promise=False):
    result = cdp_call(ws, "Runtime.evaluate", expression=expression, returnByValue=True,
                      awaitPromise=await_promise)
    return result.get("result", {}).get("value")


def shot(ws, name):
    data = cdp_call(ws, "Page.captureScreenshot", format="png", captureBeyondViewport=False)
    path = os.path.join(OUT_DIR, f"{name}.png")
    with open(path, "wb") as f:
        f.write(base64.b64decode(data["data"]))
    print(f"  saved {name}.png")


def wait_for(ws, expr, timeout=12, interval=0.3):
    for _ in range(int(timeout / interval)):
        try:
            if evaluate(ws, expr):
                return True
        except Exception:
            pass
        time.sleep(interval)
    return False


def nav(ws, path, wait=3.0):
    cdp_call(ws, "Page.navigate", url=f"{BASE}{path}")
    time.sleep(wait)


FILL_JS = """
(() => {
  const inputs = document.querySelectorAll('.el-input__inner');
  if (inputs.length < 2) return 'no-form';
  const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
  const fill = (el, v) => {
    setter.call(el, v);
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
  };
  fill(inputs[0], '%s');
  fill(inputs[1], '%s');
  const btn = document.querySelector('.login-btn');
  if (!btn) return 'no-button';
  btn.click();
  return 'clicked';
})()
"""


def login(ws, username, password="123456"):
    cdp_call(ws, "Storage.clearDataForOrigin", origin=BASE, storageTypes="all")
    cdp_call(ws, "Page.navigate", url=f"{BASE}/login")
    wait_for(ws, "!!document.querySelector('.login-btn')", timeout=15)
    evaluate(ws, FILL_JS % (username, password))
    wait_for(ws, "location.pathname !== '/login'", timeout=15)
    time.sleep(1.6)
    return evaluate(ws, "location.pathname")


def click_text(ws, selector, text, wait=1.4):
    js = """
    (() => {
      const nodes = Array.from(document.querySelectorAll('%s'));
      const hit = nodes.find(n => n.textContent.trim().includes('%s'));
      if (!hit) return 'not-found';
      hit.click();
      return 'ok';
    })()
    """ % (selector, text)
    r = evaluate(ws, js)
    time.sleep(wait)
    return r


def close_dialog(ws):
    evaluate(ws, "document.querySelector('.el-dialog__headerbtn')?.click()")
    time.sleep(0.8)


def menus(ws):
    return evaluate(ws, "Array.from(document.querySelectorAll('.sidebar .el-menu-item, .sidebar .el-sub-menu__title')).map(e=>e.textContent.trim()).filter(Boolean)")


def main():
    chrome_proc = subprocess.Popen([
        CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars",
        "--no-first-run", "--no-default-browser-check",
        f"--remote-debugging-port={PORT}", f"--user-data-dir={PROFILE_DIR}",
        "--window-size=1600,900", "about:blank",
    ], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(3.5)

    req = urllib.request.Request(f"http://127.0.0.1:{PORT}/json/new?about:blank", method="PUT")
    with urllib.request.urlopen(req, timeout=10) as resp:
        tab = json.loads(resp.read().decode())
    ws = websocket.create_connection(tab["webSocketDebuggerUrl"], timeout=40, suppress_origin=True)
    cdp_call(ws, "Page.enable")
    cdp_call(ws, "Runtime.enable")
    cdp_call(ws, "Emulation.setDeviceMetricsOverride", width=1600, height=900,
             deviceScaleFactor=1, mobile=False)
    cdp_call(ws, "Emulation.setDeviceMetricsOverride", width=1600, height=900,
             deviceScaleFactor=1, mobile=False)

    # ---------------- 管理员：总览 / 列表 / 详情 ----------------
    print("[admin] 登录")
    print("  landing =", login(ws, "admin"))
    print("  菜单 =", menus(ws))

    nav(ws, "/order/dashboard", 3.6)
    wait_for(ws, "!!document.querySelector('.stat-card, .stat-item, .el-card')", timeout=15)
    shot(ws, "p5-01-工单总览")

    nav(ws, "/order/list", 3.2)
    wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
    shot(ws, "p5-02-工单列表")

    nav(ws, "/order/detail/24", 3.6)
    wait_for(ws, "!!document.querySelector('.el-timeline')", timeout=15)
    shot(ws, "p5-03-工单详情-完整流程")

    # ---------------- 园区管理员：审核 / 派单 ----------------
    print("[manager] 登录")
    print("  landing =", login(ws, "manager"))
    print("  菜单 =", menus(ws))

    nav(ws, "/order/review", 3.4)
    wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
    shot(ws, "p5-04-审核派单-待审核")

    print("  打开审核弹窗:", click_text(ws, '.el-table__row .el-button', "审核", 1.6))
    shot(ws, "p5-05-审核弹窗")
    close_dialog(ws)

    print("  切换到待派单:", click_text(ws, '.el-tabs__item', "待派单", 2.0))
    shot(ws, "p5-06-审核派单-待派单")
    print("  打开派单弹窗:", click_text(ws, '.el-table__row .el-button', "派单", 2.2))
    # 展开工程师下拉，展示「等级 + 实时待处理单数」
    evaluate(ws, "document.querySelector('.el-dialog .el-select__wrapper')?.click()")
    time.sleep(1.6)
    shot(ws, "p5-07-派单弹窗-工程师工作量")
    # 选中第一位工程师，展示专长/负责区域/评分与优先级按钮
    print("  选择工程师:", click_text(ws, '.el-select-dropdown__item', "李明", 1.2))
    shot(ws, "p5-08-派单弹窗-已选工程师")
    close_dialog(ws)

    nav(ws, "/order/detail/5", 3.2)
    wait_for(ws, "!!document.querySelector('.title-actions')", timeout=15)
    print("  详情页派单按钮:", click_text(ws, '.title-actions .el-button', "派单", 2.2))
    shot(ws, "p5-09-详情页派单弹窗")
    close_dialog(ws)

    # ---------------- 运维工程师：工作台 / 维修 / 退回 ----------------
    print("[engineer] 登录")
    print("  landing =", login(ws, "engineer"))
    print("  菜单 =", menus(ws))

    nav(ws, "/order/workbench", 3.4)
    wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
    shot(ws, "p5-10-工程师工作台")

    nav(ws, "/order/detail/11", 3.2)
    wait_for(ws, "!!document.querySelector('.title-actions')", timeout=15)
    print("  打开维修处理弹窗:", click_text(ws, '.title-actions .el-button', "提交维修结果", 2.0))
    shot(ws, "p5-11-维修处理弹窗")
    close_dialog(ws)

    nav(ws, "/order/detail/8", 3.2)
    wait_for(ws, "!!document.querySelector('.title-actions')", timeout=15)
    print("  打开退回弹窗:", click_text(ws, '.title-actions .el-button', "退回", 1.8))
    shot(ws, "p5-12-工程师退回弹窗")
    close_dialog(ws)

    # ---------------- 普通用户：报修 / 验收 / 评价 ----------------
    print("[user] 登录")
    print("  landing =", login(ws, "user"))
    print("  菜单 =", menus(ws))
    shot(ws, "p5-13-普通用户-角色菜单差异")

    nav(ws, "/order/create", 3.2)
    wait_for(ws, "!!document.querySelector('.el-form')", timeout=15)
    shot(ws, "p5-14-提交报修页")

    nav(ws, "/order/mine", 3.0)
    wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
    shot(ws, "p5-15-我的工单")

    nav(ws, "/order/detail/16", 3.2)
    wait_for(ws, "!!document.querySelector('.title-actions')", timeout=15)
    print("  打开验收弹窗:", click_text(ws, '.title-actions .el-button', "验收", 1.8))
    shot(ws, "p5-16-验收弹窗")
    close_dialog(ws)

    nav(ws, "/order/detail/30", 3.2)
    wait_for(ws, "!!document.querySelector('.title-actions')", timeout=15)
    print("  打开评价弹窗:", click_text(ws, '.title-actions .el-button', "评价", 1.8))
    shot(ws, "p5-17-评价弹窗-星级")
    close_dialog(ws)

    # ---------------- 越权提示 ----------------
    # 工单 2 的报修人是 user2，普通用户 user 打开应被数据范围拦截（后端 403）
    cdp_call(ws, "Page.navigate", url=f"{BASE}/order/detail/2")
    time.sleep(1.9)
    shot(ws, "p5-18-数据范围越权拦截")

    nav(ws, "/403", 2.2)
    shot(ws, "p5-19-统一无权限页")

    ws.close()
    try:
        chrome_proc.terminate()
        chrome_proc.wait(timeout=8)
    except Exception:
        chrome_proc.kill()
    print("done")


if __name__ == "__main__":
    main()
