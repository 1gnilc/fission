import type { RouteRecordRaw } from 'vue-router';

import { BasicLayout } from '#/layouts';

export const routes: RouteRecordRaw[] = [
  {
    children: [
      {
        component: () => import('#/views/home/index.vue'),
        meta: { tabbar: true, title: 'home.title' },
        name: 'home',
        path: '',
      },
      {
        component: () => import('#/views/market/index.vue'),
        meta: { tabbar: true, title: 'market.title' },
        name: 'market',
        path: 'market',
      },
      {
        component: () => import('#/views/market/product-orders.vue'),
        meta: {
          requiresAuth: true,
          tabbarActive: 'market',
          title: 'market.productOrders.title',
        },
        name: 'market-product-orders',
        path: 'market/product-orders',
      },
      {
        component: () => import('#/views/market/product-ledger.vue'),
        meta: {
          requiresAuth: true,
          tabbarActive: 'market',
          title: 'market.productLedger.title',
        },
        name: 'market-product-ledger',
        path: 'market/product-ledger',
      },
      {
        component: () => import('#/views/team/index.vue'),
        meta: { requiresAuth: true, tabbar: true, title: 'team.title' },
        name: 'team',
        path: 'team',
      },
      {
        component: () => import('#/views/fund/index.vue'),
        meta: { requiresAuth: true, tabbar: true, title: 'fund.title' },
        name: 'fund',
        path: 'fund',
      },
      {
        component: () => import('#/views/fund/compute-wallet/index.vue'),
        meta: { requiresAuth: true, title: 'computeWallet.title' },
        name: 'compute-wallet',
        path: 'fund/compute-wallet',
      },
      {
        component: () => import('#/views/fund/deposit/index.vue'),
        meta: { requiresAuth: true, title: 'deposit.title' },
        name: 'deposit',
        path: 'fund/deposit',
      },
      {
        component: () => import('#/views/fund/deposit/records.vue'),
        meta: { requiresAuth: true, title: 'deposit.records' },
        name: 'deposit-records',
        path: 'fund/deposit/records',
      },
      {
        component: () => import('#/views/fund/withdraw/index.vue'),
        meta: { requiresAuth: true, title: 'withdraw.title' },
        name: 'withdraw',
        path: 'fund/withdraw',
      },
      {
        component: () => import('#/views/fund/withdraw/records.vue'),
        meta: { requiresAuth: true, title: 'withdraw.records' },
        name: 'withdraw-records',
        path: 'fund/withdraw/records',
      },
      {
        component: () => import('#/views/fund/ledger/index.vue'),
        meta: { requiresAuth: true, title: 'ledger.title' },
        name: 'ledger',
        path: 'fund/ledger',
      },
      {
        component: () => import('#/views/cash-bonus/index.vue'),
        meta: { title: 'cashBonus.title' },
        name: 'cash-bonus',
        path: 'cash-bonus',
      },
      {
        component: () => import('#/views/cash-bonus/friends.vue'),
        meta: { requiresAuth: true, title: 'cashBonus.friends.title' },
        name: 'cash-bonus-friends',
        path: 'cash-bonus/friends',
      },
      {
        component: () => import('#/views/lottery/index.vue'),
        meta: { requiresAuth: true, title: 'lottery.title' },
        name: 'lottery',
        path: 'lottery',
      },
      {
        component: () => import('#/views/lottery/rewards.vue'),
        meta: { requiresAuth: true, title: 'lottery.prizesAndRules' },
        name: 'lottery-rewards',
        path: 'lottery/rewards',
      },
      {
        component: () => import('#/views/lottery/invite.vue'),
        meta: { requiresAuth: true, title: 'lottery.invite' },
        name: 'lottery-invite',
        path: 'lottery/invite',
      },
      {
        component: () => import('#/views/lottery/detail.vue'),
        meta: { requiresAuth: true, title: 'lottery.resultTitle' },
        name: 'lottery-entry',
        path: 'lottery/entries/:roundId/:number',
        props: true,
      },
      {
        component: () => import('#/views/lottery/history.vue'),
        meta: { requiresAuth: true, title: 'lottery.history' },
        name: 'lottery-history',
        path: 'lottery/history',
      },
      {
        component: () => import('#/views/my/index.vue'),
        meta: { requiresAuth: true, tabbar: true, title: 'my.title' },
        name: 'my',
        path: 'my',
      },
      {
        component: () => import('#/views/my/vip-level.vue'),
        meta: { requiresAuth: true, title: 'vipLevel.title' },
        name: 'vip-level',
        path: 'vip-level',
      },
      {
        component: () => import('#/views/my/setting/index.vue'),
        meta: {
          requiresAuth: true,
          title: 'setting.title',
        },
        name: 'setting',
        path: 'setting',
      },
      {
        component: () => import('#/views/my/security/index.vue'),
        meta: {
          requiresAuth: true,
          title: 'security.title',
        },
        name: 'security',
        path: 'security',
      },
      {
        component: () => import('#/views/my/security/index.vue'),
        meta: { requiresAuth: true, title: 'security.changeLoginPassword' },
        name: 'security-login-password',
        path: 'security/login-password',
      },
      {
        component: () => import('#/views/my/security/index.vue'),
        meta: { requiresAuth: true, title: 'security.changePaymentPassword' },
        name: 'security-payment-password',
        path: 'security/payment-password',
      },
      {
        component: () => import('#/views/my/about-us/index.vue'),
        meta: {
          title: 'aboutUs.title',
        },
        name: 'about-us',
        path: 'about-us',
      },
      {
        component: () => import('#/views/team/referral-tier/desc/index.vue'),
        meta: {
          title: 'team.referralTier.title',
        },
        name: 'referral-tier-desc',
        path: 'team/referral-tier/desc',
      },
      {
        component: () => import('#/views/fund/bank-account/index.vue'),
        meta: { requiresAuth: true, title: 'bankAccount.title' },
        name: 'bank-account',
        path: 'bank-account',
      },
      {
        component: () => import('#/views/fund/bank-account/bind.vue'),
        meta: { requiresAuth: true, title: 'bankAccount.formTitle' },
        name: 'bank-account-bind',
        path: 'bank-account/bind',
      },
      {
        component: () => import('#/views/my/login/index.vue'),
        meta: { title: 'login.title' },
        name: 'login',
        path: 'login',
      },
      {
        component: () => import('#/views/my/register/index.vue'),
        meta: { title: 'registration.title' },
        name: 'register',
        path: 'register',
      },
      {
        component: () => import('#/views/my/privacy-policy/index.vue'),
        meta: { title: 'privacyPolicy.title' },
        name: 'privacy-policy',
        path: 'privacy-policy',
      },
      {
        component: () => import('#/views/invite/index.vue'),
        meta: { requiresAuth: true, title: 'invite.title' },
        name: 'invite',
        path: 'invite',
      },
      {
        component: () => import('#/views/home/service/index.vue'),
        meta: { title: 'service.title' },
        name: 'service',
        path: 'service',
      },
      {
        component: () => import('#/views/home/news/index.vue'),
        meta: { title: 'home.news.title' },
        name: 'news',
        path: 'news/:id',
      },
      {
        component: () => import('#/views/home/news/list.vue'),
        meta: { title: 'home.news.title' },
        name: 'news-list',
        path: 'news/list',
      },
      {
        component: () => import('#/views/not-found/index.vue'),
        meta: { title: 'notFound.title' },
        name: 'not-found',
        path: ':pathMatch(.*)*',
      },
    ],
    component: BasicLayout,
    path: '/',
  },
];
