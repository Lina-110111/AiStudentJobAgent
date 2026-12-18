<script setup lang="ts">
import { computed, type Component } from 'vue'
import { Expand, Fold } from '@element-plus/icons-vue'
import { ElIcon, ElMenu, ElMenuItem, ElSubMenu } from 'element-plus'

import AppButton from '@/components/common/AppButton.vue'

export interface AppMenuItem {
  index: string
  label: string
  icon?: Component
  roles?: string[]
  children?: AppMenuItem[]
}

const props = withDefaults(
  defineProps<{
    menus: AppMenuItem[]
    activeIndex: string
    currentRole?: string
    collapsed?: boolean
  }>(),
  {
    currentRole: '',
    collapsed: false
  }
)

const emit = defineEmits<{
  navigate: [index: string]
  'update:collapsed': [value: boolean]
}>()

const visibleMenus = computed(() =>
  props.menus.filter(
    (item) =>
      !item.roles?.length ||
      (Boolean(props.currentRole) && item.roles.includes(props.currentRole))
  )
)
</script>

<template>
  <aside class="app-sidebar" :class="{ 'app-sidebar--collapsed': collapsed }">
    <div class="app-sidebar__brand">
      <div class="app-sidebar__mark">AI</div>
      <div v-show="!collapsed" class="app-sidebar__brand-text">
        <strong>AiStudentJobAgent</strong>
        <span>就业服务智能体</span>
      </div>
    </div>

    <el-menu
      :default-active="activeIndex"
      :collapse="collapsed"
      :collapse-transition="false"
      background-color="transparent"
      text-color="#dbe7f3"
      active-text-color="#ffffff"
      @select="(index: string) => emit('navigate', index)"
    >
      <template v-for="item in visibleMenus" :key="item.index">
        <el-sub-menu v-if="item.children?.length" :index="item.index">
          <template #title>
            <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </template>
          <el-menu-item
            v-for="child in item.children"
            :key="child.index"
            :index="child.index"
          >
            <el-icon v-if="child.icon"><component :is="child.icon" /></el-icon>
            <template #title>{{ child.label }}</template>
          </el-menu-item>
        </el-sub-menu>
        <el-menu-item v-else :index="item.index">
          <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
          <template #title>{{ item.label }}</template>
        </el-menu-item>
      </template>
    </el-menu>

    <div class="app-sidebar__footer">
      <AppButton
        text
        :icon="collapsed ? Expand : Fold"
        class="app-sidebar__toggle"
        @click="emit('update:collapsed', !collapsed)"
      >
        <span v-if="!collapsed">收起导航</span>
      </AppButton>
    </div>
  </aside>
</template>

<style scoped>
.app-sidebar {
  display: flex;
  flex-direction: column;
  width: 232px;
  min-height: 100vh;
  padding: 20px 12px;
  background: #193a5b;
  transition: width 0.2s ease;
}

.app-sidebar--collapsed {
  width: 76px;
}

.app-sidebar__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 44px;
  padding: 0 8px 20px;
  color: #fff;
}

.app-sidebar__mark {
  display: grid;
  flex: 0 0 38px;
  width: 38px;
  height: 38px;
  place-items: center;
  border: 1px solid rgba(255, 255, 255, 0.28);
  border-radius: 9px;
  font-weight: 700;
}

.app-sidebar__brand-text {
  overflow: hidden;
  white-space: nowrap;
}

.app-sidebar__brand-text strong,
.app-sidebar__brand-text span {
  display: block;
}

.app-sidebar__brand-text strong {
  font-size: 14px;
}

.app-sidebar__brand-text span {
  margin-top: 3px;
  color: #b8ccdf;
  font-size: 11px;
}

.app-sidebar :deep(.el-menu) {
  border-right: 0;
}

.app-sidebar :deep(.el-menu-item) {
  margin: 4px 0;
  border-radius: 7px;
}

.app-sidebar :deep(.el-menu-item.is-active) {
  background: rgba(255, 255, 255, 0.16);
}

.app-sidebar__footer {
  margin-top: auto;
  padding: 12px 6px 0;
}

.app-sidebar__toggle {
  width: 100%;
  color: #dbe7f3;
}
</style>
