import type { Customer } from '#/api/core';

import { computed, ref } from 'vue';

import { defineStore } from 'pinia';

import {
  getCustomerUserInfo,
  login as loginCustomer,
  logout as logoutCustomer,
} from '#/api/core';
import { router } from '#/router';

/** 客户登录输入，保留所选国际区号、本地手机号和登录密码。 */
interface LoginParams {
  /** 界面选择的国际区号，可带 +；发送请求前去除 +。 */
  dialCode: string;
  /** 登录密码。 */
  password: string;
  /** 本地手机号，与国际电话区号共同构成客户身份。 */
  phone: string;
}

/** 客户会话令牌；尚未登录或退出后为 null。 */
type Token = null | string;
/** 会话中缓存的当前客户资料，字段契约沿用客户查询结果。 */
type UserInfo = Customer;

export const useAuthStore = defineStore(
  'auth',
  () => {
    const accessToken = ref<Token>(null);
    const refreshToken = ref<Token>(null);
    const userInfo = ref<null | UserInfo>(null);
    const loginLoading = ref(false);
    const authenticated = computed(() => Boolean(accessToken.value));

    /** 令牌与客户资料组成一次登录结果；资料加载失败时恢复原会话，避免留下半初始化身份。 */
    async function login(params: LoginParams) {
      const previousSession = {
        accessToken: accessToken.value,
        refreshToken: refreshToken.value,
        userInfo: userInfo.value,
      };
      try {
        loginLoading.value = true;
        const session = await loginCustomer(
          params.dialCode,
          params.phone,
          params.password,
        );
        setAccessToken(session.accessToken);
        setRefreshToken(session.refreshToken);
        await getUserInfo();
      } catch (error) {
        accessToken.value = previousSession.accessToken;
        refreshToken.value = previousSession.refreshToken;
        userInfo.value = previousSession.userInfo;
        throw error;
      } finally {
        loginLoading.value = false;
      }
      return { userInfo: userInfo.value };
    }

    async function getUserInfo() {
      userInfo.value = await getCustomerUserInfo();
      return userInfo.value;
    }

    async function logout(redirect = true) {
      const fullPath = router.currentRoute.value.fullPath;
      try {
        if (refreshToken.value) {
          await logoutCustomer(refreshToken.value);
        }
      } catch {
        // 远端注销结果不决定本地是否退出，仍需清理令牌和资料并离开受保护页面。
      }
      $reset();
      await router.replace({
        path: '/login',
        query: redirect ? { redirect: encodeURIComponent(fullPath) } : {},
      });
    }

    function setAccessToken(token: Token) {
      accessToken.value = token;
    }

    function setRefreshToken(token: Token) {
      refreshToken.value = token;
    }

    function $reset() {
      setAccessToken(null);
      setRefreshToken(null);
      userInfo.value = null;
      loginLoading.value = false;
    }

    return {
      $reset,
      accessToken,
      authenticated,
      getUserInfo,
      login,
      loginLoading,
      logout,
      refreshToken,
      setAccessToken,
      setRefreshToken,
      userInfo,
    };
  },
  {
    persist: {
      pick: ['accessToken', 'refreshToken'],
    },
  },
);
