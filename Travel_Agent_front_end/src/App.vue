<template>
  <div class="app-shell">
    <NavigationBar />
    <main class="page-content">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import NavigationBar from "@/components/NavigationBar.vue";
</script>

<style>

html, body {
  margin: 0;
  padding: 0;
  width: 100%;
  height: 100%;
}

/* 2. 让容器铺满全屏 */
.app-shell {
  min-height: 100vh;
  width: 100%;
  display: flex;
  flex-direction: column;
  /* 移除背景色，或者设为黑色以配合你的 Agent 主页 */
  background: #020617;
}

/* 3. 重要：移除 padding */
.page-content {
  flex: 1; /* 让内容区自动撑开 */
  width: 100%;
  /* padding: 24px;  <-- 就是这行导致的白边，必须删掉 */
}

/* 如果你希望除了主页以外的其他页面依然有边距，
   可以在具体的 Page 组件（如 ProfilePage.vue）里自己写内边距 */
</style>