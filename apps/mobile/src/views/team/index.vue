<script setup lang="ts">
import type { TeamCustomer as TeamCustomerResponse } from '#/api/core';

import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import { getTeamCustomers, getTeamOverview } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { formatNairaString } from '#/utils/money';

type TeamLevel = 1 | 2 | 3;

interface TeamCustomer {
  deposit: string;
  initial: string;
  joinedAt: string;
  key: string;
  name: string;
  phone: string;
  withdrawal: string;
}

interface TeamLevelSummary {
  commissionRate: string;
  level: TeamLevel;
  registered: number;
  totalEarned: string;
  valid: number;
}

const activeLevel = ref<TeamLevel>(1);
const invitationCode = ref('');
const router = useRouter();
const { locale, t } = useI18n();
const activeCustomers = ref<TeamCustomer[]>([]);
const teamSize = ref('28');
const teamSummary = computed(
  () =>
    [
      {
        icon: 'friends-o',
        label: 'team.summary.teamSize',
        value: teamSize.value,
      },
      { icon: 'passed', label: 'team.summary.depositCustomers', value: '16' },
      { icon: 'add-o', label: 'team.summary.todayTeamSize', value: '3' },
      { icon: 'fire-o', label: 'team.summary.todayValidSize', value: '2' },
    ] as const,
);
const teamLevels = reactive<Record<TeamLevel, TeamLevelSummary>>({
  1: {
    commissionRate: '10%',
    level: 1,
    registered: 12,
    totalEarned: '3,400.00',
    valid: 8,
  },
  2: {
    commissionRate: '2%',
    level: 2,
    registered: 9,
    totalEarned: '620.00',
    valid: 5,
  },
  3: {
    commissionRate: '1%',
    level: 3,
    registered: 7,
    totalEarned: '180.00',
    valid: 3,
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
    deposit: formatAmount(customer.depositTotal),
    initial: [...customer.nickname][0] ?? '',
    joinedAt: customer.registrationTime,
    key,
    name: customer.nickname,
    phone: customer.phone,
    withdrawal: formatAmount(customer.withdrawTotal),
  };
}

function formatAmount(value: string) {
  return formatNairaString(value, locale.value).replace(/^\D+/u, '');
}

async function loadOverview() {
  const overview = await getTeamOverview();
  invitationCode.value = overview.invitationCode;
  teamSize.value = overview.totalTeamSize;
  teamLevels[1].registered = Number(overview.level1Count);
  teamLevels[2].registered = Number(overview.level2Count);
  teamLevels[3].registered = Number(overview.level3Count);
  teamLevels[1].valid = Number(overview.qualifiedDirectReferralCount);
}

let requestId = 0;
async function loadMembers(level: TeamLevel) {
  const id = ++requestId;
  const firstPage = await getTeamCustomers(level, 1);
  const pages = [firstPage];
  for (let current = 2; current <= firstPage.totalPage; current += 1) {
    if (id !== requestId || level !== activeLevel.value) return;
    pages.push(await getTeamCustomers(level, current));
  }
  if (id !== requestId || level !== activeLevel.value) return;
  activeCustomers.value = pages.flatMap((page) =>
    page.list.map((customer, index) =>
      mapCustomer(customer, `${page.currentPage}-${index}`),
    ),
  );
}

onMounted(() => {
  void loadOverview().catch(() => undefined);
  void loadMembers(activeLevel.value).catch(() => undefined);
});
watch(activeLevel, (level) => {
  activeCustomers.value = [];
  void loadMembers(level).catch(() => undefined);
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
              <dd>{{ activeTeam.registered }}/{{ activeTeam.valid }}</dd>
            </div>
            <div class="team-page__level-metric">
              <dt>{{ t('team.customers.commission') }}</dt>
              <dd>{{ activeTeam.commissionRate }}</dd>
            </div>
            <div class="team-page__level-metric">
              <dt>{{ t('team.customers.totalEarned') }}</dt>
              <dd><span>₦</span>{{ activeTeam.totalEarned }}</dd>
            </div>
          </dl>

          <div class="team-page__customer-list" aria-live="polite">
            <article
              v-for="customer in activeTeam.customers"
              :key="customer.key"
              class="team-page__customer"
            >
              <div class="team-page__customer-identity">
                <span class="team-page__avatar" aria-hidden="true">
                  {{ customer.initial }}
                </span>
                <div class="team-page__customer-copy">
                  <h3 class="team-page__customer-name">{{ customer.name }}</h3>
                  <p class="team-page__customer-phone">{{ customer.phone }}</p>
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
