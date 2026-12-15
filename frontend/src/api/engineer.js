import request from './request'

/** 运维人员档案列表（含实时在办工单数） */
export const listEngineers = () => request.get('/engineers')
