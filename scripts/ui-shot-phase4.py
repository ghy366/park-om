#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
第四阶段界面验证脚本：
登录后截图园区资源树（园区/楼宇/楼层/机房/设备）、设备列表、新增设备弹窗、
设备详情各标签页，以及园区管理员/运维工程师的权限差异。

运行前需启动前端(5273)与后端(8080)
用法：python scripts/ui-shot-phase4.py
"""
import base64
import json
import os
import subprocess
import time
import urllib.request

import websocket

CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
PORT = 9224
BASE = "http://localhost:5273"
OUT_DIR = r"E:\buyyd数据缓存\park-om-shots"
PROFILE_DIR = r"E:\buyyd数据缓存\chrome-profile-parkom-p4"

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


def nav(ws, path, wait=2.6):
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


def login(ws, username, password):
    cdp_call(ws, "Storage.clearDataForOrigin", origin=BASE, storageTypes="all")
    cdp_call(ws, "Page.navigate", url=f"{BASE}/login")
    wait_for(ws, "!!document.querySelector('.login-btn')", timeout=15)
    action = evaluate(ws, FILL_JS % (username, password))
    wait_for(ws, "location.pathname !== '/login'", timeout=15)
    time.sleep(1.2)
    return action, evaluate(ws, "location.pathname")


def click_tree(ws, text):
    js = """
    (() => {
      const nodes = Array.from(document.querySelectorAll('.el-tree-node__content'));
      const hit = nodes.find(n => n.textContent.includes('%s'));
      if (!hit) return 'not-found';
      hit.click();
      return 'ok';
    })()
    """ % text
    r = evaluate(ws, js)
    time.sleep(1.4)
    return r


def click_tab(ws, text):
    js = """
    (() => {
      const tabs = Array.from(document.querySelectorAll('.el-tabs__item'));
      const hit = tabs.find(t => t.textContent.includes('%s'));
      if (!hit) return 'not-found';
      hit.click();
      return 'ok';
    })()
    """ % text
    r = evaluate(ws, js)
    time.sleep(1.0)
    return r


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

    # ---------------- 管理员 ----------------
    print("[admin] 登录")
    action, path = login(ws, "admin", "123456")
    print(f"  action={action} landing={path}")

    nav(ws, "/park/resource", 3.2)
    wait_for(ws, "!!document.querySelector('.el-tree-node__content')", timeout=15)
    shot(ws, "04-park-park")

    print("  选择楼宇节点:", click_tree(ws, "研发楼A栋"))
    shot(ws, "04-park-building")

    print("  选择楼层节点:", click_tree(ws, "A栋2层"))
    shot(ws, "04-park-floor")

    print("  选择机房节点:", click_tree(ws, "A栋2层机房"))
    shot(ws, "04-park-room")

    print("  选择设备节点:", click_tree(ws, "A栋2层接入交换机"))
    shot(ws, "04-park-device")

    nav(ws, "/device/list", 3.0)
    wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
    shot(ws, "04-device-list")

    evaluate(ws, "Array.from(document.querySelectorAll('.page-title .el-button')).find(b=>b.textContent.includes('新增设备'))?.click()")
    time.sleep(1.2)
    shot(ws, "04-device-create-dialog")
    evaluate(ws, "document.querySelector('.el-dialog__headerbtn')?.click()")
    time.sleep(0.6)

    nav(ws, "/device/detail/1", 3.0)
    wait_for(ws, "!!document.querySelector('.el-tabs__item')", timeout=15)
    shot(ws, "04-device-detail-base")
    print("  切换到运行状态:", click_tab(ws, "运行状态"))
    shot(ws, "04-device-detail-status")
    print("  切换到关联工单:", click_tab(ws, "关联工单"))
    shot(ws, "04-device-detail-orders")
    print("  切换到故障记录:", click_tab(ws, "故障记录"))
    shot(ws, "04-device-detail-alarms")

    # ---------------- 园区管理员 ----------------
    print("[manager] 登录")
    login(ws, "manager", "123456")
    nav(ws, "/park/resource", 3.0)
    wait_for(ws, "!!document.querySelector('.el-tree-node__content')", timeout=15)
    shot(ws, "04-manager-park")
    menus = evaluate(ws, "Array.from(document.querySelectorAll('.sidebar .el-menu-item, .sidebar .el-sub-menu__title')).map(e=>e.textContent.trim()).filter(Boolean)")
    print("  菜单:", menus)

    # ---------------- 运维工程师 ----------------
    print("[engineer] 登录")
    login(ws, "engineer", "123456")
    nav(ws, "/device/list", 3.0)
    wait_for(ws, "!!document.querySelector('.el-table__row')", timeout=15)
    shot(ws, "04-engineer-device-list")
    has_add = evaluate(ws, "Array.from(document.querySelectorAll('.page-title .el-button')).some(b=>b.textContent.includes('新增设备'))")
    print("  是否显示新增设备按钮:", has_add)
    nav(ws, "/device/detail/1", 6.5)
    shot(ws, "04-engineer-device-detail")
    has_status_btn = evaluate(ws, "Array.from(document.querySelectorAll('.page-title .el-button')).some(b=>b.textContent.includes('变更状态'))")
    print("  是否显示变更状态按钮:", has_status_btn)

    # ---------------- 普通用户 ----------------
    print("[user] 登录")
    login(ws, "user", "123456")
    menus = evaluate(ws, "Array.from(document.querySelectorAll('.sidebar .el-menu-item, .sidebar .el-sub-menu__title')).map(e=>e.textContent.trim()).filter(Boolean)")
    print("  菜单:", menus)
    shot(ws, "04-user-dashboard")

    ws.close()
    try:
        chrome_proc.terminate()
        chrome_proc.wait(timeout=8)
    except Exception:
        chrome_proc.kill()
    print("done")


if __name__ == "__main__":
    main()
