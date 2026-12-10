<script setup lang="ts">
import { ElCard } from 'element-plus'

defineProps<{
  title: string
  subtitle: string
}>()
</script>

<template>
  <main class="auth-shell">
    <div class="auth-shell__brand">
      <div class="auth-shell__mark">AI</div>
      <h1>AiStudentJobAgent</h1>
      <p>大学生就业服务智能体</p>
    </div>

    <el-card shadow="never" class="auth-shell__card">
      <header class="auth-shell__header">
        <h2>{{ title }}</h2>
        <p>{{ subtitle }}</p>
      </header>
      <slot />
    </el-card>

    <p class="auth-shell__footer">
      登录、注册遇到问题请联系院系管理员
    </p>
  </main>
</template>

<style scoped>
.auth-shell {
  display: grid;
  min-height: 100vh;
  padding: 32px 18px;
  place-items: center;
  align-content: center;
  background:
    radial-gradient(circle at 15% 20%, rgba(75, 141, 205, 0.2), transparent 34%),
    linear-gradient(135deg, #eaf2fa 0%, #f8fafc 55%, #e8f0f7 100%);
}

.auth-shell__brand {
  margin-bottom: 22px;
  text-align: center;
}

.auth-shell__mark {
  display: grid;
  width: 48px;
  height: 48px;
  margin: 0 auto 10px;
  place-items: center;
  border-radius: 13px;
  background: #193a5b;
  color: #fff;
  font-weight: 800;
}

.auth-shell__brand h1 {
  margin: 0;
  color: #182230;
  font-size: 26px;
}

.auth-shell__brand p {
  margin: 6px 0 0;
  color: var(--app-text-secondary);
}

.auth-shell__card {
  width: min(100%, 500px);
  border: 1px solid var(--app-border);
  border-radius: 14px;
}

.auth-shell__card :deep(.el-card__body) {
  padding: 28px 30px;
}

.auth-shell__header {
  margin-bottom: 22px;
}

.auth-shell__header h2 {
  margin: 0;
  color: #182230;
  font-size: 22px;
}

.auth-shell__header p {
  margin: 7px 0 0;
  color: var(--app-text-secondary);
  font-size: 14px;
  line-height: 1.65;
}

.auth-shell__footer {
  margin: 18px 0 0;
  color: var(--app-text-secondary);
  font-size: 12px;
  text-align: center;
}

@media (max-width: 560px) {
  .auth-shell__card :deep(.el-card__body) {
    padding: 22px 18px;
  }
}
</style>
