/**
 * 分转元（输入分为单位的整数，输出元字符串）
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
 * 格式化金额显示（输入整数分，自动除以100）
 * @deprecated 后端已统一返回元（BigDecimal/String），请使用 formatYuan
 */
export function formatMoney(cents) {
  if (cents == null) return '¥0.00'
  return '¥' + (cents / 100).toFixed(2)
}

/**
 * 格式化金额显示（输入已是元的数值/字符串，不除以100）
 */
export function formatYuan(value) {
  if (value == null || value === '') return '¥0.00'
  return '¥' + Number(value).toFixed(2)
}
