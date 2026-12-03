<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useMemberStore } from '@/stores'
import { getCollection, removeCollection, uploadCollection } from '@/services/group-collection'
const props = defineProps<{ id: string; owner: boolean; closed: boolean }>()
const member = useMemberStore()
const image = ref('')
const updatedAt = ref('')
const error = ref('')
const busy = ref(false)
let generation = 0
async function load() {
  const sequence = ++generation
  try { const result = await getCollection(props.id); if (sequence === generation) { image.value = result.data.imageDataUrl; updatedAt.value = result.data.updatedAt || ''; error.value = '' } }
  catch { if (sequence === generation) { image.value = ''; error.value = '收款码暂时无法加载，请刷新重试' } }
}
onMounted(() => { void load() })
watch(() => [props.id, member.profile?.id], () => { generation++; image.value = ''; updatedAt.value = ''; if (member.profile?.token) void load() })
async function upload() {
  if (busy.value || !props.owner || props.closed) return
  const groupId = props.id, userId = member.profile?.id
  const path = await new Promise<string>((resolve) => uni.chooseImage({ count: 1, sizeType: ['original'], success: (r) => resolve(r.tempFilePaths[0]), fail: () => resolve('') }))
  if (!path || groupId !== props.id || userId !== member.profile?.id || !props.owner || props.closed) return
  busy.value = true; const sequence = ++generation
  try { const result = await uploadCollection(groupId, path); if (sequence !== generation) return; image.value = result.imageDataUrl; updatedAt.value = result.updatedAt || ''; error.value = ''; uni.showToast({ title: '收款码已保存', icon: 'success' }) }
  catch (reason) { if (sequence === generation) error.value = reason instanceof Error ? reason.message : '收款码保存失败' }
  finally { busy.value = false }
}
async function remove() {
  if (busy.value || !props.owner || props.closed) return
  const groupId = props.id, userId = member.profile?.id
  const accepted = await new Promise<boolean>((resolve) => uni.showModal({ title: '移除收款码', content: '移除后本单成员暂时无法在此查看收款码。', success: (r) => resolve(r.confirm), fail: () => resolve(false) }))
  if (!accepted || groupId !== props.id || userId !== member.profile?.id || !props.owner || props.closed) return
  busy.value = true; const sequence = ++generation
  try { await removeCollection(groupId); if (sequence === generation) { image.value = ''; updatedAt.value = '' } } catch { /* API提示 */ } finally { busy.value = false }
}
</script>
<template>
  <view class="collection-card"><view class="heading"><text class="title">发起人的收款码</text><text class="tag">仅本单成员可见</text></view>
    <view v-if="error" class="hint error">{{ error }}</view>
    <image v-if="image" :src="image" mode="widthFix" class="collection-image" />
    <view v-else class="hint">{{ owner ? '上传自己的微信或支付宝收款码，方便搭子按账单金额补款。' : '发起人尚未上传收款码，可稍后刷新查看。' }}</view>
    <view v-if="updatedAt" class="hint">更新于 {{ updatedAt }}</view>
    <view class="hint">请核对收款人和账单金额后扫码。付款后回到账单登记补款，由发起人核对收款；本站不会自动扣款或核验到账。</view>
    <view class="buttons"><button v-if="owner && !closed" class="primary" :disabled="busy" :loading="busy" @tap="upload">{{ image ? '更换收款码' : '上传收款码' }}</button><button v-if="owner && image && !closed" class="plain" :disabled="busy" @tap="remove">移除收款码</button><button class="plain" :disabled="busy" @tap="load">刷新收款码</button></view>
  </view>
</template>
<style scoped lang="scss">.collection-card { background: #fff; border: 1rpx solid #eee7d8; border-radius: 24rpx; padding: 28rpx; margin: 24rpx 0; color: #302a1e; }.heading { display: flex; justify-content: space-between; align-items: center; gap: 12rpx; }.title { font-size: 30rpx; font-weight: 600; }.tag { font-size: 22rpx; background: #fff1c6; color: #8b6612; padding: 8rpx; border-radius: 8rpx; flex-shrink: 0; }.hint { font-size: 24rpx; line-height: 1.9; color: #857b68; margin: 14rpx 0; }.error { color: #a84d2c; }.collection-image { width: 100%; max-width: 500rpx; display: block; margin: 24rpx auto; }.buttons { display: flex; gap: 12rpx; flex-wrap: wrap; align-items: center; }button { margin: 0; font-size: 25rpx; border-radius: 12rpx; }button::after { border: 0; }.primary { background: #ffcb42; color: #352908; }.plain { background: transparent; color: #8a6810; padding: 0 12rpx; }</style>
