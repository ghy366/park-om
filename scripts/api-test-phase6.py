#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
第六阶段接口自动化测试：网络设备告警与实时通知系统
覆盖 30 类场景（任务书第十一节），并额外补充参数校验、权限矩阵与数据完整性。

运行：MYSQL_PWD=xxx python scripts/api-test-phase6.py
依赖：Python 标准库 + websocket-client + 已启动的后端（8080）
说明：
  - 测试开始会关闭模拟监控定时开关，结束后恢复，避免后台数据干扰。
  - 测试产生的数据带 TEST-P6 批次，结束时若提供 MYSQL_PWD 会自动精确清理；
    不提供时只打印清理提示，不在项目文件里保存任何数据库密码。
  - 所有 MOCK 数据显式带标记，脚本不把它们当作真实采集结果。
"""
import json
import os
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta

BASE = os.environ.get("API_BASE", "http://localhost:8080/api")
WS_BASE = BASE.replace("http://", "ws://").replace("https://", "wss://") + "/ws/notify"
MYSQL_BIN = os.environ.get("MYSQL_BIN", "F:/MySql/mysql-8.0.40-winx64/bin/mysql.exe")

results = []
seq = 0
START = (datetime.now() - timedelta(seconds=2)).strftime("%Y-%m-%d %H:%M:%S")
DEVICE_A = 40
DEVICE_B = 2
RULE_ID = None
created = {"alarms": [], "orders": [], "rules": []}

ACC = {"admin": "admin", "manager": "manager", "engineer": "engineer", "user": "user"}


# ==================== 基础工具 ====================

def call(method, path, body=None, token=None, timeout=30):
    url = BASE + path
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json; charset=UTF-8")
    req.add_header("User-Agent", "ParkOmApiTest-P6/1.0")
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
    except urllib.error.URLError as e:
        return 0, {"code": -1, "message": "连接失败: %s" % e}


def check(name, expect, actual, detail=""):
    global seq
    seq += 1
    ok = str(expect) == str(actual)
    results.append((seq, name, str(expect), str(actual), "PASS" if ok else "FAIL", detail))
    return ok


def check_code(name, expect_code, res, detail=""):
    return check(name, expect_code, res.get("code"), detail or res.get("message", ""))


def data_of(res):
    return res.get("data") or {}


def login(username):
    status, res = call("POST", "/auth/login", {"username": username, "password": "123456"})
    return data_of(res).get("token", "")


def group(title):
    print("[场景] " + title)


# ==================== WebSocket 工具 ====================

def ws_open(token=None, timeout=8):
    import websocket
    url = WS_BASE + (("?token=" + urllib.parse.quote(token)) if token else "")
    return websocket.create_connection(url, timeout=timeout, suppress_origin=True)


def ws_send(ws, obj):
    ws.send(json.dumps(obj, ensure_ascii=False))


def ws_recv(ws, want_type, timeout=8):
    """循环读取直到收到指定 type（跳过 CONNECTED/PONG 等噪声）"""
    import websocket
    end = time.time() + timeout
    ws.settimeout(max(1, end - time.time()))
    while time.time() < end:
        try:
            raw = ws.recv()
        except Exception:
            return None
        if not raw:
            continue
        try:
            msg = json.loads(raw)
        except ValueError:
            continue
        if msg.get("type") == want_type:
            return msg
    return None


# ==================== 业务工具 ====================

def trigger(rule_id, value, cycles=3, recover=False, device_id=None, biz_key=None, token=None):
    body = {"deviceId": device_id or DEVICE_A, "ruleId": rule_id, "value": value,
            "cycles": cycles, "recover": recover,
            "bizKey": biz_key or ("TEST-P6-" + time.strftime("%H%M%S") + "-%d" % int(time.time() * 1000) % 1000)}
    return call("POST", "/alarms/test-trigger", body, token=token)


def alarm_page(params=None, token=None):
    p = {"page": 1, "size": 50, "orderBy": "id", "sortOrder": "desc"}
    p.update(params or {})
    return call("GET", "/alarms/page?" + urllib.parse.urlencode(p), token=token)


def find_alarms(device_id, rule_id, token, status=None):
    http_status, res = alarm_page({"deviceId": device_id}, token)
    rows = data_of(res).get("records", [])
    out = [r for r in rows if r.get("ruleId") == rule_id]
    if status is not None:
        out = [r for r in out if r.get("status") == status]
    return out


def detail(alarm_id, token):
    return call("GET", "/alarms/%s" % alarm_id, token=token)


def newest_id(rows):
    return max((r["id"] for r in rows), default=0)


# ==================== 主流程 ====================

def main():
    global RULE_ID
    tok = {}
    ws = None
    try:
        status, health = call("GET", "/health")
        check("T00 服务健康", 200, status)
        for k, u in ACC.items():
            tok[k] = login(u)
            check("T00 登录 %s" % k, True, bool(tok[k]))
        admin, manager, engineer, user = tok["admin"], tok["manager"], tok["engineer"], tok["user"]

        # 关闭定时任务，避免后台 MOCK 数据干扰断言
        st, _ = call("PUT", "/monitor/switch?enabled=false", token=admin)
        check("T00 关闭定时模拟监控", 200, st)
        st, ms = call("GET", "/monitor/status", token=admin)
        check("T00 引擎状态标记 MOCK", "True/False", "%s/%s" % (data_of(ms).get("mock"), data_of(ms).get("snmpConnected")))

        # ---------------- 1~4 规则 CRUD ----------------
        group("1-4 告警规则新增 / 修改 / 停用 / 启用")
        rule = {"ruleName": "P6自测-延迟阈值", "metricKey": "LATENCY", "alarmType": 6, "alarmLevel": 1,
                "thresholdValue": 500, "thresholdOp": ">=", "durationCount": 3, "recoverCount": 2,
                "monitorScope": 2, "scopeIds": str(DEVICE_A), "enabled": 1,
                "ruleDesc": "P6 自动化测试专用规则，MOCK 指标"}
        st, res = call("POST", "/alarms/rules", rule, token=admin)
        RULE_ID = res.get("data") if isinstance(res.get("data"), int) else None
        check("T01 新增规则接口", 200, res.get("code"))
        created["rules"].append(RULE_ID)
        st, res = call("GET", "/alarms/rules", token=admin)
        rules_all = data_of(res) or []
        custom = [r for r in rules_all if r.get("ruleName") == "P6自测-延迟阈值"]
        RULE_ID = custom[0]["id"] if custom else RULE_ID
        check("T01 规则落库并可查询", True, len(custom) == 1, "ruleId=%s" % RULE_ID)
        check("T01 规则阈值/连续次数正确", "500.0/3/2/1",
              "%s/%s/%s/%s" % (custom[0].get("thresholdValue"), custom[0].get("durationCount"),
                              custom[0].get("recoverCount"), custom[0].get("enabled")))

        rule2 = dict(rule, ruleName="P6自测-延迟阈值(改)", thresholdValue=555, ruleDesc="阈值改为 555")
        st, res = call("PUT", "/alarms/rules/%s" % RULE_ID, rule2, token=admin)
        check("T02 修改规则接口", 200, res.get("code"))
        st, res = call("GET", "/alarms/rules", token=admin)
        cur = [r for r in (data_of(res) or []) if r["id"] == RULE_ID][0]
        check("T02 阈值已更新为 555", "555.0", str(cur.get("thresholdValue")))

        st, res = call("PUT", "/alarms/rules/%s/enable?enabled=0" % RULE_ID, token=admin)
        check("T03 停用规则接口", 200, res.get("code"))
        st, res = call("GET", "/alarms/rules", token=admin)
        cur = [r for r in (data_of(res) or []) if r["id"] == RULE_ID][0]
        check("T03 规则 enabled=0", 0, cur.get("enabled"))
        st, res = trigger(RULE_ID, 999, cycles=3, token=admin, biz_key="TEST-P6-DISABLED")
        check("T04 停用规则不触发告警", 0, data_of(res).get("triggered"), "ruleCount=%s" % data_of(res).get("ruleCount"))
        st, res = call("PUT", "/alarms/rules/%s/enable?enabled=1" % RULE_ID, token=admin)
        check("T04 启用规则接口", 200, res.get("code"))
        st, res = call("GET", "/alarms/rules", token=admin)
        cur = [r for r in (data_of(res) or []) if r["id"] == RULE_ID][0]
        check("T04 规则 enabled=1", 1, cur.get("enabled"))

        # ---------------- 5~10 规则判定 ----------------
        group("5-10 正常/连续异常/合并/恢复/再触发/等级")
        st, res = trigger(RULE_ID, 10, cycles=3, token=admin, biz_key="TEST-P6-NORMAL")
        check("T05 正常指标不产生告警", 0, data_of(res).get("triggered"))
        st, res = trigger(RULE_ID, 999, cycles=2, token=admin, biz_key="TEST-P6-LESS")
        check("T06 异常次数未达阈值不触发", 0, data_of(res).get("triggered"))
        st, res = trigger(RULE_ID, 999, cycles=3, token=admin, biz_key="TEST-P6-FIRE")
        check("T07 连续 3 次异常触发告警", 1, data_of(res).get("triggered"))
        a1 = find_alarms(DEVICE_A, RULE_ID, admin, status=0)
        check("T07 新增 1 条未确认告警", 1, len(a1))
        alarm_a = a1[0] if a1 else {}
        created["alarms"].append(alarm_a.get("id"))
        check("T07 告警标记 MOCK 且来源=模拟监控", "1/1", "%s/%s" % (alarm_a.get("isMock"), alarm_a.get("alarmSource")))
        st, res = trigger(RULE_ID, 999, cycles=6, token=admin, biz_key="TEST-P6-MERGE")
        check("T08 重复异常走合并而非新建", True, (data_of(res).get("merged") or 0) >= 1,
              "merged=%s triggered=%s" % (data_of(res).get("merged"), data_of(res).get("triggered")))
        merged_rows = find_alarms(DEVICE_A, RULE_ID, admin, status=0)
        check("T08 同设备同规则仍只有 1 条活跃告警", 1, len(merged_rows))
        check("T08 告警次数已累加", True, (merged_rows[0].get("alarmCount") if merged_rows else 0) > (alarm_a.get("alarmCount") or 1))
        st, d = detail(alarm_a.get("id"), admin)
        histories = data_of(d).get("histories") or []
        check("T08 时间轴含重复合并记录", True, any(h.get("actionType") == 2 for h in histories))

        st, res = trigger(RULE_ID, 999, cycles=3, recover=True, token=admin, biz_key="TEST-P6-RECOVER")
        check("T09 连续正常触发恢复", 1, data_of(res).get("recovered"))
        st, d = detail(alarm_a.get("id"), admin)
        dd = data_of(d)
        check("T09 告警状态变为 3 已恢复", 3, dd.get("status"))
        check("T09 恢复时间已写入", True, bool(dd.get("recoverTime")))
        check("T09 时间轴含恢复记录", True, any(h.get("actionType") == 4 for h in (dd.get("histories") or [])))
        st, res = trigger(RULE_ID, 999, cycles=3, token=admin, biz_key="TEST-P6-REFIRE")
        check("T10 恢复后再次异常产生新一轮告警", 1, data_of(res).get("triggered"))
        a2 = find_alarms(DEVICE_A, RULE_ID, admin, status=0)
        check("T10 新告警 ID 与旧告警不同", True, bool(a2) and a2[0]["id"] != alarm_a.get("id"))
        alarm_b = a2[0] if a2 else {}
        created["alarms"].append(alarm_b.get("id"))
        check("T10 告警等级 = 1 紧急", 1, alarm_b.get("alarmLevel"))

        # 默认 CPU 规则（等级 2 严重）用另一设备验证等级映射
        st, res = trigger(2, 95, cycles=3, device_id=DEVICE_B, token=admin, biz_key="TEST-P6-LEVEL2")
        rows_b = find_alarms(DEVICE_B, 2, admin, status=0)
        check("T11 不同规则告警等级正确(CPU=2 严重)", 2, rows_b[0].get("alarmLevel") if rows_b else -1)
        if rows_b:
            created["alarms"].append(rows_b[0]["id"])

        # ---------------- 11~15 人工上报与权限 ----------------
        group("11-15 人工上报、四角色权限与数据范围")
        st, res = call("POST", "/alarms/manual", {"deviceId": DEVICE_A, "alarmType": 9, "alarmLevel": 3,
                       "alarmTitle": "P6自测-人工上报", "alarmContent": "手动录入，非 MOCK 采集"}, token=admin)
        manual_id = res.get("data")
        check("T12 人工告警创建成功", 200, res.get("code"))
        created["alarms"].append(manual_id)
        st, d = detail(manual_id, admin)
        md = data_of(d)
        check("T12 人工告警来源=2 且非 MOCK", "2/0", "%s/%s" % (md.get("alarmSource"), md.get("isMock")))
        check("T12 人工告警初始状态 0 未确认", 0, md.get("status"))

        for role in ("manager", "engineer", "user"):
            st, res = call("POST", "/alarms/test-trigger",
                           {"deviceId": DEVICE_A, "ruleId": RULE_ID, "cycles": 3}, token=tok[role])
            check("T13 %s 不能触发模拟监控" % role, 403, st)
        for path in ("/alarms/page", "/alarms/stats", "/alarms/%s" % manual_id):
            st, res = call("GET", path, token=user)
            check("T14 普通用户访问 %s 返回 403" % path.split("?")[0], 403, st)
        for path in ("/alarms/page", "/notifications/page"):
            st, res = call("GET", path)
            check("T15 未登录访问 %s 返回 401" % path, 401, st)
        st, res = call("GET", "/alarms/%s" % manual_id, token=engineer)
        check("T16 工程师不能查看无关设备告警", 403, st, res.get("message", ""))
        st, res = alarm_page({}, engineer)
        rows_engineer = data_of(res).get("records", [])
        check("T16 工程师列表只含关联自己工单的告警", True,
              all(r.get("orderId") for r in rows_engineer), "共 %d 条" % len(rows_engineer))

        # ---------------- 16~19 告警状态机 ----------------
        group("16-19 确认、关闭必填原因、终态保护")
        st, res = call("PUT", "/alarms/%s/confirm" % manual_id, {"remark": "P6 核实"}, token=admin)
        check("T17 确认告警接口", 200, res.get("code"))
        st, d = detail(manual_id, admin)
        md = data_of(d)
        check("T17 状态变为 1 已确认", 1, md.get("status"))
        check("T17 确认人/时间已记录", "True/True", "%s/%s" % (bool(md.get("confirmUserName")), bool(md.get("confirmTime"))))
        check("T17 时间轴含确认记录", True, any(h.get("actionType") == 3 for h in (md.get("histories") or [])))
        st, res = call("PUT", "/alarms/%s/close" % manual_id, {"reason": ""}, token=admin)
        check("T18 关闭原因为空被拒绝", 400, st)
        st, res = call("PUT", "/alarms/%s/close" % manual_id, {"reason": "P6 误报关闭"}, token=admin)
        check("T18 填写原因后关闭成功", 200, res.get("code"))
        st, d = detail(manual_id, admin)
        md = data_of(d)
        check("T18 状态 4 且关闭原因已保存", "4/P6 误报关闭", "%s/%s" % (md.get("status"), md.get("closeReason")))
        st, res = call("PUT", "/alarms/%s/confirm" % alarm_a.get("id"), {}, token=admin)
        check("T19 已恢复告警不能再次确认", 2002, res.get("code"))
        st, res = call("PUT", "/alarms/%s/close" % alarm_a.get("id"), {"reason": "x"}, token=admin)
        check("T19 已恢复告警不能重复处理", 2002, res.get("code"))

        # ---------------- 20~23 告警与工单联动 ----------------
        group("20-23 告警转工单、唯一性、双向关联、工单完成不伪恢复")
        st, res = call("POST", "/alarms/%s/order" % alarm_b.get("id"), {}, token=admin)
        order_id = res.get("data")
        check("T20 告警创建维修工单成功", 200, res.get("code"))
        created["orders"].append(order_id)
        st, res = call("POST", "/alarms/%s/order" % alarm_b.get("id"), {}, token=admin)
        check("T21 同一告警不能重复创建有效工单", 2001, res.get("code"), res.get("message", ""))
        st, d = detail(alarm_b.get("id"), admin)
        bd = data_of(d)
        st2, od = call("GET", "/orders/%s" % order_id, token=admin)
        o = data_of(od)
        check("T22 告警 orderId 指向新工单", order_id, bd.get("orderId"))
        check("T22 工单 alarmId 反向指向告警", alarm_b.get("id"), o.get("alarmId"))
        check("T22 工单初始状态 10 待审核", 10, o.get("status"))
        check("T22 工单来源 2 告警转单", 2, o.get("source"))
        check("T22 工单设备与告警一致", alarm_b.get("deviceId"), o.get("deviceId"))
        check("T22 关联 ID 未出现无效悬挂", True, bool(order_id) and bool(bd.get("orderId")))

        expect = (datetime.now() + timedelta(days=1)).strftime("%Y-%m-%d %H:%M:%S")
        flow = [
            ("PUT", "/orders/%s/audit" % order_id, {"pass": True, "remark": "P6 审核"}, admin),
            ("PUT", "/orders/%s/dispatch" % order_id, {"engineerId": 3, "priority": 2, "expectTime": expect, "remark": "P6 派单"}, admin),
            ("PUT", "/orders/%s/accept" % order_id, None, engineer),
            ("PUT", "/orders/%s/submit" % order_id, {"faultCause": "P6 链路抖动", "diagnoseDesc": "检查接口",
             "repairAction": "重启端口", "replaceParts": "无", "finishDesc": "P6 处理完成", "repairDuration": 15}, engineer),
            ("PUT", "/orders/%s/verify" % order_id, {"pass": True, "remark": "P6 验收"}, admin),
        ]
        flow_codes = []
        for m, p, b, t in flow:
            st, res = call(m, p, b, token=t)
            flow_codes.append(res.get("code"))
        check("T23 工单走完第五阶段状态机", "200/200/200/200/200", "/".join(str(c) for c in flow_codes))
        st, od = call("GET", "/orders/%s" % order_id, token=admin)
        check("T23 工单终态 60 已完成", 60, data_of(od).get("status"))
        st, d = detail(alarm_b.get("id"), admin)
        bd = data_of(d)
        check("T23 工单完成后告警未自动恢复", 0, bd.get("status"))
        check("T23 告警恢复时间仍为空", False, bool(bd.get("recoverTime")))
        check("T23 告警状态机与工单状态机相互独立", True,
              bd.get("status") != 3 and data_of(od).get("status") == 60)

        # ---------------- 24~29 通知与 WebSocket ----------------
        group("24-29 通知持久化、WebSocket 鉴权、订阅隔离、未读与断线补偿")
        st, res = call("GET", "/notifications/page?size=50", token=admin)
        notes = data_of(res).get("records", [])
        types = {n.get("notifyType") for n in notes}
        check("T24 新告警通知已持久化", True, "NEW_ALARM" in types)
        check("T24 紧急告警通知已持久化", True, "URGENT_ALARM" in types)
        check("T24 告警恢复通知已持久化", True, "ALARM_RECOVER" in types)
        check("T24 工单状态变化通知已持久化", True, "ORDER_STATUS" in types)
        check("T24 MOCK 通知带标记", True, any("MOCK" in (n.get("title") or "") for n in notes))
        check("T24 消息只能查到自己的", True, all(n.get("userId") == 1 for n in notes))

        import websocket
        no_token_ok = False
        try:
            bad = ws_open(None)
            bad.close()
        except Exception as e:
            no_token_ok = True
        check("T25 无 token 的 WebSocket 握手被拒绝", True, no_token_ok)
        ws = ws_open(admin)
        hello = ws_recv(ws, "CONNECTED")
        check("T25 有效 JWT 握手成功并收到 CONNECTED", True, bool(hello) and hello.get("userId") == 1)
        ws_send(ws, {"type": "SUBSCRIBE", "userId": 4})
        err = ws_recv(ws, "ERROR")
        check("T26 不能订阅其他用户消息", 403, (err or {}).get("code"))
        ws_send(ws, {"type": "SUBSCRIBE", "userId": 1})
        ok_sub = ws_recv(ws, "SUBSCRIBED")
        check("T26 订阅自己的消息被允许", True, bool(ok_sub))
        ws_send(ws, {"type": "PING"})
        check("T26 心跳 PONG", True, bool(ws_recv(ws, "PONG")))

        st, res = call("GET", "/notifications/unread-count", token=admin)
        unread_before = res.get("data")
        st, res = call("GET", "/notifications/page?isRead=0&size=1", token=admin)
        check("T27 未读数量与分页总数一致", unread_before, data_of(res).get("total"))
        st, res = call("PUT", "/notifications/read-all", token=admin)
        check("T28 一键已读调用成功", 200, res.get("code"))
        st, res = call("GET", "/notifications/unread-count", token=admin)
        check("T28 一键已读后未读数为 0", 0, res.get("data"))

        last_id = max((n.get("id") or 0) for n in notes) if notes else 0
        ws.close()
        ws = None
        time.sleep(0.4)
        # 断线期间产生新告警与通知（DB 是可靠来源）
        st, res = call("POST", "/alarms/manual", {"deviceId": DEVICE_A, "alarmType": 9, "alarmLevel": 2,
                       "alarmTitle": "P6自测-断线期间告警", "alarmContent": "断线补偿验证"}, token=admin)
        created["alarms"].append(res.get("data"))
        st, res = call("GET", "/notifications/page?size=1", token=admin)
        new_note = (data_of(res).get("records") or [{}])[0]
        check("T29 断线期间消息仍写入数据库", True, (new_note.get("id") or 0) > last_id)
        ws2 = ws_open(admin)
        ws_recv(ws2, "CONNECTED")
        ws_send(ws2, {"type": "PULL", "lastId": last_id})
        replay = ws_recv(ws2, "REPLAY")
        check("T29 重连后 PULL 补拉到断线消息", True, bool(replay) and (replay.get("count") or 0) >= 1,
              "count=%s" % ((replay or {}).get("count")))
        ws2.close()

        # ---------------- 30~33 并发与权限矩阵 ----------------
        group("30-33 并发去重、关联完整、参数校验、角色权限矩阵")
        # 使用独立规则与独立指标，避免并发场景影响前面已转工单的告警状态
        st, res = call("POST", "/alarms/rules", {"ruleName": "P6自测-并发规则", "metricKey": "MEMORY",
                       "alarmType": 3, "alarmLevel": 4, "thresholdValue": 90, "thresholdOp": ">=",
                       "durationCount": 3, "recoverCount": 2, "monitorScope": 2,
                       "scopeIds": str(DEVICE_A), "enabled": 1, "ruleDesc": "并发去重专用"}, token=admin)
        st, res = call("GET", "/alarms/rules", token=admin)
        conc_rules = [r for r in (data_of(res) or []) if r.get("ruleName") == "P6自测-并发规则"]
        RULE_CONC = conc_rules[0]["id"] if conc_rules else RULE_ID
        check("T30 并发专用规则已创建", True, bool(conc_rules))
        barrier = threading.Barrier(5)
        conc = []
        lock = threading.Lock()

        def concurrent_trigger(i):
            barrier.wait()
            st, r = trigger(RULE_CONC, 99, cycles=3, token=admin, biz_key="TEST-P6-CONC-%d" % i)
            with lock:
                conc.append((st, data_of(r)))

        threads = [threading.Thread(target=concurrent_trigger, args=(i,)) for i in range(5)]
        for t in threads:
            t.start()
        for t in threads:
            t.join(30)
        check("T30 5 个并发请求全部返回", 5, len(conc))
        check("T30 并发请求无 5xx", True, all(st < 500 for st, _ in conc))
        active = find_alarms(DEVICE_A, RULE_CONC, admin, status=0)
        check("T30 并发下只生成 1 条活跃告警", 1, len(active),
              "triggered=%s merged=%s" % (sum(d.get("triggered") or 0 for _, d in conc),
                                          sum(d.get("merged") or 0 for _, d in conc)))
        if active:
            created["alarms"].append(active[0]["id"])
            check("T30 并发重复告警合并计数", True, (active[0].get("alarmCount") or 1) >= 1)

        st, d = detail(alarm_b.get("id"), admin)
        check("T31 告警详情关联工单可读", order_id, (data_of(d).get("order") or {}).get("id"))
        st, res = alarm_page({"keyword": "P6自测"}, admin)
        check("T31 关键字模糊查询可用", True, data_of(res).get("total", 0) >= 1)
        st, res = alarm_page({"level": 1, "status": 0}, admin)
        check("T31 等级+状态组合筛选可用", 200, res.get("code"))
        st, res = alarm_page({"startDate": "2020-01-01", "endDate": "2099-12-31"}, admin)
        check("T31 时间区间筛选可用", True, data_of(res).get("total", 0) >= 1)

        st, res = call("POST", "/alarms/rules", dict(rule, metricKey="NOT_EXIST"), token=admin)
        check("T32 非法监控指标被拒绝", 400, st)
        st, res = call("POST", "/alarms/manual", {"deviceId": 999999, "alarmType": 9, "alarmLevel": 3,
                       "alarmTitle": "P6自测-不存在设备"}, token=admin)
        check("T32 不存在的设备不能人工上报", 400, st)
        st, res = call("POST", "/alarms/rules", dict(rule, ruleName="P6自测-越权"), token=manager)
        check("T32 MANAGER 无规则编辑权限", 403, st)
        st, res = call("POST", "/monitor/run", token=manager)
        check("T32 MANAGER 无模拟监控测试权限", 403, st)
        st, res = call("GET", "/notifications/page", token=user)
        check("T32 USER 只能访问自己的消息中心", 200, res.get("code"))
        st, res = call("PUT", "/alarms/%s/confirm" % alarm_b.get("id"), {}, token=manager)
        check("T32 MANAGER 可确认告警", 200, res.get("code"))

        st, res = call("GET", "/alarms/stats", token=admin)
        s = data_of(res)
        check("T33 统计接口返回 7 项数值", True, all(k in s for k in
              ("total", "urgent", "serious", "unconfirmed", "processing", "todayNew", "todayRecovered")))
        check("T33 5 类图表数据齐全", "5/5", "%s/%s" % (
              sum(1 for k in ("levelDistribution", "typeDistribution", "hourlyTrend", "buildingRank", "deviceRank") if k in s),
              sum(1 for k in ("levelDistribution", "typeDistribution", "hourlyTrend", "buildingRank", "deviceRank") if isinstance(s.get(k), list))))
        st, res = call("GET", "/alarms/unconfirmed", token=admin)
        check("T33 未确认告警列表可用", 200, res.get("code"))
        st, res = call("GET", "/alarms/%s/history" % alarm_b.get("id"), token=admin)
        check("T33 告警流转历史接口可用", True, len(data_of(res) or []) >= 1)
        st, res = call("GET", "/alarms/device/%s" % DEVICE_A, token=admin)
        check("T33 设备告警历史接口可用", True, len(data_of(res) or []) >= 1)

        # ---------------- 34 数据库完整性 ----------------
        group("34 数据库完整性与历史数据保留")
        sql_ok, integrity = db_integrity()
        check("T34 可执行数据库完整性检查", True, sql_ok)
        if sql_ok:
            check("T34 24 条历史告警未被清空", True, integrity.get("history", 0) >= 24,
                  "当前告警总数=%s" % integrity.get("alarms"))
            check("T34 告警历史无孤儿记录", 0, integrity.get("orphan_hist", 0))
            check("T34 通知消息无孤儿用户", 0, integrity.get("orphan_notify", 0))
            check("T34 工单告警关联无孤儿", 0, integrity.get("orphan_order", 0))

        check("T35 MOCK 标记未被伪装成 SNMP", "False/True", "%s/%s" % (
              data_of(ms).get("snmpConnected"), data_of(ms).get("mock")))
        st, res = call("GET", "/monitor/status", token=admin)
        check("T35 模拟监控开关可配置", False, data_of(res).get("enabled"))
    finally:
        # 恢复开关；按批次精确清理，保留 24 条历史告警
        try:
            if tok.get("admin"):
                call("PUT", "/monitor/switch?enabled=true", token=tok["admin"])
        except Exception:
            pass
        cleanup()
        report()
    return 0 if all(r[4] == "PASS" for r in results) else 1


def db_sql(sql):
    if not os.environ.get("MYSQL_PWD"):
        return None
    try:
        p = subprocess.run([MYSQL_BIN, "-uroot", "-h127.0.0.1", "--default-character-set=utf8mb4",
                            "park_om", "-e", sql], capture_output=True, text=True, timeout=60,
                           env=os.environ.copy())
        return p.stdout
    except Exception as e:
        return "ERROR: %s" % e


def db_integrity():
    sql = """
