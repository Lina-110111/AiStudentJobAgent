<script setup lang="ts">
import { ArrowDown, UserFilled } from '@element-plus/icons-vue'
import { ElAvatar, ElDropdown, ElDropdownItem, ElDropdownMenu, ElIcon } from 'element-plus'

withDefaults(
  defineProps<{
    appName?: string
    userName?: string
    roleName?: string
  }>(),
  {
    appName: '大学生就业服务智能体',
    userName: '访客',
    roleName: '未登录'
  }
)

const emit = defineEmits<{
  profile: []
  logout: []
}>()
</script>

<template>
  <header class="app-header">
    <div>
      <strong class="app-header__name">{{ appName }}</strong>
      <span class="app-header__environment">基础工程</span>
    </div>

    <el-dropdown trigger="click" @command="(command: string) => emit(command as 'profile' | 'logout')">
      <button class="app-header__user" type="button">
        <el-avatar :size="32" :icon="UserFilled" />
        <span>
          <strong>{{ userName }}</strong>
          <small>{{ roleName }}</small>
        </span>
        <el-icon><ArrowDown /></el-icon>
      </button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item command="profile">个人资料</el-dropdown-item>
          <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
  </header>
</template>

<style scoped>
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 64px;
  padding: 0 24px;
  border-bottom: 1px solid var(--app-border);
  background: #fff;
}

.app-header__name {
  color: #182230;
  font-size: 16px;
}

.app-header__environment {
  margin-left: 10px;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.app-header__user {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 4px 6px;
  border: 0;
  background: transparent;
  cursor: pointer;
  color: #344054;
}

.app-header__user span {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.app-header__user small {
  margin-top: 2px;
  color: var(--app-text-secondary);
}
</style>
