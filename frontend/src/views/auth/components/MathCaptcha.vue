<script setup lang="ts">
import { computed } from 'vue'
import { Refresh } from '@element-plus/icons-vue'

import AppButton from '@/components/common/AppButton.vue'
import { captchaSvgDataUrl } from '@/views/auth/utils/captchaSvg'

const props = withDefaults(
  defineProps<{
    imageSvg?: string | null
    prompt?: string
    loading?: boolean
  }>(),
  {
    imageSvg: '',
    prompt: '',
    loading: false
  }
)

const emit = defineEmits<{
  refresh: []
}>()

const imageUrl = computed(() =>
  props.imageSvg ? captchaSvgDataUrl(props.imageSvg) : ''
)
</script>

<template>
  <div class="math-captcha">
    <div class="math-captcha__image">
      <img v-if="imageUrl" :src="imageUrl" :alt="prompt || '图形验证码'" />
      <span v-else>验证码加载中</span>
    </div>
    <AppButton
      text
      :icon="Refresh"
      :loading="loading"
      native-type="button"
      @click="emit('refresh')"
    >
      换一张
    </AppButton>
  </div>
</template>

<style scoped>
.math-captcha {
  display: flex;
  align-items: center;
  gap: 10px;
}

.math-captcha__image {
  display: grid;
  flex: 0 0 150px;
  height: 52px;
  place-items: center;
  overflow: hidden;
  border: 1px solid var(--app-border);
  border-radius: 8px;
  background: #f7fafc;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.math-captcha__image img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
</style>
