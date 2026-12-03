<script setup lang="ts">
import { computed, nextTick, onUnmounted, ref } from 'vue'
import { useMemberStore } from '@/stores'
import { deleteSelection, recognizeSelection, saveSelection } from '@/services/group-selection'
import { moneyCents } from '@/utils/bill'
import type { GroupDetail, GroupSelection } from '@/types/group-order'

const props = defineProps<{ detail: GroupDetail }>()
const emit = defineEmits<{ changed: [detail: GroupDetail] }>()
const member = useMemberStore()
const busy = ref(false)
const error = ref('')
const now = ref(Date.now())
const tick = setInterval(() => { now.value = Date.now() }, 1000)
onUnmounted(() => clearInterval(tick))
const expired = computed(() => !!props.detail.order.deadline && now.value >= Date.parse(props.detail.order.deadline.replace(' ', 'T') + '+08:00'))
const editable = computed(() => props.detail.order.status === 'OPEN' && !expired.value)
const rows = computed(() => props.detail.items || [])
const subtotal = (item: GroupSelection) => Math.round(item.unitPrice * 100) * item.quantity
const total = computed(() => rows.value.reduce((sum, item) => sum + subtotal(item), 0))
const mine = computed(() => rows.value.filter((item) => item.userId === member.profile?.id).reduce((sum, item) => sum + subtotal(item), 0))
const summary = computed(() => {
  const result = new Map<string, { name: string; specification: string; quantity: number; cents: number }>()
  rows.value.forEach((item) => {
    const key = JSON.stringify([item.name, item.specification, item.unitPrice])
    const row = result.get(key) || { name: item.name, specification: item.specification, quantity: 0, cents: 0 }
    row.quantity += item.quantity; row.cents += subtotal(item); result.set(key, row)
  })
  return [...result.values()]
})
type Draft = { name: string; specification: string; quantity: string; price: string }
const emptyDraft = (): Draft => ({ name: '', specification: '', quantity: '1', price: '' })
const form = ref<Draft>(emptyDraft())
const editing = ref<GroupSelection | null>(null)
const editorTitle = ref('添加我的餐品')
const candidates = ref<Draft[]>([])
const warnings = ref<string[]>([])
const money = (cents: number) => (cents / 100).toFixed(2)

function fill(item: GroupSelection, follow = false) {
  editing.value = follow ? null : { ...item }
  form.value = { name: item.name, specification: item.specification, quantity: follow ? '1' : String(item.quantity), price: String(item.unitPrice) }
  editorTitle.value = follow ? '跟一份：可修改口味和数量后提交' : '修改我的餐品'
  void nextTick(() => uni.pageScrollTo({ selector: '#selection-editor', duration: 200 }))
}
function reset() { editing.value = null; form.value = emptyDraft(); editorTitle.value = '添加我的餐品' }
async function save(draft: Draft, candidateIndex?: number) {
  if (busy.value || !editable.value) return
  try {
    if (!draft.name.trim()) throw new Error('请填写餐品名称')
    if (!/^\d{1,2}$/.test(draft.quantity) || Number(draft.quantity) < 1) throw new Error('数量需为1至99的整数')
    const unitPrice = moneyCents(draft.price) / 100
    busy.value = true; error.value = ''
    const item = candidateIndex === undefined ? editing.value : null
    const response = await saveSelection(props.detail.order.id, item?.id || null,
      { name: draft.name.trim(), specification: draft.specification, quantity: Number(draft.quantity), unitPrice, version: item?.version })
    emit('changed', response.data)
    if (candidateIndex !== undefined) candidates.value.splice(candidateIndex, 1)
    else reset()
    uni.showToast({ title: '餐品已保存', icon: 'success' })
  } catch (reason) { if (reason instanceof Error) error.value = reason.message }
  finally { busy.value = false }
}
async function remove(item: GroupSelection) {
  if (busy.value || !editable.value) return
  const accepted = await new Promise<boolean>((resolve) => uni.showModal({ title: '移除我的餐品', content: `移除${item.name} ×${item.quantity}？`, success: (r) => resolve(r.confirm), fail: () => resolve(false) }))
  if (!accepted) return
  busy.value = true
  try { emit('changed', (await deleteSelection(props.detail.order.id, item.id, item.version)).data); if (editing.value?.id === item.id) reset() }
  catch { /* 请求工具提示 */ } finally { busy.value = false }
}
async function recognize() {
  if (busy.value || !editable.value) return
  const path = await new Promise<string>((resolve) => uni.chooseImage({ count: 1, sizeType: ['original'], success: (r) => resolve(r.tempFilePaths[0]), fail: () => resolve('') }))
  if (!path) return
  busy.value = true; error.value = ''
  try {
    const result = await recognizeSelection(props.detail.order.id, path)
    candidates.value = result.items.map((item) => ({ name: item.name, specification: '', quantity: '1', price: String(item.amount) }))
    warnings.value = result.warnings
    if (!candidates.value.length) error.value = '未识别到带价格的餐品，请换清晰截图，或直接填写下方餐品。'
  } catch (reason) { error.value = reason instanceof Error ? reason.message : '识别失败，请重试' }
  finally { busy.value = false }
}
</script>

