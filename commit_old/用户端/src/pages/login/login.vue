<script setup lang="ts">
import { ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { postLoginAPI, postRegisterAPI } from '@/services/login'
import { useMemberStore } from '@/stores'
import type { LoginResult } from '@/types/member'

const member = useMemberStore()
const isRegister = ref(!uni.getStorageSync('campus_account_registered'))
const busy = ref(false)
const showHelp = ref(false)
const form = ref({ account: '', password: '', nickname: '', confirmPassword: '' })

function enterHall() {
  if (member.profile?.token) uni.switchTab({ url: '/pages/group/index' })
}

onLoad((options) => {
  if (options?.mode === 'login' || options?.mode === 'legacy') isRegister.value = false
  if (options?.mode === 'register') isRegister.value = true
})
onShow(enterHall)

function finish(profile: LoginResult) {
  member.setProfile(profile)
  uni.setStorageSync('campus_account_registered', true)
  form.value.password = ''
  form.value.confirmPassword = ''
  uni.switchTab({ url: '/pages/group/index' })
}

async function submit() {
  if (busy.value) return
  const account = form.value.account.trim()
  const password = form.value.password
  if (!account || !password) {
    uni.showToast({ title: '请填写账号和密码', icon: 'none' })
    return
  }
  if (isRegister.value) {
    if (!/^[a-zA-Z0-9_]{3,20}$/.test(account)) {
      uni.showToast({ title: '账号为3至20位字母、数字或下划线', icon: 'none' }); return
    }
    if (!form.value.nickname.trim()) {
      uni.showToast({ title: '请填写昵称，方便搭子认出你', icon: 'none' }); return
    }
    if (password.length < 6 || password.length > 64) {
      uni.showToast({ title: '密码需为6至64位', icon: 'none' }); return
    }
    if (password !== form.value.confirmPassword) {
      uni.showToast({ title: '两次密码不一致', icon: 'none' }); return
    }
  }
  busy.value = true
  try {
    const result = isRegister.value
      ? await postRegisterAPI({ account, password, nickname: form.value.nickname.trim() })
      : await postLoginAPI({ account, password })
    finish(result.data)
  } catch {
    // 由请求工具显示后端返回的具体原因，不把所有错误都说成“账号已存在”。
  } finally {
    busy.value = false
  }
}

function toggle() {
  if (busy.value) return
  isRegister.value = !isRegister.value
  form.value.password = ''
  form.value.confirmPassword = ''
}
</script>

<template>
  <view class="auth-page">
    <view class="brand"><view class="brand-mark">拼</view><text>校园拼单助手</text></view>
    <view class="intro">
      <view class="headline">一起凑起送，<br />配送费一起分。</view>
      <view class="subtitle">先有自己的账号，再找同店、同时间的搭子。</view>
    </view>
    <view class="auth-card">
      <view class="title">{{ isRegister ? '创建你的拼单账号' : '欢迎回来' }}</view>
      <view class="hint">{{ isRegister ? '注册成功后直接进入拼单大厅，每位测试者使用独立账号。' : '登录已有账号，继续查看和参与拼单。' }}</view>
      <form @submit="submit">
        <template v-if="isRegister">
          <text class="label">昵称</text><input v-model="form.nickname" :disabled="busy" class="input" maxlength="20" placeholder="例如：同学A，展示给拼单搭子" />
        </template>
        <text class="label">账号</text>
        <input v-model="form.account" :disabled="busy" class="input" type="text" maxlength="20" :placeholder="isRegister ? '3至20位字母、数字或下划线' : '请输入已注册的账号'" />
        <text class="label">密码</text>
        <input v-model="form.password" :disabled="busy" class="input" password maxlength="64" :placeholder="isRegister ? '设置6至64位密码' : '请输入密码'" />
        <template v-if="isRegister">
          <text class="label">确认密码</text><input v-model="form.confirmPassword" :disabled="busy" class="input" password maxlength="64" placeholder="再次输入密码" confirm-type="done" @confirm="submit" />
        </template>
        <button class="primary" form-type="submit" :disabled="busy" :loading="busy">{{ isRegister ? '注册并进入拼单' : '登录并进入拼单' }}</button>
      </form>
      <button class="toggle" :disabled="busy" @tap="toggle">{{ isRegister ? '已有账号？去登录' : '第一次使用？创建账号' }}</button>
      <view class="notice">当前为拼单实验版，账号注册不等于实名或校园身份认证。请使用测试密码。</view>
    </view>
    <view class="lab-help">
      <button class="help-toggle" @tap="showHelp = !showHelp">{{ showHelp ? '收起实验说明' : '怎么和其他同学一起实验？' }}</button>
      <view v-if="showHelp" class="help-content">
        <view>1. 手机和运行服务的电脑连接同一 Wi-Fi。</view>
        <view>2. 手机打开电脑的局域网网址，不要使用 localhost 或 127.0.0.1。</view>
        <view>3. 每个人注册不同账号。A发布，B在大厅加入，A确认清单后去平台下单。</view>
        <view>电脑浏览器与无痕窗口也可以作为两个独立账号，先验证多人流程。</view>
      </view>
    </view>
  </view>
</template>

<style lang="scss">
page { min-height: 100%; background: #faf8f1; }
</style>
<style scoped lang="scss">
.auth-page { max-width: 960rpx; margin: 0 auto; padding: 48rpx 36rpx 60rpx; color: #302a1e; }
.brand { display: flex; align-items: center; gap: 16rpx; font-size: 29rpx; font-weight: 600; }
.brand-mark { width: 64rpx; height: 64rpx; border-radius: 20rpx; background: #ffcb42; display: flex; align-items: center; justify-content: center; font-size: 32rpx; }
.intro { margin: 42rpx 0 34rpx; }.headline { font-size: 49rpx; line-height: 1.45; font-weight: 700; }
.subtitle, .hint { font-size: 25rpx; line-height: 1.8; color: #857b68; }.subtitle { margin-top: 16rpx; }
.auth-card { padding: 32rpx; background: #fff; border: 1rpx solid #eee7d8; border-radius: 28rpx; }
.title { font-size: 34rpx; font-weight: 600; margin-bottom: 10rpx; }
.label { display: block; font-size: 26rpx; margin: 24rpx 0 12rpx; }
.input { width: 100%; height: 88rpx; background: #f8f6f0; border: 1rpx solid #eee8dc; border-radius: 14rpx; padding: 0 22rpx; box-sizing: border-box; font-size: 27rpx; }
button::after { border: 0; }.primary { margin-top: 32rpx; background: #ffcb42; color: #352908; border-radius: 16rpx; font-size: 29rpx; line-height: 90rpx; }
.toggle, .help-toggle { padding: 0; background: transparent; color: #8a6810; font-size: 26rpx; }.toggle { margin-top: 16rpx; }
.notice { margin-top: 16rpx; font-size: 23rpx; line-height: 1.8; color: #918977; }
.lab-help { margin-top: 24rpx; }.help-content { font-size: 24rpx; line-height: 1.9; color: #817a6b; padding: 14rpx 8rpx; }.help-content view { margin-bottom: 10rpx; }
</style>
