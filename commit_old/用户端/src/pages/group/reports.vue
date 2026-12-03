<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { useMemberStore } from '@/stores'
import { getGroup } from '@/services/group-order'
import { getBill } from '@/services/group-bill'
import { createReport, getReports, reportAction, reportStatusText } from '@/services/group-report'
import type { GroupReportDetail } from '@/services/group-report'
import type { GroupDetail } from '@/types/group-order'
import type { BillDetail } from '@/types/group-bill'
const member = useMemberStore()
const group = ref<GroupDetail>()
const bill = ref<BillDetail>({ bill: null, shares: [], events: [] })
const reports = ref<GroupReportDetail[]>([])
const targetId = ref<number | null>(null)
const reason = ref('')
const notes = ref<Record<string, string>>({})
const busy = ref(false)
const error = ref('')
const isOwner = computed(() => group.value?.order.ownerId === member.profile?.id)
const eligible = computed(() => bill.value.shares.filter((row) => row.userId !== group.value?.order.ownerId && row.payableAmount > 0 && !row.receivedAt))
const target = computed(() => eligible.value.find((row) => row.userId === targetId.value))
const existingTarget = computed(() => reports.value.find((row) => row.report.targetId === targetId.value && ['PENDING', 'PROCESSING'].includes(row.report.status)))
const canCreate = computed(() => isOwner.value && group.value?.order.status === 'ORDERED' && !!bill.value.bill && eligible.value.length > 0)
const open = (status: string) => ['PENDING', 'PROCESSING'].includes(status)
let id = '', active = false, generation = 0
let timer: ReturnType<typeof setInterval> | undefined
onLoad((options) => { id = options?.id || ''; targetId.value = options?.target ? Number(options.target) : null })
async function load() {
  if (!id || busy.value) return
  const current = ++generation
  try {
    const [order, amount, result] = await Promise.all([getGroup(id), getBill(id), getReports(id)])
    if (active && current === generation) { group.value = order.data; bill.value = amount.data; reports.value = result.data; error.value = '' }
  } catch { if (current === generation) error.value = '举报记录加载失败，请重试' }
}
onShow(() => { active = true; if (!member.profile?.token) { uni.reLaunch({ url: '/pages/login/login' }); return }; void load(); if (timer) clearInterval(timer); timer = setInterval(() => { void load() }, 10000) })
function stop() { active = false; generation++; if (timer) clearInterval(timer) }
onHide(stop); onUnload(stop)
async function submit() {
  if (busy.value || !canCreate.value || !bill.value.bill) return
  if (!target.value || !reason.value.trim()) { uni.showToast({ title: '请选择成员并填写未收到补款的具体情况', icon: 'none' }); return }
  const accepted = await new Promise<boolean>((resolve) => uni.showModal({ title: '提交举报给平台', content: `你反映尚未收到${target.value!.displayName}的¥${Number(target.value!.payableAmount).toFixed(2)}补款。平台将查看双方说明处理，提交不代表对方已被判定违规。`, success: (r) => resolve(r.confirm), fail: () => resolve(false) }))
  if (!accepted) return
  busy.value = true; generation++
  try { await createReport(id, { billVersion: bill.value.bill.version, targetId: target.value.userId, reason: reason.value }); reason.value = ''; uni.showToast({ title: '已提交，等待平台受理', icon: 'none' }) }
  catch { /* API提示 */ } finally { busy.value = false; void load() }
}
async function action(row: GroupReportDetail, type: 'statement' | 'withdraw') {
  if (busy.value) return
  const text = notes.value[row.report.id]?.trim()
  if (!text) { uni.showToast({ title: type === 'withdraw' ? '请填写撤回原因' : '请填写补充说明', icon: 'none' }); return }
  busy.value = true; generation++
  try { await reportAction(id, row.report.id, type, { version: row.report.version, note: text }); notes.value[row.report.id] = '' }
  catch { /* API提示 */ } finally { busy.value = false; void load() }
}
</script>
<template>
  <view class="reports-page"><view class="title">举报与平台处理</view><view class="hint">{{ group?.order.shopName }} · 本页仅向相关举报双方展示记录，每10秒同步一次。</view>
    <view v-if="error" class="notice">{{ error }}</view>
    <view v-if="canCreate" class="panel"><view class="section-title">举报未收到成员补款</view><view class="hint">请先核对自己的收款记录和对方说明。金额引用当前账单，平台不自动判定是否到账。</view>
      <picker :range="eligible.map((row) => `${row.displayName} · ¥${Number(row.payableAmount).toFixed(2)}`)" @change="targetId = eligible[Number($event.detail.value)]?.userId || null"><view class="picker">{{ target ? `${target.displayName} · ¥${Number(target.payableAmount).toFixed(2)}` : '请选择尚未核对收到补款的成员' }} ▾</view></picker>
      <textarea v-model="reason" :disabled="busy" maxlength="1000" placeholder="请描述未收到的款项、已沟通的情况、需要平台协助的事项。请勿填写密码或完整银行卡信息。" />
      <view v-if="existingTarget" class="notice">该成员已有举报正在处理，请在下方记录中补充说明，避免重复提交。</view>
      <button class="primary" :disabled="busy || !!existingTarget" @tap="submit">提交举报，等待平台受理</button>
    </view>
    <view v-if="!reports.length && group" class="panel hint">暂无与你相关的举报记录。</view>
    <view v-for="row in reports" :key="row.report.id" class="panel"><view class="between"><text class="section-title">{{ row.report.reporterName }} → {{ row.report.targetName }}</text><text class="badge">{{ reportStatusText[row.report.status] }}</text></view>
      <view class="hint">第{{ row.report.billVersion }}版账单 · 争议补款 ¥{{ Number(row.report.amount).toFixed(2) }}</view><view class="text">情况说明：{{ row.report.reason }}</view>
      <view v-if="row.report.resolution" class="notice">平台处理结果：{{ row.report.resolution }}</view>
      <view v-for="event in row.events" :key="event.id" class="event"><view>{{ event.actorRole === 'ADMIN' ? '平台 · ' : '' }}{{ event.actorName }}：{{ event.note }}</view><text class="hint">{{ event.createdAt }}</text></view>
      <template v-if="open(row.report.status)"><textarea v-model="notes[row.report.id]" maxlength="1000" :disabled="busy" placeholder="补充付款、收款或沟通说明；撤回时请写明原因。" /><view class="buttons"><button class="primary" :disabled="busy" @tap="action(row, 'statement')">补充说明</button><button v-if="row.report.reporterId === member.profile?.id" class="secondary" :disabled="busy" @tap="action(row, 'withdraw')">问题已解决，撤回举报</button></view></template>
    </view>
    <button class="plain" @tap="load">刷新处理进度</button>
  </view>
