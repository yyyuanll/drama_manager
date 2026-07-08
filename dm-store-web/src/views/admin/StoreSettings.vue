<template>
  <div class="store-settings">
    <el-card>
      <template #header>
        <span>门店信息设置</span>
      </template>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="100px"
        style="max-width: 600px"
        v-loading="loading"
      >
        <el-form-item label="门店名称" prop="storeName">
          <el-input v-model="form.storeName" placeholder="请输入门店名称" />
        </el-form-item>
        <el-form-item label="门店地址" prop="address">
          <el-input v-model="form.address" placeholder="请输入门店地址" />
        </el-form-item>
        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="form.contactPhone" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="营业时间" prop="businessHours">
          <el-input v-model="form.businessHours" placeholder="例如：10:00-22:00" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSubmit" :loading="submitting">保存设置</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getStoreInfo, updateStoreInfo } from '@/api/admin'

const formRef = ref(null)
const loading = ref(false)
const submitting = ref(false)

const form = reactive({
  storeName: '',
  address: '',
  contactPhone: '',
  businessHours: '',
})

const rules = {
  storeName: [{ required: true, message: '请输入门店名称', trigger: 'blur' }],
  address: [{ required: true, message: '请输入门店地址', trigger: 'blur' }],
  contactPhone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
  ],
  businessHours: [{ required: true, message: '请输入营业时间', trigger: 'blur' }],
}

async function fetchStoreInfo() {
  loading.value = true
  try {
    const data = await getStoreInfo()
    if (data) {
      form.storeName = data.storeName || ''
      form.address = data.address || ''
      form.contactPhone = data.contactPhone || ''
      form.businessHours = data.businessHours || ''
    }
  } catch {
    // error handled in interceptor
  } finally {
    loading.value = false
  }
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await updateStoreInfo({ ...form })
    ElMessage.success('保存成功')
    fetchStoreInfo()
  } catch {
    // error handled in interceptor
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  fetchStoreInfo()
})
</script>

<style scoped>
.store-settings {
  max-width: 800px;
}
</style>
