import { http } from '@/utils/http'
import type { CheckoutDraft, CheckoutPlatform, GroupDetail, GroupSummary } from '@/types/group-order'

const root = '/member/group-orders'
export const listGroups = (scope: 'pool' | 'mine') =>
  http<GroupSummary[]>({ url: root, method: 'GET', data: { scope } })
export const createGroup = (data: { shopName: string; demand: string; pickupPoint: string; meituanUrl?: string; taobaoUrl?: string; deadline?: string | null }) =>
  http<GroupDetail>({ url: root, method: 'POST', data })
export const getGroup = (id: string) => http<GroupDetail>({ url: `${root}/${id}`, method: 'GET' })
export const joinGroup = (id: string) => http<GroupDetail>({ url: `${root}/${id}/join`, method: 'POST' })
export const readyGroup = (id: string) => http<GroupDetail>({ url: `${root}/${id}/ready`, method: 'POST' })
export const saveGroupCheckout = (id: string, data: CheckoutDraft) =>
  http<GroupDetail>({ url: `${root}/${id}/checkout`, method: 'PUT', data })
export const markGroupOrdered = (
  id: string, data: { platform: CheckoutPlatform; actualAmount: number; orderTail: string },
) => http<GroupDetail>({ url: `${root}/${id}/ordered`, method: 'POST', data })
