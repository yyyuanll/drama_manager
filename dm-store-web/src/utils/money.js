/**
 * 分转元
 */
export function centsToYuan(cents) {
  if (cents == null) return '0.00'
  return (cents / 100).toFixed(2)
}

/**
 * 元转分
 */
export function yuanToCents(yuan) {
  return Math.round(parseFloat(yuan) * 100)
}

/**
 * 格式化金额显示
 */
export function formatMoney(cents) {
  if (cents == null) return '¥0.00'
  return '¥' + (cents / 100).toFixed(2)
}