<template>
  <view class="selection-panel">
    <view class="heading"><text class="title">一起选餐</text><text class="tag">{{ editable ? '正在收集餐品' : expired && detail.order.status === 'OPEN' ? '已到截止时间' : '清单已锁定' }}</text></view>
    <view class="hint">打开上方店铺看菜单，回来填写自己的餐品。参考金额仅用于凑单，最终以平台实付账单为准。</view>
    <view class="totals"><text>我的餐品参考小计 ¥{{ money(mine) }}</text><text>全单餐品参考合计 ¥{{ money(total) }}</text></view>
    <view v-if="!rows.length" class="hint empty">还没有餐品，发起人和搭子都可以提交自己的选择。</view>
    <view v-for="item in rows" :key="item.id" class="food-card">
      <view class="heading"><text class="food-name">{{ item.name }} ×{{ item.quantity }}</text><text>¥{{ money(subtotal(item)) }}</text></view>
      <view class="hint">{{ item.displayName }} · {{ item.specification || '未填规格口味' }} · 参考单价 ¥{{ Number(item.unitPrice).toFixed(2) }}</view>
      <view v-if="editable" class="buttons">
        <button class="secondary" :disabled="busy" @tap="fill(item, true)">跟一份</button>
        <template v-if="item.userId === member.profile?.id"><button class="plain" :disabled="busy" @tap="fill(item)">修改我的餐品</button><button class="plain" :disabled="busy" @tap="remove(item)">移除</button></template>
      </view>
    </view>
    <view v-if="summary.length" class="summary"><text class="title">统一下单汇总</text><view v-for="(item, index) in summary" :key="index" class="hint">{{ item.name }}{{ item.specification ? '（' + item.specification + '）' : '' }} ×{{ item.quantity }} · 参考小计 ¥{{ money(item.cents) }}</view><view class="hint">同名同规格同价会合并数量。上方保留每个人的餐品归属。</view></view>
    <template v-if="editable">
      <button class="secondary full" :loading="busy" :disabled="busy" @tap="recognize">截图识别我的餐品（可选）</button>
      <view v-if="error" class="notice">{{ error }}</view>
      <template v-if="candidates.length">
        <view class="title section">识别候选餐品，核对后逐条加入</view>
        <view v-for="warning in warnings" :key="warning" class="hint">{{ warning }}</view>
        <view v-for="(candidate, index) in candidates" :key="index" class="food-card">
          <input v-model="candidate.name" :disabled="busy" maxlength="80" placeholder="识别的餐品名称" />
          <input v-model="candidate.specification" :disabled="busy" maxlength="120" placeholder="补充规格 / 口味" />
          <view class="fields"><view><text>数量</text><input v-model="candidate.quantity" :disabled="busy" type="number" maxlength="2" /></view><view><text>参考单价（元）</text><input v-model="candidate.price" :disabled="busy" type="digit" maxlength="7" /></view></view>
          <view class="buttons"><button class="primary" :disabled="busy" @tap="save(candidate, index)">加入我的餐品</button><button class="plain" :disabled="busy" @tap="candidates.splice(index, 1)">忽略此项</button></view>
        </view>
      </template>
      <view id="selection-editor" class="editor"><view class="title">{{ editorTitle }}</view><text class="label">餐品名称</text><input v-model="form.name" :disabled="busy" maxlength="80" placeholder="例如：牛肉饭" />
        <text class="label">规格 / 口味 / 备注</text><input v-model="form.specification" :disabled="busy" maxlength="120" placeholder="例如：大份、微辣、不要香菜" />
        <view class="fields"><view><text>数量</text><input v-model="form.quantity" :disabled="busy" type="number" maxlength="2" /></view><view><text>参考单价（元）</text><input v-model="form.price" :disabled="busy" type="digit" maxlength="7" placeholder="每份价格" /></view></view>
        <view class="buttons"><button class="primary" :disabled="busy" @tap="save(form)">{{ editing ? '保存修改' : '提交我的餐品' }}</button><button class="plain" :disabled="busy" @tap="reset">清空 / 取消</button></view>
      </view>
    </template>
    <view v-else class="notice">已提交餐品保留供所有成员查看。请发起人按汇总清单在外部平台下单，再上传实付截图核对。</view>
  </view>
