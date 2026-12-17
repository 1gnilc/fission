<script setup lang="ts">
import type { CashBonusApi, PageResult } from '#/api';

import { computed, ref, shallowRef } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { useTimezoneStore } from '@vben/stores';
import { formatDateTime } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElPagination,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus';

import { getCashBonusFriendsPage, getCashBonusParticipant } from '#/api';
import { $t } from '#/locales';
import { formatReferralTier } from '#/views/customer/data';

import {
  formatCashBonusAmount,
  formatCashBonusFriendCount,
  formatCashBonusPhone,
  formatCashBonusProgress,
  formatCashBonusStatus,
  formatCashBonusVipLevel,
} from '../presentation';
import { friendCountTitle } from './data';

const timezoneStore = useTimezoneStore();
const detail = shallowRef<CashBonusApi.Participant>();
const friends = shallowRef<PageResult<CashBonusApi.Friend>>();
const loadFailed = ref(false);
const friendsLoading = ref(false);
const friendsFailed = ref(false);
const friendPage = ref(1);
const friendPageSize = 20;
let currentCustomerId: string | undefined;

const paid = computed(() => {
  const row = detail.value;
  return row?.status === 'PAID' && row.paidAmount && row.paidAt && row.ledgerId
    ? { amount: row.paidAmount, time: row.paidAt, ledgerId: row.ledgerId }
    : undefined;
});

const [Drawer, drawer] = useVbenDrawer({
  footer: false,
  onOpenChange(open) {
    if (open) {
      currentCustomerId = drawer.getData<{ customerId: string }>().customerId;
      void load();
    } else {
      currentCustomerId = undefined;
      detail.value = undefined;
      friends.value = undefined;
    }
  },
});

async function load() {
  const customerId = currentCustomerId;
  if (!customerId) return;
  loadFailed.value = false;
  drawer.setState({ loading: true });
  try {
    const result = await getCashBonusParticipant(customerId);
    if (currentCustomerId !== customerId) return;
    detail.value = result;
    void loadFriends(1);
  } catch {
    if (currentCustomerId === customerId) loadFailed.value = true;
  } finally {
    if (currentCustomerId === customerId) drawer.setState({ loading: false });
  }
}

async function loadFriends(currentPage: number) {
  const customerId = currentCustomerId;
  if (!customerId) return;
  friendPage.value = currentPage;
  friendsLoading.value = true;
  friendsFailed.value = false;
  try {
    const result = await getCashBonusFriendsPage({
      customerId,
      currentPage,
      pageSize: friendPageSize,
    });
    if (currentCustomerId === customerId) friends.value = result;
  } catch {
    if (currentCustomerId === customerId) friendsFailed.value = true;
  } finally {
    if (currentCustomerId === customerId) friendsLoading.value = false;
  }
}

function qualification(enabled: boolean, qualified: boolean) {
  if (!enabled) return $t('cash-bonus.friends.excluded');
  return $t(
    qualified
      ? 'cash-bonus.friends.qualified'
      : 'cash-bonus.friends.unqualified',
  );
}
</script>

