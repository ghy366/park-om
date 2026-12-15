#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
第四阶段接口自动化测试
覆盖：园区信息、楼宇/楼层/机房 CRUD、设备 CRUD、唯一性校验、位置完整性、
      删除关联限制、状态变更留痕、四角色权限、数据一致性
运行：python scripts/api-test-phase4.py
依赖：仅 Python 标准库 + 已启动的后端服务
"""
import json
import os
import random
import sys
import time
import urllib.error
import urllib.request

BASE = os.environ.get("API_BASE", "http://localhost:8080/api")

results = []
seq = 0


def call(method, path, body=None, token=None, timeout=20):
    url = BASE + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    req.add_header("User-Agent", "ParkOmApiTest-P4/1.0 (Apifox-equivalent)")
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


def login(username, password="123456"):
    status, res = call("POST", "/auth/login", {"username": username, "password": password})
    return (res.get("data") or {}).get("token", "")


def data_of(res):
    return res.get("data") or {}


def main():
    suffix = time.strftime("%H%M%S")
    rand = random.randint(10, 90)
    building_code = "T" + suffix
    room_code = "TR" + suffix
    device_code = "TD" + suffix
    device_code2 = "TD" + suffix + "B"
    device_ip = f"10.99.{rand}.{int(suffix[-2:]) % 200 + 20}"
    device_mac = "02-00-1A-%02X-%02X-%02X" % (
        int(suffix[-6:-4]) % 200, int(suffix[-4:-2]) % 200, int(suffix[-2:]) % 200)

    admin = login("admin")
    manager = login("manager")
    engineer = login("engineer")
    normal_user = login("user")

    print("=" * 78)
    print("第四阶段接口测试 · 智慧园区网络运维工单系统")
    print("=" * 78)

    created = {"building": None, "floor": None, "room": None, "device": None, "manager_building": None}

    try:
        # ---------------- 园区信息 ----------------
        status, res = call("GET", "/park/info", token=admin)
        info = data_of(res)
        check("1. 园区信息查询（含资源统计）", "200/200/3",
              f"{status}/{res.get('code')}/{info.get('buildingCount')}",
              f"设备 {info.get('deviceCount')} 台，在线率 {info.get('onlineRate')}%")

        where = f"API 自测 {suffix}"
        status, res = call("PUT", "/park/info", {
            "parkName": info.get("parkName"),
            "address": info.get("address"),
            "area": info.get("area"),
            "managerName": info.get("managerName"),
            "managerPhone": info.get("managerPhone"),
            "description": where,
        }, token=admin)
        check("2. 园区信息编辑（管理员）", "200/200", f"{status}/{res.get('code')}")

        status, res = call("GET", "/park/info", token=admin)
        check("2.1 园区信息修改已持久化", where, (data_of(res)).get("description"),
              "写后读一致")

        # 还原简介，避免污染演示数据
        call("PUT", "/park/info", {
            "parkName": info.get("parkName"),
            "address": info.get("address"),
            "area": info.get("area"),
            "managerName": info.get("managerName"),
            "managerPhone": info.get("managerPhone"),
            "description": info.get("description"),
        }, token=admin)

        # ---------------- 资源树 ----------------
        status, res = call("GET", "/park/tree", token=admin)
        tree = data_of(res)
        chain = tree.get("children") or []
        first_floor = (chain[0].get("children") or [{}])[0] if chain else {}
        first_room = (first_floor.get("children") or [{}])[0] if first_floor else {}
        has_device_leaf = bool(first_room.get("children"))
        check("3. 资源树五级结构", "200/True", f"{status}/{has_device_leaf}",
              f"园区→{len(chain)} 栋楼宇，楼宇→{(chain[0].get('children') or []) and len(chain[0]['children'])} 层，机房→设备叶子节点")

        # ---------------- 楼宇 ----------------
        status, res = call("GET", "/park/buildings?page=1&size=10", token=admin)
        check("4. 楼宇分页查询", "200/200", f"{status}/{res.get('code')}",
              f"共 {(data_of(res)).get('total')} 栋")

        status, res = call("GET", "/park/buildings?page=1&size=10&keyword=%E7%A0%94%E5%8F%91", token=admin)
        check("4.1 楼宇关键字搜索", "200/200", f"{status}/{res.get('code')}",
              f"命中 {(data_of(res)).get('total')} 栋")

        status, res = call("POST", "/park/buildings", {
            "buildingCode": building_code,
            "buildingName": "测试楼" + suffix,
            "buildingType": "办公",
            "address": "测试区 1 号",
            "managerName": "测试负责人",
            "managerPhone": "13800000099",
            "description": "第四阶段接口测试临时楼宇",
            "status": 1,
        }, token=admin)
        created["building"] = data_of(res) if status == 200 else None
        check("5. 新增楼宇", "200/200", f"{status}/{res.get('code')}", f"id={created['building']}")

        status, res = call("POST", "/park/buildings", {
            "buildingCode": building_code,
            "buildingName": "重复编号楼",
            "buildingType": "办公",
            "status": 1,
        }, token=admin)
        check("5.1 楼宇编号唯一性校验", "409/2003", f"{status}/{res.get('code')}",
              res.get("message", ""))

        status, res = call("PUT", f"/park/buildings/{created['building']}", {
            "buildingCode": building_code,
            "buildingName": "测试楼" + suffix + "（改）",
            "buildingType": "研发",
            "address": "测试区 2 号",
            "managerName": "测试负责人",
            "managerPhone": "13800000099",
            "description": "已编辑",
            "status": 1,
        }, token=admin)
        check("6. 编辑楼宇", "200/200", f"{status}/{res.get('code')}")

        # ---------------- 楼层 ----------------
        status, res = call("POST", "/park/floors", {
            "buildingId": created["building"],
            "floorNo": 1,
            "floorName": "测试1层",
            "area": 800,
            "usageType": "办公",
            "description": "测试楼层",
        }, token=admin)
        created["floor"] = data_of(res) if status == 200 else None
        check("7. 新增楼层", "200/200", f"{status}/{res.get('code')}", f"id={created['floor']}")

        status, res = call("POST", "/park/floors", {
            "buildingId": created["building"], "floorNo": 1, "floorName": "重复楼层",
        }, token=admin)
        check("7.1 同楼宇楼层号唯一性校验", "409/2003", f"{status}/{res.get('code')}", res.get("message", ""))

        status, res = call("GET", f"/park/buildings/{created['building']}", token=admin)
        check("7.2 楼层数自动维护", 1, (data_of(res)).get("floorCount"))

        status, res = call("PUT", f"/park/floors/{created['floor']}", {
            "buildingId": created["building"], "floorNo": 1, "floorName": "测试1层（改）",
            "area": 820, "usageType": "实验", "description": "已编辑",
        }, token=admin)
        check("8. 编辑楼层", "200/200", f"{status}/{res.get('code')}")

        # ---------------- 机房 ----------------
        status, res = call("POST", "/park/rooms", {
            "buildingId": created["building"],
            "floorId": created["floor"],
            "roomCode": room_code,
            "roomName": "测试机房",
            "roomType": "楼层机房",
            "location": "测试楼1层东侧",
            "managerName": "测试负责人",
            "managerPhone": "13800000099",
            "area": 30,
            "temperature": 23.5,
            "humidity": 45,
            "status": 1,
            "remark": "测试机房",
        }, token=admin)
        created["room"] = data_of(res) if status == 200 else None
        check("9. 新增机房（含负责人/位置）", "200/200", f"{status}/{res.get('code')}",
              f"id={created['room']}")

        status, res = call("POST", "/park/rooms", {
            "buildingId": created["building"], "floorId": created["floor"],
            "roomCode": room_code, "roomName": "重复编号机房", "roomType": "弱电间", "status": 1,
        }, token=admin)
        check("9.1 机房编号唯一性校验", "409/2003", f"{status}/{res.get('code')}", res.get("message", ""))

        status, res = call("POST", "/park/rooms", {
            "buildingId": 1, "floorId": created["floor"],
            "roomCode": room_code + "X", "roomName": "位置不匹配机房",
            "roomType": "弱电间", "status": 1,
        }, token=admin)
        check("9.2 机房位置完整性校验（楼层不属于该楼宇）", "400/2001",
              f"{status}/{res.get('code')}", res.get("message", ""))

        # ---------------- 删除关联限制 ----------------
        status, res = call("DELETE", "/park/buildings/1", token=admin)
        check("10. 删除有设备的楼宇被拒绝", "400/2001", f"{status}/{res.get('code')}",
              res.get("message", ""))

        status, res = call("DELETE", "/park/rooms/1", token=admin)
        check("10.1 删除有设备的机房被拒绝", "400/2001", f"{status}/{res.get('code')}",
              res.get("message", ""))

        status, res = call("DELETE", f"/park/floors/{created['floor']}", token=admin)
        check("10.2 删除有机房的楼层被拒绝", "400/2001", f"{status}/{res.get('code')}",
              res.get("message", ""))

        # ---------------- 设备 ----------------
        status, res = call("GET", "/devices/page?page=1&size=5", token=admin)
        check("11. 设备分页查询", "200/200", f"{status}/{res.get('code')}",
              f"共 {(data_of(res)).get('total')} 台")

        status, res = call("GET", "/devices/page?page=1&size=50&status=2", token=admin)
        records = (data_of(res)).get("records") or []
        all_fault = bool(records) and all(r.get("status") == 2 for r in records)
        check("11.1 设备状态筛选", "200/True", f"{status}/{all_fault}",
              f"故障设备 {(data_of(res)).get('total')} 台")

        status, res = call("GET", "/devices/page?page=1&size=50&ip=10.10.1.1", token=admin)
        check("11.2 设备 IP 搜索", "200/200", f"{status}/{res.get('code')}",
              f"命中 {(data_of(res)).get('total')} 台")

        status, res = call("GET", "/devices/stats", token=admin)
        stats = data_of(res)
        check("12. 设备状态统计", "200/40", f"{status}/{stats.get('total')}",
              f"在线 {stats.get('online')}，离线 {stats.get('offline')}，故障 {stats.get('fault')}，维护 {stats.get('maintenance')}，在线率 {stats.get('onlineRate')}%")

        status, res = call("GET", "/devices/1", token=admin)
        detail = data_of(res)
        check("13. 设备详情聚合（工单/告警/维修/状态历史）", "200/True",
              f"{status}/{all(k in detail for k in ('orders', 'alarms', 'repairHistory', 'statusLogs'))}",
              f"工单 {len(detail.get('orders') or [])}，告警 {len(detail.get('alarms') or [])}，状态记录 {len(detail.get('statusLogs') or [])}")

        status, res = call("POST", "/devices", {
            "deviceCode": device_code,
            "deviceName": "测试接入交换机",
            "deviceTypeId": 1,
            "brand": "华为",
            "model": "S5735-L24T4S",
            "ipAddress": device_ip,
            "macAddress": device_mac,
            "buildingId": created["building"],
            "floorId": created["floor"],
            "roomId": created["room"],
            "installPosition": "测试机柜 1-01",
            "status": 1,
            "firmware": "V200R021C00",
            "portCount": 24,
            "purchaseDate": "2025-01-10",
            "warrantyDate": "2028-01-10",
            "remark": "第四阶段接口测试设备",
        }, token=admin)
        created["device"] = data_of(res) if status == 200 else None
        check("14. 新增设备（位置链路完整）", "200/200", f"{status}/{res.get('code')}",
              f"id={created['device']}")

        status, res = call("POST", "/devices", {
            "deviceCode": device_code2,
            "deviceName": "重复 IP 设备",
            "deviceTypeId": 1,
            "ipAddress": device_ip,
            "macAddress": "02-00-1A-AA-BB-CC",
            "buildingId": created["building"],
            "floorId": created["floor"],
            "status": 1,
        }, token=admin)
        check("14.1 设备 IP 唯一性校验", "409/2003", f"{status}/{res.get('code')}", res.get("message", ""))

        status, res = call("POST", "/devices", {
            "deviceCode": device_code2,
            "deviceName": "重复 MAC 设备",
            "deviceTypeId": 1,
            "ipAddress": f"10.99.{rand}.{(int(suffix[-2:]) % 200) + 120}",
            "macAddress": device_mac,
            "buildingId": created["building"],
            "floorId": created["floor"],
            "status": 1,
        }, token=admin)
        check("14.2 设备 MAC 唯一性校验", "409/2003", f"{status}/{res.get('code')}", res.get("message", ""))

        status, res = call("POST", "/devices", {
            "deviceCode": device_code2,
            "deviceName": "位置不匹配设备",
            "deviceTypeId": 1,
            "ipAddress": f"10.99.{rand}.{(int(suffix[-2:]) % 200) + 130}",
            "buildingId": 1,
            "floorId": created["floor"],
            "status": 1,
        }, token=admin)
        check("14.3 设备位置完整性校验（楼宇与楼层不匹配）", "400/2001",
              f"{status}/{res.get('code')}", res.get("message", ""))

        status, res = call("PUT", f"/devices/{created['device']}", {
            "deviceCode": device_code,
            "deviceName": "测试接入交换机（改）",
            "deviceTypeId": 1,
            "brand": "华为",
            "model": "S5735-L24T4S-A1",
            "ipAddress": device_ip,
            "macAddress": device_mac,
            "buildingId": created["building"],
            "floorId": created["floor"],
            "roomId": created["room"],
            "installPosition": "测试机柜 1-02",
            "status": 1,
            "portCount": 24,
            "remark": "已编辑",
        }, token=admin)
        check("15. 编辑设备", "200/200", f"{status}/{res.get('code')}")

        status, res = call("PUT", f"/devices/{created['device']}/status",
                           {"status": 3, "reason": "接口测试：模拟计划维护"}, token=admin)
        check("16. 变更设备状态（在线→维护中）", "200/200", f"{status}/{res.get('code')}")

        status, res = call("GET", f"/devices/{created['device']}/status-logs", token=admin)
        logs = data_of(res) or []
        latest = logs[0] if logs else {}
        check("16.1 状态变更写入历史", "3/维护中/True",
              f"{latest.get('newStatus')}/{latest.get('newStatusName')}/{latest.get('oldStatus') == 1}",
              f"共 {len(logs)} 条状态记录")

        status, res = call("GET", f"/devices/{created['device']}", token=admin)
        check("16.2 设备详情状态同步", "维护中", (data_of(res)).get("statusName"))

        # ---------------- 清理临时资源 ----------------
        status, res = call("DELETE", f"/devices/{created['device']}", token=admin)
        check("17. 删除设备（逻辑删除）", "200/200", f"{status}/{res.get('code')}")
        created["device"] = None

        status, res = call("DELETE", f"/park/rooms/{created['room']}", token=admin)
        check("17.1 删除无机房设备的机房", "200/200", f"{status}/{res.get('code')}")

        status, res = call("DELETE", f"/park/floors/{created['floor']}", token=admin)
        check("17.2 删除无下级楼层", "200/200", f"{status}/{res.get('code')}")

        status, res = call("DELETE", f"/park/buildings/{created['building']}", token=admin)
        check("17.3 删除无下级楼宇", "200/200", f"{status}/{res.get('code')}")

        status, res = call("GET", f"/park/buildings/{created['building']}", token=admin)
        check("17.4 删除后查询返回 404", "404/404", f"{status}/{res.get('code')}")

        # ---------------- 四角色权限 ----------------
        status, res = call("GET", "/devices/page?page=1&size=5", token=engineer)
        check("18. 运维工程师可查看设备列表", "200/200", f"{status}/{res.get('code')}")

        status, res = call("GET", "/devices/1", token=engineer)
        check("18.1 运维工程师可查看设备详情", "200/200", f"{status}/{res.get('code')}")

        status, res = call("POST", "/devices", {
            "deviceCode": device_code2, "deviceName": "工程师越权新增", "deviceTypeId": 1,
            "ipAddress": "10.99.250.250", "buildingId": 1, "floorId": 1, "status": 1,
        }, token=engineer)
        check("18.2 运维工程师不能新增设备", "403/403", f"{status}/{res.get('code')}",
              res.get("message", ""))

        status, res = call("PUT", "/devices/1/status", {"status": 0}, token=engineer)
        check("18.3 运维工程师不能变更设备状态", "403/403", f"{status}/{res.get('code')}")

        status, res = call("GET", "/park/buildings?page=1&size=5", token=engineer)
        check("18.4 运维工程师无园区资源权限", "403/403", f"{status}/{res.get('code')}")

        status, res = call("GET", "/park/info", token=normal_user)
        check("19. 普通用户无园区资源权限", "403/403", f"{status}/{res.get('code')}")

        status, res = call("GET", "/devices/page?page=1&size=5", token=normal_user)
        check("19.1 普通用户无设备管理权限", "403/403", f"{status}/{res.get('code')}")

        status, res = call("GET", "/devices/page?page=1&size=5")
        check("19.2 未登录访问设备接口返回 401", "401/401", f"{status}/{res.get('code')}")

        status, res = call("POST", "/park/buildings", {
            "buildingCode": "M" + suffix,
            "buildingName": "管理员权限验证楼",
            "buildingType": "办公",
            "status": 1,
        }, token=manager)
        created["manager_building"] = data_of(res) if status == 200 else None
        check("20. 园区管理员可新增楼宇", "200/200", f"{status}/{res.get('code')}")

        status, res = call("DELETE", f"/park/buildings/{created['manager_building']}", token=manager)
        check("20.1 园区管理员可删除空楼宇", "200/200", f"{status}/{res.get('code')}")
        created["manager_building"] = None

        status, res = call("DELETE", "/park/buildings/1", token=manager)
        check("20.2 园区管理员删除有设备楼宇被拒绝", "400/2001", f"{status}/{res.get('code')}",
              res.get("message", ""))

    finally:
        # 兜底清理，避免测试失败留下脏数据
        try:
            if created["device"]:
                call("DELETE", f"/devices/{created['device']}", token=admin)
            if created["room"]:
                call("DELETE", f"/park/rooms/{created['room']}", token=admin)
            if created["floor"]:
                call("DELETE", f"/park/floors/{created['floor']}", token=admin)
            if created["building"]:
                call("DELETE", f"/park/buildings/{created['building']}", token=admin)
            if created["manager_building"]:
                call("DELETE", f"/park/buildings/{created['manager_building']}", token=admin)
        except Exception as e:
            print("清理临时数据失败:", e)

    # ---------------- 汇总 ----------------
    print()
    print(f"{'#':>3}  {'用例':<42} {'期望':<16} {'实际':<20} 结果  说明")
    print("-" * 118)
    for item in results:
        no, name, expect, actual, result, detail = item
        print(f"{no:>3}  {name:<42} {expect:<16} {actual:<20} {result}  {detail}")

    passed = sum(1 for r in results if r[4] == "PASS")
    print("-" * 118)
    print(f"合计 {len(results)} 项，通过 {passed} 项，失败 {len(results) - passed} 项")
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
