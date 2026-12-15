/**
 * 工单状态与优先级字典
 * 与后端 OrderStatus / OrderPriority 枚举保持一致，只做展示映射，不参与业务判断
 */
export const ORDER_STATUS = {
  10: { label: '待审核', tone: 'audit' },
  20: { label: '待派单', tone: 'dispatch' },
  30: { label: '待接单', tone: 'accept' },
  40: { label: '处理中', tone: 'processing' },
  50: { label: '待验收', tone: 'verify' },
  60: { label: '已完成', tone: 'done' },
  70: { label: '已驳回', tone: 'rejected' },
  80: { label: '已取消', tone: 'cancelled' },
  90: { label: '已退回', tone: 'returned' }
}

export const PRIORITY = {
  1: { label: '紧急', tone: 'urgent' },
  2: { label: '高', tone: 'high' },
  3: { label: '普通', tone: 'normal' },
  4: { label: '低', tone: 'low' }
}

export const PRIORITY_OPTIONS = [
  { value: 1, label: '紧急' },
  { value: 2, label: '高' },
  { value: 3, label: '普通' },
  { value: 4, label: '低' }
]

/** 状态筛选项（列表页用） */
export const STATUS_OPTIONS = Object.entries(ORDER_STATUS).map(([value, item]) => ({
  value: Number(value),
  label: item.label
}))

export const statusLabel = (status) => ORDER_STATUS[status]?.label || '未知状态'

export const statusTone = (status) => ORDER_STATUS[status]?.tone || 'cancelled'

export const priorityLabel = (priority) => PRIORITY[priority]?.label || '普通'

export const priorityTone = (priority) => PRIORITY[priority]?.tone || 'normal'

/** 流转记录类型 */
export const PROCESS_TYPE = {
  1: '提交报修',
  2: '审核通过',
  3: '审核驳回',
  4: '派单',
  5: '工程师接单',
  6: '维修处理',
  7: '提交维修结果',
  8: '用户验收',
  9: '工单评价',
  10: '退回',
  11: '撤销工单'
}

/** 是否终态 */
export const isFinalStatus = (status) => [60, 70, 80].includes(status)