<template>
  <Drawer
    class="w-full md:max-w-3xl"
    :title="$t('cash-bonus.participants.detail')"
  >
    <template #close-icon>
      <button
        type="button"
        class="grid size-8 place-items-center"
        :aria-label="$t('cash-bonus.participants.close')"
      >
        <IconifyIcon icon="lucide:x" class="size-4" aria-hidden="true" />
      </button>
    </template>
    <ElAlert
      v-if="loadFailed"
      :title="$t('cash-bonus.participants.detailFailed')"
      type="error"
      :closable="false"
      show-icon
    >
      <ElButton @click="load">{{ $t('page.finance.common.retry') }}</ElButton>
    </ElAlert>
    <div v-else-if="detail" class="cash-bonus-detail">
      <section
        class="cash-bonus-detail__section"
        aria-labelledby="cash-bonus-detail-customer"
      >
        <header class="cash-bonus-detail__header">
          <h3 id="cash-bonus-detail-customer">
            {{ formatCashBonusPhone(detail) }}
          </h3>
          <ElTag
            effect="plain"
            :type="
              detail.status === 'PAID'
                ? 'success'
                : detail.status === 'READY'
                  ? 'warning'
                  : 'info'
            "
          >
            {{ formatCashBonusStatus(detail.status) }}
          </ElTag>
        </header>
        <dl class="cash-bonus-detail__values">
          <dt>{{ $t('cash-bonus.fields.customerId') }}</dt>
          <dd>{{ detail.customerId }}</dd>
          <dt>{{ $t('cash-bonus.fields.joinedAt') }}</dt>
          <dd>{{ formatDateTime(detail.joinedAt, timezoneStore.timezone) }}</dd>
          <dt>{{ $t('cash-bonus.fields.progress') }}</dt>
          <dd>{{ formatCashBonusProgress(detail.progress) }}</dd>
        </dl>
      </section>

      <section
        v-if="paid"
        class="cash-bonus-detail__section cash-bonus-detail__section--paid"
        aria-labelledby="cash-bonus-detail-paid"
      >
        <h3 id="cash-bonus-detail-paid">
          {{ $t('cash-bonus.participants.payment') }}
        </h3>
        <dl class="cash-bonus-detail__values">
          <dt>{{ $t('cash-bonus.fields.paidAmount') }}</dt>
          <dd>{{ formatCashBonusAmount(paid.amount) }}</dd>
          <dt>{{ $t('cash-bonus.fields.paidAt') }}</dt>
          <dd>{{ formatDateTime(paid.time, timezoneStore.timezone) }}</dd>
          <dt>{{ $t('cash-bonus.fields.ledgerId') }}</dt>
          <dd>{{ paid.ledgerId }}</dd>
        </dl>
      </section>

      <section
        class="cash-bonus-detail__section"
        aria-labelledby="cash-bonus-detail-qualification"
      >
        <h3 id="cash-bonus-detail-qualification">
          {{ $t('cash-bonus.participants.currentQualification') }}
        </h3>
        <dl class="cash-bonus-detail__values">
          <dt>
            {{
              $t('cash-bonus.participants.taskField', {
                task: formatCashBonusStatus('VIP'),
                field: $t('page.vip.level'),
              })
            }}
          </dt>
          <dd>
            {{
              $t('cash-bonus.participants.currentAndRequired', {
                current: formatCashBonusVipLevel(detail.vipLevel),
                required: formatCashBonusVipLevel(detail.requiredVipLevel),
              })
            }}
          </dd>
          <dt>{{ friendCountTitle('invitation', detail.inviteVipLevel) }}</dt>
          <dd>
            {{
              formatCashBonusFriendCount(
                detail.qualifiedFriendCount,
                detail.inviteCount,
              )
            }}
          </dd>
          <dt>
            {{
              $t('cash-bonus.participants.taskField', {
                task: formatCashBonusStatus('FINAL'),
                field: $t('cash-bonus.fields.referralTier'),
              })
            }}
          </dt>
          <dd>
            {{
              $t('cash-bonus.participants.currentAndRequired', {
                current: formatReferralTier(detail.referralTier),
                required: formatReferralTier(detail.requiredReferralTier),
              })
            }}
          </dd>
          <dt>{{ friendCountTitle('final', detail.finalVipLevel) }}</dt>
          <dd>
            {{
              formatCashBonusFriendCount(
                detail.finalQualifiedFriendCount,
                detail.finalInviteCount,
              )
            }}
          </dd>
        </dl>
      </section>

      <section
        class="cash-bonus-detail__section"
        aria-labelledby="cash-bonus-detail-friends"
      >
        <h3 id="cash-bonus-detail-friends">
          {{ $t('cash-bonus.friends.title') }}
        </h3>
        <ElAlert
          v-if="friendsFailed"
          :title="$t('cash-bonus.friends.loadFailed')"
          type="error"
          :closable="false"
          show-icon
        >
          <ElButton @click="loadFriends(friendPage)">
            {{ $t('page.finance.common.retry') }}
          </ElButton>
        </ElAlert>
        <template v-else>
          <ElTable
            v-loading="friendsLoading"
            :data="friends?.list ?? []"
            row-key="customerId"
            :empty-text="$t('cash-bonus.friends.empty')"
          >
            <ElTableColumn
              :label="$t('cash-bonus.fields.phone')"
              min-width="150"
            >
              <template #default="{ row }">
                {{
                  formatCashBonusPhone({
                    dialCode: row.dialCode,
                    phone: row.phone,
                  })
                }}
              </template>
            </ElTableColumn>
            <ElTableColumn :label="$t('page.vip.level')" min-width="85">
              <template #default="{ row }">
                {{ formatCashBonusVipLevel(row.vipLevel) }}
              </template>
            </ElTableColumn>
            <ElTableColumn
              :label="$t('cash-bonus.friends.accountStatus')"
              min-width="110"
            >
              <template #default="{ row }">
                <ElTag effect="plain" :type="row.enabled ? 'success' : 'info'">
                  {{
                    $t(
                      row.enabled
                        ? 'cash-bonus.friends.active'
                        : 'cash-bonus.friends.disabled',
                    )
                  }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn
              :label="friendCountTitle('invitation', detail.inviteVipLevel)"
              min-width="140"
            >
              <template #default="{ row }">
                {{ qualification(row.enabled, row.qualified) }}
              </template>
            </ElTableColumn>
            <ElTableColumn
              :label="friendCountTitle('final', detail.finalVipLevel)"
              min-width="145"
            >
              <template #default="{ row }">
                {{ qualification(row.enabled, row.finalQualified) }}
              </template>
            </ElTableColumn>
          </ElTable>
          <ElPagination
            v-if="friends && friends.totalCount > 0"
            class="cash-bonus-detail__pagination"
            :current-page="friendPage"
            :disabled="friendsLoading"
            :page-size="friendPageSize"
            :total="friends.totalCount"
            layout="total, prev, pager, next"
            @current-change="loadFriends"
          />
        </template>
      </section>
    </div>
  </Drawer>
</template>

<style scoped>
.cash-bonus-detail {
  display: grid;
  gap: 1rem;
}

.cash-bonus-detail__section {
  min-width: 0;
  padding: 0.875rem;
  border: 1px solid var(--el-border-color-light);
  border-radius: 0.5rem;
}

.cash-bonus-detail__section h3 {
  margin: 0;
  font-weight: 600;
}

.cash-bonus-detail__section--paid {
  background: var(--el-color-success-light-9);
}

.cash-bonus-detail__header {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
  justify-content: space-between;
}

.cash-bonus-detail__values {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 0.5rem;
  padding-top: 0.625rem;
  font-size: 0.875rem;
}

.cash-bonus-detail__values dt {
  color: var(--el-text-color-secondary);
}

.cash-bonus-detail__values dd {
  margin: 0;
  font-variant-numeric: tabular-nums;
  text-align: end;
  overflow-wrap: anywhere;
}

.cash-bonus-detail__pagination {
  justify-content: flex-end;
  padding-top: 0.75rem;
  overflow: auto;
}
</style>
