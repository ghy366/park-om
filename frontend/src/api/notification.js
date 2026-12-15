import request from './request'

export const getNotificationPage = (params) => request.get('/notifications/page', { params })
export const getUnreadCount = () => request.get('/notifications/unread-count')
export const readNotification = (id) => request.put(`/notifications/${id}/read`)
export const readAllNotifications = () => request.put('/notifications/read-all')
export const deleteNotification = (id) => request.delete(`/notifications/${id}`)
export const getWsStatus = () => request.get('/notifications/ws-status')