</template>

<style scoped lang="scss">
.selection-panel { background: #fff; border: 1rpx solid #eee9de; border-radius: 24rpx; padding: 28rpx; margin-bottom: 24rpx; color: #302a1e; }.heading { display: flex; justify-content: space-between; align-items: flex-start; gap: 16rpx; font-size: 27rpx; }.title { font-size: 30rpx; font-weight: 600; }.tag { flex-shrink: 0; background: #fff1c6; color: #8b6612; padding: 8rpx 12rpx; border-radius: 10rpx; font-size: 22rpx; }.hint { font-size: 24rpx; line-height: 1.8; color: #857b68; margin: 12rpx 0; word-break: break-word; }.totals { display: flex; flex-direction: column; gap: 10rpx; padding: 20rpx; background: #fff6d9; font-size: 26rpx; border-radius: 14rpx; }.food-card { border: 1rpx solid #eee7d8; padding: 20rpx; margin-top: 20rpx; border-radius: 16rpx; }.food-name { flex: 1; min-width: 0; word-break: break-word; }.summary { padding: 20rpx; background: #faf8f1; margin-top: 24rpx; border-radius: 14rpx; }.buttons { display: flex; gap: 12rpx; flex-wrap: wrap; align-items: center; margin-top: 16rpx; }button { margin: 0; border-radius: 12rpx; font-size: 25rpx; }button::after { border: 0; }.primary { background: #ffcb42; color: #352908; }.secondary { background: #f5f0df; color: #756128; }.plain { background: transparent; color: #8a6810; padding: 0 12rpx; }.full { margin: 24rpx 0; }.notice { background: #fff3d2; color: #8b6612; border-radius: 14rpx; padding: 18rpx; margin-top: 16rpx; font-size: 24rpx; line-height: 1.8; }.editor { margin-top: 28rpx; border-top: 1rpx solid #eee7d8; padding-top: 24rpx; }.label, .fields text { display: block; font-size: 24rpx; margin: 20rpx 0 12rpx; }input { width: 100%; box-sizing: border-box; height: 84rpx; background: #f8f6f0; border-radius: 12rpx; padding: 18rpx; font-size: 26rpx; margin-top: 12rpx; }.fields { display: flex; gap: 18rpx; }.fields > view { flex: 1; min-width: 0; }.section { margin-top: 24rpx; }
</style>
