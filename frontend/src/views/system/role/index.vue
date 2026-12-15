<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">角色权限<span class="title-desc">角色档案与菜单/按钮权限分配</span></span>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增角色</el-button>
    </div>

    <div class="table-card">
      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="text-secondary">共 {{ list.length }} 个角色</span>
        </div>
        <div class="toolbar-right">
          <el-button :icon="Refresh" circle @click="load" />
        </div>
      </div>

      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column label="角色" min-width="200">
          <template #default="{ row }">
            <div class="role-name">
              {{ row.roleName }}
              <el-tag v-if="isBuiltIn(row)" size="small" type="warning" effect="plain">内置</el-tag>
            </div>
            <div class="role-code mono">{{ row.roleCode }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" min-width="260" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '—' }}</template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="70" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-tooltip :disabled="!isBuiltIn(row)" content="内置角色权限不允许修改" placement="top">
              <el-button link type="primary" :disabled="isBuiltIn(row)" @click="openPerm(row)">分配权限</el-button>
            </el-tooltip>
            <el-button v-if="!isBuiltIn(row)" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新增 / 编辑角色 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑角色' : '新增角色'" width="460px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="角色编码" required>
          <el-input v-model="form.roleCode" :disabled="isBuiltIn(form)" placeholder="如 AUDITOR" maxlength="32" />
        </el-form-item>
        <el-form-item label="角色名称" required>
          <el-input v-model="form.roleName" :disabled="isBuiltIn(form)" placeholder="如 审计员" maxlength="32" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="职责说明" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="1" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配权限 -->
    <el-dialog v-model="permVisible" :title="`分配权限 · ${permRole?.roleName || ''}`" width="480px">
      <div class="perm-tip">勾选菜单与按钮权限，保存后立即生效（用户重新登录后刷新）</div>
      <div class="perm-tree-box" v-loading="permLoading">
        <el-tree
          ref="treeRef"
          :data="permTree"
          show-checkbox
          node-key="id"
          :props="{ label: 'permName', children: 'children' }"
          default-expand-all
          :default-checked-keys="checkedIds"
        />
      </div>
      <template #footer>
        <el-button @click="permVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePerms">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import {
  assignRolePermissions, createRole, deleteRole, listAllPermissions,
  listRoles, rolePermissionIds, updateRole
} from '@/api/system'

const BUILT_IN_MAX_ID = 4

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const editVisible = ref(false)
const permVisible = ref(false)
const permLoading = ref(false)
const permRole = ref(null)
const permTree = ref([])
const checkedIds = ref([])
const treeRef = ref(null)
const form = ref({ id: null, roleCode: '', roleName: '', description: '', sort: 99, status: 1 })

const isBuiltIn = computed(() => (row) => row?.id <= BUILT_IN_MAX_ID)

async function load() {
  loading.value = true
  try {
    const res = await listRoles()
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.value = { id: null, roleCode: '', roleName: '', description: '', sort: 99, status: 1 }
  editVisible.value = true
}

function openEdit(row) {
  form.value = { ...row }
  editVisible.value = true
}

async function save() {
  if (!form.value.roleCode || !form.value.roleName) {
    ElMessage.warning('角色编码与名称不能为空')
    return
  }
  saving.value = true
  try {
    if (form.value.id) {
      await updateRole(form.value.id, form.value)
      ElMessage.success('保存成功')
    } else {
      await createRole(form.value)
      ElMessage.success('新增成功')
    }
    editVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

function buildTree(nodes, parentId = 0) {
  return nodes
    .filter((n) => (n.parentId ?? 0) === parentId)
    .map((n) => {
      const children = buildTree(nodes, n.id)
      return { ...n, children: children.length ? children : undefined }
    })
}

async function openPerm(row) {
  permRole.value = row
  permVisible.value = true
  permLoading.value = true
  try {
    const [permRes, idsRes] = await Promise.all([listAllPermissions(), rolePermissionIds(row.id)])
    permTree.value = buildTree(permRes.data || [])
    checkedIds.value = idsRes.data || []
  } finally {
    permLoading.value = false
  }
}

async function savePerms() {
  // 半选的父节点也要提交，保证菜单路径完整
  const keys = [
    ...(treeRef.value?.getCheckedKeys() || []),
    ...(treeRef.value?.getHalfCheckedKeys() || [])
  ]
  saving.value = true
  try {
    await assignRolePermissions(permRole.value.id, keys)
    ElMessage.success('权限已保存')
    permVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除角色「${row.roleName}」？该操作不可恢复`, '删除确认', { type: 'warning' })
  await deleteRole(row.id)
  ElMessage.success('删除成功')
  await load()
}

onMounted(load)
</script>

<style scoped>
.role-name { font-size: 13px; font-weight: 600; color: #243342; display: flex; align-items: center; gap: 6px; }
.role-code { font-size: 11px; color: #7d8ea3; margin-top: 2px; }
.mono { font-family: 'JetBrains Mono', Consolas, monospace; }
.text-secondary { color: #9aa9bb; font-size: 12px; }
.perm-tip { font-size: 12px; color: #8b9bb0; margin-bottom: 10px; }
.perm-tree-box { max-height: 420px; overflow: auto; border: 1px solid var(--park-border, #e4e9f0); border-radius: 6px; padding: 8px; }
</style>
