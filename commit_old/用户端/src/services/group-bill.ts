import { http } from '@/utils/http'
import type { BillDetail, BillPublish, BillRecognition } from '@/types/group-bill'

const root = (id: string) => `/member/group-orders/${id}/bill`
export const getBill = (id: string) => http<BillDetail>({ url: root(id), method: 'GET' })
export const completeGroup = (id: string, version: number) => http<BillDetail>({ url: `${root(id)}/complete`, method: 'POST', data: { version } })
export const publishBill = (id: string, data: BillPublish) => http<BillDetail>({ url: root(id), method: 'POST', data })
export const billAction = (id: string, action: 'confirm' | 'dispute' | 'transfer' | 'receipt' | 'receipt-reject', data: { version: number; note?: string; userId?: number }) =>
  http<BillDetail>({ url: `${root(id)}/${action}`, method: 'POST', data })

export const recognizeBill = (id: string, filePath: string) => new Promise<BillRecognition>((resolve, reject) => {
  uni.uploadFile({
    url: `${root(id)}/recognize`, filePath, name: 'file', timeout: 90000,
    success(response) {
      try {
        const result = JSON.parse(response.data)
        if (result.code === '200') resolve(result.data)
        else reject(new Error(result.msg || '识别失败，请换一张清晰截图'))
      } catch (error) { reject(error instanceof Error ? error : new Error('识别结果无法读取')) }
    },
    fail() { reject(new Error('截图上传失败，请检查连接后重试')) },
  })
})
