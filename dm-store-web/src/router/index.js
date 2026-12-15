import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/utils/auth'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: { noAuth: true },
  },
  {
    path: '/',
    component: () => import('@/components/LayoutView.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/DashboardView.vue'),
        meta: { title: '工作台' },
      },
      {
        path: 'members',
        name: 'MemberList',
        component: () => import('@/views/member/MemberList.vue'),
        meta: { title: '会员管理' },
      },
      {
        path: 'members/:id',
        name: 'MemberDetail',
        component: () => import('@/views/member/MemberDetail.vue'),
        meta: { title: '会员详情' },
      },
      {
        path: 'members/:id/recharge',
        name: 'MemberRecharge',
        component: () => import('@/views/member/MemberRecharge.vue'),
        meta: { title: '会员充值' },
      },
      {
        path: 'member-level-config',
        name: 'MemberLevelConfig',
        component: () => import('@/views/member/MemberLevelConfig.vue'),
        meta: { title: '等级配置' },
      },
      {
        path: 'member-transactions',
        name: 'TransactionRecord',
        component: () => import('@/views/member/TransactionRecord.vue'),
        meta: { title: '交易流水' },
      },
      {
        path: 'seat-activities',
        name: 'SeatActivity',
        component: () => import('@/views/member/SeatActivity.vue'),
        meta: { title: '席次活动' },
      },
      {
        path: 'scripts',
        name: 'ScriptList',
        component: () => import('@/views/script/ScriptList.vue'),
        meta: { title: '剧本管理' },
      },
      {
        path: 'scripts/create',
        name: 'ScriptCreate',
        component: () => import('@/views/script/ScriptCreate.vue'),
        meta: { title: '添加剧本' },
      },
      {
        path: 'scripts/:id',
        name: 'ScriptDetail',
        component: () => import('@/views/script/ScriptDetail.vue'),
        meta: { title: '剧本详情' },
      },
      {
        path: 'schedules',
        name: 'ScheduleCalendar',
        component: () => import('@/views/schedule/ScheduleCalendar.vue'),
        meta: { title: '排班管理' },
      },
      {
        path: 'schedules/create',
        name: 'ScheduleCreate',
        component: () => import('@/views/schedule/ScheduleCreate.vue'),
        meta: { title: '创建排班' },
      },
      {
        path: 'schedules/:id',
        name: 'ScheduleDetail',
        component: () => import('@/views/schedule/ScheduleDetail.vue'),
        meta: { title: '排班详情' },
      },
      {
        path: 'dm-staff',
        name: 'DmStaffList',
        component: () => import('@/views/schedule/DmStaffList.vue'),
        meta: { title: 'DM管理' },
      },
      {
        path: 'dm-staff/:id',
        name: 'DmStaffDetail',
        component: () => import('@/views/schedule/DmStaffDetail.vue'),
        meta: { title: 'DM详情' },
      },
      {
        path: 'leaves',
        name: 'LeaveRecord',
        component: () => import('@/views/schedule/LeaveRecord.vue'),
        meta: { title: '请假管理' },
      },
      {
        path: 'payslips',
        name: 'PayslipList',
        component: () => import('@/views/payroll/PayslipList.vue'),
        meta: { title: '工资管理' },
      },
      {
        path: 'payslips/:id',
        name: 'PayslipDetail',
        component: () => import('@/views/payroll/PayslipDetail.vue'),
        meta: { title: '工资详情' },
      },
      {
        path: 'payslips/confirm',
        name: 'PayrollConfirm',
        component: () => import('@/views/payroll/PayrollConfirm.vue'),
        meta: { title: '工资确认' },
      },
      {
        path: 'store-settings',
        name: 'StoreSettings',
        component: () => import('@/views/admin/StoreSettings.vue'),
        meta: { title: '门店设置' },
      },
      {
        path: 'night-shift-config',
        name: 'NightShiftConfig',
        component: () => import('@/views/admin/NightShiftConfig.vue'),
        meta: { title: '剧本修仙配置' },
      },
      {
        path: 'tiered-base-pay',
        name: 'TieredBasePayConfig',
        component: () => import('@/views/admin/TieredBasePayConfig.vue'),
        meta: { title: '阶梯底薪配置' },
      },
      {
        path: 'expenses',
        name: 'ExpenseList',
        component: () => import('@/views/admin/ExpenseList.vue'),
        meta: { title: '支出管理' },
      },
      {
        path: 'reports',
        name: 'DataReport',
        component: () => import('@/views/admin/DataReport.vue'),
        meta: { title: '数据报表' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to, from, next) => {
  if (to.meta.noAuth) {
    next()
    return
  }
  const token = getToken()
  if (!token) {
    next('/login')
  } else {
    next()
  }
})

export default router
