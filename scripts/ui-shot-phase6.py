#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
第六阶段界面验证脚本：告警中心 + 通知中心 17 类截图
覆盖：告警总览、告警列表、紧急告警详情、确认/关闭/转工单弹窗、规则管理、
      消息中心、顶栏铃铛、WebSocket 实时推送、四角色权限差异、越权拦截。

运行前需启动前端(5273)与后端(8080)，并已生成第六阶段演示 MOCK 数据。
用法：python scripts/ui-shot-phase6.py
说明：只打开弹窗不提交；仅「实时推送」演示会人工上报 1 条告警用于产生通知。
"""
import base64
import json
import os
import subprocess
import time
import urllib.request

import websocket

CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
PORT = 9228
BASE = "http://localhost:5273"
API = "http://localhost:8080/api"
OUT_DIR = r"E:\基于 Spring Boot 的智慧园区网络运维工单系统\docs\screenshots"
PROFILE_DIR = r"E:\buyyd数据缓存\chrome-profile-parkom-p6"

os.makedirs(OUT_DIR, exist_ok=True)
_counter = {"id": 0}


def cdp_call(ws, method, **params):
    _counter["id"] += 1
    msg_id = _counter["id"]
    ws.send(json.dumps({"id": msg_id, "method": method, "params": params}))
    while True:
        data = json.loads(ws.recv())
        if data.get("id") == msg_id:
            if "error" in data:
                raise RuntimeError(f"{method} -> {data['error']}")
            return data.get("result", {})


def evaluate(ws, expression, await_promise=False):
    r = cdp_call(ws, "Runtime.evaluate", expression=expression, returnByValue=True,
                 awaitPromise=await_promise)
    return r.get("result", {}).get("value")


def shot(ws, name):
    data = cdp_call(ws, "Page.captureScreenshot", format="png", captureBeyondViewport=False)
    path = os.path.join(OUT_DIR, f"{name}.png")
    with open(path, "wb") as f:
        f.write(base64.b64decode(data["data"]))
    print(f"  saved {name}.png")


def wait_for(ws, expr, timeout=15, interval=0.3):
    for _ in range(int(timeout / interval)):
        try:
            if evaluate(ws, expr):
                return True
        except Exception:
            pass
        time.sleep(interval)
    return False


def nav(ws, path, wait=3.2):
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
  document.querySelector('.login-btn').click();
  return 'clicked';
})()
"""


def login(ws, username, password="123456"):
    cdp_call(ws, "Storage.clearDataForOrigin", origin=BASE, storageTypes="all")
    cdp_call(ws, "Page.navigate", url=f"{BASE}/login")
    wait_for(ws, "!!document.querySelector('.login-btn')", timeout=15)
    evaluate(ws, FILL_JS % (username, password))
    wait_for(ws, "location.pathname !== '/login'", timeout=15)
    time.sleep(2.0)
    return evaluate(ws, "location.pathname")


def click_text(ws, selector, text, wait=1.5):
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
    time.sleep(0.7)


def menus(ws):
    return evaluate(ws, "Array.from(document.querySelectorAll('.sidebar .el-menu-item, .sidebar .el-sub-menu__title')).map(e=>e.textContent.trim()).filter(Boolean)")


def api_call(method, path, body=None, token=None):
    req = urllib.request.Request(API + path,
        data=json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None,
        method=method)
    req.add_header("Content-Type", "application/json; charset=UTF-8")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode("utf-8"))


