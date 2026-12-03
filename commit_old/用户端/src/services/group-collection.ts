import { http } from '@/utils/http'
export interface CollectionView { imageDataUrl: string; updatedAt: string | null }
const root = (id: string) => `/member/group-orders/${id}/collection`
export const getCollection = (id: string) => http<CollectionView>({ url: root(id), method: 'GET' })
export const removeCollection = (id: string) => http<CollectionView>({ url: root(id), method: 'DELETE' })
export const uploadCollection = (id: string, filePath: string) => new Promise<CollectionView>((resolve, reject) => {
  uni.uploadFile({ url: root(id), filePath, name: 'file', timeout: 20000,
    success(response) {
      try { const result = JSON.parse(response.data); if (result.code === '200') resolve(result.data); else reject(new Error(result.msg || '收款码上传失败')) }
      catch { reject(new Error('收款码上传结果无法读取')) }
    }, fail() { reject(new Error('收款码上传失败，请检查网络')) },
  })
})
