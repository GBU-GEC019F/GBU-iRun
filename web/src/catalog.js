// GBU 校园五类地点订单目录：地点 → 后端任务大类/小类映射
export const CATEGORIES = [
  {
    id: 'takeout',
    name: '北一门外卖',
    desc: '外卖代取送到寝',
    pickup: '北一门外卖柜',
    type: '代拿餐食',
    subType: '校外餐饮'
  },
  {
    id: 'express',
    name: '北一门快件',
    desc: '快递驿站代取',
    pickup: '北一门快递驿站',
    type: '代取快递',
    subType: '小件快递'
  },
  {
    id: 'water',
    name: '水吧',
    desc: '水吧饮品代买',
    pickup: '水吧',
    type: '代购物品',
    subType: '校内代购'
  },
  {
    id: 'market',
    name: '湾畔小集',
    desc: '湾畔小集代买代送',
    pickup: '湾畔小集',
    type: '代购物品',
    subType: '校内代购'
  },
  {
    id: 'other',
    name: '其他',
    desc: '其他特殊跑腿',
    pickup: '',
    type: '通用代办',
    subType: ''
  }
]

export const TASK_STATUS = {
  1: '待接单',
  2: '已接单',
  3: '配送中',
  4: '待确认',
  5: '已完成',
  6: '已取消'
}

export const ORDER_STATUS = {
  1: '待取货',
  2: '配送中',
  3: '待确认',
  4: '已完成',
  5: '已取消'
}

function parseSpecs(task) {
  try {
    const raw = task && task.taskSpecs
    if (!raw) return {}
    const obj = JSON.parse(raw)
    return obj && typeof obj === 'object' ? obj : {}
  } catch (e) {
    return {}
  }
}

export function categoryOf(task) {
  const specs = parseSpecs(task)
  if (specs.category) {
    const byId = CATEGORIES.find((c) => c.id === specs.category || c.name === specs.category)
    if (byId) return byId
  }
  const byType = CATEGORIES.find(
    (c) => c.type === task.type && (!c.subType || c.subType === task.subType)
  )
  if (byType) return byType
  return {
    id: 'unknown',
    name: task.subType || task.type || '跑腿任务',
    desc: '',
    pickup: task.pickupAddress || '',
    type: task.type,
    subType: task.subType
  }
}

export function money(v) {
  return Number(v || 0).toFixed(2)
}

export function shortTime(value) {
  if (!value) return ''
  const s = String(value)
  return s.length >= 16 ? s.slice(5, 16) : s
}

export function remainText(expireTime) {
  if (!expireTime) return ''
  const target = new Date(String(expireTime).replace(/-/g, '/')).getTime()
  if (Number.isNaN(target)) return ''
  const diff = target - Date.now()
  if (diff <= 0) return '已过期'
  const minutes = Math.floor(diff / 60000)
  if (minutes < 60) return `${minutes} 分钟后过期`
  return `${Math.floor(minutes / 60)} 小时后过期`
}
