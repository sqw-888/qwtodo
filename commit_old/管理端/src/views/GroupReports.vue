<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request.js'
const rows = ref([]), status = ref(''), selected = ref(null), note = ref(''), busy = ref(false), visible = ref(false)
const statuses = { PENDING: '待受理', PROCESSING: '处理中', RESOLVED: '已处理', REJECTED: '已驳回', WITHDRAWN: '已撤回' }
async function load() {
  try { const result = await request.get('/platform/group-reports', { params: { status: status.value } }); if (result.code !== '200') throw new Error(result.msg); rows.value = result.data }
  catch (error) { ElMessage.error(error.message || '举报列表加载失败') }
}
async function show(row) {
  try { const result = await request.get('/platform/group-reports/' + row.id); if (result.code !== '200') throw new Error(result.msg); selected.value = result.data; note.value = ''; visible.value = true }
  catch (error) { ElMessage.error(error.message || '详情加载失败') }
}
async function review(next) {
  if (busy.value || !selected.value) return
  if (!note.value.trim()) { ElMessage.warning('请填写受理说明或具体处理结果'); return }
  busy.value = true
  try {
    const result = await request.post('/platform/group-reports/' + selected.value.report.id + '/review', { version: selected.value.report.version, status: next, note: note.value })
    if (result.code !== '200') throw new Error(result.msg)
    selected.value = result.data; note.value = ''; ElMessage.success('处理进度已保存，双方可查看'); await load()
  } catch (error) { ElMessage.error(error.message || '处理失败，请刷新后重试') } finally { busy.value = false }
}
onMounted(load)
</script>
<template>
  <el-card><template #header><div class="heading"><strong>拼单举报受理</strong><el-select v-model="status" placeholder="全部状态" clearable style="width:160px" @change="load"><el-option v-for="(label, value) in statuses" :key="value" :label="label" :value="value" /></el-select><el-button @click="load">刷新列表</el-button></div></template>
    <el-alert title="这里处理双方反映的收款争议。受理或填写处理结果不会执行扣款、退款、封号，也不会自动证明真实到账。" type="info" :closable="false" />
    <el-table :data="rows" style="margin-top:18px"><el-table-column prop="shopName" label="店铺" min-width="150" /><el-table-column prop="reporterName" label="发起人" /><el-table-column prop="targetName" label="相关成员" /><el-table-column label="补款金额"><template #default="scope">¥{{ Number(scope.row.amount).toFixed(2) }}</template></el-table-column><el-table-column label="状态"><template #default="scope">{{ statuses[scope.row.status] }}</template></el-table-column><el-table-column prop="createdAt" label="提交时间" min-width="170" /><el-table-column label="操作"><template #default="scope"><el-button @click="show(scope.row)">查看 / 受理</el-button></template></el-table-column></el-table>
  </el-card>
  <el-dialog v-model="visible" title="举报详情与受理" width="min(900px, 94vw)">
    <template v-if="selected"><div class="heading"><strong>{{ selected.report.shopName }}</strong><el-tag>{{ statuses[selected.report.status] }}</el-tag><span>第{{ selected.report.billVersion }}版账单</span></div>
      <p>{{ selected.report.reporterName }}反映未收到{{ selected.report.targetName }}的 ¥{{ Number(selected.report.amount).toFixed(2) }}补款。</p><p class="text">提交说明：{{ selected.report.reason }}</p>
      <el-table :data="selected.billShares"><el-table-column prop="displayName" label="账单成员" /><el-table-column prop="itemsText" label="餐品" min-width="170" /><el-table-column prop="payableAmount" label="应承担" /><el-table-column prop="transferMarkedAt" label="补款登记时间" min-width="170" /><el-table-column prop="receivedAt" label="收款核对时间" min-width="170" /></el-table>
      <h4>双方说明与平台记录</h4><div v-for="event in selected.events" :key="event.id" class="event"><strong>{{ event.actorRole === 'ADMIN' ? '平台 · ' : '' }}{{ event.actorName }}</strong><div class="text">{{ event.note }}</div><small>{{ event.createdAt }}</small></div>
      <el-alert v-if="selected.report.resolution" :title="'处理结果：' + selected.report.resolution" type="success" :closable="false" />
      <template v-if="['PENDING', 'PROCESSING'].includes(selected.report.status)"><el-input v-model="note" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="填写受理说明、核对情况或处理结果，双方都能看到。" style="margin-top:18px" /><div class="heading actions"><el-button v-if="selected.report.status === 'PENDING'" type="primary" :loading="busy" @click="review('PROCESSING')">平台受理</el-button><template v-else><el-button type="primary" :loading="busy" @click="review('RESOLVED')">保存结果，标记已处理</el-button><el-button :disabled="busy" @click="review('REJECTED')">说明原因并驳回</el-button></template></div></template>
    </template>
  </el-dialog>
</template>
<style scoped>.heading { display: flex; align-items: center; gap: 14px; flex-wrap: wrap; }.text { white-space: pre-wrap; word-break: break-word; line-height: 1.8; }.event { border-bottom: 1px solid #eee; padding: 14px 0; }.event small { color: #888; }.actions { margin-top: 18px; }</style>
