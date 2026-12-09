<script setup lang="ts">
import { ArrowLeft } from '@element-plus/icons-vue'
import { ElIcon } from 'element-plus'

import AppButton from './AppButton.vue'

withDefaults(
  defineProps<{
    title: string
    description?: string
    showBack?: boolean
  }>(),
  {
    description: '',
    showBack: false
  }
)

const emit = defineEmits<{
  back: []
}>()
</script>

<template>
  <header class="app-page-header">
    <div class="app-page-header__main">
      <AppButton v-if="showBack" text :icon="ArrowLeft" @click="emit('back')">
        返回
      </AppButton>
      <div>
        <h1>{{ title }}</h1>
        <p v-if="description">{{ description }}</p>
      </div>
    </div>
    <div v-if="$slots.actions" class="app-page-header__actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.app-page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 20px;
}

.app-page-header__main {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.app-page-header h1 {
  margin: 0;
  color: #182230;
  font-size: 24px;
  line-height: 1.35;
}

.app-page-header p {
  max-width: 760px;
  margin: 8px 0 0;
  color: var(--app-text-secondary);
  font-size: 14px;
  line-height: 1.7;
}

.app-page-header__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 768px) {
  .app-page-header {
    flex-direction: column;
  }
}
</style>
