import request from './request'

/* ---------------- 查询 ---------------- */
export const pageOrders = (params) => request.get('/orders/page', { params })
export const myOrders = (params) => request.get('/orders/my', { params })
export const getOrder = (id) => request.get(`/orders/${id}`)
export const getOrderHistory = (id) => request.get(`/orders/${id}/history`)
export const getOrderStats = () => request.get('/orders/stats')
export const getWorkbench = () => request.get('/orders/workbench')
export const getEngineerOptions = () => request.get('/orders/engineer-options')
export const getFaultTypes = () => request.get('/orders/fault-types')
export const getDeviceOptions = (keyword) =>
  request.get('/orders/device-options', { params: { keyword } })

/* ---------------- 流转 ---------------- */
export const createOrder = (data) => request.post('/orders', data)
export const updateOrder = (id, data) => request.put(`/orders/${id}`, data)
export const cancelOrder = (id, reason) => request.put(`/orders/${id}/cancel`, { reason })
export const auditOrder = (id, data) => request.put(`/orders/${id}/audit`, data)
export const dispatchOrder = (id, data) => request.put(`/orders/${id}/dispatch`, data)
export const acceptOrder = (id) => request.put(`/orders/${id}/accept`)
export const returnOrder = (id, reason) => request.put(`/orders/${id}/return`, { reason })
export const submitResult = (id, data) => request.put(`/orders/${id}/submit`, data)
export const verifyOrder = (id, data) => request.put(`/orders/${id}/verify`, data)
export const evaluateOrder = (id, data) => request.put(`/orders/${id}/evaluate`, data)

/* ---------------- SLA ---------------- */
export const getSlaConfig = () => request.get('/orders/sla/config')
export const updateSlaConfig = (data) => request.put('/orders/sla/config', data)
export const runSlaScan = () => request.post('/orders/sla/scan')

/* ---------------- 上传 ---------------- */
export const uploadImage = (file) => {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/files/upload', formData)
}
