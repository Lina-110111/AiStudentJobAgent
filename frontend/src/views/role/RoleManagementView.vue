<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElDescriptions,
  ElDescriptionsItem,
  ElDialog,
  ElDrawer,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
  ElTag,
  ElTree,
  ElMessage
} from 'element-plus'

import { permissionsApi } from '@/api/permissions'
import { rolesApi } from '@/api/roles'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import AppTable, {
  type AppTableColumn
} from '@/components/common/AppTable.vue'
import { useAuthStore } from '@/stores/auth'
import type { PermissionTreeNode } from '@/types/permission'
import type {
  PermissionType,
  RoleDetail,
  RoleListItem,
  RolePageQuery,
  RolePermissionItem,
  RolePermissions
} from '@/types/role'

const authStore = useAuthStore()
const activeTab = ref('roles')
const roles = ref<RoleListItem[]>([])
const loading = ref(false)
const total = ref(0)
const query = reactive<RolePageQuery>({
  page: 1,
  size: 10,
  keyword: '',
  status: undefined
})
const statusOptions = {
  1: { label: '启用', type: 'success' as const },
  0: { label: '停用', type: 'danger' as const }
}
const roleColumns: AppTableColumn[] = [
  { prop: 'roleId', label: 'ID', width: 80 },
  { prop: 'roleCode', label: '角色编码', minWidth: 150 },
  { prop: 'roleName', label: '角色名称', minWidth: 130 },
  { prop: 'description', label: '说明', minWidth: 220 },
  { prop: 'permissionCount', label: '权限数', width: 100 },
  { prop: 'userCount', label: '用户数', width: 100 },
  { prop: 'status', label: '状态', width: 90 }
]
const roleTableData = computed(
  () => roles.value as unknown as Record<string, unknown>[]
)

const detailVisible = ref(false)
const detailLoading = ref(false)
const roleDetail = ref<RoleDetail | null>(null)

const permissionVisible = ref(false)
const permissionLoading = ref(false)
const permissionSaving = ref(false)
const rolePermissions = ref<RolePermissions | null>(null)
const permissionTreeRef = ref<{
  setCheckedKeys: (keys: number[]) => void
  getCheckedKeys: (leafOnly?: boolean) => unknown[]
  getHalfCheckedKeys: () => unknown[]
} | null>(null)
const permissionTypes: PermissionType[] = [
  'MENU',
  'PAGE',
  'BUTTON',
  'API',
  'DATA'
]
const typeLabels: Record<PermissionType, string> = {
  MENU: '菜单权限',
  PAGE: '页面权限',
  BUTTON: '按钮权限',
  API: '接口权限',
  DATA: '数据权限'
}
const groupedPermissions = computed(() =>
  permissionTypes.map((type) => ({
    type,
    label: typeLabels[type],
    items: rolePermissions.value?.permissionsByType[type] ?? []
  }))
)

const treeType = ref<PermissionType | undefined>()
const permissionTree = ref<PermissionTreeNode[]>([])
const treeLoading = ref(false)

const canListRoles = computed(() => authStore.hasPermission('api.role.list'))
const canViewRolePermissions = computed(() =>
  authStore.hasPermission('api.role.permission.get')
)
const canViewPermissionTree = computed(() =>
  authStore.hasPermission('api.permission.tree')
)
const canUpdatePermissions = computed(() =>
  authStore.hasPermission('api.role.permission.update')
)

