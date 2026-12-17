<script setup lang="ts">
import type { CashBonusApi } from '#/api/core/cash-bonus';

import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';

import { getCashBonusFriends } from '#/api/core/cash-bonus';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';

import BonusProgress from './components/bonus-progress.vue';
import { useCashBonus } from './use-cash-bonus';

import './cash-bonus.css';

const PAGE_SIZE = 10;
const { t } = useI18n();
const bonus = useCashBonus(refresh);
const friends = ref<CashBonusApi.Friend[]>([]);
const nextPage = ref(1);
const exhausted = ref(false);
const loading = ref(false);
const failedPage = ref<number>();
let request: AbortController | undefined;

const target = computed(() => {
  const current = bonus.progress;
  if (!current?.enabled) return undefined;
  if (current.status === 'INVITE') {
    return {
      count: current.qualifiedFriendCount,
      level: current.inviteVipLevel,
      status: current.status,
      total: current.inviteCount,
    };
  }
  if (current.status === 'FINAL' || current.status === 'READY') {
    return {
      count: current.finalQualifiedFriendCount,
      level: current.finalVipLevel,
      status: current.status,
      total: current.finalInviteCount,
    };
  }
  return undefined;
});

watch(
  [() => bonus.session, () => target.value?.status, () => target.value?.level],
  () => {
    request?.abort();
    friends.value = [];
    nextPage.value = 1;
    loading.value = false;
    exhausted.value = false;
    failedPage.value = undefined;
  },
  { flush: 'sync' },
);
onBeforeUnmount(() => request?.abort());

async function loadPage(page = nextPage.value) {
  if (!target.value) return;
  request?.abort();
  request = new AbortController();
  const { signal } = request;
  loading.value = true;
  failedPage.value = undefined;
  try {
    const result = await getCashBonusFriends(page, PAGE_SIZE, signal);
    if (signal.aborted) return;
    friends.value =
      page === 1 ? result.list : [...friends.value, ...result.list];
    nextPage.value = result.currentPage + 1;
    exhausted.value = result.currentPage >= result.totalPage;
  } catch {
    if (!signal.aborted) failedPage.value = page;
  } finally {
    if (!signal.aborted) loading.value = false;
  }
}

async function refresh() {
  if (await bonus.refresh()) await loadPage(1);
}
</script>

<template>
  <main class="mobile-page cash-bonus-friends">
    <NavBar
      left-arrow
      left-arrow-fallback="/cash-bonus"
      :title="t('cashBonus.friends.title')"
    />
    <div class="cash-bonus-page__content">
      <section v-if="bonus.loadFailed" class="cash-bonus-card" role="status">
        <h2>{{ t('cashBonus.loadFailed.title') }}</h2>
        <p>{{ t('cashBonus.loadFailed.help') }}</p>
        <van-button
          block
          type="primary"
          :loading="bonus.loading"
          @click="refresh"
        >
          {{ t('cashBonus.retry') }}
        </van-button>
      </section>

      <template v-if="target">
        <section class="cash-bonus-card">
          <h2>{{ t('cashBonus.friends.level', { level: target.level }) }}</h2>
          <p>{{ t('cashBonus.friends.rule') }}</p>
          <dl class="cash-bonus-friends__summary">
            <dt>{{ t('cashBonus.friends.count') }}</dt>
            <dd>{{ target.count }}</dd>
          </dl>
          <BonusProgress
            :label="t('cashBonus.friends.count')"
            :max="target.total"
            :value="target.count"
          />
        </section>

        <ul
          v-if="friends.length"
          class="cash-bonus-card cash-bonus-friends__list"
        >
          <li
            v-for="(friend, index) in friends"
            :key="`${friend.phone}-${index}`"
          >
            <span class="cash-bonus-friends__avatar" aria-hidden="true">
              <van-icon name="user-o" />
            </span>
            <span class="cash-bonus-friends__identity">
              <strong>{{ friend.phone }}</strong>
              <span>{{
                t('cashBonus.vip.level', { level: friend.vipLevel })
              }}</span>
            </span>
            <strong
              class="cash-bonus-friends__status"
              :class="{
                'cash-bonus-friends__status--qualified':
                  friend.qualified && friend.enabled,
              }"
            >
              {{
                t(
                  friend.qualified && friend.enabled
                    ? 'cashBonus.friends.qualified'
                    : 'cashBonus.friends.pending',
                )
              }}
            </strong>
          </li>
        </ul>

        <EmptyState
          v-else-if="exhausted && !loading && !failedPage"
          :description="t('cashBonus.friends.empty')"
        >
          <p>{{ t('cashBonus.friends.share') }}</p>
        </EmptyState>

        <div v-if="failedPage" class="cash-bonus-card" role="status">
          <p>{{ t('cashBonus.friends.moreFailed') }}</p>
          <van-button block plain @click="loadPage(failedPage)">
            {{ t('cashBonus.retry') }}
          </van-button>
        </div>
        <van-loading v-else-if="loading && !friends.length" vertical>
          {{ t('cashBonus.friends.loading') }}
        </van-loading>
        <van-button
          v-else-if="!exhausted && friends.length"
          block
          plain
          :disabled="bonus.loading || bonus.loadFailed"
          :loading="loading"
          @click="loadPage()"
        >
          {{ t('cashBonus.friends.more') }}
        </van-button>
        <van-button
          block
          class="cash-bonus-gold-button"
          :to="{ name: 'invite' }"
        >
          {{ t('cashBonus.invite.title') }}
        </van-button>
      </template>
      <van-loading v-else-if="!bonus.activity && !bonus.loadFailed" vertical>
        {{ t('cashBonus.loading') }}
      </van-loading>
      <section v-else-if="!bonus.loadFailed" class="cash-bonus-card">
        <p>
          {{
            t(
              bonus.activity?.enabled
                ? 'cashBonus.friends.unavailable'
                : 'cashBonus.closed.help',
            )
          }}
        </p>
        <van-button block type="primary" :to="{ name: 'cash-bonus' }">
          {{ t('cashBonus.ineligible.view') }}
        </van-button>
      </section>
    </div>
  </main>
</template>

<style scoped lang="scss">
.cash-bonus-friends {
  &__summary {
    display: flex;
    gap: 10px;
    justify-content: space-between;
    margin: 0 0 12px;
    color: var(--color-text-2);
  }

  &__summary dd {
    margin: 0;
    font-weight: 650;
    color: var(--color-text);
  }

  &__list {
    padding-block: 6px;
    margin: 0;
  }

  &__list li {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr) auto;
    gap: 10px;
    align-items: center;
    padding-block: 11px;
  }

  &__list li + li {
    border-top: 1px solid var(--color-edge);
  }

  &__avatar {
    display: grid;
    place-items: center;
    width: 40px;
    height: 40px;
    font-size: 19px;
    color: var(--color-primary);
    background: var(--color-surface-soft);
    border-radius: 11px;
  }

  &__identity {
    display: grid;
    gap: 4px;
    overflow-wrap: anywhere;
  }

  &__identity span {
    font-size: 13px;
    color: var(--color-text-2);
  }

  &__status {
    max-width: 8em;
    font-size: 13px;
    font-weight: 600;
    color: var(--color-text-2);
    text-align: end;
  }

  &__status--qualified {
    color: var(--color-success);
  }
}
</style>
