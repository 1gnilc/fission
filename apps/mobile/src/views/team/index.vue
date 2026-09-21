<script setup lang="ts">
import type { TeamCustomer as TeamCustomerResponse } from '#/api/core';

import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { formatDateTime } from '@vben/utils';

import { getTeamCustomers, getTeamOverview } from '#/api/core';
import EmptyState from '#/components/empty-state/index.vue';
import NavBar from '#/components/nav-bar/index.vue';
import { formatNairaString } from '#/utils/money';

type TeamLevel = 1 | 2 | 3;

interface TeamCustomer {
  avatarUrl?: string;
  deposit: string;
  initial: string;
  joinedAt: string;
  key: string;
  name: string;
  phone: string;
  qualified?: boolean;
  withdrawal: string;
}

interface TeamLevelSummary {
  commissionRate: string;
  level: TeamLevel;
  registered: number;
  totalEarned: string;
  valid: null | number;
}

const activeLevel = ref<TeamLevel>(1);
const invitationCode = ref('');
const router = useRouter();
const { locale, t } = useI18n();
const customersByLevel = reactive<Record<TeamLevel, TeamCustomer[]>>({
  1: [],
  2: [],
  3: [],
});
const activeCustomers = computed({
  get: () => customersByLevel[activeLevel.value],
  set: (customers: TeamCustomer[]) => {
    customersByLevel[activeLevel.value] = customers;
  },
});
const membersCurrentPage = ref(0);
const membersError = ref(false);
const membersFinished = ref(false);
const membersLoading = ref(false);
const membersPending = ref(false);
const membersRefreshing = ref(false);
const overviewAvailable = ref(false);
const overviewLoading = ref(false);
const teamSize = ref('0');
const everDepositedCustomerCount = ref('0');
const todayTeamSize = ref('0');
const todayNewEverDepositedCustomerCount = ref('0');
const qualifiedReferralCount = ref('0');
const referralTier = ref('regular');
const autoTier = ref(false);
const currentTierRate = ref('0.00');
const highestTier = ref(false);
const nextTier = ref('');
const nextTierRemaining = ref('0');
const nextTierThreshold = ref('0');
const teamSummary = computed(
  () =>
    [
      {
        icon: 'friends-o',
        label: 'team.summary.teamSize',
        value: teamSize.value,
      },
      {
        icon: 'passed',
        label: 'team.summary.everDepositedCustomers',
        value: everDepositedCustomerCount.value,
      },
      {
        icon: 'add-o',
        label: 'team.summary.todayTeamSize',
        value: todayTeamSize.value,
      },
      {
        icon: 'fire-o',
        label: 'team.summary.todayNewEverDepositedCustomers',
        value: todayNewEverDepositedCustomerCount.value,
      },
    ] as const,
);
const tierProgressPercentage = computed(() => {
  const threshold = Number(nextTierThreshold.value);
  const count = Number(qualifiedReferralCount.value);
  if (highestTier.value || threshold <= 0) return 100;
  return Math.min(100, Math.max(0, Math.round((count / threshold) * 100)));
});
const teamLevels = reactive<Record<TeamLevel, TeamLevelSummary>>({
  1: {
    commissionRate: '--',
    level: 1,
    registered: 0,
    totalEarned: '--',
    valid: 0,
  },
  2: {
    commissionRate: '--',
    level: 2,
    registered: 0,
    totalEarned: '--',
    valid: null,
  },
  3: {
    commissionRate: '--',
    level: 3,
    registered: 0,
    totalEarned: '--',
    valid: null,
  },
});
const teamLevelOptions = computed(() => Object.values(teamLevels));
const activeTeam = computed(() => ({
  ...teamLevels[activeLevel.value],
  customers: activeCustomers.value,
}));
const invitationLink = computed(() => {
  if (!invitationCode.value) return '';
  const href = router.resolve({
    name: 'register',
    query: { inviteCode: invitationCode.value },
  }).href;
  return new URL(href, window.location.origin).href;
});

function mapCustomer(
  customer: TeamCustomerResponse,
  key: string,
): TeamCustomer {
  return {
    avatarUrl: customer.avatarUrl,
    deposit: formatAmount(customer.depositTotal),
    initial: [...customer.nickname][0] ?? '',
    joinedAt: formatDateTime(customer.registrationTime),
    key,
    name: customer.nickname,
    phone: customer.phone,
    qualified: customer.qualified,
    withdrawal: formatAmount(customer.withdrawTotal),
  };
}

