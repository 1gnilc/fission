import type { Customer } from '#/api/core';

import { computed, ref } from 'vue';

import { defineStore } from 'pinia';

import {
  getCustomerUserInfo,
  login as loginCustomer,
  logout as logoutCustomer,
} from '#/api/core';
import { router } from '#/router';

interface LoginParams {
  dialCode: string;
  password: string;
  phone: string;
}

type Token = null | string;
type UserInfo = Customer;

export const useAuthStore = defineStore(
  'auth',
  () => {
    const accessToken = ref<Token>(null);
    const refreshToken = ref<Token>(null);
    const userInfo = ref<null | UserInfo>(null);
    const loginLoading = ref(false);
    const sessionRevision = ref(0);
    const authenticated = computed(() => Boolean(accessToken.value));

    async function login(params: LoginParams) {
      const previousSession = {
        accessToken: accessToken.value,
        refreshToken: refreshToken.value,
        userInfo: userInfo.value,
      };
      let sessionReplaced = false;
      try {
        loginLoading.value = true;
        const session = await loginCustomer(
          params.dialCode,
          params.phone,
          params.password,
        );
        sessionReplaced = true;
        sessionRevision.value += 1;
        setAccessToken(session.accessToken);
        setRefreshToken(session.refreshToken);
        await getUserInfo();
      } catch (error) {
        if (sessionReplaced) sessionRevision.value += 1;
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
        // Local session cleanup must not depend on the remote logout result.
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
      sessionRevision.value += 1;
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
      sessionRevision,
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
