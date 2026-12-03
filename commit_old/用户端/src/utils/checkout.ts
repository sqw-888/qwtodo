import type { CheckoutPlatform, GroupDetail } from '@/types/group-order'

export const checkoutPlatforms = [
  { key: 'meituan' as const, name: '美团外卖', entry: 'https://waimai.meituan.com/', roots: ['meituan.com', 'dpurl.cn'] },
  { key: 'taobao' as const, name: '淘宝闪购', entry: 'https://h5.ele.me/', roots: ['ele.me', 'taobao.com', 'tb.cn'] },
]

export const groupStatusText = { OPEN: '找搭子中', READY: '待平台下单', ORDERED: '待补款核对与结束', COMPLETED: '拼单已结束' }

export function normalizeCheckoutLink(text: string, platform: CheckoutPlatform): string {
  if (!text.trim()) return ''
  if (text.length > 6000) throw new Error('分享文案过长，请只粘贴店铺链接')
  const candidate = text.match(/https?:\/\/[^\s<>"'，。；！？、（）【】「」]+/i)?.[0]?.replace(/[)\]}.!,;?]+$/, '')
  if (!candidate) throw new Error('请粘贴包含 HTTPS 链接的店铺分享文案')
  const config = checkoutPlatforms.find((item) => item.key === platform)!
  // 不依赖小程序环境是否提供浏览器 URL 类；完整校验 authority，拒绝凭据和非标准端口。
  const match = candidate.match(/^https:\/\/([^/?#]+)([/?#].*)?$/i)
  const authority = match?.[1]?.toLowerCase() || ''
  const host = authority.replace(/:443$/, '')
  if (!match || /[@\\:%]/.test(host) || !config.roots.some((root) => host === root || host.endsWith('.' + root))
      || candidate.length > 2048 || /[\\\u0000-\u001f]/.test(candidate)) {
    throw new Error('请使用该平台官方 HTTPS 分享链接，不支持口令、其他域名或特殊端口')
  }
  return candidate
}

export function groupChecklist(detail: GroupDetail): string {
  const order = detail.order
  const lines = ['【校园拼单清单】', `店铺：${order.shopName}`, `需求：${order.demand}`,
    `共同取餐点：${order.pickupPoint}`, `参与者：${detail.members.map((m) => m.displayName).join('、')}`]
  if (order.deadline) lines.push(`截止选餐：${order.deadline.replace('T', ' ')}`)
  if (detail.items?.length) {
    lines.push('【各人餐品，金额为参考价】')
    let total = 0
    for (const item of detail.items) {
      const cents = Math.round(item.unitPrice * 100) * item.quantity; total += cents
      lines.push(`${item.displayName}：${item.name}${item.specification ? '（' + item.specification + '）' : ''} ×${item.quantity}，参考单价¥${Number(item.unitPrice).toFixed(2)}，参考小计¥${(cents / 100).toFixed(2)}`)
    }
    lines.push(`餐品参考合计：¥${(total / 100).toFixed(2)}，未计共同优惠、包装费和配送费。`)
  }
  if (['ORDERED', 'COMPLETED'].includes(order.status)) {
    lines.push(`下单人登记的整单实付：¥${order.actualAmount}`, `订单尾号：${order.orderTail || '未填'}`)
  } else {
    lines.push('商品、优惠、配送费及每人承担金额，请在下单前与所有成员确认；最终以平台结算为准。')
  }
  return lines.join('\n')
}
