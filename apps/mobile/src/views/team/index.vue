<script setup lang="ts">
import type { TeamCustomer as TeamCustomerResponse } from '#/api/core';

import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { formatDateTime } from '@vben/utils';
import { Decimal, toPlainString } from '@vben/utils/decimal';

import { getTeamCustomers, getTeamOverview } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';

/** 团队相对当前客户的推荐层级，只支持 1、2、3。 */
type TeamLevel = 1 | 2 | 3;

/** 团队成员列表的展示模型，金额和注册时间已格式化，身份信息来自脱敏响应。 */
interface TeamCustomer {
  /** 可选的团队客户头像地址。 */
  avatarUrl?: string;
  /** 累计成功充值入账金额的 NGN 格式化文本，不含赠金与推荐奖励。 */
  deposit: string;
  /** 脱敏昵称的首个 Unicode 字符，用于无头像时展示。 */
  initial: string;
  /** 按当前显示时区格式化后的注册时间文本。 */
  joinedAt: string;
  /** 本次成员列表渲染的稳定行键，不是服务端客户 ID。 */
  key: string;
  /** 服务端脱敏后的客户昵称。 */
  name: string;
  /** 服务端合并区号并脱敏后的电话显示文本。 */
  phone: string;
  /** 是否为合格直推；仅一级团队返回该判断。 */
  qualified?: boolean;
  /** 累计已支付提现申请金额的 NGN 格式化文本，包含手续费。 */
  withdrawal: string;
}

/** 某一级团队的页面汇总，数值已格式化，未加载时可使用占位文本。 */
interface TeamLevelSummary {
  /** 该层推荐奖励百分比的显示文本；未加载时为 --。 */
  commissionRate: string;
  /** 相对当前客户的推荐层级。 */
  level: TeamLevel;
  /** 该层注册人数的显示文本。 */
  registered: string;
  /** 该层累计推荐奖励的 NGN 显示文本；未加载时为 --。 */
  totalEarned: string;
  /** 一级团队合格直推人数的显示文本；二、三级不适用，值为 null。 */
  valid: null | string;
}

const activeLevel = ref<TeamLevel>(1);
const invitationCode = ref('');
const router = useRouter();
const { locale, t } = useI18n();
const activeCustomers = ref<TeamCustomer[]>([]);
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
const nextTierThreshold = ref(0);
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
  const threshold = nextTierThreshold.value;
  const count = new Decimal(qualifiedReferralCount.value);
  if (highestTier.value || threshold <= 0) return 100;
  return Decimal.min(
    100,
    Decimal.max(
      0,
      count
        .dividedBy(threshold)
        .times(100)
        .toDecimalPlaces(0, Decimal.ROUND_HALF_UP),
    ),
  ).toNumber();
});

