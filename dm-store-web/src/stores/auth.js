import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login as loginApi } from '@/api/auth'
import { setToken, removeToken, getToken } from '@/utils/auth'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(getToken() || '')
  const userId = ref(null)
  const username = ref('')
  const realName = ref('')
  const role = ref(null)

  const isLoggedIn = computed(() => !!token.value)

  async function login(credentials) {
    const res = await loginApi(credentials)
    token.value = res.token
    userId.value = res.userId
    username.value = res.username
    realName.value = res.realName
    role.value = res.role
    setToken(res.token)
  }

  function logout() {
    token.value = ''
    userId.value = null
    username.value = ''
    realName.value = ''
    role.value = null
    removeToken()
  }

  return { token, userId, username, realName, role, isLoggedIn, login, logout }
})
