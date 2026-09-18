<script setup lang="ts">
import type { FinanceApi } from '#/api/core';

import { computed, onMounted, ref, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRoute, useRouter } from 'vue-router';

import { Decimal, toPlainString } from '@vben/utils/decimal';

import axios from 'axios';

import { getDepositCatalog, initiateDeposit } from '#/api/core';
import NavBar from '#/components/nav-bar/index.vue';
import { useAuthStore } from '#/stores';
import { formatNairaString } from '#/utils/money';

const { locale, t } = useI18n();
const auth = useAuthStore();
const route = useRoute();
const router = useRouter();
const catalogError = ref(false);
const catalogLoading = ref(false);
const depositAmountOptions = ref<FinanceApi.DepositAmount[]>([]);
const submitting = ref(false);
const selectedAmount = ref('');
const selectedPaymentChannelId = ref('');
const submissionError = ref(false);
const selectedOption = computed(() =>
  depositAmountOptions.value.find(
    ({ amount }) => amount === selectedAmount.value,
  ),
);
const paymentChannels = computed(() => selectedOption.value?.channels ?? []);
const selectedPaymentChannel = computed(() =>
  paymentChannels.value.find(({ id }) => id === selectedPaymentChannelId.value),
);
const depositCredit = computed(() =>
  toPlainString(
    new Decimal(selectedOption.value?.amount ?? '0.00').plus(
      selectedOption.value?.gift ?? '0.00',
    ),
  ),
);
const canSubmit = computed(
  () =>
    Boolean(selectedOption.value) &&
    Boolean(selectedPaymentChannel.value) &&
    !submitting.value,
);

function formatMoney(amount: string) {
  return formatNairaString(amount, locale.value);
}

function hasPositiveGift(gift: string) {
  return new Decimal(gift).gt(0);
}

async function loadCatalog() {
  if (catalogLoading.value) return;
  catalogLoading.value = true;
  catalogError.value = false;
  try {
    const catalog = await getDepositCatalog();
    depositAmountOptions.value = catalog.amounts;
    selectedAmount.value = catalog.amounts[0]?.amount ?? '';
  } catch {
    depositAmountOptions.value = [];
    selectedAmount.value = '';
    selectedPaymentChannelId.value = '';
    catalogError.value = true;
  } finally {
    catalogLoading.value = false;
  }
}

/** 发起充值，并按 Server 返回的状态进入收银台或定位记录；本地提交锁只防当前页面重复点击。 */
async function submitDeposit() {
  if (!canSubmit.value) return;
  submitting.value = true;
  submissionError.value = false;
  /** 充值发起后返回记录页时携带的定位条件。 */
  let historyQuery:
    | {
        /** 需要突出显示的充值交易编号；发起失败后仅返回列表时省略。 */
        transactionNo?: string;
      }
    | undefined;
  try {
    const href = router.resolve({
      name: 'deposit',
      query: { paymentReturn: '1' },
    }).href;
    const result = await initiateDeposit({
      amount: selectedAmount.value,
      paymentChannelId: selectedPaymentChannelId.value,
      redirectUrl: new URL(href, window.location.origin).href,
    });
    // Provider 回调可能早于发起响应，已观察到 PAID 时无需再打开收银台。
    if (result.status === 'PAID') {
      showToast({ message: t('deposit.completed'), type: 'success' });
      await auth.getUserInfo();
      historyQuery = { transactionNo: result.transactionNo };
    } else if (result.checkoutUrl) {
      window.location.assign(result.checkoutUrl);
    }
  } catch (error: unknown) {
    if (axios.isAxiosError(error) && !error.response) {
      showToast({ message: t('deposit.unknownResult'), type: 'fail' });
      historyQuery = {};
    } else {
      await loadCatalog();
      submissionError.value = true;
    }
  } finally {
    submitting.value = false;
  }
  if (historyQuery) {
    await router.replace({ name: 'deposit-records', query: historyQuery });
  }
}

watch(selectedOption, (option) => {
  submissionError.value = false;
  if (
    option?.channels.some(({ id }) => id === selectedPaymentChannelId.value)
  ) {
    return;
  }
  selectedPaymentChannelId.value = option?.channels[0]?.id ?? '';
});

onMounted(() => {
  // 返回参数只表示从 Provider 导航回来，不是付款证明；记录页负责重新读取业务状态。
  if (route.query.paymentReturn === '1') {
    void auth
      .getUserInfo()
      .catch(() => undefined)
      .then(() => router.replace({ name: 'deposit-records' }));
    return;
  }
  void loadCatalog();
  if (auth.authenticated) void auth.getUserInfo();
});
</script>

