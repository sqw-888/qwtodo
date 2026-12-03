<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { useMemberStore } from '@/stores'
import { getGroup } from '@/services/group-order'
import { billAction, completeGroup, getBill, publishBill, recognizeBill } from '@/services/group-bill'
import GroupCollection from '@/components/GroupCollection.vue'
import { allocateCents, moneyCents } from '@/utils/bill'
import type { GroupDetail, CheckoutPlatform } from '@/types/group-order'
import type { BillDetail, BillPublish } from '@/types/group-bill'

type ItemDraft = { name: string; amount: string; userId: number | null }
const member = useMemberStore()
const group = ref<GroupDetail>()
const data = ref<BillDetail>({ bill: null, shares: [], events: [] })
const busy = ref(false)
const error = ref('')
const editing = ref(false)
const warnings = ref<string[]>([])
const ocrText = ref('')
const showOcrText = ref(false)
const imagePath = ref('')
const recognizedPackaging = ref<number | null>(null)
const note = ref('')
const copyFallback = ref('')
const draftVersion = ref(0)
const form = ref({ platform: 'meituan' as CheckoutPlatform, actual: '', tail: '', discount: '0', delivery: '0', receiving: '',
  items: [] as ItemDraft[], packaging: [] as { userId: number; name: string; amount: string }[] })
const isOwner = computed(() => group.value?.order.ownerId === member.profile?.id)
const closed = computed(() => group.value?.order.status === 'COMPLETED')
const canEdit = computed(() => isOwner.value && !closed.value && !data.value.bill?.reconciliationStarted)
const own = computed(() => data.value.shares.find((row) => row.userId === member.profile?.id))
const members = computed(() => group.value?.members || [])
const memberNames = computed(() => members.value.map((person) => `${person.displayName}${person.userId === group.value?.order.ownerId ? '（下单人）' : ''}`))
const referenceTotal = computed(() => (group.value?.items || []).reduce((sum, item) => sum + Math.round(item.unitPrice * 100) * item.quantity, 0) / 100)
const statuses = { PENDING_CONFIRMATION: '待成员核对金额', AWAITING_TRANSFER: '待补款与对账', SETTLED: '已核对收款，待发起人结束' }
let id = ''
let active = false
let timer: ReturnType<typeof setInterval> | undefined
let generation = 0

function initializeEditor() {
  if (!group.value) return
  draftVersion.value = data.value.bill?.version || 0
  const bill = data.value.bill
  form.value.platform = group.value.order.orderedPlatform || 'meituan'
  form.value.actual = String(bill?.actualAmount ?? group.value.order.actualAmount ?? '')
  form.value.tail = group.value.order.orderTail || ''
  form.value.discount = String(bill?.discountAmount ?? 0)
  form.value.delivery = String(bill?.deliveryFee ?? 0)
  form.value.receiving = bill?.receivingInstructions || ''
  form.value.items = data.value.shares.flatMap((row) => {
    const items = row.itemsText.trim().split('\n').flatMap((line) => {
      const match = line.match(/^(.*) ¥(\d+(?:\.\d{1,2})?)$/)
      return match ? [{ name: match[1], amount: match[2], userId: row.userId }] : []
    })
    return items.length ? items : row.foodAmount > 0 ? [{ name: '餐品小计', amount: String(row.foodAmount), userId: row.userId }] : []
  })
  if (!bill && group.value.items?.length) importSelections()
  form.value.packaging = members.value.map((person) => ({ userId: person.userId, name: person.displayName,
    amount: String(data.value.shares.find((row) => row.userId === person.userId)?.packagingAmount || 0) }))
  warnings.value = []; ocrText.value = ''; imagePath.value = ''; recognizedPackaging.value = null
  editing.value = true
}

async function load(initial = false) {
  if (!id || busy.value) return
  const version = ++generation
  try {
    const [order, bill] = await Promise.all([getGroup(id), getBill(id)])
    if (!active || version !== generation) return
    group.value = order.data; data.value = bill.data; error.value = ''
    if (initial && isOwner.value && !bill.data.bill && ['READY', 'ORDERED'].includes(order.data.order.status)) initializeEditor()
  } catch { if (version === generation) error.value = '账单暂时无法加载，请检查连接后重试。' }
}
onLoad((options) => { id = options?.id || '' })
onShow(() => {
  active = true
  if (!member.profile?.token) { uni.reLaunch({ url: '/pages/login/login' }); return }
  if (!id) { error.value = '缺少拼单编号，请返回拼单详情。'; return }
  void load(!group.value)
  if (timer) clearInterval(timer)
  timer = setInterval(() => { if (!editing.value) void load() }, 10000)
})
function stop() { active = false; generation++; if (timer) clearInterval(timer) }
onHide(stop); onUnload(stop)

