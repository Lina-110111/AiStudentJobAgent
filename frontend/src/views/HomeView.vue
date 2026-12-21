<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Connection, Refresh } from '@element-plus/icons-vue'
import {
  ElCard,
  ElDescriptions,
  ElDescriptionsItem,
  ElIcon,
  ElMessage
} from 'element-plus'

import { healthApi } from '@/api/health'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import type { HealthData } from '@/types/api'
import type { MenuNode } from '@/types/auth'

const router = useRouter()
const authStore = useAuthStore()

const loading = ref(false)
const health = ref<HealthData | null>(null)
const healthError = ref('')

const statusOptions = {
  UP: { label: '后端运行正常', type: 'success' as const },
  DOWN: { label: '后端不可用', type: 'danger' as const },
  UNKNOWN: { label: '尚未检查', type: 'info' as const }
}

const status = computed(() => health.value?.status ?? (healthError.value ? 'DOWN' : 'UNKNOWN'))

const roleLabels: Record<string, string> = {
  STUDENT: '学生',
  COUNSELOR: '辅导员',
  HR: '企业 HR',
  COLLEGE_ADMIN: '院系管理员'
}

const displayName = computed(
  () => authStore.user?.realName || authStore.user?.username || '用户'
)

const roleLabel = computed(
  () => authStore.roles.map((role) => roleLabels[role] ?? role).join(' / ') || '未登录'
)

const today = new Date().toLocaleDateString('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long'
})

const entryDescriptions: Record<string, string> = {
  'page.job.list': '浏览在招岗位并投递简历',
  'page.job.management': '发布与维护招聘岗位',
  'page.job.applications': '跟进岗位申请进度',
  'page.job.recommend': '查看个性化岗位推荐',
  'page.resume.list': '管理简历与版本',
  'page.internship.my': '提交并跟踪实习申请',
  'page.internship.approval': '审批学生实习申请',
  'page.interview.create': '开始模拟面试',
  'page.interview.history': '查看面试记录与报告',
  'page.policy.list': '浏览就业政策',
  'page.policy.qa': '基于知识库的政策问答',
  'page.search': '全文检索岗位与政策',
  'page.notification.center': '查看系统通知',
  'page.dashboard.employment': '查看就业数据看板',
  'page.dashboard.personal': '查看个人就业数据',
  'page.dashboard.screen': '查看实时数据大屏',
  'page.user.management': '管理用户与数据范围',
  'page.role.management': '配置角色与权限',
  'page.system.dictionary': '维护数据字典',
  'page.user.profile': '维护个人资料'
}

interface QuickEntry {
  path: string
  label: string
  code: string
  description: string
}

const quickEntries = computed<QuickEntry[]>(() => {
  const entries: QuickEntry[] = []
  const collect = (node: MenuNode) => {
    // 详情类页面带路径参数（如 /internship/:id），不能作为可直达的功能入口
    if (!node.path || node.path === '/' || node.path.includes(':')) {
      return
    }
    entries.push({
      path: node.path,
      label: node.label,
      code: node.code,
      description: entryDescriptions[node.code] ?? '进入该功能模块'
    })
  }
  for (const node of authStore.menus) {
    if (node.children?.length) {
      node.children.forEach(collect)
    } else {
      collect(node)
    }
  }
  return entries.slice(0, 9)
})

function openEntry(path: string) {
  if (path !== router.currentRoute.value.path) {
    void router.push(path)
  }
}

async function checkBackend() {
  loading.value = true
  healthError.value = ''
  try {
    health.value = await healthApi.check()
    ElMessage.success('系统运行正常')
  } catch (error) {
    health.value = null
    healthError.value = error instanceof Error ? error.message : '后端连接失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      :title="`欢迎回来，${displayName}`"
      :description="`${roleLabel} · ${today}`"
    >
      <template #actions>
        <AppButton type="primary" :icon="Refresh" :loading="loading" @click="checkBackend">
          刷新系统状态
        </AppButton>
      </template>
    </AppPageHeader>

    <section class="entry-section">
      <h2 class="section-title">功能入口</h2>
      <div class="entry-grid">
        <button
          v-for="entry in quickEntries"
          :key="entry.path"
          type="button"
          class="entry-card"
          @click="openEntry(entry.path)"
        >
          <span class="entry-card__label">{{ entry.label }}</span>
          <span class="entry-card__description">{{ entry.description }}</span>
          <el-icon class="entry-card__arrow"><ArrowRight /></el-icon>
        </button>
      </div>
      <p v-if="quickEntries.length === 0" class="entry-empty">
        当前账号暂无可访问的功能模块，请联系管理员配置权限。
      </p>
    </section>

    <div class="status-grid">
      <el-card shadow="never" class="section-card">
        <template #header>
          <div class="card-heading">
            <span>系统运行状态</span>
            <AppStatusTag :status="status" :options="statusOptions" />
          </div>
        </template>

        <el-descriptions v-if="health" :column="1" border>
          <el-descriptions-item label="服务">{{ health.service }}</el-descriptions-item>
          <el-descriptions-item label="版本">{{ health.version }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ health.status }}</el-descriptions-item>
          <el-descriptions-item label="响应时间">{{ health.time }}</el-descriptions-item>
        </el-descriptions>

        <div v-else class="empty-state">
          <el-icon :size="32"><Connection /></el-icon>
          <p>{{ healthError || '点击“刷新系统状态”检查后端服务可用性。' }}</p>
        </div>
      </el-card>

      <el-card shadow="never" class="section-card">
        <template #header>
          <div class="card-heading"><span>技术架构</span></div>
        </template>
        <div class="tech-list">
          <span>Vue 3 + TypeScript</span>
          <span>Element Plus + ECharts</span>
          <span>Spring Boot 3.5.x</span>
          <span>Spring Security + JWT</span>
          <span>MyBatis-Plus + MySQL 8</span>
          <span>Redis + Elasticsearch + Kafka</span>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.entry-section {
  margin-bottom: 20px;
}

.section-title {
  margin: 0 0 12px;
  color: #182230;
  font-size: 15px;
  font-weight: 600;
}

.entry-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 14px;
}

.entry-card {
  display: grid;
  gap: 6px;
  padding: 16px 18px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
  color: #344054;
  cursor: pointer;
  text-align: left;
  transition: border-color 0.2s, box-shadow 0.2s, transform 0.2s;
}

.entry-card:hover {
  border-color: var(--app-primary);
  box-shadow: 0 6px 18px rgb(47 110 165 / 12%);
  transform: translateY(-2px);
}

.entry-card__label {
  color: #182230;
  font-size: 15px;
  font-weight: 600;
}

.entry-card__description {
  color: var(--app-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.entry-card__arrow {
  justify-self: end;
  color: var(--app-primary);
}

.entry-empty {
  margin: 0;
  color: var(--app-text-secondary);
}

.status-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(280px, 0.7fr);
  gap: 18px;
}

.card-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.empty-state {
  display: grid;
  min-height: 190px;
  place-items: center;
  align-content: center;
  color: var(--app-text-secondary);
  text-align: center;
}

.empty-state p {
  max-width: 360px;
  line-height: 1.7;
}

.tech-list {
  display: grid;
  gap: 10px;
}

.tech-list span {
  padding: 10px 12px;
  border-left: 3px solid var(--app-primary);
  background: var(--app-primary-soft);
  color: #344054;
  font-size: 14px;
}
</style>
