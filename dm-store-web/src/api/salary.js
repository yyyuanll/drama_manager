import request from '@/utils/request'

/** 查询当前门店的阶梯底薪档位 */
export function getTieredBasePayConfig() {
  return request.get('/tiered-base-pay')
}

/** 整体保存（替换）阶梯底薪档位 */
export function saveTieredBasePayConfig(data) {
  return request.put('/tiered-base-pay', data)
}