async function recognize() {
  if (busy.value) return
  const path = await new Promise<string>((resolve) => uni.chooseImage({ count: 1, sizeType: ['original'],
    success: (result) => resolve(result.tempFilePaths[0]), fail: () => resolve('') }))
  if (!path) return
  busy.value = true; generation++; error.value = ''; imagePath.value = path
  try {
    const result = await recognizeBill(id, path)
    ocrText.value = result.text; warnings.value = result.warnings; recognizedPackaging.value = result.packagingAmount
    const matched = result.assignedItems?.length ? result.assignedItems : result.items.map((item) => ({ ...item, userId: null }))
    form.value.items = matched.map((item) => ({ name: item.name, amount: String(item.amount), userId: item.userId }))
    form.value.actual = result.actualAmount === null ? '' : String(result.actualAmount)
    form.value.discount = String(result.discountAmount ?? 0)
    form.value.delivery = String(result.deliveryFee ?? 0)
    form.value.packaging.forEach((row) => { row.amount = '0' })
    uni.showToast({ title: '识别完成，可直接修改', icon: 'success' })
  } catch (reason) { error.value = reason instanceof Error ? reason.message : '识别失败，请重试' }
  finally { busy.value = false }
}

function assign(index: number, value: unknown) {
  const person = members.value[Number(value)]
  if (person) form.value.items[index].userId = person.userId
}
function personLabel(userId: number | null) { return members.value.find((person) => person.userId === userId)?.displayName || '选择购买者' }
function importSelections() {
  form.value.items = (group.value?.items || []).map((item) => ({ name: `${item.name}${item.specification ? '（' + item.specification + '）' : ''}`.slice(0, 80),
    amount: ((Math.round(item.unitPrice * 100) * item.quantity) / 100).toFixed(2), userId: item.userId }))
}
async function restoreSelections() {
  if (await confirmDialog('带入共同清单', '将当前餐品行替换为成员提交的参考清单，保留归属。参考金额需要按实际订单核对修改，实付与费用不会被覆盖。')) importSelections()
}
const preview = computed(() => {
  try {
    const people = [...members.value].sort((a, b) => a.userId - b.userId)
    const foods = people.map((person) => form.value.items.filter((item) => item.userId === person.userId).reduce((sum, item) => sum + moneyCents(item.amount), 0))
    if (form.value.items.some((item) => item.userId === null)) return null
    const discount = moneyCents(form.value.discount), delivery = moneyCents(form.value.delivery)
    if (discount > foods.reduce((a, b) => a + b, 0)) return null
    const discounts = allocateCents(discount, foods), deliveries = allocateCents(delivery, people.map(() => 1))
    const rows = people.map((person, index) => ({ name: person.displayName, userId: person.userId,
      cents: foods[index] + moneyCents(form.value.packaging.find((row) => row.userId === person.userId)?.amount || '0') - discounts[index] + deliveries[index] }))
    return { rows, total: rows.reduce((sum, row) => sum + row.cents, 0), actual: moneyCents(form.value.actual) }
  } catch { return null }
})
function money(value: number | null | undefined) { return Number(value || 0).toFixed(2) }
async function confirmDialog(title: string, content: string) {
  return new Promise<boolean>((resolve) => uni.showModal({ title, content, success: (result) => resolve(result.confirm), fail: () => resolve(false) }))
}