def main():
    chrome = subprocess.Popen([
        CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars",
        "--no-first-run", "--no-default-browser-check",
        f"--remote-debugging-port={PORT}", f"--user-data-dir={PROFILE_DIR}",
        "--window-size=1600,1100", "about:blank",
    ], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(3.5)
    req = urllib.request.Request(f"http://127.0.0.1:{PORT}/json/new?about:blank", method="PUT")
    with urllib.request.urlopen(req, timeout=10) as resp:
        tab = json.loads(resp.read().decode())
    ws = websocket.create_connection(tab["webSocketDebuggerUrl"], timeout=40, suppress_origin=True)
    cdp_call(ws, "Page.enable")
    cdp_call(ws, "Runtime.enable")
    cdp_call(ws, "Emulation.setDeviceMetricsOverride", width=1600, height=1100,
             deviceScaleFactor=1, mobile=False)

    try:
        print("[admin] 登录")
        print("  landing =", login(ws, "admin"))
        print("  菜单 =", menus(ws))

        nav(ws, "/alarm/overview", 4.5)
        wait_for(ws, "!!document.querySelector('.stat-card')", timeout=15)
        shot(ws, "p6-01-告警总览")

        nav(ws, "/alarm/list", 3.4)
        wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
        shot(ws, "p6-02-告警列表")

        nav(ws, "/alarm/detail/40", 3.8)
        wait_for(ws, "!!document.querySelector('.hero')", timeout=15)
        shot(ws, "p6-03-紧急告警详情")

        # 从未关联工单的告警打开转工单弹窗（不提交）
        nav(ws, "/alarm/detail/41", 3.4)
        wait_for(ws, "!!document.querySelector('.title-actions')", timeout=15)
        print("  转工单弹窗:", click_text(ws, '.title-actions .el-button', "创建维修工单", 2.0))
        shot(ws, "p6-08-告警转工单弹窗")
        close_dialog(ws)

        # 确认 / 关闭弹窗（在列表页打开，不提交）
        nav(ws, "/alarm/list", 3.0)
        wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
        print("  确认弹窗:", click_text(ws, '.el-table__row .el-button', "确认", 1.8))
        shot(ws, "p6-04-告警确认弹窗")
        close_dialog(ws)
        print("  关闭弹窗:", click_text(ws, '.el-table__row .el-button', "关闭", 1.8))
        shot(ws, "p6-05-告警关闭弹窗")
        close_dialog(ws)

        nav(ws, "/alarm/rules", 3.2)
        wait_for(ws, "!!document.querySelector('.monitor-card')", timeout=15)
        shot(ws, "p6-06-告警规则管理")
        print("  新增规则弹窗:", click_text(ws, '.page-title .el-button', "新增规则", 1.8))
        shot(ws, "p6-07-新增规则弹窗")
        close_dialog(ws)

        # 告警关联工单详情（第五阶段工单页面，展示来源告警信息）
        nav(ws, "/order/detail/78", 3.4)
        wait_for(ws, "!!document.querySelector('.title-actions') || !!document.querySelector('.el-timeline')", timeout=15)
        shot(ws, "p6-09-告警关联工单详情")

        # 消息中心 + WebSocket 实时推送
        nav(ws, "/notification/center", 3.6)
        wait_for(ws, "!!document.querySelector('.notice-item')", timeout=15)
        ws_state = evaluate(ws, "document.querySelector('.ws-badge')?.textContent.trim() || 'unknown'")
        print("  WebSocket 状态:", ws_state)
        shot(ws, "p6-10-消息通知中心")

        token = api_call("POST", "/auth/login", {"username": "admin", "password": "123456"})["data"]["token"]
        api_call("POST", "/alarms/manual", {"deviceId": 26, "alarmType": 8, "alarmLevel": 2,
                 "alarmTitle": "P6演示-WebSocket 实时推送验证", "alarmContent": "截图时实时推送的一条通知（人工上报）"}, token)
        time.sleep(2.2)
        shot(ws, "p6-12-WebSocket实时消息推送")

        # 顶栏铃铛（返回告警总览再展开 popover）
        nav(ws, "/alarm/overview", 3.0)
        evaluate(ws, "document.querySelector('.notice-wrap')?.click()")
        time.sleep(1.6)
        shot(ws, "p6-11-顶栏通知铃铛")
        evaluate(ws, "document.body.click()")
        time.sleep(0.5)

        # ---------------- 四角色权限差异 ----------------
        for role, label, path, wait in [
            ("admin", "p6-13-ADMIN角色权限", "/alarm/list", 2.8),
            ("manager", "p6-14-MANAGER角色权限", "/alarm/rules", 3.0),
            ("engineer", "p6-15-ENGINEER角色权限", "/alarm/list", 2.8),
            ("user", "p6-16-USER角色权限", "/notification/center", 3.0),
        ]:
            print(f"[{role}] 登录")
            landing = login(ws, role)
            print("  landing =", landing, "菜单 =", menus(ws))
            if path:
                nav(ws, path, wait)
            shot(ws, label)

        # 工程师越权访问他人告警：详情页给明确提示（USER 会被路由守卫挡到 403 页）
        print("[engineer] 越权验证登录")
        login(ws, "engineer")
        nav(ws, "/alarm/detail/40", 3.2)
        shot(ws, "p6-17-工程师越权拦截")
    finally:
        ws.close()
        chrome.terminate()
    print("done")


if __name__ == "__main__":
    main()
