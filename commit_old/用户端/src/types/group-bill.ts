export interface BillShare {
  userId: number
  displayName: string
  itemsText: string
  foodAmount: number
  packagingAmount: number
  discountShare: number
  deliveryShare: number
  payableAmount: number
  confirmedAt: string | null
  disputeNote: string | null
  transferMarkedAt: string | null
  transferNote: string | null
  receivedAt: string | null
}
export interface BillDetail {
  bill: {
    id: string; version: number; status: 'PENDING_CONFIRMATION' | 'AWAITING_TRANSFER' | 'SETTLED'
    actualAmount: number; discountAmount: number; deliveryFee: number
    receivingInstructions: string; reconciliationStarted: boolean
  } | null
  shares: BillShare[]
  events: { id: number; billVersion: number; actorId: number; actorName: string; targetId: number | null; action: string; note: string; createdAt: string }[]
}
export interface BillPublish {
  expectedVersion: number
  platform: 'meituan' | 'taobao'
  actualAmount: number
  orderTail: string
  items: { userId: number; name: string; amount: number }[]
  packaging: { userId: number; amount: number }[]
  discountAmount: number
  deliveryFee: number
  receivingInstructions: string
}
export interface BillRecognition {
  text: string
  actualAmount: number | null
  discountAmount: number | null
  deliveryFee: number | null
  packagingAmount: number | null
  items: { name: string; amount: number }[]
  assignedItems?: { name: string; amount: number; userId: number | null }[]
  warnings: string[]
}