async function publish() {
  if (busy.value || !canEdit.value) return
  let payload: BillPublish
  try {
    if (!form.value.items.length || form.value.items.some((item) => item.userId === null || !item.name.trim())) throw new Error('请补充餐品名称，并为每项餐品选择购买者')
    payload = { expectedVersion: draftVersion.value, platform: form.value.platform, actualAmount: moneyCents(form.value.actual) / 100,
      orderTail: form.value.tail, items: form.value.items.map((item) => ({ userId: item.userId!, name: item.name.trim(), amount: moneyCents(item.amount) / 100 })),
      packaging: form.value.packaging.map((row) => ({ userId: row.userId, amount: moneyCents(row.amount) / 100 })),
      discountAmount: moneyCents(form.value.discount) / 100, deliveryFee: moneyCents(form.value.delivery) / 100, receivingInstructions: form.value.receiving }
    if (!preview.value || preview.value.total !== preview.value.actual || preview.value.actual <= 0) throw new Error('分摊合计与实付不一致，请修正商品、优惠或费用金额')
  } catch (reason) { uni.showToast({ title: (reason as Error).message, icon: 'none' }); return }
  const accepted = await confirmDialog('发布分摊账单', `请确认已在外部平台完成下单，整单实付为¥${money(payload.actualAmount)}。${data.value.bill ? '重发后原金额确认失效，所有成员需重新核对。' : '发布后每人都能查看自己的应付金额。'}`)
  if (!accepted) return
  busy.value = true; generation++
  try { data.value = (await publishBill(id, payload)).data; editing.value = false; error.value = '' }
  catch { /* 请求工具显示校验原因，保留编辑内容 */ }
  finally { busy.value = false }
}

async function action(type: 'confirm' | 'dispute' | 'transfer' | 'receipt' | 'receipt-reject', userId?: number) {
  if (busy.value || !data.value.bill) return
  const row = userId ? data.value.shares.find((share) => share.userId === userId) : own.value
  if (!row) return
  if (['dispute', 'receipt-reject'].includes(type) && !note.value.trim()) { uni.showToast({ title: '请先填写需要修改或未收到款项的说明', icon: 'none' }); return }
  const messages = {
    confirm: `确认本版账单中你承担¥${money(row.payableAmount)}？`,
    dispute: '将说明发送给下单人，账单返回待核对状态。',
    transfer: `请先实际向下单人转账¥${money(row.payableAmount)}。此操作只登记补款，不会转账或自动核验到账。`,
    receipt: `请核对自己的收款记录，确认已收到${row.displayName}的¥${money(row.payableAmount)}。`,
    'receipt-reject': '将记录未收到款项的说明，保留原补款登记历史，请对方重新核对。',
  }
  if (!await confirmDialog('核对账单', messages[type])) return
  busy.value = true; generation++
  try { data.value = (await billAction(id, type, { version: data.value.bill.version, note: note.value, userId })).data; note.value = '' }
  catch { /* API已提示 */ } finally { busy.value = false }
}
function copyReceiving() {
  const text = `收款人：${members.value.find((person) => person.userId === group.value?.order.ownerId)?.displayName || '下单人'}\n补款：¥${money(own.value?.payableAmount)}\n${data.value.bill?.receivingInstructions || '请与下单人核对收款方式'}`
  uni.setClipboardData({ data: text, fail: () => { copyFallback.value = text } })
}
async function complete() {
  if (busy.value || !isOwner.value || !data.value.bill || closed.value) return
  if (!await confirmDialog('确认结束拼单', '请确认所有应收补款已逐笔核对、相关争议已处理。结束后清单、账单和收款码将只读，不会自动转账。')) return
  busy.value = true; generation++
  try { data.value = (await completeGroup(id, data.value.bill.version)).data; group.value = (await getGroup(id)).data; editing.value = false; uni.showToast({ title: '拼单已结束', icon: 'success' }) }
  catch { /* API显示原因 */ } finally { busy.value = false }
}
</script>

