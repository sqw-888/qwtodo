<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useMemberStore } from '@/stores'
import { createGroup, joinGroup, listGroups } from '@/services/group-order'
import { groupStatusText, normalizeCheckoutLink } from '@/utils/checkout'
import type { GroupSummary } from '@/types/group-order'

const props = defineProps<{ mine?: boolean }>()
const member = useMemberStore()
const loggedIn = computed(() => !!member.profile?.token)
const groups = ref<GroupSummary[]>([])
const busy = ref(false)
const error = ref('')
const showForm = ref(false)
const emptyForm = () => ({ shopName: '', demand: '', pickupPoint: '', platform: 'meituan' as 'meituan' | 'taobao', link: '', date: '', time: '' })
const form = ref(emptyForm())
const today = new Date().toLocaleDateString('sv-SE')
let timer: ReturnType<typeof setInterval> | undefined
let generation = 0

async function refresh() {
  if (!loggedIn.value || busy.value) return
  const current = ++generation
  try {
    const result = await listGroups(props.mine ? 'mine' : 'pool')
    if (current !== generation) return
    groups.value = result.data
    error.value = ''
  } catch {
    if (current === generation) error.value = '暂时无法加载，请确认后端服务与数据库已启动，然后重试。'
  }
}

function start() {
  if (!loggedIn.value) {
    groups.value = []
    uni.reLaunch({ url: '/pages/login/login' })
    return
  }
  void refresh()
  if (timer) clearInterval(timer)
  timer = setInterval(refresh, 10000)
}
function stop() { generation++; if (timer) clearInterval(timer) }
onMounted(start)
onUnmounted(stop)
defineExpose({ start, stop })

async function submit() {
  if (!form.value.shopName.trim() || !form.value.demand.trim() || !form.value.pickupPoint.trim()) {
    uni.showToast({ title: '请填写店名、需求和取餐地点', icon: 'none' }); return
  }
  busy.value = true
  try {
    if (!!form.value.date !== !!form.value.time) throw new Error('请选择完整的截止日期和时间')
    const link = normalizeCheckoutLink(form.value.link, form.value.platform)
    const result = await createGroup({ shopName: form.value.shopName, demand: form.value.demand, pickupPoint: form.value.pickupPoint,
      meituanUrl: form.value.platform === 'meituan' ? link : '', taobaoUrl: form.value.platform === 'taobao' ? link : '',
      deadline: form.value.date ? `${form.value.date}T${form.value.time}:00` : null })
    showForm.value = false
    form.value = emptyForm()
    uni.navigateTo({ url: `/pages/group/detail?id=${result.data.order.id}` })
  } catch (reason) { if (reason instanceof Error) uni.showToast({ title: reason.message, icon: 'none' }) } finally { busy.value = false }
}

async function enter(group: GroupSummary) {
  if (busy.value) return
  busy.value = true
  try {
    if (!props.mine && group.ownerId !== member.profile?.id) await joinGroup(group.id)
    uni.navigateTo({ url: `/pages/group/detail?id=${group.id}` })
  } catch { /* 请求工具显示具体原因 */ } finally { busy.value = false }
}
</script>