<template>
  <main class="mobile-page deposit-page">
    <NavBar left-arrow :title="t('deposit.title')">
      <template #right>
        <RouterLink
          class="deposit-page__records"
          :to="{ name: 'deposit-records' }"
          :aria-label="t('deposit.records')"
        >
          <van-icon name="records-o" aria-hidden="true" />
        </RouterLink>
      </template>
    </NavBar>

    <form
      class="mobile-page__content deposit-page__content"
      @submit.prevent="submitDeposit"
    >
      <section
        class="deposit-page__balance"
        :aria-label="t('deposit.availableBalance')"
      >
        <span class="deposit-page__balance-icon" aria-hidden="true">
          <van-icon name="balance-o" />
        </span>
        <span class="deposit-page__balance-copy">
          <span class="deposit-page__eyebrow">
            {{ t('deposit.availableBalance') }}
          </span>
          <strong class="deposit-page__balance-value">
            {{ formatMoney(auth.userInfo?.balance ?? '0.00') }}
          </strong>
        </span>
        <span class="deposit-page__currency">NGN</span>
      </section>

      <section class="deposit-page__section">
        <h1 class="deposit-page__section-title">
          {{ t('deposit.amountOptions') }}
        </h1>
        <div
          v-if="depositAmountOptions.length"
          class="deposit-page__amount-grid"
          :aria-label="t('deposit.amountOptions')"
          role="group"
        >
          <button
            v-for="option in depositAmountOptions"
            :key="option.amount"
            class="deposit-page__amount-option"
            :class="{
              'deposit-page__amount-option--selected':
                option.amount === selectedAmount,
            }"
            type="button"
            :aria-pressed="option.amount === selectedAmount"
            @click="selectedAmount = option.amount"
          >
            <strong>{{ formatMoney(option.amount) }}</strong>
            <span v-if="hasPositiveGift(option.gift)">
              {{ t('deposit.giftValue', { amount: formatMoney(option.gift) }) }}
            </span>
          </button>
        </div>
        <van-loading v-else-if="catalogLoading" />
        <van-button
          v-else-if="catalogError"
          icon="replay"
          size="small"
          @click="loadCatalog"
        >
          {{ t('deposit.catalogRetry') }}
        </van-button>
        <van-empty v-else :description="t('deposit.catalogEmpty')" />
      </section>

      <section class="deposit-page__section">
        <h2 class="deposit-page__section-title">
          {{ t('deposit.paymentChannel') }}
        </h2>
        <div
          v-if="paymentChannels.length"
          class="deposit-page__channels"
          :aria-label="t('deposit.paymentChannel')"
          role="radiogroup"
        >
          <button
            v-for="channel in paymentChannels"
            :key="channel.id"
            class="deposit-page__channel"
            :class="{
              'deposit-page__channel--selected':
                channel.id === selectedPaymentChannelId,
            }"
            type="button"
            role="radio"
            :aria-checked="channel.id === selectedPaymentChannelId"
            @click="selectedPaymentChannelId = channel.id"
          >
            <span class="deposit-page__channel-icon" aria-hidden="true">
              <van-icon name="credit-pay" />
            </span>
            <strong class="deposit-page__channel-title">
              {{ channel.title }}
            </strong>
            <span class="deposit-page__channel-indicator" aria-hidden="true">
              <van-icon
                :name="
                  channel.id === selectedPaymentChannelId ? 'success' : 'circle'
                "
              />
            </span>
          </button>
        </div>
        <van-empty v-else :description="t('deposit.channelEmpty')" />
      </section>

      <dl class="deposit-page__summary">
        <div class="deposit-page__summary-row">
          <dt>{{ t('deposit.principal') }}</dt>
          <dd>{{ formatMoney(selectedOption?.amount ?? '0.00') }}</dd>
        </div>
        <div class="deposit-page__summary-row">
          <dt>{{ t('deposit.gift') }}</dt>
          <dd>+{{ formatMoney(selectedOption?.gift ?? '0.00') }}</dd>
        </div>
        <div class="deposit-page__summary-row deposit-page__summary-row--total">
          <dt>{{ t('deposit.credit') }}</dt>
          <dd>{{ formatMoney(depositCredit) }}</dd>
        </div>
      </dl>

      <van-notice-bar
        v-if="submissionError"
        left-icon="warning-o"
        :text="t('deposit.submitFailed')"
        wrapable
      />

      <div class="deposit-page__action">
        <van-button
          block
          class="deposit-page__submit"
          :disabled="!canSubmit"
          :loading="submitting"
          native-type="submit"
          type="primary"
        >
          {{ t('deposit.submit') }}
        </van-button>
      </div>
    </form>
  </main>
</template>

