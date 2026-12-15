import request from './request'

/**
 * 监控大屏数据聚合。
 * 所有数值来自后端真实接口，不使用静态假数据。
 * 普通用户已移除 screen:view 菜单权限，可进入的为管理员 / 园区管理 / 工程师，
 * 但仍用 allSettled + silent 请求：单个模块 403 时返回 null，
 * 页面显示「当前角色无数据权限」，不编造数据、不弹错误提示。
 */
const silent = { silent: true }

const pick = (r, fallback = null) =>
  r.status === 'fulfilled' && r.value?.code === 200 ? (r.value.data ?? fallback) : fallback

export async function fetchScreenData() {
  const [device, alarm, order, recent, buildings, devices, monitor, notify] = await Promise.allSettled([
    request.get('/devices/stats', silent),
    request.get('/alarms/stats', silent),
    request.get('/orders/stats', silent),
    request.get('/alarms/page', { params: { page: 1, size: 6, orderBy: 'first_time', sortOrder: 'desc' }, ...silent }),
    request.get('/park/buildings/options', silent),
    request.get('/devices/page', { params: { page: 1, size: 60 }, ...silent }),
    request.get('/monitor/status', silent),
    request.get('/notifications/unread-count', silent)
  ])

  const deviceData = pick(device)
  const alarmData = pick(alarm)
  const orderData = pick(order)
  const recentData = pick(recent)
  const buildingData = pick(buildings, [])
  const devicePage = pick(devices)
  const monitorData = pick(monitor)
  const unread = pick(notify)

  return {
    device: deviceData,
    alarm: alarmData,
    order: orderData,
    recentAlarms: recentData?.records || null,
    buildings: buildingData || null,
    devices: devicePage?.records || null,
    totalDevices: devicePage?.total ?? deviceData?.total ?? null,
    monitor: monitorData,
    unread,
    // 明确记录哪些模块因权限不足没有数据，供页面展示
    denied: {
      device: !deviceData,
      alarm: !alarmData,
      order: !orderData,
      buildings: !buildingData
    }
  }
}

/** 3D 场景点击楼宇时，按需拉取该楼宇的设备与告警 */
export async function fetchBuildingDetail(buildingId) {
  const [dev, alarms] = await Promise.allSettled([
    request.get('/devices/page', { params: { page: 1, size: 1, buildingId }, ...silent }),
    request.get('/alarms/page', { params: { page: 1, size: 5, buildingId }, ...silent })
  ])
  return {
    deviceCount: pick(dev)?.total ?? null,
    alarms: pick(alarms)?.records || []
  }
}
