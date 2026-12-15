import request from './request'

/** 总览指标 */
export const statsSummary = () => request.get('/statistics/summary')

/** 工单趋势（近 N 天新增/完成） */
export const orderTrend = (days = 14) => request.get('/statistics/order-trend', { params: { days } })

/** 告警趋势（近 N 天新增） */
export const alarmTrend = (days = 14) => request.get('/statistics/alarm-trend', { params: { days } })

/** 故障类型分布 */
export const faultDistribution = () => request.get('/statistics/fault-distribution')

/** 工程师绩效排行 */
export const engineerRank = () => request.get('/statistics/engineer-rank')
