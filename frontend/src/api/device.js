import request from './request'

export const pageDevices = (params) => request.get('/devices/page', { params })
export const deviceStats = () => request.get('/devices/stats')
export const deviceTypeOptions = () => request.get('/devices/type-options')
export const getDevice = (id) => request.get(`/devices/${id}`)
export const createDevice = (data) => request.post('/devices', data)
export const updateDevice = (id, data) => request.put(`/devices/${id}`, data)
export const deleteDevice = (id) => request.delete(`/devices/${id}`)
export const updateDeviceStatus = (id, data) => request.put(`/devices/${id}/status`, data)

export const deviceOrders = (id) => request.get(`/devices/${id}/orders`)
export const deviceAlarms = (id) => request.get(`/devices/${id}/alarms`)
export const deviceStatusLogs = (id) => request.get(`/devices/${id}/status-logs`)
