<template>
  <div class="page-container">
    <div class="page-title">
      <span class="title-text">用户管理<span class="title-desc">系统账号、角色与状态管理</span></span>
      <el-button v-if="canAdd" type="primary" :icon="Plus" @click="openCreate">新增用户</el-button>
    </div>

    <!-- 查询条件 -->
    <div class="filter-bar">
      <el-input
        v-model="query.keyword"
        placeholder="账号 / 姓名 / 手机号"
        :prefix-icon="Search"
        clearable
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      />
      <el-select v-model="query.roleId" placeholder="全部角色" clearable @change="handleSearch">
        <el-option v-for="role in roles" :key="role.id" :label="role.roleName" :value="role.id" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable @change="handleSearch">
        <el-option label="启用" :value="1" />
        <el-option label="禁用" :value="0" />
      </el-select>
      <div class="filter-actions">
        <el-button @click="handleReset">重置</el-button>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      </div>
    </div>

    <!-- 列表 -->
    <div class="table-card">
      <div class="table-toolbar">
        <div class="toolbar-left">
          <span class="text-secondary">共 {{ total }} 个账号</span>
        </div>
        <div class="toolbar-right">
          <el-button :icon="Refresh" circle @click="load" />
        </div>
      </div>

      <el-table :data="list" v-loading="loading" row-key="id" stripe>
        <el-table-column label="账号 / 姓名" min-width="180">
          <template #default="{ row }">
            <div class="user-cell">
              <span class="mini-avatar">{{ (row.realName || row.username || 'U').slice(0, 1) }}</span>
              <div class="user-cell-text">
                <div class="u-name">{{ row.realName }}</div>
                <div class="u-account mono">{{ row.username }}</div>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="角色" min-width="150">
          <template #default="{ row }">
            <el-tag
              v-for="role in row.roles"
              :key="role.id"
              size="small"
              :type="roleTagType(role.roleCode)"
              class="role-tag"
            >
              {{ role.roleName }}
            </el-tag>
            <span v-if="!row.roles || !row.roles.length" class="text-secondary">未分配</span>
          </template>
        </el-table-column>

        <el-table-column prop="deptName" label="所属部门" min-width="110">
          <template #default="{ row }">{{ row.deptName || '—' }}</template>
        </el-table-column>

        <el-table-column label="联系方式" min-width="180">
          <template #default="{ row }">
            <div class="contact mono">{{ row.phone || '—' }}</div>
            <div class="contact-sub">{{ row.email || '' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              :loading="statusLoading === row.id"
              :disabled="!canStatus || row.id === 1"
              @change="() => toggleStatus(row)"
            />
          </template>
        </el-table-column>

        <el-table-column label="最后登录" min-width="160">
          <template #default="{ row }">
            <div class="contact">{{ row.lastLoginTime || '从未登录' }}</div>
            <div class="contact-sub mono">{{ row.lastLoginIp || '' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="268" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canEdit" link type="primary" @click="openRole(row)">分配角色</el-button>
            <el-button v-if="canReset && row.id !== 1" link type="warning" @click="handleResetPwd(row)">重置密码</el-button>
            <el-button
              v-if="canDelete && row.id !== 1"
              link
              type="danger"
              @click="handleDelete(row)"
            >删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="load"
          @size-change="handleSearch"
        />
      </div>
    </div>

    <!-- 新增 / 编辑 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑用户' : '新增用户'"
      width="560px"
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="92px">
        <el-form-item label="登录账号" prop="username">
          <el-input v-model="form.username" :disabled="isEdit" placeholder="字母开头，3-20 位" />
        </el-form-item>
        <el-form-item v-if="!isEdit" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="不填则默认 123456" />
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName">
          <el-input v-model="form.realName" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="所属角色" prop="roleIds">
          <el-select v-model="form.roleIds" multiple placeholder="请选择角色" style="width: 100%">
            <el-option v-for="role in roles" :key="role.id" :label="role.roleName" :value="role.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属部门" prop="deptName">
          <el-input v-model="form.deptName" placeholder="如：运维组" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="11 位手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="如：name@park.com" />
        </el-form-item>
        <el-form-item label="账号状态">
          <el-radio-group v-model="form.status" :disabled="isEdit && form.id === 1">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="120" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配角色 -->
    <el-dialog v-model="roleDialogVisible" title="分配角色" width="420px">
      <div class="role-dialog-tip">
        为账号 <span class="mono">{{ roleTarget?.username }}</span> 分配角色，保存后该账号需要重新登录。
      </div>
      <el-select v-model="roleForm.roleIds" multiple placeholder="请选择角色" style="width: 100%">
        <el-option v-for="role in roles" :key="role.id" :label="role.roleName" :value="role.id" />
      </el-select>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="roleSaving" @click="submitRoles">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import {
  pageUsers,
  createUser,
  updateUser,
  updateUserStatus,
  assignRoles,
  resetUserPassword,
  deleteUser,
  roleOptions
} from '@/api/user'

const userStore = useUserStore()

const canAdd = computed(() => userStore.hasPermission('system:user:add'))
const canEdit = computed(() => userStore.hasPermission('system:user:edit'))
const canDelete = computed(() => userStore.hasPermission('system:user:delete'))
const canStatus = computed(() => userStore.hasPermission('system:user:status'))
const canReset = computed(() => userStore.hasPermission('system:user:reset'))

const list = ref([])
const total = ref(0)
const loading = ref(false)
const statusLoading = ref(null)
const roles = ref([])

const query = reactive({ page: 1, size: 10, keyword: '', roleId: null, status: null })

function roleTagType(code) {
  return { ADMIN: 'danger', MANAGER: 'warning', ENGINEER: 'success', USER: 'info' }[code] || 'info'
}

async function load() {
  loading.value = true
  try {
    const res = await pageUsers({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      roleId: query.roleId || undefined,
      status: query.status ?? undefined
    })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } catch (e) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  load()
}

function handleReset() {
  query.keyword = ''
  query.roleId = null
  query.status = null
  handleSearch()
}

/* ---------------- 新增 / 编辑 ---------------- */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const isEdit = computed(() => !!form.id)

const defaultForm = () => ({
  id: null,
  username: '',
  password: '',
  realName: '',
  phone: '',
  email: '',
  deptName: '',
  status: 1,
  remark: '',
  roleIds: []
})

const form = reactive(defaultForm())

const formRules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9_]{2,19}$/,
      message: '账号需以字母开头，3-20 位字母、数字或下划线',
      trigger: 'blur'
    }
  ],
  password: [{ min: 6, max: 20, message: '密码长度需为 6-20 位', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  roleIds: [{ required: true, type: 'array', min: 1, message: '请至少选择一个角色', trigger: 'change' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

function openCreate() {
  Object.assign(form, defaultForm())
  roles.value.length === 1 && (form.roleIds = [roles.value[0].id])
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    username: row.username,
    password: '',
    realName: row.realName,
    phone: row.phone || '',
    email: row.email || '',
    deptName: row.deptName || '',
    status: row.status,
    remark: row.remark || '',
    roleIds: (row.roles || []).map((r) => r.id)
  })
  dialogVisible.value = true
}

function handleDialogClosed() {
  formRef.value?.clearValidate()
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      if (isEdit.value) {
        await updateUser(form.id, {
          realName: form.realName,
          phone: form.phone,
          email: form.email,
          deptName: form.deptName,
          status: form.status,
          remark: form.remark,
          roleIds: form.roleIds
        })
        ElMessage.success('保存成功')
      } else {
        await createUser({
          username: form.username,
          password: form.password || undefined,
          realName: form.realName,
          phone: form.phone,
          email: form.email,
          deptName: form.deptName,
          status: form.status,
          remark: form.remark,
          roleIds: form.roleIds
        })
        ElMessage.success('新增成功，初始密码为 123456')
      }
      dialogVisible.value = false
      load()
    } finally {
      saving.value = false
    }
  })
}

