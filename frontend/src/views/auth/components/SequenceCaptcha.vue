<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Refresh } from '@element-plus/icons-vue'

import AppButton from '@/components/common/AppButton.vue'
import type { CaptchaSequenceOption } from '@/types/auth'
import { captchaSvgDataUrl } from '@/views/auth/utils/captchaSvg'

const props = withDefaults(
  defineProps<{
    options: CaptchaSequenceOption[]
    prompt?: string
    loading?: boolean
  }>(),
  {
    prompt: '',
    loading: false
  }
)

const emit = defineEmits<{
  'update:answer': [answer: string]
  refresh: []
}>()

const selectedIds = ref<string[]>([])
const requiredCount = computed(() => Math.min(3, props.options.length))

const optionViews = computed(() =>
  props.options.map((option) => ({
    ...option,
    imageUrl: captchaSvgDataUrl(option.imageSvg)
  }))
)

watch(
  () => props.options,
  () => {
    selectedIds.value = []
    emit('update:answer', '')
  },
  { deep: true }
)

function selectOption(optionId: string) {
  if (
    selectedIds.value.includes(optionId) ||
    selectedIds.value.length >= requiredCount.value
  ) {
    return
  }
  selectedIds.value = [...selectedIds.value, optionId]
  emit('update:answer', selectedIds.value.join(','))
}

function resetSelection() {
  selectedIds.value = []
  emit('update:answer', '')
}
</script>

<template>
  <div class="sequence-captcha">
    <p class="sequence-captcha__prompt">{{ prompt }}</p>
    <div class="sequence-captcha__options">
      <button
        v-for="option in optionViews"
        :key="option.id"
        type="button"
        class="sequence-captcha__option"
        :class="{
          'sequence-captcha__option--selected': selectedIds.includes(option.id)
        }"
        :aria-label="option.accessibleName"
        :disabled="loading || selectedIds.length >= requiredCount"
        @click="selectOption(option.id)"
      >
        <img :src="option.imageUrl" :alt="option.accessibleName" />
        <span
          v-if="selectedIds.includes(option.id)"
          class="sequence-captcha__order"
        >
          {{ selectedIds.indexOf(option.id) + 1 }}
        </span>
      </button>
    </div>
    <div class="sequence-captcha__actions">
      <AppButton text native-type="button" @click="resetSelection">
        重选
      </AppButton>
      <AppButton
        text
        :icon="Refresh"
        :loading="loading"
        native-type="button"
        @click="emit('refresh')"
      >
        换一组
      </AppButton>
    </div>
  </div>
</template>

<style scoped>
.sequence-captcha {
  width: 100%;
}

.sequence-captcha__prompt {
  margin: 0 0 10px;
  color: #344054;
  font-size: 13px;
}

.sequence-captcha__options {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.sequence-captcha__option {
  position: relative;
  width: 64px;
  height: 64px;
  padding: 4px;
  border: 1px solid var(--app-border);
  border-radius: 9px;
  background: #fff;
  cursor: pointer;
}

.sequence-captcha__option:disabled {
  cursor: not-allowed;
  opacity: 0.65;
}

.sequence-captcha__option--selected {
  border-color: var(--app-primary);
  box-shadow: 0 0 0 2px rgba(31, 95, 153, 0.12);
  opacity: 1 !important;
}

.sequence-captcha__option img {
  width: 100%;
  height: 100%;
}

.sequence-captcha__order {
  position: absolute;
  top: -6px;
  right: -6px;
  display: grid;
  width: 20px;
  height: 20px;
  place-items: center;
  border-radius: 50%;
  background: var(--app-primary);
  color: #fff;
  font-size: 11px;
}

.sequence-captcha__actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 8px;
}
</style>
