import request from './request'

/** AI 助手可用模型（只返回名称，密钥留在服务端） */
export const getAiOptions = () => request.get('/ai/options')

/** 非流式对话（流式不可用时的兜底） */
export const chatAi = (data) => request.post('/ai/chat', data, { silent: true })