<template>
  <view class="group-list">
    <view class="hero">
      <text class="eyebrow">校园拼单助手</text>
      <view class="headline">{{ mine ? '和搭子一起，省一点' : '凑够起送，一起分配送费' }}</view>
      <view class="intro">同一家店 · 同一时间 · 同一个取餐点</view>
    </view>
    <view v-if="!loggedIn" class="panel empty">
      <view>登录后发布需求，或加入同学的拼单。</view>
      <navigator url="/pages/login/login" class="primary login">登录 / 注册</navigator>
    </view>
    <template v-else>
      <view v-if="!mine" class="panel">
        <view class="between"><text class="section-title">还差一点起送？</text><button class="primary small" @tap="showForm = !showForm">{{ showForm ? '收起' : '发布拼单' }}</button></view>
        <view class="meta" style="margin-top: 16rpx;">有一位搭子加入就能确认下单，也可以继续等更多人一起拼，人数不设上限。</view>
        <view v-if="showForm" class="form">
          <text class="label">店铺名称</text><input v-model="form.shopName" maxlength="80" placeholder="例如：学校东门张亮麻辣烫" />
          <text class="label">你想怎么拼</text><textarea v-model="form.demand" maxlength="1000" placeholder="例如：美团还差8元起送，今晚6点吃，不要香菜。请写明平台与需求。" />
          <text class="label">共同取餐地点</text><input v-model="form.pickupPoint" maxlength="120" placeholder="例如：杏苑1栋楼下" />
          <text class="label">店铺链接（可选，成员可打开看菜单）</text>
          <view class="between"><button class="text-button" @tap="form.platform = 'meituan'">{{ form.platform === 'meituan' ? '✓ ' : '' }}美团外卖</button><button class="text-button" @tap="form.platform = 'taobao'">{{ form.platform === 'taobao' ? '✓ ' : '' }}淘宝闪购</button></view>
          <textarea v-model="form.link" maxlength="6000" placeholder="粘贴店铺分享链接或含链接的文案；也可在发布后补充" />
          <text class="label">截止选餐时间（可选）</text>
          <view class="deadline-pickers"><picker mode="date" :start="today" @change="form.date = $event.detail.value"><view>{{ form.date || '选择日期' }}</view></picker><picker mode="time" @change="form.time = $event.detail.value"><view>{{ form.time || '选择时间' }}</view></picker><button v-if="form.date || form.time" class="text-button" @tap="form.date = ''; form.time = ''">清除</button></view>
          <button class="primary submit" :disabled="busy" @tap="submit">发布并等待搭子</button>
        </view>
      </view>
      <view class="list-heading between"><text class="section-title">{{ mine ? '我参与的拼单' : '正在找搭子' }}</text><button class="text-button" @tap="refresh">刷新</button></view>
      <view v-if="error" class="notice">{{ error }}</view>
      <view v-else-if="!groups.length" class="panel empty">{{ mine ? '还没有参与的拼单，去大厅找找吧。' : '暂时没有拼单，发布你的第一条需求吧。' }}</view>
      <view v-for="group in groups" :key="group.id" class="panel order-card">
        <view class="between"><text class="shop">{{ group.shopName }}</text><text class="status">{{ groupStatusText[group.status] }}</text></view>
        <view class="demand">{{ group.demand }}</view>
        <view class="meta">取餐点：{{ group.pickupPoint }}</view>
        <view v-if="group.deadline" class="meta">截止：{{ group.deadline.replace('T', ' ') }}</view>
        <view class="between bottom"><text class="meta">{{ group.ownerName }}发起 · {{ group.memberCount }}人参与</text><button class="primary small" :disabled="busy" @tap="enter(group)">{{ mine || group.ownerId === member.profile?.id ? '查看拼单' : '加入并查看' }}</button></view>
      </view>
      <view class="footnote">下单在美团 / 淘宝闪购完成。此处登记的实付与进度由下单人提供，不代表平台已核验交易或保障资金。</view>
    </template>
  </view>
</template>

<style scoped lang="scss">
.group-list { padding: 28rpx; padding-bottom: 60rpx; color: #28251d; }
.hero { padding: 20rpx 4rpx 38rpx; }
.eyebrow { font-size: 24rpx; color: #8a6810; }
.headline { font-size: 42rpx; font-weight: 700; margin: 12rpx 0; line-height: 1.35; }
.intro, .meta, .footnote { font-size: 24rpx; color: #7d7769; }
.panel { padding: 28rpx; background: #fff; border: 1rpx solid #eee9de; border-radius: 24rpx; margin-bottom: 22rpx; }
.between { display: flex; align-items: center; justify-content: space-between; gap: 18rpx; }
.section-title, .shop { font-size: 30rpx; font-weight: 600; }
.primary { background: #ffcb42; color: #352908; border-radius: 16rpx; font-size: 28rpx; margin: 0; }
.primary::after, .text-button::after { border: 0; }
.small { padding: 0 22rpx; line-height: 68rpx; font-size: 25rpx; flex-shrink: 0; }
.form { margin-top: 24rpx; }
.deadline-pickers { display: flex; gap: 16rpx; align-items: center; flex-wrap: wrap; }.deadline-pickers picker { background: #f7f6f2; border-radius: 14rpx; padding: 20rpx; font-size: 26rpx; }
.label { display: block; font-size: 25rpx; margin: 22rpx 0 12rpx; }
input, textarea { box-sizing: border-box; width: 100%; background: #f7f6f2; border-radius: 14rpx; padding: 22rpx; font-size: 27rpx; }
input { height: 84rpx; } textarea { height: 150rpx; }
.submit { margin-top: 26rpx; }
.list-heading { margin: 30rpx 4rpx 22rpx; }
.text-button { font-size: 25rpx; margin: 0; background: transparent; color: #796525; padding: 0 12rpx; }
.demand { font-size: 28rpx; white-space: pre-wrap; word-break: break-word; margin: 22rpx 0; }
.shop { word-break: break-word; flex: 1; }
.status { background: #fff3cb; color: #8a6810; font-size: 22rpx; padding: 8rpx 14rpx; border-radius: 10rpx; flex-shrink: 0; }
.bottom { margin-top: 24rpx; }
.notice { padding: 24rpx; background: #fff0e8; font-size: 25rpx; border-radius: 16rpx; }
.empty { color: #8a8375; text-align: center; font-size: 27rpx; line-height: 1.8; }
.login { display: block; margin-top: 22rpx; padding: 14rpx; }
.footnote { padding: 14rpx 8rpx; line-height: 1.8; }
</style>
