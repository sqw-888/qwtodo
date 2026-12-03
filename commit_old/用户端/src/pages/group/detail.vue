<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { onHide, onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import { useMemberStore } from '@/stores'
import { getGroup, markGroupOrdered, readyGroup, saveGroupCheckout } from '@/services/group-order'
import { checkoutPlatforms, groupChecklist, groupStatusText, normalizeCheckoutLink } from '@/utils/checkout'
import type { CheckoutPlatform, GroupDetail } from '@/types/group-order'
import GroupSelection from '@/components/GroupSelection.vue'
import GroupCollection from '@/components/GroupCollection.vue'

const member = useMemberStore()
const detail = ref<GroupDetail>()
const error = ref('')
const busy = ref(false)
const dirtyLinks = ref(false)
const draftMessage = ref('')
const manualCopy = ref('')
const manualEntry = ref(false)
const platform = ref<CheckoutPlatform>('meituan')
const form = ref({ meituanUrl: '', taobaoUrl: '', actual: '', tail: '' })
const isOwner = computed(() => detail.value?.order.ownerId === member.profile?.id)
const editable = computed(() => isOwner.value && !!detail.value && ['OPEN', 'READY'].includes(detail.value.order.status))
let id = ''
let active = false
let generation = 0
let hydrating = false
let poll: ReturnType<typeof setInterval> | undefined
let autoSave: ReturnType<typeof setTimeout> | undefined

function hydrate(data: GroupDetail) {
  hydrating = true
  form.value = { meituanUrl: data.order.meituanUrl || '', taobaoUrl: data.order.taobaoUrl || '',
    actual: data.order.draftActualAmount == null ? '' : String(data.order.draftActualAmount), tail: data.order.draftOrderTail || '' }
  dirtyLinks.value = false
  // watcher使用同步刷新，避免把后端初始化误当成编辑。
  hydrating = false
}

async function load(initial = false) {
  if (!id || busy.value) return
  const current = ++generation
  try {
    const result = await getGroup(id)
    if (!active || current !== generation) return
    detail.value = result.data
    if (initial) hydrate(result.data)
    error.value = ''
  } catch { if (current === generation) error.value = '无法加载拼单，请检查连接或返回列表重试。' }
}

onLoad((options) => { id = options?.id || '' })
onShow(() => {
  active = true
  if (!member.profile?.token) { uni.reLaunch({ url: '/pages/login/login' }); return }
  if (!id) { error.value = '缺少拼单编号，请从列表重新进入。'; return }
  void load(!detail.value)
  if (poll) clearInterval(poll)
  poll = setInterval(() => load(), 10000)
})
function stop() {
  active = false; generation++
  if (poll) clearInterval(poll)
  if (autoSave) { clearTimeout(autoSave); autoSave = undefined; void save(false, true) }
}
onHide(stop)
onUnload(stop)

watch(() => [form.value.actual, form.value.tail], () => {
  if (hydrating || !editable.value) return
  draftMessage.value = '草稿待保存'
  if (autoSave) clearTimeout(autoSave)
  autoSave = setTimeout(() => { autoSave = undefined; void save(false, true) }, 900)
}, { flush: 'sync' })

function amount(required: boolean) {
  const raw = form.value.actual.trim()
  if (!raw && !required) return null
  if (!/^\d{1,4}(\.\d{1,2})?$/.test(raw) || Number(raw) <= 0 || Number(raw) > 9999.99) {
    throw new Error('请输入0.01至9999.99元的实付金额，最多两位小数')
  }
  return Number(raw)
}

async function save(showToast = true, draftOnly = false) {
  if (!detail.value || !editable.value || busy.value) return
  const snapshot = JSON.stringify(form.value)
  try {
    const actual = amount(false)
    const meituanUrl = draftOnly ? detail.value.order.meituanUrl : normalizeCheckoutLink(form.value.meituanUrl, 'meituan')
    const taobaoUrl = draftOnly ? detail.value.order.taobaoUrl : normalizeCheckoutLink(form.value.taobaoUrl, 'taobao')
    busy.value = true; generation++
    const result = await saveGroupCheckout(id, { meituanUrl, taobaoUrl, draftActualAmount: actual, draftOrderTail: form.value.tail })
    detail.value = result.data
    if (!draftOnly && snapshot === JSON.stringify(form.value)) hydrate(result.data)
    draftMessage.value = snapshot === JSON.stringify(form.value) || !draftOnly ? '草稿已保存到后端' : '草稿待保存'
    if (showToast) uni.showToast({ title: '已保存', icon: 'success' })
    return true
  } catch (reason) {
    const message = reason instanceof Error ? reason.message : '保存失败，请检查连接后重试'
    draftMessage.value = message
    if (showToast && reason instanceof Error) uni.showToast({ title: message, icon: 'none' })
    return false
  } finally { busy.value = false }
}

async function ready() {
  if (!detail.value || busy.value) return
  const memberCount = detail.value.members.length
  const confirmed = await new Promise<boolean>((resolve) => uni.showModal({ title: '确认清单与成员',
    content: `当前${memberCount}人参与，现在即可确认拼单，无需等待更多人。请先和成员商量好要买的餐品，确认后停止接收新成员。你在平台下单后，回来上传截图，识别金额并分配餐品归属。`, success: (r) => resolve(r.confirm), fail: () => resolve(false) }))
  if (!confirmed) return
  busy.value = true; generation++
  try { detail.value = (await readyGroup(id)).data } catch { /* API已提示 */ } finally { busy.value = false }
}

function target(key: CheckoutPlatform) {
  const config = checkoutPlatforms.find((p) => p.key === key)!
  const link = key === 'meituan' ? detail.value?.order.meituanUrl : detail.value?.order.taobaoUrl
  try { return normalizeCheckoutLink(link || '', key) || config.entry } catch { return config.entry }
}

function beforeOpen(event: Event) {
  if (!isOwner.value || detail.value?.order.status !== 'READY' || dirtyLinks.value) {
    event.preventDefault()
    uni.showToast({ title: dirtyLinks.value ? '请先保存店铺链接，再打开' : '请先确认清单后再去下单', icon: 'none' })
  }
}

function copy(text: string) {
  uni.setClipboardData({ data: text, fail: () => { manualCopy.value = text } })
}
function selectionChanged(data: GroupDetail) { generation++; detail.value = data }

async function ordered() {
  if (busy.value || !isOwner.value || detail.value?.order.status !== 'READY') return
  try { amount(true) } catch (reason) { uni.showToast({ title: (reason as Error).message, icon: 'none' }); return }
  const selected = checkoutPlatforms.find((p) => p.key === platform.value)!
  const confirmed = await new Promise<boolean>((resolve) => uni.showModal({ title: '确认已经下单',
    content: `确认已在${selected.name}完成下单，整单实付为¥${form.value.actual}？这只记录你的确认，不会验证外部订单。`, success: (r) => resolve(r.confirm), fail: () => resolve(false) }))
  if (!confirmed) return
  busy.value = true; generation++
  if (autoSave) { clearTimeout(autoSave); autoSave = undefined }
  try {
    detail.value = (await markGroupOrdered(id, { platform: platform.value, actualAmount: amount(true)!, orderTail: form.value.tail })).data
    draftMessage.value = ''
    uni.showToast({ title: '已记录，成员可查看', icon: 'success' })
  } catch { /* API已提示 */ } finally { busy.value = false }
}
</script>

<template>
  <view class="detail-page">
    <view v-if="error" class="notice">{{ error }}<button class="plain" @tap="load(!detail)">重试</button></view>
    <template v-if="detail">
      <view class="panel">
        <view class="between"><text class="status">{{ groupStatusText[detail.order.status] }}</text><button class="plain" @tap="load()">刷新</button></view>
        <view class="title">{{ detail.order.shopName }}</view>
        <view class="demand">{{ detail.order.demand }}</view>
        <view class="meta">共同取餐点：{{ detail.order.pickupPoint }}</view>
        <view class="meta">截止选餐：{{ detail.order.deadline?.replace('T', ' ') || '未设置，发起人确认后截止' }}</view>
        <view class="members"><text v-for="person in detail.members" :key="person.userId" class="member">{{ person.displayName }}{{ person.userId === detail.order.ownerId ? ' · 代下单人' : '' }}</text></view>
        <view class="row"><button class="secondary" @tap="copy(groupChecklist(detail))">复制下单清单</button><button class="secondary" @tap="copy(detail.order.shopName)">复制店名</button></view>
        <view v-if="detail.order.status === 'OPEN'" class="notice">当前 {{ detail.members.length }} 人参与。{{ detail.members.length < 2 ? '再有一位搭子加入即可确认下单。' : '已可以拼单，发起人可随时确认下单，无需等待更多人。' }}人数不设上限，确认后停止接收新成员。</view>
        <button v-if="isOwner && detail.order.status === 'OPEN'" class="primary" :disabled="busy || detail.members.length < 2" @tap="ready">{{ detail.members.length < 2 ? '等一位搭子加入即可下单' : '确认拼单，去下单' }}</button>
      </view>

      <view class="panel">
        <view class="section-title">打开店铺看菜单</view>
        <view class="meta">每位成员都可以先看外部店铺菜单，再回来提交自己的餐品。打开链接不会下单。</view>
        <!-- #ifdef H5 -->
        <view class="row menu-links"><a v-for="item in checkoutPlatforms" :key="item.key" class="external-link" :href="target(item.key)" target="_blank" rel="noopener noreferrer">{{ item.name }} · {{ detail.order[item.key === 'meituan' ? 'meituanUrl' : 'taobaoUrl'] ? '看店铺菜单' : '平台入口' }}</a></view>
        <!-- #endif -->
        <!-- #ifndef H5 -->
        <view class="row"><button v-for="item in checkoutPlatforms" :key="item.key" class="secondary" @tap="copy(target(item.key))">复制{{ item.name }}链接看菜单</button></view>
        <!-- #endif -->
      </view>

      <GroupSelection :detail="detail" @changed="selectionChanged" />
      <GroupCollection :id="detail.order.id" :owner="isOwner" :closed="detail.order.status === 'COMPLETED'" />

      <view v-if="isOwner && ['OPEN', 'READY'].includes(detail.order.status)" class="panel">
        <view class="section-title">去平台下单</view>
        <view class="meta">粘贴店铺分享链接后保存，优先直达店铺；未设置则打开平台入口。进入后请核对店名与校区。</view>
        <view v-for="item in checkoutPlatforms" :key="item.key" class="platform-card">
          <view class="platform-name">{{ item.name }}</view>
          <textarea v-if="item.key === 'meituan'" v-model="form.meituanUrl" :disabled="busy" class="link-input" maxlength="6000" placeholder="粘贴美团店铺 HTTPS 链接或分享文案" @input="dirtyLinks = true" />
          <textarea v-else v-model="form.taobaoUrl" :disabled="busy" class="link-input" maxlength="6000" placeholder="粘贴淘宝闪购店铺 HTTPS 链接或分享文案" @input="dirtyLinks = true" />
          <!-- #ifdef H5 -->
          <view class="row"><a class="external-link" :href="target(item.key)" target="_blank" rel="noopener noreferrer" @click="beforeOpen">{{ item.name }} · {{ detail.order[item.key === 'meituan' ? 'meituanUrl' : 'taobaoUrl'] ? '打开店铺' : '打开平台入口' }}</a><a class="entry-link" :href="item.entry" target="_blank" rel="noopener noreferrer">平台入口备用</a></view>
          <!-- #endif -->
          <!-- #ifndef H5 -->
          <button class="secondary" @tap="copy(target(item.key))">复制已保存的{{ item.name }}链接</button>
          <view class="meta">当前端请复制链接后在手机浏览器打开；网页端支持直接点击跳转。</view>
          <!-- #endif -->
        </view>
        <button class="primary" :disabled="busy" @tap="save()">保存店铺链接与草稿</button>
        <view class="meta tips">清空输入并保存可恢复平台入口。链接是否仍有效、能否唤起 App，由外部平台和浏览器决定。</view>
      </view>

      <view v-if="editable && detail.order.status === 'READY'" class="panel">
        <view class="section-title">平台下单后，上传截图算钱</view>
        <view class="meta">你去美团或淘宝闪购完成下单，再上传订单截图。系统识别餐品和金额，你选择每份餐品属于谁，就能算出各人应付。</view>
        <navigator :url="`/pages/group/bill?id=${detail.order.id}`" class="bill-entry">我已在平台下单，上传截图算应付 →</navigator>
        <button class="plain" @tap="manualEntry = !manualEntry">{{ manualEntry ? '收起直接填写' : '不方便上传截图？直接填写实付' }}</button>
        <template v-if="manualEntry">
        <view class="section-title">下单后，回来记录实付</view>
        <view class="meta">打开平台不会自动变成已下单。实付与尾号草稿会自动保存；链接需点击保存。</view>
        <text class="label">实际下单平台</text>
        <view class="row"><button v-for="item in checkoutPlatforms" :key="item.key" :class="['platform-choice', { selected: platform === item.key }]" @tap="platform = item.key">{{ item.name }}</button></view>
        <text class="label">整单实付（元）</text><input v-model="form.actual" :disabled="busy" type="digit" maxlength="7" placeholder="填写平台订单页的实际金额" />
        <text class="label">订单尾号（可选）</text><input v-model="form.tail" :disabled="busy" maxlength="32" placeholder="例如：8821，仅用于人工对账" />
        <view class="draft-status" aria-live="polite">{{ draftMessage }}</view>
        <button class="primary" :disabled="busy || detail.order.status !== 'READY'" @tap="ordered">我已下单，确认实付</button>
        </template>
      </view>
      <view v-else-if="['OPEN', 'READY'].includes(detail.order.status)" class="panel meta">由发起人保存平台链接并下单，其他成员可在此查看更新。每10秒刷新一次，也可手动刷新。</view>

      <view v-if="['ORDERED', 'COMPLETED'].includes(detail.order.status)" class="panel">
        <view class="section-title">{{ detail.order.status === 'COMPLETED' ? '发起人已确认结束拼单' : '下单人已登记，待补款核对与结束' }}</view>
        <view class="amount">¥{{ Number(detail.order.actualAmount).toFixed(2) }}</view>
        <view class="meta">整单实付 · {{ detail.order.orderedPlatform === 'meituan' ? '美团外卖' : '淘宝闪购' }} · 尾号 {{ detail.order.orderTail || '未填' }}</view>
        <navigator :url="`/pages/group/bill?id=${detail.order.id}`" class="bill-entry">{{ isOwner ? '上传订单截图 / 查看分摊账单' : '查看我应付多少钱 / 对账记录' }} →</navigator>
        <navigator :url="`/pages/group/reports?id=${detail.order.id}`" class="entry-link">查看举报与平台处理进度</navigator>
        <view class="notice">进入分摊账单可识别截图、修改金额、核对各自应付与补款记录。实际转账仍需双方自行完成。</view>
      </view>
      <view v-if="manualCopy" class="panel">
        <view class="section-title">请长按文本手动复制</view>
        <textarea class="manual-copy" :value="manualCopy" readonly auto-height />
        <button class="plain" @tap="manualCopy = ''">收起</button>
      </view>
    </template>
    <view v-else-if="!error" class="loading">正在连接后端，读取拼单…</view>
  </view>
</template>

<style scoped lang="scss">
.detail-page { padding: 28rpx; padding-bottom: 60rpx; color: #28251d; }
.bill-entry { display: block; margin: 18rpx 0 26rpx; padding: 24rpx; background: #ffcb42; color: #352908; border-radius: 16rpx; font-size: 27rpx; font-weight: 600; }
.panel { background: #fff; padding: 28rpx; border: 1rpx solid #eee9de; border-radius: 24rpx; margin-bottom: 24rpx; }
.title { font-size: 40rpx; font-weight: 700; margin: 18rpx 0; word-break: break-word; }
.section-title { font-size: 31rpx; font-weight: 600; margin-bottom: 16rpx; }
.meta { font-size: 25rpx; color: #817a6c; line-height: 1.8; word-break: break-word; }
.demand { font-size: 29rpx; line-height: 1.7; white-space: pre-wrap; word-break: break-word; margin-bottom: 20rpx; }
.between, .row { display: flex; align-items: center; gap: 16rpx; }.between { justify-content: space-between; }.row { flex-wrap: wrap; }
.status { color: #8a6810; background: #fff1c6; padding: 8rpx 16rpx; border-radius: 10rpx; font-size: 23rpx; }
.members { display: flex; flex-wrap: wrap; gap: 12rpx; margin: 24rpx 0; }.member { padding: 10rpx 16rpx; background: #f6f4ee; border-radius: 12rpx; font-size: 24rpx; }
button { font-size: 27rpx; border-radius: 16rpx; margin: 0; }button::after { border: 0; }
.primary { background: #ffcb42; color: #352908; margin-top: 24rpx; }.primary[disabled] { background: #eee9de; color: #999; }
.secondary { background: #f4f1e7; color: #6b5c31; font-size: 24rpx; padding: 0 18rpx; }
.plain { background: transparent; color: #8a6810; font-size: 25rpx; padding: 0 12rpx; }
.platform-card { margin-top: 24rpx; padding: 22rpx; border: 1rpx solid #ebe5d6; border-radius: 18rpx; }
.menu-links { margin-top: 20rpx; }
.platform-name { font-size: 29rpx; font-weight: 600; margin-bottom: 16rpx; }
.link-input, input { width: 100%; box-sizing: border-box; background: #f7f6f2; border-radius: 12rpx; font-size: 26rpx; padding: 20rpx; }
.link-input { height: 150rpx; margin-bottom: 18rpx; }input { height: 86rpx; }
.external-link { background: #ffcb42; color: #352908; padding: 18rpx 20rpx; border-radius: 12rpx; font-size: 25rpx; text-decoration: none; }
.entry-link { font-size: 24rpx; color: #7f6c35; text-decoration: underline; padding: 14rpx 0; }
.label { display: block; font-size: 25rpx; margin: 24rpx 0 12rpx; }
.platform-choice { background: #f4f1e7; font-size: 25rpx; flex: 1; padding: 0 14rpx; }.selected { background: #ffe89b; color: #634600; }
.notice { background: #fff5d9; padding: 22rpx; border-radius: 14rpx; font-size: 25rpx; color: #8a6810; line-height: 1.8; margin-top: 20rpx; }
.draft-status, .tips { margin-top: 14rpx; font-size: 23rpx; color: #817a6c; }
.amount { font-size: 54rpx; font-weight: 700; margin: 20rpx 0; }.manual-copy { width: 100%; font-size: 25rpx; line-height: 1.8; min-height: 160rpx; }.loading { text-align: center; color: #817a6c; padding: 80rpx 0; }
</style>
<style>page { background: #faf8f1; }</style>