function formatAmount(value: string) {
  return formatNairaString(value, locale.value).replace(/^\D+/u, '');
}

function formatReferralTier(value: string) {
  const tierKeys: Record<string, string> = {
    diamond: 'team.referralTier.diamond',
    gold: 'team.referralTier.gold',
    platinum: 'team.referralTier.platinum',
    regular: 'team.referralTier.regular',
  };
  return t(tierKeys[value.toLowerCase()] ?? 'team.referralTier.regular');
}

async function loadOverview() {
  if (overviewLoading.value) return;
  overviewLoading.value = true;
  try {
    const overview = await getTeamOverview();
    invitationCode.value = overview.invitationCode;
    teamSize.value = overview.totalTeamSize;
    everDepositedCustomerCount.value = overview.everDepositedCustomerCount;
    todayTeamSize.value = overview.todayTeamSize;
    todayNewEverDepositedCustomerCount.value =
      overview.todayNewEverDepositedCustomerCount;
    qualifiedReferralCount.value = overview.qualifiedDirectReferralCount;
    referralTier.value = overview.referralTier ?? 'regular';
    autoTier.value = overview.autoTier ?? false;
    currentTierRate.value = overview.currentTierRate ?? '0.00';
    highestTier.value = overview.highestTier ?? false;
    nextTier.value = overview.nextTier ?? '';
    nextTierRemaining.value = overview.nextTierRemaining ?? '0';
    nextTierThreshold.value = overview.nextTierThreshold ?? '0';
    teamLevels[1].registered = Number(overview.level1Count);
    teamLevels[2].registered = Number(overview.level2Count);
    teamLevels[3].registered = Number(overview.level3Count);
    teamLevels[1].commissionRate = overview.level1CommissionRate;
    teamLevels[2].commissionRate = overview.level2CommissionRate;
    teamLevels[3].commissionRate = overview.level3CommissionRate;
    teamLevels[1].totalEarned = formatAmount(overview.level1TotalEarned);
    teamLevels[2].totalEarned = formatAmount(overview.level2TotalEarned);
    teamLevels[3].totalEarned = formatAmount(overview.level3TotalEarned);
    teamLevels[1].valid = Number(overview.qualifiedDirectReferralCount);
    overviewAvailable.value = true;
  } catch {
    // The shared request interceptor owns API failure feedback.
  } finally {
    overviewLoading.value = false;
  }
}

let requestId = 0;
async function loadMembers(refresh = false) {
  if (membersPending.value) return;
  if (!refresh && membersFinished.value) return;

  const id = requestId;
  const level = activeLevel.value;
  const pageNumber = refresh ? 1 : membersCurrentPage.value + 1;
  membersPending.value = true;
  membersError.value = false;
  if (refresh) {
    membersRefreshing.value = true;
  } else {
    membersLoading.value = true;
  }

  try {
    const page = await getTeamCustomers(level, pageNumber);
    if (id !== requestId || level !== activeLevel.value) return;

    const customers = page.list.map((customer, index) =>
      mapCustomer(customer, `${level}-${page.currentPage}-${index}`),
    );
    if (pageNumber === 1) {
      activeCustomers.value = customers;
    } else {
      activeCustomers.value.push(...customers);
    }
    membersCurrentPage.value = page.currentPage;
    membersFinished.value = page.currentPage >= page.totalPage;
  } catch {
    if (id === requestId && level === activeLevel.value) {
      membersError.value = true;
    }
  } finally {
    if (id === requestId && level === activeLevel.value) {
      membersPending.value = false;
      membersLoading.value = false;
      membersRefreshing.value = false;
    }
  }
}

function resetMembers() {
  requestId += 1;
  membersCurrentPage.value = 0;
  membersError.value = false;
  membersFinished.value = false;
  membersLoading.value = false;
  membersPending.value = false;
  membersRefreshing.value = false;
  void loadMembers();
}

onMounted(() => {
  void loadOverview();
  resetMembers();
});
watch(activeLevel, () => {
  resetMembers();
});

