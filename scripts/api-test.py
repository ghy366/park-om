#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
第三阶段接口自动化测试
覆盖：登录认证、JWT 校验、RBAC 鉴权、数据范围、用户管理全流程
运行：python scripts/api-test.py
依赖：仅 Python 标准库 + 已启动的后端服务
"""
import base64
import hashlib
import hmac
import io
import json
import os
import sys
import time
import urllib.error
import urllib.request

BASE = os.environ.get("API_BASE", "http://localhost:8080/api")
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LOCAL_YML = os.path.join(ROOT, "backend", "src", "main", "resources", "application-local.yml")

results = []
seq = 0


def call(method, path, body=None, token=None, timeout=15):
    url = BASE + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    req.add_header("User-Agent", "ParkOmApiTest/1.0 (Apifox-equivalent)")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8")
            return resp.status, (json.loads(raw) if raw else {})
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        try:
            return e.code, json.loads(raw) if raw else {}
        except json.JSONDecodeError:
            return e.code, {"raw": raw}


def check(name, expect, actual, detail=""):
    global seq
    seq += 1
    ok = expect == actual
    results.append((seq, name, str(expect), str(actual), "PASS" if ok else "FAIL", detail))
    return ok


def read_secret():
    with io.open(LOCAL_YML, encoding="utf-8") as f:
        for line in f:
            s = line.strip()
            if s.startswith("secret:"):
                return s.split(":", 1)[1].strip()
    raise SystemExit("未在 application-local.yml 中找到 JWT 密钥")


def b64(raw):
    return base64.urlsafe_b64encode(raw).rstrip(b"=")


def craft_token(secret, user_id=1, username="admin", iat_offset=-7200, exp_offset=-3600, jti="forged"):
    header = b64(b'{"alg":"HS512"}')
    now = int(time.time())
    payload = b64(json.dumps({
        "jti": jti, "sub": str(user_id), "username": username,
        "iat": now + iat_offset, "exp": now + exp_offset,
    }, separators=(",", ":")).encode())
    signing_input = header + b"." + payload
    sig = hmac.new(secret.encode(), signing_input, hashlib.sha512).digest()
    return (signing_input + b"." + b64(sig)).decode()


def main():
    secret = read_secret()
    suffix = time.strftime("%H%M%S")
    temp_username = "apitest" + suffix

    # ---------- 1. 正确账号登录 ----------
    status, res = call("POST", "/auth/login", {"username": "admin", "password": "123456"})
    admin_token = (res.get("data") or {}).get("token", "")
    check("1. 正确账号登录（admin/123456）", "200/200", f"{status}/{res.get('code')}",
          "返回 token、角色、权限、菜单" if admin_token else res.get("message", ""))

    # ---------- 2. 错误密码 ----------
    status, res = call("POST", "/auth/login", {"username": "admin", "password": "wrong-password"})
    check("2. 错误密码无法登录", "401/1001", f"{status}/{res.get('code')}", res.get("message", ""))

    # ---------- 3. 禁用账号 ----------
    status, res = call("POST", "/auth/login", {"username": "user3", "password": "123456"})
    check("3. 禁用账号无法登录（user3）", "403/1002", f"{status}/{res.get('code')}", res.get("message", ""))

    # ---------- 4. Token 访问受保护接口 ----------
    status, res = call("GET", "/auth/info", token=admin_token)
    info = res.get("data") or {}
    perms = ((info.get("userInfo") or {}).get("permissions") or [])
    menus = info.get("menus") or []
    check("4. Token 访问受保护接口", "200/200", f"{status}/{res.get('code')}",
          f"权限 {len(perms)} 项，一级菜单 {len(menus)} 个")

    # 4.1 无 Token
    status, res = call("GET", "/auth/info")
    check("4.1 无 Token 访问受保护接口", "401/401", f"{status}/{res.get('code')}", res.get("message", ""))

    # ---------- 5. 过期 Token ----------
    expired = craft_token(secret, exp_offset=-3600)
    status, res = call("GET", "/auth/info", token=expired)
    check("5. 过期 Token 无法访问", "401/401", f"{status}/{res.get('code')}", res.get("message", ""))

    # 5.1 伪造签名
    forged = craft_token(secret.replace(secret[-4:], "0000"), exp_offset=3600)
    status, res = call("GET", "/auth/info", token=forged)
    check("5.1 伪造签名 Token 无法访问", "401/1003", f"{status}/{res.get('code')}", res.get("message", ""))

    # ---------- 6. 普通用户访问管理员接口 ----------
    status, res = call("POST", "/auth/login", {"username": "user", "password": "123456"})
    user_token = (res.get("data") or {}).get("token", "")
    status, res = call("GET", "/system/users?page=1&size=10", token=user_token)
    check("6. 普通用户无法访问管理员接口", "403/403", f"{status}/{res.get('code')}", res.get("message", ""))

    # ---------- 7. 工程师越权访问他人工单 ----------
    status, res = call("GET", "/orders/page?page=1&size=100", token=admin_token)
    orders = (res.get("data") or {}).get("records") or []
    other_order = next((o for o in orders if o.get("engineerId") not in (None, 3)), None)
    own_order = next((o for o in orders if o.get("engineerId") == 3), None)

    status, res = call("POST", "/auth/login", {"username": "engineer", "password": "123456"})
    engineer_token = (res.get("data") or {}).get("token", "")
    engineer_id = ((res.get("data") or {}).get("userInfo") or {}).get("id")

    if other_order:
        status, res = call("GET", f"/orders/{other_order['id']}", token=engineer_token)
        check(f"7. 工程师访问他人（engineerId={other_order.get('engineerId')}）工单",
              "403/403", f"{status}/{res.get('code')}", res.get("message", ""))
        status, res = call("GET", f"/orders/{other_order['id']}", token=admin_token)
        check("7.1 管理员可访问同一工单", "200/200", f"{status}/{res.get('code')}", "")
    else:
        check("7. 工程师访问他人工单", "403/403", "无数据", "跳过：未找到他人负责的工单")

    if own_order:
        status, res = call("GET", f"/orders/{own_order['id']}", token=engineer_token)
        check(f"7.2 工程师访问本人（engineerId={engineer_id}）工单", "200/200",
              f"{status}/{res.get('code')}", "")

    status, res = call("GET", "/orders/page?page=1&size=100", token=engineer_token)
    eng_orders = (res.get("data") or {}).get("records") or []
    all_own = all(o.get("engineerId") == engineer_id for o in eng_orders)
    check("7.3 工程师工单列表仅含本人负责数据", "True", str(all_own),
          f"共 {len(eng_orders)} 条")

    # ---------- 8. 管理员访问授权接口 ----------
    status, res = call("GET", "/system/users?page=1&size=5", token=admin_token)
    total = (res.get("data") or {}).get("total")
    check("8. 管理员访问用户管理接口", "200/200", f"{status}/{res.get('code')}", f"用户总数 {total}")

    # ---------- 9. 用户管理全流程 + 改密后登录 ----------
    status, res = call("POST", "/system/users", {
        "username": temp_username, "password": "123456", "realName": "接口测试账号",
        "phone": "13900000001", "email": temp_username + "@park.com",
        "deptName": "测试部", "status": 1, "roleIds": [4],
    }, token=admin_token)
    temp_id = res.get("data")
    check("9.1 新增用户", "200/200", f"{status}/{res.get('code')}", f"新用户ID={temp_id}")

    status, res = call("GET", f"/system/users?page=1&size=10&keyword={temp_username}", token=admin_token)
    found = (res.get("data") or {}).get("records") or []
    check("9.2 用户分页搜索", "200/200", f"{status}/{res.get('code')}",
          f"命中 {len(found)} 条，角色={found[0]['roles'][0]['roleName'] if found else '-'}")

    status, res = call("POST", "/auth/login", {"username": temp_username, "password": "123456"})
    temp_token = (res.get("data") or {}).get("token", "")
    check("9.3 新用户默认密码登录", "200/200", f"{status}/{res.get('code')}", "")

    status, res = call("PUT", "/auth/password", {"oldPassword": "123456", "newPassword": "newpass123"},
                       token=temp_token)
    check("9.4 修改密码", "200/200", f"{status}/{res.get('code')}", res.get("message", ""))

    status, res = call("GET", "/auth/info", token=temp_token)
    check("9.5 改密后旧 Token 立即失效", "401/1003", f"{status}/{res.get('code')}", res.get("message", ""))

    status, res = call("POST", "/auth/login", {"username": temp_username, "password": "newpass123"})
    check("9.6 新密码可以登录", "200/200", f"{status}/{res.get('code')}", "")

    status, res = call("POST", "/auth/login", {"username": temp_username, "password": "123456"})
    check("9.7 旧密码无法登录", "401/1001", f"{status}/{res.get('code')}", res.get("message", ""))

    status, res = call("PUT", f"/system/users/{temp_id}/status", {"status": 0}, token=admin_token)
    check("9.8 禁用用户", "200/200", f"{status}/{res.get('code')}", res.get("message", ""))
    status, res = call("POST", "/auth/login", {"username": temp_username, "password": "newpass123"})
    check("9.9 被禁用后无法登录", "403/1002", f"{status}/{res.get('code')}", res.get("message", ""))

    status, res = call("PUT", f"/system/users/{temp_id}/status", {"status": 1}, token=admin_token)
    status, res = call("PUT", f"/system/users/{temp_id}/password", {}, token=admin_token)
    check("9.10 重置密码为 123456", "200/200", f"{status}/{res.get('code')}", res.get("message", ""))
    status, res = call("POST", "/auth/login", {"username": temp_username, "password": "123456"})
    check("9.11 重置后可用默认密码登录", "200/200", f"{status}/{res.get('code')}", "")

    status, res = call("PUT", f"/system/users/{temp_id}/roles", {"roleIds": [3]}, token=admin_token)
    check("9.12 分配角色（改为运维工程师）", "200/200", f"{status}/{res.get('code')}", "")
    status, res = call("GET", f"/system/users/{temp_id}", token=admin_token)
    role_code = ((res.get("data") or {}).get("roles") or [{}])[0].get("roleCode")
    check("9.13 角色变更已生效", "ENGINEER", role_code, "")

    # ---------- 10. 登出后 Token 失效 ----------
    status, res = call("POST", "/auth/login", {"username": "manager", "password": "123456"})
    manager_token = (res.get("data") or {}).get("token", "")
    status, res = call("GET", "/orders/page?page=1&size=1", token=manager_token)
    before = res.get("code")
    status, res = call("POST", "/auth/logout", token=manager_token)
    logout_code = f"{status}/{res.get('code')}"
    last_status, res = call("GET", "/orders/page?page=1&size=1", token=manager_token)
    check("10. 登出后 Token 立即失效", "200/200/200/401",
          f"{before}/{logout_code}/{last_status}", res.get("message", ""))

    # ---------- 11. 管理员权限边界 ----------
    status, res = call("GET", "/system/users/1", token=admin_token)
    admin_self = res.get("data") or {}
    check("11. 接口不返回密码字段", "True", str("password" not in admin_self), "")

    status, res = call("DELETE", "/system/users/1", token=admin_token)
    check("12. 内置管理员不可删除", "2001", str(res.get("code")), res.get("message", ""))

    status, res = call("DELETE", f"/system/users/{temp_id}", token=admin_token)
    check("13. 删除测试用户（逻辑删除）", "200/200", f"{status}/{res.get('code')}", "")

    # ---------- 输出 ----------
    print()
    print("=" * 118)
    print(f"{'#':<4}{'用例':<44}{'预期':<16}{'实际':<16}{'结果':<8}备注")
    print("-" * 118)
    for no, name, expect, actual, verdict, detail in results:
        print(f"{no:<4}{name:<44}{expect:<16}{actual:<16}{verdict:<8}{detail[:40]}")
    print("=" * 118)
    passed = sum(1 for r in results if r[4] == "PASS")
    print(f"合计 {len(results)} 项，通过 {passed} 项，失败 {len(results) - passed} 项")
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
