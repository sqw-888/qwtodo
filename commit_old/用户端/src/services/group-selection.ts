import { http } from '@/utils/http'
import type { GroupDetail, SelectionDraft } from '@/types/group-order'

const root = (id: string) => `/member/group-orders/${id}/items`
export const saveSelection = (id: string, itemId: string | null, data: SelectionDraft) =>
  http<GroupDetail>({ url: itemId ? `${root(id)}/${itemId}` : root(id), method: itemId ? 'PUT' : 'POST', data })
export const deleteSelection = (id: string, itemId: string, version: number) =>
  http<GroupDetail>({ url: `${root(id)}/${itemId}?version=${version}`, method: 'DELETE' })

export interface SelectionRecognition { items: { name: string; amount: number }[]; warnings: string[] }
export const recognizeSelection = (id: string, filePath: string) => new Promise<SelectionRecognition>((resolve, reject) => {
  uni.uploadFile({ url: `${root(id)}/recognize`, filePath, name: 'file', timeout: 90000,
    success(response) {
      try {
        const result = JSON.parse(response.data)
        if (result.code === '200') resolve(result.data)
        else reject(new Error(result.msg || '餐品识别失败，请换一张清晰截图'))
      } catch { reject(new Error('识别结果无法读取，请重试')) }
    },
    fail() { reject(new Error('截图上传失败，请检查连接后重试')) },
  })
})