<style scoped lang="scss">
.deposit-page {
  &__records {
    display: grid;
    place-items: center;
    width: 44px;
    height: 44px;
    margin-right: calc(0px - var(--van-padding-md));
    font-size: 23px;
    color: var(--van-nav-bar-icon-color);
  }

  &__content,
  &__section,
  &__channels {
    display: grid;
  }

  &__content {
    gap: 24px;
  }

  &__balance {
    display: grid;
    grid-template-columns: 44px minmax(0, 1fr) auto;
    gap: 12px;
    align-items: center;
    padding: 4px 0 20px;
    border-bottom: 1px solid var(--color-border);
  }

  &__balance-icon,
  &__channel-icon {
    display: grid;
    place-items: center;
    color: var(--color-on-primary);
    background: var(--color-accent);
    border-radius: 8px;
  }

  &__balance-icon {
    width: 44px;
    height: 44px;
    font-size: 22px;
  }

  &__balance-copy {
    display: grid;
    min-width: 0;
  }

  &__eyebrow {
    font-size: 12px;
    line-height: 18px;
    color: var(--color-text-2);
  }

  &__balance-value {
    margin-top: 2px;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 24px;
    font-variant-numeric: tabular-nums;
    line-height: 32px;
    white-space: nowrap;
  }

  &__currency {
    align-self: end;
    padding-bottom: 5px;
    font-size: 11px;
    font-weight: 700;
    color: var(--color-success);
  }

  &__section {
    gap: 12px;
  }

  &__section-title {
    margin: 0;
    font-size: 15px;
    font-weight: 650;
    line-height: 22px;
    letter-spacing: 0;
  }

  &__amount-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  &__amount-option {
    display: grid;
    gap: 3px;
    place-items: center;
    min-width: 0;
    min-height: 48px;
    padding: 8px 6px;
    overflow: hidden;
    font-variant-numeric: tabular-nums;
    color: var(--color-text);
    cursor: pointer;
    background: var(--color-surface-alt);
    border: 1px solid transparent;
    border-radius: 8px;

    strong {
      max-width: 100%;
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 14px;
      line-height: 20px;
      white-space: nowrap;
    }

    span {
      overflow: hidden;
      text-overflow: ellipsis;
      font-size: 11px;
      line-height: 16px;
      white-space: nowrap;
    }

    &--selected {
      color: var(--color-on-primary);
      background: var(--color-primary);
      border-color: var(--color-primary);
    }
  }

  &__channels {
    gap: 8px;
  }

  &__channel {
    display: grid;
    grid-template-columns: 38px minmax(0, 1fr) 22px;
    gap: 12px;
    align-items: center;
    width: 100%;
    min-height: 62px;
    padding: 11px 14px;
    color: var(--color-text);
    text-align: left;
    cursor: pointer;
    background: var(--color-surface);
    border: 1px solid var(--color-border);
    border-radius: 8px;

    &--selected {
      background: color-mix(in srgb, var(--color-accent) 14%, transparent);
      border-color: var(--color-accent);
    }
  }

  &__channel-icon {
    width: 38px;
    height: 38px;
    font-size: 19px;
  }

  &__channel-title {
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 14px;
    line-height: 20px;
    white-space: nowrap;
  }

  &__channel-indicator {
    justify-self: end;
    font-size: 19px;
    color: var(--color-text-3);
  }

  &__channel--selected &__channel-indicator {
    color: var(--color-success);
  }

  &__summary {
    margin: 0;
    border-top: 1px solid var(--color-border);
    border-bottom: 1px solid var(--color-border);
  }

  &__summary-row {
    display: flex;
    gap: 16px;
    align-items: center;
    justify-content: space-between;
    min-height: 44px;
    font-size: 13px;
    line-height: 20px;

    & + & {
      border-top: 1px solid var(--color-border);
    }

    dt {
      color: var(--color-text-2);
    }

    dd {
      margin: 0;
      font-weight: 650;
      font-variant-numeric: tabular-nums;
      text-align: right;
    }

    &--total {
      min-height: 52px;

      dt,
      dd {
        color: var(--color-success);
      }

      dd {
        font-size: 18px;
      }
    }
  }

  &__action {
    position: sticky;
    bottom: 0;
    z-index: 1;
    padding: 10px 0 max(10px, env(safe-area-inset-bottom));
    margin: -10px 0 calc(0px - max(10px, env(safe-area-inset-bottom)));
    background: var(--color-canvas);
    border-top: 1px solid var(--color-border);
  }

  &__submit {
    min-height: 50px;
    font-weight: 700;
    border-radius: 8px;
  }

  &__amount-option:focus-visible,
  &__channel:focus-visible {
    outline: 2px solid var(--color-focus);
    outline-offset: 2px;
  }
}

@media (max-width: 359px) {
  .deposit-page {
    &__content {
      gap: 20px;
      padding-right: 12px;
      padding-left: 12px;
    }

    &__amount-grid {
      gap: 8px;
    }

    &__amount-option strong {
      font-size: 13px;
    }
  }
}
</style>