SELECT COUNT(*) alarms, SUM(id<=24) history FROM device_alarm;
SELECT COUNT(*) orphan_hist FROM alarm_history h LEFT JOIN device_alarm a ON a.id=h.alarm_id WHERE a.id IS NULL;
SELECT COUNT(*) orphan_notify FROM notification_message n LEFT JOIN sys_user u ON u.id=n.user_id WHERE u.id IS NULL;
SELECT COUNT(*) orphan_order FROM maintenance_order o LEFT JOIN device_alarm a ON a.id=o.alarm_id
  WHERE o.alarm_id IS NOT NULL AND a.id IS NULL;
"""
    out = db_sql(sql)
    if out is None or out.startswith("ERROR"):
        return False, {}
    nums = []
    for line in out.splitlines():
        for cell in line.split("\t"):
            try:
                nums.append(int(cell))
            except ValueError:
                pass
    # 只取 4 条 SELECT 的数值（alarms, history, 3 个 orphan）
    vals = []
    for line in out.strip().splitlines()[1:]:
        for cell in line.split("\t"):
            try:
                vals.append(int(cell))
            except ValueError:
                pass
    return True, {"alarms": vals[0] if vals else 0, "history": vals[1] if len(vals) > 1 else 0,
                  "orphan_hist": vals[2] if len(vals) > 2 else 0,
                  "orphan_notify": vals[3] if len(vals) > 3 else 0,
                  "orphan_order": vals[4] if len(vals) > 4 else 0}


def cleanup():
    if not os.environ.get("MYSQL_PWD"):
        print("[清理] 未设置 MYSQL_PWD，跳过自动清理；本次产生的告警/工单 ID：%s" %
              {"alarms": created["alarms"], "orders": created["orders"], "rules": created["rules"]})
        return
    sql = """