</template>
<style>page { background: #faf8f1; }</style>
<style scoped lang="scss">.reports-page { padding: 28rpx; color: #302a1e; padding-bottom: 60rpx; }.title { font-size: 38rpx; font-weight: 600; margin: 18rpx 0; }.section-title { font-size: 29rpx; font-weight: 600; }.hint { color: #857b68; font-size: 24rpx; line-height: 1.9; margin: 12rpx 0; }.panel { background: #fff; border: 1rpx solid #eee7d8; padding: 26rpx; border-radius: 22rpx; margin-top: 24rpx; }.between, .buttons { display: flex; gap: 12rpx; align-items: center; flex-wrap: wrap; }.between { justify-content: space-between; }.badge, .notice, .picker { background: #fff3d2; color: #8b6612; border-radius: 12rpx; padding: 14rpx; font-size: 24rpx; line-height: 1.8; }.notice { margin: 18rpx 0; }.text, .event { font-size: 25rpx; white-space: pre-wrap; word-break: break-word; line-height: 1.9; }.event { padding: 16rpx 0; border-bottom: 1rpx solid #eee7d8; }textarea { box-sizing: border-box; width: 100%; height: 180rpx; background: #f8f6f0; border-radius: 12rpx; padding: 18rpx; font-size: 25rpx; margin: 20rpx 0; }button { margin: 0; border-radius: 12rpx; font-size: 25rpx; }button::after { border: 0; }.primary { background: #ffcb42; color: #352908; }.secondary { background: #f5f0df; color: #756128; }.plain { background: transparent; color: #8a6810; margin-top: 24rpx; }</style>