async function loadRoles() {
  loading.value = true
  try {
    const result = await rolesApi.page({
      ...query,
      keyword: query.keyword?.trim() || undefined
    })
    roles.value = result.records
    total.value = result.total
    query.page = result.page
    query.size = result.size
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  Object.assign(query, {
    page: 1,
    size: 10,
    keyword: '',
    status: undefined
  })
  void loadRoles()
}

async function openDetail(roleId: number) {
  detailVisible.value = true
  detailLoading.value = true
  roleDetail.value = null
  try {
    roleDetail.value = await rolesApi.detail(roleId)
  } finally {
    detailLoading.value = false
  }
}

async function openPermissions(roleCode: string) {
  permissionVisible.value = true
  permissionLoading.value = true
  rolePermissions.value = null
  try {
    rolePermissions.value = await rolesApi.permissions(roleCode)
    if (canUpdatePermissions.value) {
      permissionTree.value = await permissionsApi.tree(undefined)
      await nextTick()
      permissionTreeRef.value?.setCheckedKeys(
        rolePermissions.value.permissions.map((item) => item.permissionId)
      )
    }
  } finally {
    permissionLoading.value = false
  }
}

async function saveRolePermissions() {
  if (!rolePermissions.value || !permissionTreeRef.value) return
  const ids = [
    ...permissionTreeRef.value.getCheckedKeys(false),
    ...permissionTreeRef.value.getHalfCheckedKeys()
  ].map(Number)
  permissionSaving.value = true
  try {
    rolePermissions.value = await rolesApi.replacePermissions(
      rolePermissions.value.roleCode,
      [...new Set(ids)]
    )
    await nextTick()
    permissionTreeRef.value?.setCheckedKeys(
      rolePermissions.value.permissions.map((item) => item.permissionId)
    )
    ElMessage.success('角色权限已保存')
    await loadRoles()
  } finally {
    permissionSaving.value = false
  }
}

async function loadPermissionTree() {
  treeLoading.value = true
  try {
    permissionTree.value = await permissionsApi.tree(treeType.value)
  } finally {
    treeLoading.value = false
  }
}

function handleTabChange(name: string | number) {
  if (name === 'tree' && permissionTree.value.length === 0) {
    void loadPermissionTree()
  }
}

function permissionTypeTag(type: PermissionType): 'success' | 'warning' | 'info' | 'primary' | 'danger' {
  const mapping = {
    MENU: 'primary',
    PAGE: 'success',
    BUTTON: 'warning',
    API: 'info',
    DATA: 'danger'
  } as const
  return mapping[type]
}

onMounted(loadRoles)
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="角色与权限"
      :description="canUpdatePermissions
        ? '管理员可维护四种固定角色的菜单、页面、按钮、接口和数据权限；不能修改角色编码。'
        : '当前账号只可查看角色、角色权限和权限树。'"
    />
    <ElAlert
      :title="canUpdatePermissions ? '权限维护已启用' : '只读模式'"
      :description="canUpdatePermissions
        ? '保存后目标角色下一次请求即使用新权限；院系管理员必须保留角色管理和权限修改能力。'
        : '当前账号没有角色权限修改权限。'"
      :type="canUpdatePermissions ? 'warning' : 'info'"
      :closable="false"
      show-icon
      class="role-alert"
    />

    <ElTabs v-model="activeTab" @tab-change="handleTabChange">
      <ElTabPane v-if="canListRoles" label="角色列表" name="roles">
        <AppSearch :loading="loading" @search="loadRoles" @reset="resetQuery">
          <ElFormItem label="关键词">
            <ElInput
              v-model="query.keyword"
              clearable
              placeholder="角色编码或名称"
            />
          </ElFormItem>
          <ElFormItem label="状态">
            <ElSelect v-model="query.status" clearable style="width: 120px">
              <ElOption label="启用" :value="1" />
              <ElOption label="停用" :value="0" />
            </ElSelect>
          </ElFormItem>
        </AppSearch>

        <AppTable
          :columns="roleColumns"
          :data="roleTableData"
          :loading="loading"
          show-pagination
          :total="total"
          :page="query.page"
          :size="query.size"
          @page-change="(page, size) => { query.page = page; query.size = size; loadRoles() }"
        >
          <template #cell-description="{ value }">
            {{ value || '-' }}
          </template>
          <template #cell-status="{ value }">
            <AppStatusTag :status="String(value)" :options="statusOptions" />
          </template>
          <template #actions="{ row }">
            <div class="row-actions">
              <AppButton text type="primary" @click="openDetail(Number(row.roleId))">
                详情
              </AppButton>
              <AppButton
                v-if="canViewRolePermissions"
                text
                type="primary"
                @click="openPermissions(String(row.roleCode))"
              >
                权限
              </AppButton>
            </div>
          </template>
        </AppTable>
      </ElTabPane>

      <ElTabPane
        v-if="canViewPermissionTree"
        label="权限树"
        name="tree"
      >
        <div class="tree-toolbar">
          <ElSelect
            v-model="treeType"
            clearable
            placeholder="全部权限类型"
            style="width: 180px"
          >
            <ElOption
              v-for="type in permissionTypes"
              :key="type"
              :label="typeLabels[type]"
              :value="type"
            />
          </ElSelect>
          <AppButton type="primary" :loading="treeLoading" @click="loadPermissionTree">
            刷新权限树
          </AppButton>
        </div>

        <div v-loading="treeLoading" class="permission-tree-panel">
          <ElTree
            :data="permissionTree"
            node-key="id"
            default-expand-all
            :props="{ label: 'label', children: 'children' }"
          >
            <template #default="{ data }">
              <div class="tree-node">
                <span class="tree-node__label">{{ data.label }}</span>
                <code>{{ data.permissionCode }}</code>
                <ElTag
                  size="small"
                  :type="permissionTypeTag(data.permissionType)"
                >
                  {{ data.permissionType }}
                </ElTag>
                <ElTag v-if="data.status === 0" size="small" type="info">
                  停用
                </ElTag>
                <ElTag
                  v-if="data.parentMissing"
                  size="small"
                  type="warning"
                >
                  父节点缺失
                </ElTag>
                <ElTag
                  v-if="data.cycleDetected"
                  size="small"
                  type="danger"
                >
                  循环已断开
                </ElTag>
              </div>
            </template>
          </ElTree>
        </div>
      </ElTabPane>
    </ElTabs>

    <ElDrawer v-model="detailVisible" title="角色详情" size="480px">
      <div v-loading="detailLoading">
        <ElDescriptions v-if="roleDetail" :column="1" border>
          <ElDescriptionsItem label="角色 ID">{{ roleDetail.roleId }}</ElDescriptionsItem>
          <ElDescriptionsItem label="角色编码">{{ roleDetail.roleCode }}</ElDescriptionsItem>
          <ElDescriptionsItem label="角色名称">{{ roleDetail.roleName }}</ElDescriptionsItem>
          <ElDescriptionsItem label="说明">{{ roleDetail.description || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="权限数量">{{ roleDetail.permissionCount }}</ElDescriptionsItem>
          <ElDescriptionsItem label="用户数量">{{ roleDetail.userCount }}</ElDescriptionsItem>
          <ElDescriptionsItem label="状态">
            <AppStatusTag :status="String(roleDetail.status)" :options="statusOptions" />
          </ElDescriptionsItem>
        </ElDescriptions>
      </div>
    </ElDrawer>

    <ElDialog
      v-model="permissionVisible"
      title="角色权限"
      width="820px"
      destroy-on-close
    >
      <div v-loading="permissionLoading">
        <template v-if="rolePermissions">
          <div class="permission-heading">
            <strong>{{ rolePermissions.roleName }}</strong>
            <code>{{ rolePermissions.roleCode }}</code>
            <span>共 {{ rolePermissions.permissions.length }} 项权限</span>
          </div>
          <template v-if="canUpdatePermissions">
            <ElAlert
              title="勾选权限并保存"
              description="父级菜单和页面会随子权限自动计入；取消勾选后保存即撤销对应权限。"
              type="info"
              :closable="false"
              show-icon
              class="permission-edit-tip"
            />
            <div class="permission-tree-panel permission-edit-tree">
              <ElTree
                ref="permissionTreeRef"
                :data="permissionTree"
                node-key="id"
                show-checkbox
                default-expand-all
                :props="{ label: 'label', children: 'children' }"
              >
                <template #default="{ data }">
                  <div class="tree-node">
                    <span class="tree-node__label">{{ data.label }}</span>
                    <code>{{ data.permissionCode }}</code>
                    <ElTag size="small" :type="permissionTypeTag(data.permissionType)">
                      {{ data.permissionType }}
                    </ElTag>
                    <ElTag v-if="data.status === 0" size="small" type="info">停用</ElTag>
                  </div>
                </template>
              </ElTree>
            </div>
            <div class="permission-actions">
              <AppButton @click="permissionVisible = false">取消</AppButton>
              <AppButton
                type="primary"
                :loading="permissionSaving"
                @click="saveRolePermissions"
              >
                保存权限
              </AppButton>
            </div>
          </template>
          <ElTabs v-else>
            <ElTabPane
              v-for="group in groupedPermissions"
              :key="group.type"
              :label="`${group.label} (${group.items.length})`"
            >
              <ElTable :data="group.items" stripe>
                <ElTableColumn prop="permissionCode" label="权限编码" min-width="190" />
                <ElTableColumn prop="permissionName" label="权限名称" min-width="150" />
                <ElTableColumn label="类型" width="90">
                  <template #default="{ row }">
                    <ElTag
                      size="small"
                      :type="permissionTypeTag(row.permissionType)"
                    >
                      {{ row.permissionType }}
                    </ElTag>
                  </template>
                </ElTableColumn>
                <ElTableColumn prop="resourcePath" label="资源路径" min-width="190">
                  <template #default="{ row }">{{ row.resourcePath || '-' }}</template>
                </ElTableColumn>
                <ElTableColumn prop="httpMethod" label="方法" width="80">
                  <template #default="{ row }">{{ row.httpMethod || '-' }}</template>
                </ElTableColumn>
                <ElTableColumn prop="sortNo" label="排序" width="70" />
                <ElTableColumn label="状态" width="80">
                  <template #default="{ row }">
                    <ElTag :type="row.status === 1 ? 'success' : 'info'" size="small">
                      {{ row.status === 1 ? '启用' : '停用' }}
                    </ElTag>
                  </template>
                </ElTableColumn>
              </ElTable>
            </ElTabPane>
          </ElTabs>
        </template>
      </div>
    </ElDialog>
  </div>
</template>

<style scoped>
.role-alert {
  margin-bottom: 18px;
}

.row-actions {
  display: flex;
  justify-content: center;
  gap: 4px;
}

.tree-toolbar {
  display: flex;
  gap: 10px;
  margin-bottom: 14px;
}

.permission-tree-panel {
  min-height: 280px;
  padding: 18px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.permission-edit-tip {
  margin-bottom: 12px;
}

.permission-edit-tree {
  max-height: 460px;
  overflow: auto;
}

.permission-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 14px;
}

.tree-node {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-height: 28px;
}

.tree-node__label {
  color: #344054;
}

.tree-node code,
.permission-heading code {
  color: #176b87;
  font-size: 12px;
}

.permission-heading {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}

.permission-heading span {
  margin-left: auto;
  color: var(--app-text-secondary);
  font-size: 13px;
}
</style>
