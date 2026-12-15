import request from './request'

/* ---------------- 园区信息 ---------------- */
export const getParkInfo = () => request.get('/park/info')
export const updateParkInfo = (data) => request.put('/park/info', data)

/* ---------------- 资源树 ---------------- */
export const getResourceTree = () => request.get('/park/tree')

/* ---------------- 楼宇 ---------------- */
export const pageBuildings = (params) => request.get('/park/buildings', { params })
export const getBuilding = (id) => request.get(`/park/buildings/${id}`)
export const buildingOptions = () => request.get('/park/buildings/options')
export const createBuilding = (data) => request.post('/park/buildings', data)
export const updateBuilding = (id, data) => request.put(`/park/buildings/${id}`, data)
export const deleteBuilding = (id) => request.delete(`/park/buildings/${id}`)

/* ---------------- 楼层 ---------------- */
export const pageFloors = (params) => request.get('/park/floors', { params })
export const getFloor = (id) => request.get(`/park/floors/${id}`)
export const floorOptions = (buildingId) =>
  request.get('/park/floors/options', { params: { buildingId } })
export const createFloor = (data) => request.post('/park/floors', data)
export const updateFloor = (id, data) => request.put(`/park/floors/${id}`, data)
export const deleteFloor = (id) => request.delete(`/park/floors/${id}`)

/* ---------------- 机房 ---------------- */
export const pageRooms = (params) => request.get('/park/rooms', { params })
export const getRoom = (id) => request.get(`/park/rooms/${id}`)
export const roomOptions = (params) => request.get('/park/rooms/options', { params })
export const createRoom = (data) => request.post('/park/rooms', data)
export const updateRoom = (id, data) => request.put(`/park/rooms/${id}`, data)
export const deleteRoom = (id) => request.delete(`/park/rooms/${id}`)
