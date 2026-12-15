/**
 * 分转元（输入分为单位的整数，输出元字符串）
 */
export function centsToYuan(cents) {
  if (cents == null) return '0.00'
  return (Number(cents) / 100).toFixed(2)
}

/**
 * 元转分（宽松，保留给既有模块）
 */
export function yuanToCents(yuan) {
  return Math.round(parseFloat(yuan) * 100)
}

/**
 * 精确解析元字符串为整数分（不经过浮点乘法，处理负号与缺省小数位）
 */
export function parseYuanToCents(value) {
  if (value == null || value === '') return 0
  let s = String(value).trim()
  let negative = false
  if (s.startsWith('-')) {
    negative = true
    s = s.slice(1)
  } else if (s.startsWith('+')) {
    s = s.slice(1)
  }
  if (!/^\d+(\.\d+)?$/.test(s)) return 0
  const [intPart, fracPart = ''] = s.split('.')
  const frac = (fracPart + '00').slice(0, 2)
  const cents = Number(intPart || '0') * 100 + Number(frac)
  return negative ? -cents : cents
}

/** 将数字/字符串格式化为两位十进制元字符串，用于提交给后端 */
export function toYuanString(value) {
  if (value == null || value === '') return null
  const s = String(value).trim()
  if (!/^-?\d+(\.\d+)?$/.test(s)) return null
  const negative = s.startsWith('-')
  const body = negative ? s.slice(1) : s
  const [intPart, fracPart = ''] = body.split('.')
  const frac = (fracPart + '00').slice(0, 2)
  return (negative ? '-' : '') + String(Number(intPart || '0')) + '.' + frac
}

/** 整数分格式化为两位元字符串 */
export function formatCentsYuan(cents) {
  const neg = cents < 0
  const abs = Math.abs(cents)
  const intPart = Math.floor(abs / 100)
  const frac = String(abs % 100).padStart(2, '0')
  return (neg ? '-' : '') + intPart + '.' + frac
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
  const n = Number(value)
  return '¥' + (isNaN(n) ? '0.00' : n.toFixed(2))
}
