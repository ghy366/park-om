#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
第五阶段接口自动化测试：工单全生命周期管理
覆盖：
  1) 报修创建与字段校验        2) 数据范围隔离
  3) 审核通过 / 驳回            4) 派单与工程师校验
  5) 接单 / 退回 / 重新派单     6) 维修结果提交
  7) 验收通过与不通过           8) 评价唯一性
  9) 撤销与终态保护            10) 并发派单 / 接单 / 评价
 11) 状态与流转记录一致性      12) 工单与设备关联
 13) 四角色越权 403           14) 附件上传安全校验
 15) 统计口径一致性

运行：python scripts/api-test-phase5.py
依赖：仅 Python 标准库 + 已启动的后端服务
说明：测试会在库中留下若干「P5自测-*」工单，脚本结束会打印其 ID，便于按需清理。
"""
import json
import os
import re
import sys
import threading
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta

BASE = os.environ.get("API_BASE", "http://localhost:8080/api")

results = []
seq = 0
created_orders = []

SUFFIX = time.strftime("%H%M%S")
DEVICE_ID = 1
FAULT_TYPE_ID = 1

# 账号（第三阶段种子数据）
ACC = {
    "admin": ("admin", "123456", 1),
    "manager": ("manager", "123456", 2),
    "engineer": ("engineer", "123456", 3),
    "user": ("user", "123456", 4),
    "engineer2": ("engineer2", "123456", 5),
    "user2": ("user2", "123456", 7),
}


# ==================== 基础工具 ====================

def call(method, path, body=None, token=None, timeout=30):
    url = BASE + path
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json; charset=UTF-8")
    req.add_header("User-Agent", "ParkOmApiTest-P5/1.0")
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


def upload(filename, content, content_type, token):
    boundary = "----ParkOmP5Boundary%d" % int(time.time() * 1000 % 1000000)
    body = b""
    body += ("--" + boundary + "\r\n").encode()
    body += ('Content-Disposition: form-data; name="file"; filename="%s"\r\n' % filename).encode()
    body += ("Content-Type: %s\r\n\r\n" % content_type).encode()
    body += content + b"\r\n"
    body += ("--" + boundary + "--\r\n").encode()

    req = urllib.request.Request(BASE + "/files/upload", data=body, method="POST")
    req.add_header("Content-Type", "multipart/form-data; boundary=" + boundary)
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=60) as resp:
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
    ok = str(expect) == str(actual)
    results.append((seq, name, str(expect), str(actual), "PASS" if ok else "FAIL", detail))
    return ok


def check_code(name, expect_code, res, detail=""):
    return check(name, expect_code, res.get("code"), detail or res.get("message", ""))


def login(username):
    password = "123456"
    status, res = call("POST", "/auth/login", {"username": username, "password": password})
    return (res.get("data") or {}).get("token", "")


def data_of(res):
    return res.get("data") or {}


def now_str(offset_minutes=0):
    return (datetime.now() + timedelta(minutes=offset_minutes)).strftime("%Y-%m-%d %H:%M:%S")


def create_order(token, tag, device_id=DEVICE_ID, fault_type=FAULT_TYPE_ID,
                 minutes_ago=60, extra=None):
    body = {
        "title": "P5自测-%s-%s" % (SUFFIX, tag),
        "faultTypeId": fault_type,
        "faultDesc": "接口自测故障描述（%s），用于验证工单全生命周期。" % tag,
        "faultTime": now_str(-minutes_ago),
        "deviceId": device_id,
        "reporterPhone": "13800001111",
    }
    if extra:
        body.update(extra)
    status, res = call("POST", "/orders", body, token)
    oid = res.get("data") if res.get("code") == 200 else None
    if oid:
        created_orders.append(oid)
    return oid, status, res


def detail(token, oid):
    status, res = call("GET", "/orders/%s" % oid, token=token)
    return data_of(res), res


def parallel(funcs):
    """让多个请求尽可能同时打到服务端，用于验证条件更新（CAS）的并发正确性"""
    barrier = threading.Barrier(len(funcs))
    out = [None] * len(funcs)

    def runner(idx, fn):
        try:
            barrier.wait(timeout=10)
            out[idx] = fn()
        except Exception as e:  # 线程异常也要回收，避免主流程卡死
            out[idx] = (0, {"code": -1, "message": "线程异常: %s" % e})

    threads = [threading.Thread(target=runner, args=(i, f)) for i, f in enumerate(funcs)]
    for t in threads:
        t.start()
    for t in threads:
        t.join(timeout=60)
    return out


def ok(oid, t):
    """便捷构造：审核通过"""
    return call("PUT", "/orders/%s/audit" % oid, {"pass": True, "remark": "自测审核通过"}, t)


def dispatch(oid, t, engineer_id=3, priority=2, expect_time=None, remark="自测派单"):
    body = {"engineerId": engineer_id, "priority": priority, "remark": remark}
    if expect_time:
        body["expectTime"] = expect_time
    return call("PUT", "/orders/%s/dispatch" % oid, body, t)


def submit_body(**kwargs):
    body = {
        "faultCause": "交换机上联端口光模块老化",
        "diagnoseDesc": "查看端口日志发现 CRC 错误持续增长，确认光模块收光功率偏低。",
        "repairAction": "更换千兆单模光模块，重新插拔光纤并清洁端面。",
        "replaceParts": "千兆单模光模块 ×1",
        "finishDesc": "更换后端口 CRC 错误归零，链路恢复，测试业务正常。",
        "repairDuration": 45,
    }
    body.update(kwargs)
    return body


def main():
    print("=" * 96)
    print("第五阶段接口测试 · 工单全生命周期管理")
    print("测试账号：admin / manager / engineer(3) / user(4) / engineer2(5) / user2(7)")
    print("=" * 96)

    admin = login("admin")
    manager = login("manager")
    engineer = login("engineer")
    engineer2 = login("engineer2")
    user = login("user")
    user2 = login("user2")

    if not all([admin, manager, engineer, engineer2, user, user2]):
        print("登录失败，请确认后端已启动且种子账号可用")
        return 1

    try:
        # ==================== 一、报修创建 ====================
        print("\n【一】报修创建与字段校验")

        status, res = call("GET", "/devices/1", token=admin)
        dev = data_of(res)

        o_main, st, res = create_order(user, "主流程")
        check("T01 普通用户提交报修成功", "200/True",
              "%s/%s" % (st, o_main is not None), "工单 id=%s" % o_main)

        d, _ = detail(user, o_main)
        check("T02 新建工单初始状态为待审核(10)", "10/待审核",
              "%s/%s" % (d.get("status"), d.get("statusLabel")))
        check("T03 新建工单默认优先级为普通(3)", "3/普通",
              "%s/%s" % (d.get("priority"), d.get("priorityLabel")))
        check("T04 报修人绑定为当前登录用户", ACC["user"][2], d.get("reporterId"),
              "报修人 %s" % d.get("reporterName"))
        check("T05 工单位置由设备档案推导",
              "%s/%s/%s" % (dev.get("buildingId"), dev.get("floorId"), dev.get("roomId")),
              "%s/%s/%s" % (d.get("buildingId"), d.get("floorId"), d.get("roomId")),
              "%s / %s / %s" % (d.get("buildingName"), d.get("floorName"), d.get("roomName")))
        check("T06 待审核工单可执行动作=修改+撤销", "['edit', 'cancel']", d.get("actions"))
        check("T07 工单号符合 WO+日期+序号", "True",
              bool(re.match(r"^WO\d{8}\d{3,}$", d.get("orderNo") or "")), d.get("orderNo"))

        _, _, r = create_order(user, "设备不存在", device_id=999999)
        check_code("T08 关联设备不存在被拒绝", 400, r)

        _, _, r = create_order(user, "类型不存在", fault_type=999)
        check_code("T09 故障类型不存在被拒绝", 400, r)

        _, _, r = create_order(user, "未来时间", minutes_ago=-120)
        check_code("T10 故障发生时间晚于当前被拒绝", 400, r)

        _, _, r = create_order(user, "缺标题", extra={"title": ""})
        check_code("T11 必填字段缺失被拒绝", 400, r)

        # 前端即使伪造 status / engineerId，也必须被后端忽略
        o_forge, _, _ = create_order(user, "伪造字段",
                                     extra={"status": 60, "engineerId": 5, "priority": 1})
        d_forge, _ = detail(user, o_forge)
        check("T12 请求体伪造 status/engineerId 不生效", "10/None/3",
              "%s/%s/%s" % (d_forge.get("status"), d_forge.get("engineerId"),
                            d_forge.get("priority")),
              "状态与工程师只能由状态机写入")

        # ==================== 二、数据范围 ====================
        print("\n【二】数据范围隔离")

        status, res = call("GET", "/orders/page?page=1&size=100", token=user)
        records = data_of(res).get("records") or []
        check("T13 普通用户工单列表仅含本人报修", "200/True",
              "%s/%s" % (status, bool(records) and all(r.get("reporterId") == 4 for r in records)),
              "共 %d 条" % len(records))

        status, res = call("GET", "/orders/%s" % o_main, token=user2)
        check("T14 其他用户查看他人工单返回 403", "403/403", "%s/%s" % (status, res.get("code")),
              res.get("message", ""))

        status, res = call("GET", "/orders/%s" % o_main, token=engineer2)
        check("T15 工程师查看未派给自己的工单返回 403", "403/403",
              "%s/%s" % (status, res.get("code")), res.get("message", ""))

        status, res = call("PUT", "/orders/%s" % o_main, {
            "title": "他人篡改", "faultTypeId": 1, "faultDesc": "x",
            "faultTime": now_str(-30), "deviceId": 1,
        }, token=user2)
        check("T16 其他用户修改他人工单返回 403", "403/403", "%s/%s" % (status, res.get("code")),
              res.get("message", ""))

        status, res = call("GET", "/orders/%s" % o_main, token=admin)
        check("T17 管理员可查看任意工单", "200/200", "%s/%s" % (status, res.get("code")))

        status, res = call("GET", "/orders/page?page=1&size=100", token=engineer)
        records = data_of(res).get("records") or []
        check("T18 工程师列表仅含派给自己的工单", "True",
              bool(records) and all(r.get("engineerId") == 3 for r in records),
              "共 %d 条" % len(records))

        # ==================== 三、审核 ====================
        print("\n【三】审核（10 → 20 / 70）")

        status, res = call("PUT", "/orders/%s/audit" % o_main, {"pass": True}, token=user)
        check("T19 普通用户调用审核接口返回 403", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("PUT", "/orders/%s/audit" % o_main, {"pass": True}, token=engineer)
        check("T20 工程师调用审核接口返回 403", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("PUT", "/orders/%s/audit" % o_main, {"pass": False}, token=manager)
        check("T21 驳回不填原因被拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = call("PUT", "/orders/%s/audit" % o_main,
                           {"pass": True, "remark": "故障描述清晰，同意处理"}, token=manager)
        check_code("T22 园区管理员审核通过", 200, res)

        d, _ = detail(user, o_main)
        check("T23 审核通过后状态=待派单(20)", "20/待派单",
              "%s/%s" % (d.get("status"), d.get("statusLabel")))
        check("T24 审核人与审核时间落库", "2/True",
              "%s/%s" % (d.get("auditUserId"), d.get("auditTime") is not None),
              "%s %s" % (d.get("auditUserName"), d.get("auditTime")))

        status, res = call("PUT", "/orders/%s/audit" % o_main, {"pass": True}, token=manager)
        check_code("T25 重复审核被状态机拒绝", 2002, res)

        o_reject, _, _ = create_order(user, "驳回单")
        call("PUT", "/orders/%s/audit" % o_reject,
             {"pass": False, "remark": "该故障不属于网络运维范围，请报至后勤"}, token=admin)
        d, _ = detail(user, o_reject)
        check("T26 驳回后状态=已驳回(70)且原因落库", "70/True",
              "%s/%s" % (d.get("status"), bool(d.get("auditRemark"))), d.get("auditRemark"))

        # ==================== 四、派单 ====================
        print("\n【四】派单（20 → 30）")

        status, res = dispatch(o_main, user)
        check("T27 普通用户调用派单接口返回 403", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = dispatch(o_main, manager, engineer_id=7)
        check("T28 派给非工程师账号被拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = dispatch(o_main, manager, engineer_id=999999)
        check("T29 派给不存在用户被拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = dispatch(o_main, manager, priority=5)
        check("T30 优先级越界被参数校验拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = dispatch(o_main, manager, expect_time=now_str(-60))
        check("T31 处理期限早于当前时间被拒绝", "400", res.get("code"), res.get("message", ""))

        expect_time = now_str(60 * 24)
        status, res = dispatch(o_main, manager, engineer_id=3, priority=2,
                               expect_time=expect_time, remark="请今日内上门处理")
        check_code("T32 合法派单成功", 200, res)

        d, _ = detail(manager, o_main)
        check("T33 派单后状态=待接单(30)且工程师/优先级正确", "30/3/2",
              "%s/%s/%s" % (d.get("status"), d.get("engineerId"), d.get("priority")),
              "工程师 %s" % d.get("engineerName"))

        dispatch_list = d.get("dispatches") or []
        latest_dispatch = dispatch_list[0] if dispatch_list else {}
        check("T34 派单记录生成（首次派单 type=1，未接单，期限落库）",
              "1/0/%s" % expect_time,
              "%s/%s/%s" % (latest_dispatch.get("dispatchType"),
                            latest_dispatch.get("acceptStatus"),
                            d.get("expectTime")),
              "派单 %d 条，说明：%s" % (len(dispatch_list), latest_dispatch.get("dispatchRemark")))

        status, res = dispatch(o_main, manager)
        check_code("T35 重复派单被状态机拒绝", 2002, res)

        # 已派单状态下再次派单，即使请求体带 status 也不能绕过
        status, res = call("PUT", "/orders/%s/dispatch" % o_main,
                           {"engineerId": 5, "priority": 1, "status": 20}, manager)
        check_code("T36 请求体携带 status 不能绕过状态机", 2002, res)

        # ==================== 五、接单与退回 ====================
        print("\n【五】接单与退回（30 → 40 / 90）")

        status, res = call("PUT", "/orders/%s/accept" % o_main, token=engineer2)
        check("T37 非被派单工程师接单返回 403", "403/403", "%s/%s" % (status, res.get("code")),
              res.get("message", ""))

        status, res = call("PUT", "/orders/%s/accept" % o_main, token=admin)
        check("T38 管理员调用接单接口返回 403", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("PUT", "/orders/%s/accept" % o_main, token=engineer)
        check_code("T39 被派单工程师接单成功", 200, res)

        d, _ = detail(engineer, o_main)
        check("T40 接单后状态=处理中(40)且接单时间落库", "40/True",
              "%s/%s" % (d.get("status"), d.get("acceptTime") is not None))

        dispatch_list = d.get("dispatches") or []
        check("T41 派单记录标记为已接单", "1",
              (dispatch_list[0] if dispatch_list else {}).get("acceptStatus"),
              (dispatch_list[0] if dispatch_list else {}).get("acceptStatusLabel"))

        status, res = call("PUT", "/orders/%s/accept" % o_main, token=engineer)
        check_code("T42 重复接单被状态机拒绝", 2002, res)

        status, res = call("PUT", "/orders/%s/accept" % o_main, token=user)
        check("T43 普通用户调用接单接口返回 403", "403/403", "%s/%s" % (status, res.get("code")))

        # 退回链：create → audit → dispatch → return → redispatch → accept
        o_return, _, _ = create_order(user, "退回单")
        ok(o_return, manager)
        dispatch(o_return, manager, engineer_id=3, priority=3)

        status, res = call("PUT", "/orders/%s/return" % o_return,
                           {"reason": ""}, token=engineer)
        check("T44 工程师退回不填原因被拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = call("PUT", "/orders/%s/return" % o_return,
                           {"reason": "缺少备用板卡，需先领料"}, token=engineer)
        check_code("T45 工程师退回成功", 200, res)

        d, _ = detail(manager, o_return)
        dispatch_list = d.get("dispatches") or []
        check("T46 退回后状态=已退回(90)且派单标记退回", "90/2/True",
              "%s/%s/%s" % (d.get("status"),
                            (dispatch_list[0] if dispatch_list else {}).get("acceptStatus"),
                            bool((dispatch_list[0] if dispatch_list else {}).get("rejectReason"))),
              (dispatch_list[0] if dispatch_list else {}).get("rejectReason"))

        status, res = dispatch(o_return, manager, engineer_id=3, priority=2,
                              remark="已领到备件，重新安排")
        check_code("T47 退回后可重新派单", 200, res)

        d, _ = detail(manager, o_return)
        dispatch_list = d.get("dispatches") or []
        check("T48 重新派单记录类型=转派(2)", "30/2",
              "%s/%s" % (d.get("status"),
                         (dispatch_list[0] if dispatch_list else {}).get("dispatchType")),
              "派单 %d 条" % len(dispatch_list))

        status, res = call("PUT", "/orders/%s/accept" % o_return, token=engineer)
        check("T49 重新派单后可再次接单（不卡死）", "200/40",
              "%s/%s" % (res.get("code"), (detail(engineer, o_return)[0]).get("status")))

        # ==================== 六、维修结果提交 ====================
        print("\n【六】维修结果提交（40 → 50）")

        status, res = call("PUT", "/orders/%s/submit" % o_return,
                           submit_body(finishDesc=""), token=engineer)
        check("T50 未填处理结果不能提交验收", "400", res.get("code"), res.get("message", ""))

        status, res = call("PUT", "/orders/%s/submit" % o_return,
                           submit_body(), token=engineer2)
        check("T51 非本单工程师提交维修记录返回 403", "403/403",
              "%s/%s" % (status, res.get("code")), res.get("message", ""))

        status, res = call("PUT", "/orders/%s/submit" % o_return, submit_body(), token=engineer)
        check_code("T52 提交维修结果成功", 200, res)

        d, _ = detail(user, o_return)
        check("T53 提交后状态=待验收(50)且维修字段落库", "50/True",
              "%s/%s" % (d.get("status"), bool(d.get("faultCause") and d.get("repairAction")
                                               and d.get("finishDesc"))),
              "故障原因：%s" % (d.get("faultCause") or "")[:20])
        check("T54 维修时长与完成时间落库", "45/True",
              "%s/%s" % (d.get("repairDuration"), d.get("finishTime") is not None))

        status, res = call("PUT", "/orders/%s/submit" % o_return, submit_body(), token=engineer)
        check_code("T55 重复提交维修结果被拒绝", 2002, res)

        # ==================== 七、验收 ====================
        print("\n【七】验收（50 → 60 / 90）")

        status, res = call("PUT", "/orders/%s/verify" % o_return, {"pass": True}, token=admin)
        check("T56 管理员不能冒充报修人验收", "403/403", "%s/%s" % (status, res.get("code")),
              res.get("message", ""))

        status, res = call("PUT", "/orders/%s/verify" % o_return, {"pass": False}, token=user)
        check("T57 验收不通过不填原因被拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = call("PUT", "/orders/%s/verify" % o_return,
                           {"pass": False, "remark": "无线信号仍然断流，请复查"}, token=user)
        check_code("T58 验收不通过成功", 200, res)

        d, _ = detail(user, o_return)
        check("T59 验收不通过后状态=已退回(90)", 90, d.get("status"))

        status, res = dispatch(o_return, manager, engineer_id=3, priority=1,
                               remark="用户反馈仍断流，加急复查")
        check("T60 验收不通过后可重新派单", "200/30",
              "%s/%s" % (res.get("code"), (detail(manager, o_return)[0]).get("status")))

        status, res = call("PUT", "/orders/%s/accept" % o_return, token=engineer)
        check("T61 重新派单后可再次接单", "200/40",
              "%s/%s" % (res.get("code"), (detail(engineer, o_return)[0]).get("status")))

        status, res = call("PUT", "/orders/%s/submit" % o_return,
                           submit_body(repairAction="更换无线 AP 并调整信道，复测无断流",
                                       finishDesc="连续 ping 30 分钟无丢包，用户确认可正常使用"),
                           token=engineer)
        check("T62 重新处理后再次提交维修结果", "200/50",
              "%s/%s" % (res.get("code"), (detail(engineer, o_return)[0]).get("status")))

        status, res = call("PUT", "/orders/%s/verify" % o_return,
                           {"pass": True, "remark": "已恢复正常，感谢"}, token=user)
        check_code("T63 验收通过成功", 200, res)

        d, _ = detail(user, o_return)
        check("T64 验收通过后状态=已完成(60)且验收时间落库", "60/True",
              "%s/%s" % (d.get("status"), d.get("verifyTime") is not None))

        status, res = call("PUT", "/orders/%s/verify" % o_return, {"pass": True}, token=user)
        check_code("T65 已完成工单不能重复验收", 2002, res)

        status, res = call("PUT", "/orders/%s/submit" % o_return, submit_body(), token=engineer)
        check_code("T66 已完成工单不能再次提交维修", 2002, res)

        status, res = call("PUT", "/orders/%s/accept" % o_return, token=engineer)
        check_code("T67 已完成工单不能再次接单", 2002, res)

        # 主流程单推进到已完成，用于评价与终态测试
        call("PUT", "/orders/%s/submit" % o_main, submit_body(), token=engineer)
        call("PUT", "/orders/%s/verify" % o_main, {"pass": True, "remark": "验收通过"}, token=user)

        # ==================== 八、评价 ====================
        print("\n【八】评价（每单一次）")

        o_eval_before, _, _ = create_order(user, "未完成评价")
        ok(o_eval_before, manager)
        dispatch(o_eval_before, manager, engineer_id=3)
        call("PUT", "/orders/%s/accept" % o_eval_before, token=engineer)
        status, res = call("PUT", "/orders/%s/evaluate" % o_eval_before,
                           {"score": 5, "qualityScore": 5, "speedScore": 5,
                            "attitudeScore": 5, "content": "x"}, token=user)
        check_code("T68 未完成工单不能评价", 2002, res)

        status, res = call("PUT", "/orders/%s/evaluate" % o_main,
                           {"score": 5, "qualityScore": 5, "speedScore": 5,
                            "attitudeScore": 5, "content": "处理很快"}, token=admin)
        check("T69 非报修人评价返回 403", "403/403", "%s/%s" % (status, res.get("code")),
              res.get("message", ""))

        status, res = call("PUT", "/orders/%s/evaluate" % o_main,
                           {"score": 5, "qualityScore": 5, "speedScore": 4,
                            "attitudeScore": 5, "content": "响应及时，处理专业"}, token=user)
        check_code("T70 报修人评价成功", 200, res)

        d, _ = detail(user, o_main)
        ev = d.get("evaluation") or {}
        check("T71 评价落库且综合评分正确", "1/5/4",
              "%s/%s/%s" % (d.get("evaluated"), ev.get("score"), ev.get("speedScore")),
              "评价人 %s" % ev.get("userName"))

        status, res = call("PUT", "/orders/%s/evaluate" % o_main,
                           {"score": 1, "qualityScore": 1, "speedScore": 1,
                            "attitudeScore": 1, "content": "重复评价"}, token=user)
        check_code("T72 重复评价被拒绝", 2002, res)

        status, res = call("PUT", "/orders/%s/evaluate" % o_main,
                           {"score": 5, "qualityScore": 5, "speedScore": 5,
                            "attitudeScore": 5}, token=user2)
        check("T73 他人不能评价本工单", "403/403", "%s/%s" % (status, res.get("code")))

        # ==================== 九、撤销与终态 ====================
        print("\n【九】撤销与终态保护（10/20 → 80）")

        o_cancel, _, _ = create_order(user, "撤销单")

        status, res = call("PUT", "/orders/%s/cancel" % o_cancel,
                           {"reason": "误报，问题已自行恢复"}, token=user2)
        check("T74 他人不能撤销本工单", "403/403", "%s/%s" % (status, res.get("code")),
              res.get("message", ""))

        status, res = call("PUT", "/orders/%s/cancel" % o_cancel,
                           {"reason": "误报，问题已自行恢复"}, token=user)
        check_code("T75 报修人撤销工单成功", 200, res)

        d, _ = detail(user, o_cancel)
        check("T76 撤销后状态=已取消(80)", 80, d.get("status"))

        status, res = call("PUT", "/orders/%s/cancel" % o_cancel, {"reason": "再撤一次"}, token=user)
        check_code("T77 已取消工单不能重复撤销", 2002, res)

        status, res = dispatch(o_cancel, manager)
        check_code("T78 已取消工单不能派单", 2002, res)

        status, res = call("PUT", "/orders/%s/audit" % o_cancel, {"pass": True}, token=manager)
        check_code("T79 已取消工单不能审核", 2002, res)

        status, res = dispatch(o_reject, manager)
        check_code("T80 已驳回工单不能直接派单", 2002, res)

        status, res = call("PUT", "/orders/%s/submit" % o_reject, submit_body(), token=engineer)
        check("T81 已驳回工单不能直接进入处理中（未派单，业务身份校验拦截）", "403/403",
              "%s/%s" % (status, res.get("code")), res.get("message", ""))

        status, res = dispatch(o_main, manager)
        check_code("T82 已完成工单不能再次派单", 2002, res)

        # ==================== 十、并发 ====================
        print("\n【十】并发派单 / 接单 / 评价")

        o_cd, _, _ = create_order(user, "并发派单")
        ok(o_cd, manager)
        pair = parallel([
            lambda: dispatch(o_cd, manager, engineer_id=3, priority=2, remark="并发A"),
            lambda: dispatch(o_cd, manager, engineer_id=5, priority=1, remark="并发B"),
        ])
        codes = sorted(r.get("code") for _, r in pair)
        check("T83 并发派单只有一次成功", "[200, 2002]", codes)
        d, _ = detail(manager, o_cd)
        check("T84 并发派单后仅一条有效派单", "30/1",
              "%s/%s" % (d.get("status"), len(d.get("dispatches") or [])),
              "失败请求的派单记录已随事务回滚")

        o_cc, _, _ = create_order(user, "并发接单")
        ok(o_cc, manager)
        dispatch(o_cc, manager, engineer_id=3)
        pair = parallel([
            lambda: call("PUT", "/orders/%s/accept" % o_cc, token=engineer),
            lambda: call("PUT", "/orders/%s/accept" % o_cc, token=engineer),
        ])
        codes = sorted(r.get("code") for _, r in pair)
        check("T85 并发接单只有一次成功", "[200, 2002]", codes)
        d, _ = detail(engineer, o_cc)
        accept_logs = [p for p in (d.get("processes") or []) if p.get("processType") == 5]
        check("T86 并发接单只产生一条接单记录", "40/1",
              "%s/%s" % (d.get("status"), len(accept_logs)),
              "状态被覆盖或重复流转都可被此断言捕获")

        o_ce, _, _ = create_order(user, "并发评价")
        ok(o_ce, manager)
        dispatch(o_ce, manager, engineer_id=3)
        call("PUT", "/orders/%s/accept" % o_ce, token=engineer)
        call("PUT", "/orders/%s/submit" % o_ce, submit_body(), token=engineer)
        call("PUT", "/orders/%s/verify" % o_ce, {"pass": True}, token=user)
        pair = parallel([
            lambda: call("PUT", "/orders/%s/evaluate" % o_ce,
                         {"score": 5, "qualityScore": 5, "speedScore": 5,
                          "attitudeScore": 5, "content": "并发A"}, token=user),
            lambda: call("PUT", "/orders/%s/evaluate" % o_ce,
                         {"score": 4, "qualityScore": 4, "speedScore": 4,
                          "attitudeScore": 4, "content": "并发B"}, token=user),
        ])
        codes = sorted(r.get("code") for _, r in pair)
        check("T87 并发评价只有一次成功", "[200, 2002]", codes)
        d, _ = detail(user, o_ce)
        check("T88 并发评价只落一条评价记录", "1/True",
              "%s/%s" % (d.get("evaluated"), d.get("evaluation") is not None))

        # ==================== 十一、一致性 ====================
        print("\n【十一】状态与流转记录一致性")

        consistency_ok = True
        broken = []
        for oid in (o_main, o_return, o_cancel, o_reject):
            d, _ = detail(admin, oid)
            procs = d.get("processes") or []
            if not procs:
                consistency_ok = False
                broken.append("%s 无流转记录" % oid)
                continue
            # 最新流转记录的目标状态 == 工单当前状态
            if procs[-1].get("newStatus") != d.get("status"):
                consistency_ok = False
                broken.append("%s 末条流转 %s≠当前 %s" % (oid, procs[-1].get("newStatus"), d.get("status")))
            # 相邻记录首尾相接
            for i in range(1, len(procs)):
                if procs[i].get("oldStatus") != procs[i - 1].get("newStatus"):
                    consistency_ok = False
                    broken.append("%s 第%d条断链" % (oid, i + 1))
            if procs[0].get("newStatus") != 10:
                consistency_ok = False
                broken.append("%s 首条非待审核" % oid)
        check("T89 工单状态与流转记录完全一致", "True", consistency_ok,
              "；".join(broken) if broken else "主流程/退回/撤销/驳回 4 单链路完整")

        d, _ = detail(admin, o_return)
        expect_chain = [10, 20, 30, 90, 30, 40, 50, 90, 30, 40, 50, 60]
        actual_chain = [p.get("newStatus") for p in (d.get("processes") or [])]
        check("T90 退回单完整流转链", str(expect_chain), str(actual_chain),
              "审核→派单→退回→重派→接单→维修→验收不过→重派→接单→维修→验收")

        d, _ = detail(admin, o_main)
        dev_now = data_of(call("GET", "/devices/%s" % d.get("deviceId"), token=admin)[1])
        check("T91 工单与设备关联正确",
              "%s/%s/%s" % (dev_now.get("buildingId"), dev_now.get("floorId"), dev_now.get("roomId")),
              "%s/%s/%s" % (d.get("buildingId"), d.get("floorId"), d.get("roomId")),
              "%s（%s）" % (d.get("deviceName"), d.get("deviceIp")))

        status, res = call("GET", "/orders/engineer-options", token=manager)
        engineers = data_of(res) or []
        ids = set(e.get("engineerId") for e in engineers)
        check("T92 可选工程师列表只含 ENGINEER 角色", "200/True",
              "%s/%s" % (status, bool(engineers) and ids.issubset({3, 5, 6})),
              "共 %d 人，待处理数已按实时工单累加" % len(engineers))

        # ==================== 十二、角色权限 ====================
        print("\n【十二】四角色越权 403")

        status, res = call("GET", "/orders/stats", token=user)
        check("T93 普通用户无工单统计权限", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("GET", "/orders/engineer-options", token=user)
        check("T94 普通用户无工程师下拉权限", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("GET", "/orders/engineer-options", token=engineer)
        check("T95 工程师无派单权限", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("GET", "/orders/workbench", token=manager)
        check("T96 园区管理员无工程师工作台权限", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("PUT", "/orders/%s/accept" % o_main, token=manager)
        check("T97 园区管理员无接单接口权限", "403/403", "%s/%s" % (status, res.get("code")))

        status, res = call("GET", "/orders/workbench", token=engineer)
        check("T98 工程师工作台可正常访问", "200/200", "%s/%s" % (status, res.get("code")),
              "待接单 %s / 处理中 %s / 待验收 %s" % (
                  data_of(res).get("pendingAcceptCount"),
                  data_of(res).get("processingCount"),
                  data_of(res).get("pendingVerifyCount")))

        status, res = call("GET", "/orders/page?page=1&size=5")
        check("T99 未登录访问工单列表返回 401", "401/401", "%s/%s" % (status, res.get("code")))

        status, res = call("GET", "/orders/stats")
        check("T100 未登录访问统计返回 401", "401/401", "%s/%s" % (status, res.get("code")))

        status, res = call("POST", "/orders", {
            "title": "越权报修", "faultTypeId": 1, "faultDesc": "x",
            "faultTime": now_str(-30), "deviceId": 1,
        }, token=manager)
        check("T101 园区管理员未授予报修权限，创建工单返回 403", "403/403",
              "%s/%s" % (status, res.get("code")))

        # ==================== 十三、附件上传 ====================
        print("\n【十三】附件上传安全校验")

        png = b"\x89PNG\r\n\x1a\n" + b"\x00" * 200
        status, res = upload("shot.png", png, "image/png", user)
        up_url = data_of(res).get("url") or ""
        check("T102 合法 PNG 上传成功", "200/True", "%s/%s" % (status, up_url.startswith("/api/files/")),
              up_url)

        if up_url:
            try:
                with urllib.request.urlopen(BASE.replace("/api", "") + up_url, timeout=10) as r:
                    code = r.status
            except urllib.error.HTTPError as e:
                code = e.code
            check("T103 上传文件可通过静态映射访问", 200, code)

        status, res = upload("note.txt", b"this is a plain text file, not an image", "text/plain", user)
        check("T104 非图片文件被拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = upload("fake.jpg", b"<?php echo 1; ?> not an image at all", "image/jpeg", user)
        check("T105 伪造扩展名（真实类型校验）被拒绝", "400", res.get("code"), res.get("message", ""))

        big = b"\x89PNG\r\n\x1a\n" + b"\x00" * (6 * 1024 * 1024)
        status, res = upload("big.png", big, "image/png", user)
        check("T106 超过 5MB 的文件被拒绝", "400", res.get("code"), res.get("message", ""))

        status, res = upload("shot.png", png, "image/png", None)
        check("T107 未登录上传返回 401", "401/401", "%s/%s" % (status, res.get("code")))

        # ==================== 十四、统计口径 ====================
        print("\n【十四】统计口径一致性")

        status, res = call("GET", "/orders/stats", token=admin)
        stats = data_of(res)
        bucket_sum = sum(int(stats.get(k) or 0) for k in (
            "pendingAudit", "pendingDispatch", "pendingAccept", "processing",
            "pendingVerify", "completed", "rejected", "cancelled", "returned"))
        check("T108 各状态数量之和等于工单总数", stats.get("total"), bucket_sum,
              "待审核 %s，待派单 %s，处理中 %s，待验收 %s，已完成 %s" % (
                  stats.get("pendingAudit"), stats.get("pendingDispatch"),
                  stats.get("processing"), stats.get("pendingVerify"), stats.get("completed")))

        status, res = call("GET", "/orders/page?page=1&size=1", token=admin)
        page_total = data_of(res).get("total")
        check("T109 统计总数与分页总数一致", page_total, stats.get("total"))

        status, res = call("GET", "/orders/stats", token=engineer)
        eng_stats = data_of(res)
        status, res2 = call("GET", "/orders/page?page=1&size=1", token=engineer)
        check("T110 工程师统计只覆盖本人范围", data_of(res2).get("total"), eng_stats.get("total"),
              "工程师可见 %s 单" % eng_stats.get("total"))

        check("T111 平均评分在 0-5 区间", "True",
              0 <= float(stats.get("avgScore") or 0) <= 5, "平均分 %s" % stats.get("avgScore"))

    finally:
        print("\n" + "-" * 96)
        print("本次自测创建的工单 ID：%s" % created_orders)
        print("如需清理：DELETE FROM maintenance_order WHERE id IN (%s);"
              % ",".join(str(i) for i in created_orders))

    # ==================== 汇总 ====================
    print()
    print(f"{'#':>4}  {'用例':<44}{'期望':<18}{'实际':<20}结果  说明")
    print("-" * 128)
    for item in results:
        no, name, expect, actual, result, desc = item
        print(f"{no:>4}  {name:<44}{expect:<18}{actual:<20}{result}  {desc}")

    passed = sum(1 for r in results if r[4] == "PASS")
    print("-" * 128)
    print(f"合计 {len(results)} 项，通过 {passed} 项，失败 {len(results) - passed} 项")
    if passed != len(results):
        print("失败用例：")
        for item in results:
            if item[4] == "FAIL":
                print("  #%s %s｜期望 %s，实际 %s｜%s" % (item[0], item[1], item[2], item[3], item[5]))
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
