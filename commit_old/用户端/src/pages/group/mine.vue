<script setup lang="ts">
import GroupOrderList from '@/components/GroupOrderList.vue'
import { ref } from 'vue'
import { onShow, onHide } from '@dcloudio/uni-app'
const list = ref<InstanceType<typeof GroupOrderList>>()
onShow(() => list.value?.start())
onHide(() => list.value?.stop())
</script>
<template><GroupOrderList ref="list" mine /></template>
<style>page { background: #faf8f1; }</style>
