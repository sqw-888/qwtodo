import { http } from '@/utils/http'
import type { BillShare } from '@/types/group-bill'
export type ReportStatus = 'PENDING' | 'PROCESSING' | 'RESOLVED' | 'REJECTED' | 'WITHDRAWN'
export const reportStatusText: Record<ReportStatus, string> = { PENDING: '待平台受理', PROCESSING: '平台处理中', RESOLVED: '已处理', REJECTED: '已驳回', WITHDRAWN: '已撤回' }
export interface GroupReportDetail {
  report: { id: string; groupId: string; shopName: string; billVersion: number; reporterId: number; reporterName: string; targetId: number; targetName: string; amount: number; reason: string; status: ReportStatus; resolution: string | null; version: number; operatorName: string | null; createdAt: string; updatedAt: string }
  events: { id: number; actorName: string; actorRole: string; action: string; note: string; createdAt: string }[]
  billShares: BillShare[]
}
const root = (id: string) => `/member/group-orders/${id}/reports`
export const getReports = (id: string) => http<GroupReportDetail[]>({ url: root(id), method: 'GET' })
export const createReport = (id: string, data: { billVersion: number; targetId: number; reason: string }) => http<GroupReportDetail>({ url: root(id), method: 'POST', data })
export const reportAction = (id: string, reportId: string, action: 'statement' | 'withdraw', data: { version: number; note: string }) => http<GroupReportDetail>({ url: `${root(id)}/${reportId}/${action}`, method: 'POST', data })