async function copyInvitation(value: string) {
  try {
    if (!value) throw new Error('Invitation unavailable');
    if (!navigator.clipboard?.writeText)
      throw new Error('Clipboard unavailable');
    await navigator.clipboard.writeText(value);
    showToast({ message: t('team.invitation.copied'), type: 'success' });
  } catch {
    showToast({ message: t('team.invitation.copyFailed'), type: 'fail' });
  }
}
</script>

<template>
  <main class="mobile-page team-page">
    <NavBar locale :title="t('team.title')" />
    <header class="mobile-page__title-group">
      <h1 class="mobile-page__heading">{{ t('team.title') }}</h1>
    </header>

    <div class="mobile-page__content team-page__content">
      <section
        v-if="!overviewAvailable"
        class="team-page__overview-status"
        :aria-label="t('team.summary.title')"
      >
        <van-loading v-if="overviewLoading" />
        <van-button
          v-else
          data-overview-retry
          icon="replay"
          size="small"
          @click="loadOverview"
        >
          {{ t('team.customers.retry') }}
        </van-button>
      </section>

      <section
        v-if="overviewAvailable"
        class="team-page__invitation"
        :aria-label="t('team.invitation.title')"
      >
        <div class="team-page__invitation-fields">
          <div class="team-page__invitation-field">
            <span class="team-page__field-label">
              {{ t('team.invitation.code') }}
            </span>
            <strong class="team-page__code">{{ invitationCode }}</strong>
            <button
              class="team-page__copy"
              type="button"
              data-copy="code"
              :aria-label="t('team.invitation.copyCode')"
              :title="t('team.invitation.copyCode')"
              @click="copyInvitation(invitationCode)"
            >
              <van-icon name="description" aria-hidden="true" />
            </button>
          </div>
          <div class="team-page__invitation-field">
            <span class="team-page__field-label">
              {{ t('team.invitation.link') }}
            </span>
            <span class="team-page__link">{{ invitationLink }}</span>
            <button
              class="team-page__copy"
              type="button"
              data-copy="link"
              :aria-label="t('team.invitation.copyLink')"
              :title="t('team.invitation.copyLink')"
              @click="copyInvitation(invitationLink)"
            >
              <van-icon name="link-o" aria-hidden="true" />
            </button>
          </div>
        </div>
      </section>

      <section
        v-if="overviewAvailable"
        class="team-page__overview"
        :aria-label="t('team.summary.title')"
      >
        <div class="team-page__section-heading">
          <h2 class="team-page__section-title">
            {{ t('team.summary.title') }}
          </h2>
          <button
            class="team-page__overview-refresh"
            type="button"
            :aria-label="t('team.summary.refresh')"
            :title="t('team.summary.refresh')"
            @click="loadOverview"
          >
            <van-icon name="replay" aria-hidden="true" />
          </button>
        </div>
        <dl class="team-page__summary-grid">
          <div
            v-for="item in teamSummary"
            :key="item.label"
            class="team-page__summary-item"
          >
            <dt class="team-page__summary-label">
              <van-icon :name="item.icon" aria-hidden="true" />
              <span>{{ t(item.label) }}</span>
            </dt>
            <dd class="team-page__summary-value">{{ item.value }}</dd>
          </div>
        </dl>

        <div class="team-page__tier-progress">
          <div class="team-page__tier-heading">
            <strong>
              {{
                t('team.summary.currentRate', {
                  rate: currentTierRate,
                  tier: formatReferralTier(referralTier),
                })
              }}
            </strong>
            <span>
              {{
                t(
                  autoTier
                    ? 'team.summary.autoTierEnabled'
                    : 'team.summary.autoTierDisabled',
                )
              }}
            </span>
          </div>
          <p v-if="highestTier" class="team-page__tier-terminal">
            {{ t('team.summary.highestTier') }}
          </p>
          <template v-else>
            <div class="team-page__tier-progress-copy">
              <span>
                {{
                  t('team.summary.nextProgress', {
                    count: qualifiedReferralCount,
                    threshold: nextTierThreshold,
                    tier: formatReferralTier(nextTier),
                  })
                }}
              </span>
              <span>
                {{
                  t('team.summary.remaining', {
                    count: nextTierRemaining,
                  })
                }}
              </span>
            </div>
            <van-progress
              :percentage="tierProgressPercentage"
              :show-pivot="false"
              stroke-width="6"
            />
          </template>
        </div>
      </section>

      <section
        class="team-page__customers"
        :aria-label="t('team.customers.title')"
      >
        <div class="team-page__customer-heading">
          <div>
            <h2 class="team-page__section-title">
              {{ t('team.customers.title') }}
            </h2>
            <p class="team-page__section-caption">
              {{
                t('team.customers.caption', {
                  level: `L${activeLevel}`,
                })
              }}
            </p>
          </div>
          <span class="team-page__customer-count">
            {{
              t('team.customers.count', {
                count: activeTeam.customers.length,
              })
            }}
          </span>
        </div>

        <div
          class="team-page__level-tabs"
          role="tablist"
          :aria-label="t('team.customers.levels')"
        >
          <button
            v-for="team in teamLevelOptions"
            :id="`team-level-tab-${team.level}`"
            :key="team.level"
            class="team-page__level-tab"
            :class="{
              'team-page__level-tab--active': activeLevel === team.level,
            }"
            type="button"
            role="tab"
            :aria-controls="`team-level-panel-${team.level}`"
            :aria-selected="activeLevel === team.level"
            @click="activeLevel = team.level"
          >
            <span class="team-page__level-name">L{{ team.level }}</span>
            <span class="team-page__level-total">
              {{ team.registered }} {{ t('team.customers.registeredShort') }}
            </span>
          </button>
        </div>

        <div
          :id="`team-level-panel-${activeLevel}`"
          class="team-page__level-panel"
          role="tabpanel"
          :aria-labelledby="`team-level-tab-${activeLevel}`"
        >
          <dl class="team-page__level-summary">
            <div class="team-page__level-metric">
              <dt>{{ t('team.customers.registeredValid') }}</dt>
              <dd>
                {{ activeTeam.registered }}/{{ activeTeam.valid ?? '--' }}
              </dd>
            </div>
            <div class="team-page__level-metric">
              <dt>{{ t('team.customers.commission') }}</dt>
              <dd>{{ activeTeam.commissionRate }}%</dd>
            </div>
            <div class="team-page__level-metric">
              <dt>{{ t('team.customers.totalEarned') }}</dt>
              <dd><span>₦</span>{{ activeTeam.totalEarned }}</dd>
            </div>
          </dl>

          <van-pull-refresh
            v-model="membersRefreshing"
            class="team-page__member-refresh"
            :disabled="membersLoading"
            :aria-busy="membersPending"
            @refresh="loadMembers(true)"
          >
            <van-list
              v-model:error="membersError"
              v-model:loading="membersLoading"
              class="team-page__member-loader"
              :error-text="t('team.customers.retry')"
              :finished="membersFinished"
              :finished-text="
                activeTeam.customers.length ? t('team.customers.finished') : ''
              "
              :immediate-check="false"
              :loading-text="t('team.customers.loading')"
              @load="loadMembers()"
            >
              <div class="team-page__customer-list" aria-live="polite">
                <article
                  v-for="customer in activeTeam.customers"
                  :key="customer.key"
                  class="team-page__customer"
                >
                  <div class="team-page__customer-identity">
                    <span class="team-page__avatar" aria-hidden="true">
                      <img
                        v-if="customer.avatarUrl"
                        :src="customer.avatarUrl"
                        alt=""
                      />
                      <template v-else>{{ customer.initial }}</template>
                    </span>
                    <div class="team-page__customer-copy">
                      <h3 class="team-page__customer-name">
                        {{ customer.name }}
                      </h3>
                      <p class="team-page__customer-phone">
                        {{ customer.phone }}
                      </p>
                      <span
                        v-if="activeLevel === 1 && customer.qualified != null"
                        class="team-page__customer-qualification"
                        :class="{
                          'team-page__customer-qualification--qualified':
                            customer.qualified,
                        }"
                      >
                        {{
                          t(
                            customer.qualified
                              ? 'team.customers.qualified'
                              : 'team.customers.notQualified',
                          )
                        }}
                      </span>
                    </div>
                    <span class="team-page__customer-level">
                      L{{ activeLevel }}
                    </span>
                  </div>
                  <p class="team-page__joined-at">
                    <van-icon name="clock-o" aria-hidden="true" />
                    {{ t('team.customers.joinedAt') }} {{ customer.joinedAt }}
                  </p>
                  <dl class="team-page__customer-finance">
                    <div>
                      <dt>{{ t('team.customers.deposit') }}</dt>
                      <dd><span>₦</span>{{ customer.deposit }}</dd>
                    </div>
                    <div>
                      <dt>{{ t('team.customers.withdrawal') }}</dt>
                      <dd><span>₦</span>{{ customer.withdrawal }}</dd>
                    </div>
                  </dl>
                </article>
              </div>

              <EmptyState
                v-if="
                  membersFinished &&
                  !membersLoading &&
                  !membersError &&
                  activeTeam.customers.length === 0
                "
                class="team-page__member-empty"
                :description="t('team.customers.empty')"
                icon="search"
              />
            </van-list>
          </van-pull-refresh>
        </div>
      </section>
    </div>
  </main>