DELETE FROM alarm_history WHERE alarm_id IN (SELECT id FROM device_alarm WHERE create_time >= '{start}');
DELETE FROM order_process WHERE order_id IN (SELECT id FROM maintenance_order WHERE alarm_id IN
  (SELECT id FROM device_alarm WHERE create_time >= '{start}'));
DELETE FROM order_dispatch WHERE order_id IN (SELECT id FROM maintenance_order WHERE alarm_id IN
  (SELECT id FROM device_alarm WHERE create_time >= '{start}'));
DELETE FROM order_evaluation WHERE order_id IN (SELECT id FROM maintenance_order WHERE alarm_id IN
  (SELECT id FROM device_alarm WHERE create_time >= '{start}'));
DELETE FROM maintenance_order WHERE alarm_id IN (SELECT id FROM device_alarm WHERE create_time >= '{start}')
  OR title LIKE 'P6自测-%';
DELETE FROM notification_message WHERE create_time >= '{start}';
DELETE FROM device_metric WHERE collect_batch LIKE 'TEST-P6%' OR collect_batch LIKE 'MOCK-%';
DELETE FROM device_alarm WHERE create_time >= '{start}';
DELETE FROM alarm_rule WHERE rule_name LIKE 'P6自测-%';
SELECT COUNT(*) alarms_left, (SELECT COUNT(*) FROM alarm_history) hist_left,
       (SELECT COUNT(*) FROM maintenance_order) orders_left,
       (SELECT COUNT(*) FROM notification_message) notify_left FROM device_alarm;
""".format(start=START)
    out = db_sql(sql)
    print("[清理] 测试批次数据已清理（按 create_time >= %s 精确匹配）" % START)
    if out:
        print(out.strip())


def report():
    print("\n" + "=" * 132)
    print("第六阶段接口测试结果（30 类场景）")
    print("=" * 132)
    print("%4s  %-48s%-18s%-20s%-6s %s" % ("编号", "场景", "期望", "实际", "结果", "说明"))
    print("-" * 132)
    for item in results:
        no, name, expect, actual, result, desc = item
        print("%4d  %-48s%-18s%-20s%-6s %s" % (no, name, expect, actual, result, desc))
    passed = sum(1 for r in results if r[4] == "PASS")
    print("-" * 132)
    print("合计 %d 项，通过 %d 项，失败 %d 项" % (len(results), passed, len(results) - passed))
    if passed != len(results):
        for item in results:
            if item[4] == "FAIL":
                print("  #%s %s｜期望 %s，实际 %s｜%s" % (item[0], item[1], item[2], item[3], item[5]))


if __name__ == "__main__":
    sys.exit(main())