/* ---------------- 状态 ---------------- */
async function toggleStatus(row) {
  const next = row.status === 1 ? 0 : 1
  const action = next === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(`确定要${action}账号「${row.username}」吗？`, '提示', {
      type: 'warning',
      confirmButtonText: action,
      cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }
  statusLoading.value = row.id
  try {
    await updateUserStatus(row.id, next)
    ElMessage.success(`已${action}`)
    load()
  } finally {
    statusLoading.value = null
  }
}

/* ---------------- 重置密码 ---------------- */
async function handleResetPwd(row) {
  try {
    await ElMessageBox.confirm(
      `将账号「${row.username}」的密码重置为 123456？重置后该账号需使用新密码登录。`,
      '重置密码',
      { type: 'warning', confirmButtonText: '确定重置' }
    )
  } catch (e) {
    return
  }
  await resetUserPassword(row.id)
  ElMessage.success('密码已重置为 123456')
}

/* ---------------- 分配角色 ---------------- */
const roleDialogVisible = ref(false)
const roleSaving = ref(false)
const roleTarget = ref(null)
const roleForm = reactive({ roleIds: [] })

function openRole(row) {
  roleTarget.value = row
  roleForm.roleIds = (row.roles || []).map((r) => r.id)
  roleDialogVisible.value = true
}

async function submitRoles() {
  if (!roleForm.roleIds.length) {
    ElMessage.warning('请至少选择一个角色')
    return
  }
  roleSaving.value = true
  try {
    await assignRoles(roleTarget.value.id, roleForm.roleIds)
    ElMessage.success('角色分配成功')
    roleDialogVisible.value = false
    load()
  } finally {
    roleSaving.value = false
  }
}

/* ---------------- 删除 ---------------- */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `删除后账号「${row.username}」将无法登录，历史操作记录仍会保留。确定删除？`,
      '删除用户',
      { type: 'error', confirmButtonText: '确定删除' }
    )
  } catch (e) {
    return
  }
  await deleteUser(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(async () => {
  try {
    const res = await roleOptions()
    roles.value = res.data || []
  } catch (e) {
    roles.value = []
  }
  load()
})
</script>

<style scoped lang="scss">
.user-cell {
  display: flex;
  align-items: center;
  gap: 9px;
}

.mini-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  flex: none;
  background: linear-gradient(135deg, #e8f0ff, #d3e2ff);
  color: #1e6fff;
  font-size: 13px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.user-cell-text {
  line-height: 1.3;
}

.u-name {
  font-size: 13.5px;
  font-weight: 500;
  color: var(--park-text);
}

.u-account {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
}

.role-tag {
  margin-right: 4px;
}

.contact {
  font-size: 12.5px;
  color: #2b3a52;
  line-height: 1.5;
}

.contact-sub {
  font-size: 11.5px;
  color: var(--park-text-placeholder);
  line-height: 1.5;
}

.role-dialog-tip {
  font-size: 13px;
  color: var(--park-text-secondary);
  margin-bottom: 14px;
  line-height: 1.6;
}
</style>