</template>

<style scoped lang="scss">
.team-page {
  &__content {
    display: grid;
    gap: 20px;
    padding: 16px var(--page-inset) 24px;
  }

  &__invitation,
  &__overview,
  &__overview-status,
  &__customers {
    padding: 0;
    background: transparent;
  }

  &__invitation {
    padding: 16px 18px;
    background: var(--color-surface);
    border-radius: var(--radius-card);
    box-shadow: var(--shadow-panel);
  }

  &__overview-status {
    display: grid;
    place-items: center;
    min-height: 88px;
  }

  &__overview-refresh {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    margin-left: auto;
    font-size: 18px;
    color: var(--color-text-2);
    cursor: pointer;
    background: transparent;
    border: 0;
  }

  &__section-heading {
    display: flex;
    gap: 8px;
    align-items: center;
  }

  &__section-title {
    margin: 0;
    font-size: 20px;
    font-weight: 550;
    line-height: 1.3;
    letter-spacing: 0;
  }

  &__section-caption {
    margin: 2px 0 0;
    font-size: 13px;
    line-height: 1.4;
    color: var(--color-text-2);
  }

  &__invitation-fields {
    display: grid;
    gap: 10px;
  }

  &__invitation-field {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 44px;
    gap: 4px 10px;
    align-items: center;
  }

  &__field-label {
    grid-column: 1;
    font-size: 12px;
    color: var(--color-text-2);
  }

  &__code {
    grid-column: 1;
    font-size: 28px;
    font-weight: 500;
    line-height: 1.3;
    letter-spacing: 0.1em;
  }

  &__link {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    line-height: 1.35;
    white-space: nowrap;
  }

  &__copy {
    display: grid;
    grid-row: 1 / 3;
    grid-column: 2;
    place-items: center;
    width: 44px;
    height: 44px;
    font-size: 20px;
    color: var(--color-text);
    cursor: pointer;
    background: var(--color-surface-soft);
    border: 0;
    border-radius: var(--radius-icon);
  }

  &__summary-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px 24px;
    margin: 12px 0 18px;
  }

  &__summary-item {
    display: flex;
    flex-direction: column;
    gap: 6px;
    min-width: 0;
  }

  &__summary-label {
    font-size: 12px;
    line-height: 1.5;
    color: var(--color-text-2);

    .van-icon {
      display: none;
    }
  }

  &__summary-value {
    margin: auto 0 0;
    font-size: 27px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
    line-height: 1.15;
  }

  &__tier-progress {
    display: grid;
    gap: 10px;
    padding: 14px 0 0;
    border-top: 1px solid var(--color-edge);
  }

  &__tier-heading,
  &__tier-progress-copy {
    display: flex;
    gap: 8px;
    align-items: center;
    justify-content: space-between;
    font-size: 12px;
    line-height: 1.4;
  }

  &__tier-heading strong {
    color: var(--color-warning);
  }

  &__tier-heading span,
  &__tier-progress-copy,
  &__tier-terminal {
    color: var(--color-text-2);
  }

  &__tier-terminal {
    margin: 0;
    font-size: 12px;
  }

  &__customer-heading {
    display: flex;
    gap: 8px;
    align-items: flex-start;
    justify-content: space-between;
  }

  &__customer-count {
    flex: 0 0 auto;
    padding: 3px 6px;
    font-size: 13px;
    color: var(--color-info);
    background: color-mix(in srgb, var(--color-info) 11%, transparent);
    border: 1px solid color-mix(in srgb, var(--color-info) 22%, transparent);
    border-radius: 5px;
  }

  &__level-tabs {
    display: flex;
    gap: 4px;
    padding: 4px;
    margin-top: 14px;
    background: var(--color-recessed);
    border-radius: 12px;
  }

  &__level-tab {
    display: grid;
    flex: 1;
    gap: 3px;
    min-width: 0;
    min-height: 48px;
    padding: 4px 3px;
    font: inherit;
    color: var(--color-text-2);
    cursor: pointer;
    background: transparent;
    border: 0;
    border-radius: 5px;

    &--active {
      color: var(--color-on-primary);
      background: var(--color-accent);
      box-shadow: var(--shadow-panel);
    }

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 1px;
    }
  }

  &__level-name {
    font-size: 17px;
    font-weight: 700;
  }

  &__level-total {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 12px;
    white-space: nowrap;
  }

  &__level-panel {
    margin-top: 6px;
  }

  &__level-summary {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    margin: 0;
    background: color-mix(in srgb, var(--color-canvas) 22%, transparent);
    border: 1px solid color-mix(in srgb, var(--color-text) 7%, transparent);
    border-radius: var(--radius-card);
  }

  &__level-metric {
    display: grid;
    gap: 3px;
    min-width: 0;
    padding: 7px 4px;
    text-align: center;

    & + & {
      border-left: 1px solid
        color-mix(in srgb, var(--color-text) 7%, transparent);
    }

    dt {
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 12px;
      line-height: 1.3;
      color: var(--color-text-2);
      white-space: nowrap;
    }

    dd {
      min-width: 0;
      margin: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 16px;
      font-weight: 680;
      white-space: nowrap;

      span {
        margin-right: 2px;
        font-size: 12px;
        color: var(--color-text-2);
      }
    }
  }

  &__customer-list {
    display: grid;
    gap: 4px;
    margin-top: 6px;
  }

  &__customer {
    padding: 18px 0;
    border-bottom: 1px solid var(--color-edge);
  }

  &__customer-identity {
    display: grid;
    grid-template-columns: 36px minmax(0, 1fr) auto;
    gap: 6px;
    align-items: center;
  }

  &__avatar {
    display: grid;
    place-items: center;
    width: 36px;
    height: 36px;
    font-size: 15px;
    font-weight: 700;
    color: var(--color-on-primary);
    background: var(--color-accent);
    border-radius: 50%;

    img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      border-radius: inherit;
    }
  }

  &__customer-copy {
    min-width: 0;
  }

  &__customer-name {
    margin: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 16px;
    font-weight: 650;
    line-height: 1.35;
    white-space: nowrap;
  }

  &__customer-phone {
    margin: 2px 0 0;
    font-size: 13px;
    color: var(--color-text-2);
  }

  &__customer-qualification {
    display: inline-block;
    margin-top: 2px;
    font-size: 12px;
    color: var(--color-text-3);

    &--qualified {
      color: var(--color-success);
    }
  }

  &__customer-level {
    padding: 4px 7px;
    font-size: 12px;
    font-weight: 700;
    color: var(--color-warning);
    background: color-mix(in srgb, var(--color-warning) 10%, transparent);
    border: 1px solid color-mix(in srgb, var(--color-warning) 20%, transparent);
    border-radius: 5px;
  }

  &__joined-at {
    display: flex;
    gap: 4px;
    align-items: center;
    margin: 5px 0 0 42px;
    font-size: 12px;
    color: var(--color-text-3);
  }

  &__customer-finance {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
    margin: 12px 0 0;

    div {
      padding: 0;
      background: transparent;
      border: 0;
    }

    dt {
      font-size: 12px;
      color: var(--color-text-2);
    }

    dd {
      margin: 4px 0 0;
      font-size: 16px;
      font-variant-numeric: tabular-nums;
    }
  }
}

.team-page__overview {
  padding: 0 2px;
}

.team-page__invitation-field + .team-page__invitation-field {
  padding-top: 10px;
  border-top: 1px solid var(--color-edge);
}

.team-page__member-refresh {
  min-height: calc(100dvh - var(--van-nav-bar-height) - 24px);
}
</style>
