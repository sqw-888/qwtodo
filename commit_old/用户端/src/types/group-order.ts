export type GroupStatus = 'OPEN' | 'READY' | 'ORDERED' | 'COMPLETED'
export type CheckoutPlatform = 'meituan' | 'taobao'

export interface GroupSummary {
  id: string
  ownerId: number
  ownerName: string
  shopName: string
  demand: string
  pickupPoint: string
  status: GroupStatus
  memberCount: number
  createdAt: string
  deadline: string | null
}

export interface GroupOrder {
  id: string
  ownerId: number
  shopName: string
  demand: string
  pickupPoint: string
  status: GroupStatus
  meituanUrl: string
  taobaoUrl: string
  draftActualAmount: number | null
  draftOrderTail: string | null
  orderedPlatform: CheckoutPlatform | null
  actualAmount: number | null
  orderTail: string | null
  deadline: string | null
}

export interface GroupSelection {
  id: string
  groupId: string
  userId: number
  displayName: string
  name: string
  specification: string
  quantity: number
  unitPrice: number
  version: number
}

export interface SelectionDraft {
  name: string
  specification: string
  quantity: number
  unitPrice: number
  version?: number
}

export interface GroupDetail {
  order: GroupOrder
  members: { userId: number; displayName: string; joinedAt: string }[]
  items: GroupSelection[]
}

export interface CheckoutDraft {
  meituanUrl: string
  taobaoUrl: string
  draftActualAmount: number | null
  draftOrderTail: string
}
