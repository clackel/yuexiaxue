import { computed, ref } from 'vue'
import { toast } from '../components/ui/toast'
import request, { apiData } from '../utils/request'
import { normalizeUserMedia } from '../utils/media'

const token = ref(localStorage.getItem('token') || '')
const userInfo = ref(normalizeUserMedia(parseStoredUser()))
const isAdmin = computed(() => Boolean(token.value && userInfo.value?.admin))
const showAuthDialog = ref(false)
const isLoginMode = ref(true)
const authForm = ref({ username: '', password: '', nickname: '', inviteCode: '' })
const authLoading = ref(false)
const authRedirect = ref('')

function parseStoredUser() {
  try {
    return JSON.parse(localStorage.getItem('user') || 'null')
  } catch {
    localStorage.removeItem('user')
    return null
  }
}

function saveSession(rawToken, user) {
  const displayUser = normalizeUserMedia(user)
  token.value = rawToken
  userInfo.value = displayUser
  localStorage.setItem('token', rawToken)
  localStorage.setItem('user', JSON.stringify(displayUser))
}

// 修改密码后后端会签发新 token，旧 token 随即失效
function saveToken(rawToken) {
  token.value = rawToken
  localStorage.setItem('token', rawToken)
}

function saveUser(user) {
  const displayUser = normalizeUserMedia(user)
  userInfo.value = displayUser
  localStorage.setItem('user', JSON.stringify(displayUser))
}

function clearSession() {
  token.value = ''
  userInfo.value = null
  localStorage.removeItem('token')
  localStorage.removeItem('user')
}

// request.js 发现登录失效或收到续期的 token 时通知这里
window.addEventListener('yukiss:auth-expired', clearSession)
window.addEventListener('yukiss:token-renewed', (event) => saveToken(event.detail))

export function useUser() {
  const openAuth = (mode = 'login', redirect = '') => {
    isLoginMode.value = mode !== 'register'
    authRedirect.value = redirect
    showAuthDialog.value = true
  }

  const closeAuth = () => {
    showAuthDialog.value = false
    authRedirect.value = ''
  }

  const consumeAuthRedirect = () => {
    const redirect = authRedirect.value
    authRedirect.value = ''
    return redirect
  }

  const doLogin = async () => {
    authLoading.value = true
    try {
      const data = apiData(
        await request.post('/user/login', {
          username: authForm.value.username,
          password: authForm.value.password,
        })
      )
      saveSession(data.token, data.user)
      toast.success('登录成功')
      showAuthDialog.value = false
      authForm.value = { username: '', password: '', nickname: '', inviteCode: '' }
      return data.user
    } finally {
      authLoading.value = false
    }
  }

  const doRegister = async () => {
    authLoading.value = true
    try {
      await request.post('/user/register', authForm.value)
      toast.success('注册成功，现在可以登录了')
      isLoginMode.value = true
      authForm.value.password = ''
    } finally {
      authLoading.value = false
    }
  }

  const refreshMe = async () => {
    if (!token.value) return null
    const user = apiData(await request.get('/user/me'))
    saveUser(user)
    return user
  }

  const doLogout = () => {
    clearSession()
    toast.success('已退出登录')
  }

  return {
    token,
    userInfo,
    isAdmin,
    showAuthDialog,
    isLoginMode,
    authForm,
    authLoading,
    authRedirect,
    saveToken,
    saveUser,
    clearSession,
    openAuth,
    closeAuth,
    consumeAuthRedirect,
    doLogin,
    doRegister,
    doLogout,
    refreshMe,
  }
}