function formatReferralRate(rate: string) {
  return toPlainString(new Decimal(rate));
}
const teamLevels = reactive<Record<TeamLevel, TeamLevelSummary>>({
  1: {
    commissionRate: '--',
    level: 1,
    registered: '0',
    totalEarned: '--',
    valid: '0',
  },
  2: {
    commissionRate: '--',
    level: 2,
    registered: '0',
    totalEarned: '--',
    valid: null,
  },
  3: {
    commissionRate: '--',
    level: 3,
    registered: '0',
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
  return new Intl.NumberFormat(locale.value, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(toPlainString(new Decimal(value)));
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
    referralTier.value = overview.referralTier;
    autoTier.value = overview.autoTier;
    currentTierRate.value = overview.currentTierRate;
    highestTier.value = overview.highestTier;
    nextTier.value = overview.nextTier ?? '';
    nextTierRemaining.value = overview.nextTierRemaining ?? '0';
    nextTierThreshold.value = overview.nextTierThreshold ?? 0;
    teamLevels[1].registered = overview.level1Count;
    teamLevels[2].registered = overview.level2Count;
    teamLevels[3].registered = overview.level3Count;
    teamLevels[1].commissionRate = overview.level1CommissionRate;
    teamLevels[2].commissionRate = overview.level2CommissionRate;
    teamLevels[3].commissionRate = overview.level3CommissionRate;
    teamLevels[1].totalEarned = formatAmount(overview.level1TotalEarned);
    teamLevels[2].totalEarned = formatAmount(overview.level2TotalEarned);
    teamLevels[3].totalEarned = formatAmount(overview.level3TotalEarned);
    teamLevels[1].valid = overview.qualifiedDirectReferralCount;
    overviewAvailable.value = true;
  } catch {
    // 此 catch 同时覆盖请求与本地映射，不能将所有异常都视为已由请求层反馈。
  } finally {
    overviewLoading.value = false;
  }
}

let requestId = 0;
/** 请求绑定当前推荐层级与世代；切换层级后旧响应不能追加到新列表，也不能结束新请求的加载状态。 */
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
  activeCustomers.value = [];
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
        <div class="team-page__section-heading">
          <span class="team-page__section-icon" aria-hidden="true">
            <van-icon name="share-o" />
          </span>
          <div>
            <h1 class="team-page__section-title">
              {{ t('team.invitation.title') }}
            </h1>
            <p class="team-page__section-caption">
              {{ t('team.invitation.caption') }}
            </p>
          </div>
        </div>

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
          <span class="team-page__section-icon" aria-hidden="true">
            <van-icon name="cluster-o" />
          </span>
          <div>
            <h2 class="team-page__section-title">
              {{ t('team.summary.title') }}
            </h2>
            <p class="team-page__section-caption">{{ t('team.subtitle') }}</p>
          </div>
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
                  rate: formatReferralRate(currentTierRate),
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

              <van-empty
                v-if="
                  membersFinished &&
                  !membersLoading &&
                  !membersError &&
                  activeTeam.customers.length === 0
                "
                class="team-page__member-empty"
                :description="t('team.customers.empty')"
                image="search"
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
    gap: 8px;
    padding: 12px 10px 20px;
  }

  &__invitation,
  &__overview,
  &__overview-status,
  &__customers {
    padding: 10px;
    background: var(--color-surface);
    border: 1px solid rgb(255 255 255 / 8%);
    border-radius: 8px;
  }

  &__invitation {
    background:
      linear-gradient(135deg, rgb(251 111 48 / 16%), transparent 52%),
      var(--color-surface);
  }

  &__overview-status {
    display: grid;
    place-items: center;
    min-height: 88px;
  }

  &__overview-refresh {
    display: grid;
    flex: 0 0 auto;
    place-items: center;
    width: 34px;
    height: 34px;
    padding: 0;
    margin-left: auto;
    font-size: 16px;
    color: var(--color-primary);
    cursor: pointer;
    background: transparent;
    border: 0;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__section-heading {
    display: flex;
    gap: 8px;
    align-items: center;
  }

  &__section-icon {
    display: grid;
    flex: 0 0 auto;
    place-items: center;
    width: 34px;
    height: 34px;
    font-size: 18px;
    color: var(--color-primary);
    background: rgb(251 111 48 / 13%);
    border: 1px solid rgb(251 111 48 / 24%);
    border-radius: 8px;
  }

  &__section-title {
    margin: 0;
    font-size: 18px;
    font-weight: 680;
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
    gap: 4px;
    margin-top: 8px;
  }

  &__invitation-field {
    display: grid;
    grid-template-columns: minmax(72px, auto) minmax(0, 1fr) 34px;
    gap: 6px;
    align-items: center;
    min-height: 44px;
    padding: 4px 4px 4px 8px;
    background: rgb(13 15 53 / 28%);
    border: 1px solid rgb(255 255 255 / 8%);
    border-radius: 6px;
  }

  &__field-label {
    font-size: 14px;
    color: var(--color-text-2);
  }

  &__code {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 19px;
    font-weight: 720;
    color: var(--color-warning);
    white-space: nowrap;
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
    place-items: center;
    width: 34px;
    height: 34px;
    padding: 0;
    font-size: 16px;
    color: var(--color-primary);
    cursor: pointer;
    background: rgb(251 111 48 / 10%);
    border: 1px solid rgb(251 111 48 / 24%);
    border-radius: 6px;

    &:focus-visible {
      outline: 2px solid var(--color-focus);
      outline-offset: 2px;
    }
  }

  &__summary-grid {
    display: grid;
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 3px;
    margin: 8px 0 0;
  }

  &__summary-item {
    display: grid;
    gap: 4px;
    align-content: center;
    justify-items: center;
    min-width: 0;
    min-height: 72px;
    padding: 6px 2px;
    text-align: center;
    background: rgb(13 15 53 / 24%);
    border: 1px solid rgb(255 255 255 / 7%);
    border-radius: 6px;
  }

  &__summary-label {
    display: grid;
    gap: 4px;
    place-items: center;
    min-width: 0;
    font-size: 12px;
    line-height: 1.25;
    color: var(--color-text-2);

    .van-icon {
      flex: 0 0 auto;
      font-size: 13px;
      color: var(--color-info);
    }
  }

  &__summary-value {
    margin: 0;
    font-size: 21px;
    font-weight: 720;
    line-height: 1;
  }

  &__tier-progress {
    display: grid;
    gap: 8px;
    padding: 10px;
    margin-top: 8px;
    background: rgb(13 15 53 / 24%);
    border: 1px solid rgb(255 255 255 / 7%);
    border-radius: 6px;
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
    background: rgb(103 214 197 / 11%);
    border: 1px solid rgb(103 214 197 / 22%);
    border-radius: 5px;
  }

  &__level-tabs {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 3px;
    padding: 3px;
    margin-top: 8px;
    background: rgb(13 15 53 / 26%);
    border-radius: 7px;
  }

  &__level-tab {
    display: grid;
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
      box-shadow: 0 5px 14px rgb(13 15 53 / 24%);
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
    background: rgb(13 15 53 / 22%);
    border: 1px solid rgb(255 255 255 / 7%);
    border-radius: 6px;
  }

  &__level-metric {
    display: grid;
    gap: 3px;
    min-width: 0;
    padding: 7px 4px;
    text-align: center;

    & + & {
      border-left: 1px solid rgb(255 255 255 / 7%);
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
    padding: 8px;
    background: rgb(13 15 53 / 22%);
    border: 1px solid rgb(255 255 255 / 7%);
    border-radius: 7px;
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
    background: rgb(231 195 145 / 10%);
    border: 1px solid rgb(231 195 145 / 20%);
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
    gap: 4px;
    margin: 6px 0 0;

    div {
      display: grid;
      gap: 3px;
      padding: 6px;
      background: rgb(255 255 255 / 4%);
      border-radius: 5px;
    }

    dt {
      font-size: 12px;
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 15px;
      font-weight: 650;
      white-space: nowrap;

      span {
        margin-right: 2px;
        font-size: 12px;
        color: var(--color-text-2);
      }
    }
  }
}

:root.van-theme-light .team-page {
  &__invitation,
  &__overview,
  &__overview-status,
  &__customers {
    border-color: rgb(13 15 53 / 8%);
  }

  &__invitation-field,
  &__summary-item,
  &__level-tabs,
  &__level-summary,
  &__customer {
    background: rgb(13 15 53 / 4%);
    border-color: rgb(13 15 53 / 8%);
  }

  &__level-metric + .team-page__level-metric {
    border-color: rgb(13 15 53 / 8%);
  }

  &__customer-finance div {
    background: rgb(13 15 53 / 4%);
  }
}

@media (max-width: 359px) {
  .team-page {
    &__content {
      padding-inline: 8px;
    }

    &__invitation,
    &__overview,
    &__customers {
      padding: 14px;
    }

    &__invitation-field {
      grid-template-columns: minmax(58px, auto) minmax(0, 1fr) 36px;
      gap: 7px;
    }

    &__level-metric {
      padding-inline: 4px;
    }
  }
}
</style>
