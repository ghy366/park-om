export const ALARM_LEVELS = [
  { value: 1, label: '紧急', tone: 'danger', color: '#f04438' },
  { value: 2, label: '严重', tone: 'warning', color: '#f79009' },
  { value: 3, label: '警告', tone: 'primary', color: '#1e6fff' },
  { value: 4, label: '提示', tone: 'info', color: '#667085' }
]

export const ALARM_STATUS = [
  { value: 0, label: '未确认', tone: 'warning' },
  { value: 1, label: '已确认', tone: 'primary' },
  { value: 2, label: '处理中', tone: 'primary' },
  { value: 3, label: '已恢复', tone: 'success' },
  { value: 4, label: '已关闭', tone: 'info' }
]

export const ALARM_TYPES = [
  { value: 1, label: '设备离线' },
  { value: 2, label: 'CPU 使用率过高' },
  { value: 3, label: '内存使用率过高' },
  { value: 4, label: '网络接口异常' },
  { value: 5, label: '网络丢包率过高' },
  { value: 6, label: '网络延迟过高' },
  { value: 7, label: '设备温度过高' },
  { value: 8, label: '电源异常' },
  { value: 9, label: '设备故障' }
]

export const ALARM_SOURCES = [
  { value: 1, label: '模拟监控 MOCK' },
  { value: 2, label: '人工上报' },
  { value: 3, label: 'SNMP 采集（预留）' }
]

export const METRIC_OPTIONS = [
  { value: 'ONLINE', label: '在线状态', unit: '' },
  { value: 'CPU', label: 'CPU 使用率', unit: '%' },
  { value: 'MEMORY', label: '内存使用率', unit: '%' },
  { value: 'PACKET_LOSS', label: '丢包率', unit: '%' },
  { value: 'LATENCY', label: '网络延迟', unit: 'ms' },
  { value: 'TEMPERATURE', label: '设备温度', unit: '℃' },
  { value: 'INTERFACE', label: '接口状态', unit: '' }
]

export const NOTIFY_TYPES = [
  { value: 'NEW_ALARM', label: '新告警' },
  { value: 'URGENT_ALARM', label: '紧急告警' },
  { value: 'ALARM_RECOVER', label: '告警恢复' },
  { value: 'ORDER_CREATED', label: '工单创建' },
  { value: 'ORDER_STATUS', label: '工单状态变化' },
  { value: 'ORDER_VERIFY', label: '工单验收' },
  { value: 'SYSTEM', label: '系统通知' }
]

export const levelLabel = (v) => ALARM_LEVELS.find((i) => i.value === v)?.label || '未知'
export const levelTone = (v) => ALARM_LEVELS.find((i) => i.value === v)?.tone || 'info'
export const levelColor = (v) => ALARM_LEVELS.find((i) => i.value === v)?.color || '#667085'
export const statusLabel = (v) => ALARM_STATUS.find((i) => i.value === v)?.label || '未知'
export const statusTone = (v) => ALARM_STATUS.find((i) => i.value === v)?.tone || 'info'
export const typeLabel = (v) => ALARM_TYPES.find((i) => i.value === v)?.label || '未知'
export const sourceLabel = (v) => ALARM_SOURCES.find((i) => i.value === v)?.label || '未知'
export const notifyLabel = (v) => NOTIFY_TYPES.find((i) => i.value === v)?.label || v
export const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 19) : '—')
export const fmtShort = (v) => (v ? String(v).replace('T', ' ').slice(5, 16) : '—')
