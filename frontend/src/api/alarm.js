import request from './request'

export const getAlarmPage = (params) => request.get('/alarms/page', { params })
export const getAlarm = (id) => request.get(`/alarms/${id}`)
export const getAlarmStats = () => request.get('/alarms/stats')
export const getUnconfirmed = () => request.get('/alarms/unconfirmed')
export const getAlarmHistory = (id) => request.get(`/alarms/${id}/history`)
export const getDeviceAlarms = (id) => request.get(`/alarms/device/${id}`)
export const confirmAlarm = (id, data) => request.put(`/alarms/${id}/confirm`, data || {})
export const closeAlarm = (id, data) => request.put(`/alarms/${id}/close`, data)
export const createManualAlarm = (data) => request.post('/alarms/manual', data)
export const createAlarmOrder = (id, data) => request.post(`/alarms/${id}/order`, data || {})
export const testTrigger = (data) => request.post('/alarms/test-trigger', data)

export const getRules = () => request.get('/alarms/rules')
export const createRule = (data) => request.post('/alarms/rules', data)
export const updateRule = (id, data) => request.put(`/alarms/rules/${id}`, data)
export const enableRule = (id, enabled) => request.put(`/alarms/rules/${id}/enable`, null, { params: { enabled } })
export const deleteRule = (id) => request.delete(`/alarms/rules/${id}`)

export const getMonitorStatus = () => request.get('/monitor/status')
export const runMonitor = () => request.post('/monitor/run')
export const switchMonitor = (enabled) => request.put('/monitor/switch', null, { params: { enabled } })

export const getDeviceOptions = (keyword) => request.get('/alarms/device-options', { params: { keyword } })