<template>
  <view class="bill-page">
    <view class="page-title">截图识别 · 分摊账单</view>
    <view class="sub">{{ group?.order.shopName }} · 各自餐品计价，优惠按餐费比例分，配送费平摊。</view>
    <view v-if="closed" class="notice">发起人已确认结束本次拼单。账单和对账记录保留，当前只读。</view>
    <view v-if="error" class="notice error">{{ error }}<button class="plain" @tap="load(!group)">重新加载账单</button></view>

    <view v-if="editing && canEdit" class="panel">
      <view class="title">1. 上传订单截图</view>
      <view class="sub">发起人在美团或淘宝闪购下单后，上传包含餐品、优惠、费用和实付的清晰截图。系统先识别金额，再选择每份餐品属于谁；识别有误可直接修改。</view>
      <button class="primary" :loading="busy" :disabled="busy" @tap="recognize">{{ busy ? '正在处理…' : '选择截图并识别金额' }}</button>
      <view v-if="group?.items?.length" class="preview"><view class="title">下单前共同清单 · 参考合计 ¥{{ money(referenceTotal) }}</view><view v-for="item in group.items" :key="item.id" class="sub">{{ item.displayName }}：{{ item.name }} {{ item.specification }} ×{{ item.quantity }} · 参考小计 ¥{{ money(Math.round(item.unitPrice * 100) * item.quantity / 100) }}</view><view class="sub">截图识别会尝试关联餐品归属，实际金额仍需核对。规格不同或识别不明确的餐品保留待分配。</view><button class="secondary" :disabled="busy" @tap="restoreSelections">重新带入共同清单的餐品归属</button></view>
      <image v-if="imagePath" :src="imagePath" mode="widthFix" class="receipt-preview" />
      <view v-for="warning in warnings" :key="warning" class="warning">{{ warning }}</view>
      <template v-if="ocrText"><button class="plain" @tap="showOcrText = !showOcrText">{{ showOcrText ? '收起识别原文' : '查看识别原文' }}</button><text v-if="showOcrText" class="ocr-text" selectable>{{ ocrText }}</text></template>

      <view class="title section">2. 修改金额，分配给购买者</view>
      <view class="sub">每行填该购买者的餐品小计。多人共有的一行可拆分补充。餐品专属优惠先计入对应餐品价格，共同优惠在下方单独填写。</view>
      <view v-for="(item, index) in form.items" :key="index" class="item">
        <input v-model="item.name" :disabled="busy" maxlength="80" placeholder="餐品名称" />
        <view class="row"><input v-model="item.amount" :disabled="busy" type="digit" maxlength="7" placeholder="该行金额" />
          <picker :range="memberNames" :disabled="busy" @change="assign(index, $event.detail.value)"><view class="picker">{{ personLabel(item.userId) }} ▾</view></picker>
          <button class="plain" :disabled="busy" @tap="form.items.splice(index, 1)">删除</button>
        </view>
      </view>
      <button class="secondary" :disabled="busy" @tap="form.items.push({ name: '', amount: '', userId: null })">＋ 补充漏识别的餐品</button>
      <view v-if="recognizedPackaging !== null" class="warning">识别到包装费总额 ¥{{ money(recognizedPackaging) }}，请按实际归属填到各人名下。</view>
      <view v-for="person in form.packaging" :key="person.userId" class="fee-row"><text>{{ person.name }}的包装费</text><input v-model="person.amount" :disabled="busy" type="digit" maxlength="7" /></view>
      <view class="fee-row"><text>共同优惠总额</text><input v-model="form.discount" :disabled="busy" type="digit" maxlength="7" /></view>
      <view class="fee-row"><text>配送费总额</text><input v-model="form.delivery" :disabled="busy" type="digit" maxlength="7" /></view>
      <view class="fee-row"><text>平台整单实付</text><input v-model="form.actual" :disabled="busy" type="digit" maxlength="7" placeholder="以订单页为准" /></view>
      <view class="row platforms"><button :class="['secondary', { selected: form.platform === 'meituan' }]" @tap="form.platform = 'meituan'">美团外卖</button><button :class="['secondary', { selected: form.platform === 'taobao' }]" @tap="form.platform = 'taobao'">淘宝闪购</button></view>
      <text class="label">订单尾号（可选）</text><input v-model="form.tail" :disabled="busy" maxlength="32" placeholder="用于人工对账，不填完整订单隐私信息" />
      <text class="label">收款说明（可选，仅成员可见）</text><textarea v-model="form.receiving" :disabled="busy" maxlength="300" placeholder="例如：请私聊核对我的微信收款方式，转账备注拼单店名。" />
      <view v-if="preview" class="preview"><view class="title">分摊预览</view><view v-for="row in preview.rows" :key="row.userId" class="between"><text>{{ row.name }}</text><text>¥{{ money(row.cents / 100) }}</text></view><view class="between"><text>分摊合计 / 平台实付</text><text>{{ money(preview.total / 100) }} / {{ money(preview.actual / 100) }}</text></view><view v-if="preview.total !== preview.actual" class="error">金额不一致，差额 ¥{{ money((preview.total - preview.actual) / 100) }}，请修正后发布。</view></view>
      <button class="primary" :disabled="busy || !preview || preview.total !== preview.actual" @tap="publish">{{ data.bill ? '修正并发布新版账单' : '生成并发布分摊账单' }}</button>
      <button v-if="data.bill" class="plain" :disabled="busy" @tap="editing = false">取消编辑</button>
    </view>

    <template v-if="data.bill">
      <view class="panel">
        <view class="between"><text class="title">第{{ data.bill.version }}版账单</text><text class="badge">{{ closed ? '拼单已结束' : statuses[data.bill.status] }}</text></view>
        <view class="total">¥{{ money(data.bill.actualAmount) }}</view><view class="sub">下单人登记的整单实付，下面每个人的金额合计与此一致。</view>
        <view v-if="own" class="my-share"><template v-if="isOwner">你已垫付 ¥{{ money(data.bill.actualAmount) }}，自己承担 ¥{{ money(own.payableAmount) }}，应收搭子补款 ¥{{ money(data.bill.actualAmount - own.payableAmount) }}。</template><template v-else>你应承担 ¥{{ money(own.payableAmount) }}，补给下单人 ¥{{ money(own.payableAmount) }}。</template></view>
        <view v-if="data.bill.receivingInstructions" class="instructions">收款说明：{{ data.bill.receivingInstructions }}</view>
        <button v-if="canEdit && !editing" class="secondary" @tap="initializeEditor">识别有误？修改并重发账单</button>
        <button v-if="isOwner && !closed && data.bill.status === 'SETTLED'" class="primary" :disabled="busy" @tap="complete">所有补款已核对，确认结束拼单</button>
        <view v-if="!isOwner && !closed && data.bill.status === 'SETTLED'" class="sub">补款已核对完毕，等待发起人最终确认结束。</view>
        <navigator :url="`/pages/group/reports?id=${id}`" class="plain">查看举报与平台处理进度 →</navigator>
      </view>
      <GroupCollection v-if="group" :id="id" :owner="isOwner" :closed="closed" />
      <view v-for="row in data.shares" :key="row.userId" class="panel">
        <view class="between"><text class="title">{{ row.displayName }}{{ row.userId === group?.order.ownerId ? '（下单人）' : '' }}</text><text class="price">¥{{ money(row.payableAmount) }}</text></view>
        <text class="items-text" selectable>{{ row.itemsText }}</text>
        <view class="breakdown">餐品 {{ money(row.foodAmount) }} ＋ 包装 {{ money(row.packagingAmount) }} − 优惠 {{ money(row.discountShare) }} ＋ 配送 {{ money(row.deliveryShare) }}</view>
        <view class="sub">{{ row.disputeNote ? '金额有异议：' + row.disputeNote : row.confirmedAt ? '已核对本版金额' : '待核对金额' }}</view>
        <view v-if="row.userId !== group?.order.ownerId" class="sub">{{ row.payableAmount === 0 ? '无需补款' : row.receivedAt ? '收款人已核对收到' : row.transferMarkedAt ? '对方已登记补款，待收款人核对' : '尚未登记补款' }}</view>
        <view v-if="row.transferNote" class="sub">补款备注：{{ row.transferNote }}</view>
        <view v-if="!closed && row.userId === member.profile?.id" class="row actions">
          <button v-if="!row.confirmedAt" class="primary" :disabled="busy" @tap="action('confirm')">确认我承担 ¥{{ money(row.payableAmount) }}</button>
          <button v-if="!data.bill.reconciliationStarted" class="secondary" :disabled="busy" @tap="action('dispute')">金额有误，提出修改</button>
          <template v-if="!isOwner && row.payableAmount > 0 && data.bill.status === 'AWAITING_TRANSFER' && !row.transferMarkedAt"><button class="secondary" @tap="copyReceiving">复制补款信息</button><button class="primary" :disabled="busy" @tap="action('transfer')">登记我已补款</button></template>
        </view>
        <view v-if="!closed && isOwner && row.transferMarkedAt && !row.receivedAt" class="row actions"><button class="primary" :disabled="busy" @tap="action('receipt', row.userId)">已收到这笔补款</button><button class="secondary" :disabled="busy" @tap="action('receipt-reject', row.userId)">暂未收到</button></view>
        <navigator v-if="!closed && isOwner && row.userId !== group?.order.ownerId && row.payableAmount > 0 && !row.receivedAt" :url="`/pages/group/reports?id=${id}&target=${row.userId}`" class="plain">未收到补款？提交举报 →</navigator>
      </view>
      <view v-if="!closed" class="panel"><text class="label">修改说明 / 补款或收款备注</text><textarea v-model="note" maxlength="300" placeholder="金额有误或暂未收到时，请先在此写明原因。" /><view class="sub">补款与收款由双方登记，本页不会转账，也不自动核验真实到账。</view></view>
    </template>
    <view v-else-if="group && !isOwner" class="panel sub">等待下单人上传订单截图并发布分摊账单，每10秒同步一次。</view>
    <view v-if="data.events.length" class="panel"><view class="title">对账记录</view><view v-for="event in data.events" :key="event.id" class="event"><view>{{ event.actorName }} · 第{{ event.billVersion }}版</view><view>{{ event.note }}</view><text class="sub">{{ event.createdAt }}</text></view></view>
    <view v-if="copyFallback" class="panel"><view class="title">长按手动复制</view><textarea :value="copyFallback" auto-height /><button class="plain" @tap="copyFallback = ''">收起</button></view>
    <button v-if="group" class="plain" @tap="load()">刷新账单与记录</button>
  </view>
