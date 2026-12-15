#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
基于 Chrome DevTools Protocol 的界面验证脚本：
四种角色真实登录，截图侧边栏菜单差异、用户管理页、个人中心与 403 页面

运行前需先启动前端(5273)与后端(8080)
用法：python scripts/ui-shot.py
"""
import base64
import json
import os
import subprocess
import time
import urllib.request

import websocket

CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
PORT = 9223
BASE = "http://localhost:5273"
OUT_DIR = r"E:\buyyd数据缓存\park-om-shots"
PROFILE_DIR = r"E:\buyyd数据缓存\chrome-profile-parkom"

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
    return path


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
    # 等待登录表单渲染完成（首次访问需等待 Vite 按需编译）
    for _ in range(40):
        time.sleep(0.25)
        if evaluate(ws, "!!document.querySelector('.login-btn')"):
            break
    r = evaluate(ws, FILL_JS % (username, password))
    time.sleep(3.0)
    path = evaluate(ws, "location.pathname")
    return r, path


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
    ws = websocket.create_connection(tab["webSocketDebuggerUrl"], timeout=30,
                                     suppress_origin=True)
    cdp_call(ws, "Page.enable")
    cdp_call(ws, "Runtime.enable")
    cdp_call(ws, "Emulation.setDeviceMetricsOverride", width=1600, height=900,
             deviceScaleFactor=1, mobile=False)

    roles = [
        ("admin", "123456", "03-admin"),
        ("manager", "123456", "04-manager"),
        ("engineer", "123456", "05-engineer"),
        ("user", "123456", "06-user"),
    ]

    for username, password, tag in roles:
        print(f"[{username}] 登录")
        action, path = login(ws, username, password)
        print(f"  action={action} landing={path}")
        time.sleep(0.6)
        shot(ws, f"{tag}-dashboard")

        menus = evaluate(ws, "Array.from(document.querySelectorAll('.sidebar .el-menu-item, .sidebar .el-sub-menu__title')).map(e=>e.textContent.trim()).filter(Boolean)")
        print(f"  菜单: {menus}")

        if username == "admin":
            cdp_call(ws, "Page.navigate", url=f"{BASE}/system/user")
            time.sleep(2.2)
            shot(ws, "07-admin-user-list")
            evaluate(ws, "Array.from(document.querySelectorAll('.page-title .el-button')).find(b=>b.textContent.includes('新增用户'))?.click()")
            time.sleep(1.0)
            shot(ws, "07b-user-dialog")
            evaluate(ws, "document.querySelector('.el-dialog__headerbtn')?.click()")
            time.sleep(0.5)
            cdp_call(ws, "Page.navigate", url=f"{BASE}/profile")
            time.sleep(1.8)
            shot(ws, "08-profile")
        if username == "user":
            cdp_call(ws, "Page.navigate", url=f"{BASE}/system/user")
            time.sleep(2.2)
            print(f"  普通用户访问 /system/user 落地: {evaluate(ws, 'location.pathname')}")
            shot(ws, "09-user-forbidden")

    # 登录页
    cdp_call(ws, "Storage.clearDataForOrigin", origin=BASE, storageTypes="all")
    cdp_call(ws, "Page.navigate", url=f"{BASE}/login")
    time.sleep(2.0)
    shot(ws, "02-login-new")

    ws.close()

    # 只关闭本脚本启动的无头浏览器进程，不影响用户自己的 Chrome
    try:
        chrome_proc.terminate()
        chrome_proc.wait(timeout=8)
    except Exception:
        chrome_proc.kill()
    print("done")


if __name__ == "__main__":
    main()
