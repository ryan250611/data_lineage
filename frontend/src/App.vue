<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="brand">数据血缘平台</div>
      <el-menu :default-active="activePath" router class="menu">
        <el-menu-item index="/dashboard">资产管理</el-menu-item>
        <el-menu-item index="/lineage">血缘探索</el-menu-item>
        <el-menu-item index="/changes">变更中心</el-menu-item>
        <el-menu-item index="/history">历史记录</el-menu-item>
        <el-menu-item index="/notifications">通知订阅</el-menu-item>
      </el-menu>
    </aside>
    <main class="content">
      <router-view />
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const activePath = computed(() => route.path)
</script>