</template>

<style>page { background: #faf8f1; }</style>
<style scoped lang="scss">
.bill-page { padding: 28rpx; color: #302a1e; padding-bottom: 70rpx; }.page-title { font-size: 40rpx; font-weight: 700; margin: 12rpx 0; }
.panel { background: #fff; border: 1rpx solid #eee7d8; border-radius: 24rpx; padding: 28rpx; margin-top: 24rpx; }.title { font-size: 30rpx; font-weight: 600; }.section { margin-top: 36rpx; }
.sub { font-size: 24rpx; color: #857b68; line-height: 1.8; margin: 10rpx 0; word-break: break-word; }.notice, .warning { background: #fff3d2; color: #8b6612; border-radius: 14rpx; padding: 18rpx; margin: 14rpx 0; font-size: 24rpx; line-height: 1.8; }.error { color: #b8482c; }
button { font-size: 26rpx; border-radius: 14rpx; margin: 0; }button::after { border: 0; }.primary { background: #ffcb42; color: #352908; margin-top: 18rpx; }.secondary { background: #f5f0df; color: #756128; margin-top: 16rpx; }.plain { background: transparent; color: #8a6810; font-size: 24rpx; }
.row { display: flex; align-items: center; gap: 12rpx; flex-wrap: wrap; }.between { display: flex; align-items: center; justify-content: space-between; gap: 14rpx; line-height: 1.8; }.item { border: 1rpx solid #eee7d8; padding: 18rpx; margin: 18rpx 0; border-radius: 16rpx; }.item .row { margin-top: 12rpx; }.item .row input { width: 160rpx; flex: 1; }.picker { padding: 18rpx; background: #fff3d2; font-size: 24rpx; border-radius: 12rpx; }
input, textarea { box-sizing: border-box; width: 100%; background: #f8f6f0; border-radius: 12rpx; padding: 20rpx; font-size: 26rpx; }input { height: 84rpx; }textarea { height: 150rpx; }.label { display: block; font-size: 25rpx; margin: 22rpx 0 12rpx; }.fee-row { display: flex; align-items: center; gap: 18rpx; margin-top: 18rpx; font-size: 25rpx; }.fee-row text { flex: 1; }.fee-row input { width: 240rpx; }
.receipt-preview { width: 100%; max-height: 550rpx; overflow: hidden; margin-top: 18rpx; }.ocr-text, .items-text { display: block; white-space: pre-wrap; font-size: 25rpx; line-height: 1.8; word-break: break-word; }.preview, .my-share { background: #fff6d9; padding: 22rpx; border-radius: 16rpx; margin: 22rpx 0; font-size: 26rpx; }.total { font-size: 54rpx; font-weight: 700; margin: 20rpx 0; }.price { font-size: 34rpx; font-weight: 600; }.badge { font-size: 23rpx; background: #fff1c6; color: #8b6612; padding: 8rpx 14rpx; border-radius: 10rpx; }.breakdown { font-size: 24rpx; color: #857b68; margin-top: 12rpx; line-height: 1.8; }.instructions { white-space: pre-wrap; font-size: 26rpx; line-height: 1.8; }.event { border-bottom: 1rpx solid #eee7d8; padding: 18rpx 0; font-size: 25rpx; line-height: 1.8; }.actions .primary, .actions .secondary { flex: 1; min-width: 200rpx; }.platforms button { flex: 1; }.selected { background: #ffe49a; }
</style>
