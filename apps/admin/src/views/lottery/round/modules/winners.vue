<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { LotteryApi } from '#/api';

import { computed, nextTick, ref } from 'vue';

import { useAccess } from '@vben/access';
import { useVbenDrawer, VbenButton } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import { useNow } from '@vueuse/core';
import { ElAlert, ElButton, ElMessage, ElOption, ElSelect } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import {
  getLotteryNumbers,
  getLotteryParticipants,
  getLotteryRound,
  saveLotteryWinners,
} from '#/api';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

import {
  lotteryActivityMessageKeys,
  lotteryProgressMessageKeys,
} from '../message-keys';

interface WinnerForm {
  tier: number;
  kind: 'CUSTOMER' | 'VIRTUAL';
  customer?: LotteryApi.Participant;
  number?: string;
  dialCode: string;
  phone: string;
}
interface Selection extends LotteryApi.WinnerInput {
  key: string;
  dialCode: string;
  phone: string;
}

const emit = defineEmits<{ success: [] }>();
const { hasAccessByCodes } = useAccess();
const now = useNow({ interval: 1000 });
const detail = ref<LotteryApi.Detail>();
const selections = ref<Selection[]>([]);
const initial = ref<Selection[]>([]);
const initialForm = ref<WinnerForm>();
const candidates = ref<LotteryApi.Participant[]>([]);
const numbers = ref<LotteryApi.Entry[]>([]);
const customerLoading = ref(false);
const numberLoading = ref(false);
const customerFailed = ref(false);
const numberFailed = ref(false);
const customerFinished = ref(false);
const numberFinished = ref(false);
const failed = ref(false);
const saved = ref(false);
let customerPage = 1;
let numberPage = 1;
let phonePrefix = '';
let customerGeneration = 0;
let numberGeneration = 0;
let roundId = '';
const readonly = computed(
  () =>
    !hasAccessByCodes(['lottery:winners']) ||
    !detail.value ||
    detail.value.progressStatus === 'SETTLED' ||
    now.value.getTime() >= Date.parse(detail.value.drawTime),
);

const schema: VbenFormSchema<WinnerForm>[] = [
  {
    component: 'Select',
    fieldName: 'tier',
    label: $t('page.lottery.prizes'),
    rules: 'required',
    componentProps: () => ({
      options:
        detail.value?.prizes.map((prize) => ({
          value: prize.tier,
          label: $t('page.lottery.tier', { tier: prize.tier }),
        })) ?? [],
    }),
  },
  {
    component: 'Select',
    fieldName: 'kind',
    label: $t('page.lottery.winners'),
    rules: 'required',
    componentProps: {
      options: [
        { value: 'CUSTOMER', label: $t('page.lottery.real') },
        { value: 'VIRTUAL', label: $t('page.lottery.virtual') },
      ],
    },
  },
  {
    component: 'Select',
    fieldName: 'customer',
    label: $t('page.lottery.customer'),
    rules: 'required',
    dependencies: {
      resolve: ({ values }) => ({ if: values.kind === 'CUSTOMER' }),
      triggerFields: ['kind'],
    },
  },
  {
    component: 'Select',
    fieldName: 'number',
    label: $t('page.lottery.number'),
    rules: 'required',
    dependencies: {
      resolve: ({ values }) => ({
        if: values.kind === 'CUSTOMER',
        disabled: !values.customer,
      }),
      triggerFields: ['kind', 'customer'],
    },
  },
  {
    component: 'Select',
    fieldName: 'dialCode',
    label: $t('page.lottery.dialCode'),
    rules: 'required',
    componentProps: {
      options: [
        { label: '+234', value: '234' },
        { label: '+1', value: '1' },
      ],
    },
    dependencies: {
      resolve: ({ values }) => ({ if: values.kind === 'VIRTUAL' }),
      triggerFields: ['kind'],
    },
  },
  {
    component: 'Input',
    fieldName: 'phone',
    label: $t('page.lottery.phone'),
    rules: z.string().regex(/^[0-9]{1,15}$/u, {
      error: () => $t('page.lottery.phoneRequired'),
    }),
    componentProps: { maxlength: 15, inputmode: 'numeric' },
    dependencies: {
      resolve: ({ values }) => ({ if: values.kind === 'VIRTUAL' }),
      triggerFields: ['kind'],
    },
  },
];
const [Form, formApi] = useVbenForm<WinnerForm>({
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1 md:grid-cols-2',
  commonConfig: { componentProps: { class: 'w-full' }, labelWidth: 150 },
  handleSubmit: addWinner,
});

async function loadCustomers(reset = false) {
  if (reset) {
    customerGeneration++;
    customerPage = 1;
    customerFinished.value = false;
    candidates.value = [];
  }
  if (!reset && (customerLoading.value || customerFinished.value)) return;
  const generation = customerGeneration;
  customerLoading.value = true;
  customerFailed.value = false;
  try {
    const result = await getLotteryParticipants(roundId, {
      currentPage: customerPage,
      pageSize: 20,
      phone: phonePrefix,
    });
    if (generation !== customerGeneration) return;
    candidates.value.push(...result.list);
    customerFinished.value = candidates.value.length >= result.totalCount;
    customerPage++;
  } catch {
    if (generation === customerGeneration) customerFailed.value = true;
  } finally {
    if (generation === customerGeneration) customerLoading.value = false;
  }
}

function searchCustomers(value: string) {
  phonePrefix = value;
  void loadCustomers(true);
}

async function loadNumbers(reset = false) {
  if (reset) {
    numberGeneration++;
    numberPage = 1;
    numberFinished.value = false;
    numbers.value = [];
    await formApi.setFieldValue('number', undefined, false);
  }
  if (!reset && (numberLoading.value || numberFinished.value)) return;
  const values = await formApi.getValues();
  if (!values.customer) return;
  const generation = numberGeneration;
  numberLoading.value = true;
  numberFailed.value = false;
  try {
    const result = await getLotteryNumbers(roundId, {
      currentPage: numberPage,
      pageSize: 20,
      customerId: values.customer.customerId,
    });
    if (generation !== numberGeneration) return;
    numbers.value.push(...result.list);
    numberFinished.value = numbers.value.length >= result.totalCount;
    numberPage++;
  } catch {
    if (generation === numberGeneration) numberFailed.value = true;
  } finally {
    if (generation === numberGeneration) numberLoading.value = false;
  }
}

async function addWinner(values: WinnerForm) {
  if (readonly.value) return;
  const prize = detail.value?.prizes.find((item) => item.tier === values.tier);
  if (
    !prize ||
    selections.value.filter((item) => item.tier === values.tier).length >=
      prize.slotCount
  ) {
    ElMessage.error($t('page.lottery.prizeFull'));
    return;
  }
  if (values.kind === 'CUSTOMER') {
    if (!values.customer || !values.number) {
      ElMessage.error($t('page.lottery.numberRequired'));
      return;
    }
    if (selections.value.some((item) => item.number === values.number)) {
      ElMessage.error($t('page.lottery.numberUsed'));
      return;
    }
    selections.value.push({
      key: crypto.randomUUID(),
      tier: values.tier,
      customerId: values.customer.customerId,
      number: values.number,
      dialCode: values.customer.dialCode,
      phone: values.customer.phone,
    });
  } else {
    selections.value.push({
      key: crypto.randomUUID(),
      tier: values.tier,
      dialCode: values.dialCode,
      phone: values.phone,
    });
  }
  await formApi.reset({ values: { ...values, number: undefined, phone: '' } });
}

async function load() {
  failed.value = false;
  drawerApi.setState({ loading: true, showConfirmButton: false });
  try {
    detail.value = await getLotteryRound(roundId);
    const values = detail.value.winners.map((winner) => ({
      key: winner.id,
      id: winner.id,
      tier: winner.tier,
      number: winner.number,
      customerId: winner.customerId ?? undefined,
      dialCode: winner.dialCode,
      phone: winner.phone,
    }));
    selections.value = values;
    initial.value = structuredClone(values);
    if (!readonly.value) {
      await nextTick();
      await formApi.setValues(
        { tier: 1, kind: 'CUSTOMER', dialCode: '234', phone: '' },
        false,
      );
      initialForm.value = await formApi.getValues();
    }
    drawerApi.setState({ showConfirmButton: !readonly.value });
    if (!readonly.value) await loadCustomers(true);
  } catch {
    failed.value = true;
  } finally {
    drawerApi.setState({ loading: false });
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    if (saved.value) return true;
    const formChanged =
      !readonly.value &&
      initialForm.value !== undefined &&
      !isEqual(await formApi.getValues(), initialForm.value);
    return confirmDrawerClose(
      formChanged || !isEqual(selections.value, initial.value),
    );
  },
  async onConfirm() {
    if (readonly.value || failed.value) return;
    drawerApi.lock();
    try {
      const winners = selections.value.map(
        ({ id, tier, number, customerId, dialCode, phone }) => ({
          id,
          tier,
          number,
          customerId,
          dialCode,
          phone,
        }),
      );
      await saveLotteryWinners(roundId, winners);
      saved.value = true;
      ElMessage.success($t('page.lottery.saveSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    roundId = drawerApi.getData<{ id: string }>().id;
    saved.value = false;
    drawerApi.setState({ title: $t('page.lottery.winners') });
    await load();
  },
});
</script>

<template>
  <Drawer
    class="w-full md:max-w-4xl"
    :confirm-text="$t('page.lottery.saveWinners')"
    :show-confirm-button="!readonly && !failed"
  >
    <ElAlert
      v-if="failed"
      type="error"
      :title="$t('page.lottery.loadFailed')"
      :closable="false"
    >
      <ElButton @click="load">
        {{ $t('page.lottery.retry') }}
      </ElButton>
    </ElAlert>
    <template v-else-if="detail">
      <p class="lottery-winners__hint">
        {{ $t('page.lottery.progress') }}:
        {{ $t(lotteryProgressMessageKeys[detail.progressStatus]) }} ·
        {{ $t('page.lottery.activity') }}:
        {{ $t(lotteryActivityMessageKeys[detail.activityStatus]) }}
      </p>
      <ElAlert
        v-if="
          detail.progressStatus === 'SETTLED' ||
          now.getTime() >= Date.parse(detail.drawTime)
        "
        :title="$t('page.lottery.locked')"
        type="info"
        :closable="false"
      />
      <template v-if="!readonly">
        <Form>
          <template #customer="{ componentField }">
            <ElSelect
              v-bind="componentField"
              value-key="customerId"
              filterable
              remote
              :remote-method="searchCustomers"
              :loading="customerLoading"
              :placeholder="$t('page.lottery.selectCustomer')"
              @change="loadNumbers(true)"
            >
              <ElOption
                v-for="candidate in candidates"
                :key="candidate.customerId"
                :value="candidate"
                :label="`+${candidate.dialCode} ${candidate.phone}`"
              />
              <template #footer>
                <ElButton
                  v-if="customerFailed || !customerFinished"
                  :loading="customerLoading"
                  @click.stop="loadCustomers()"
                >
                  {{
                    $t(
                      customerFailed
                        ? 'page.lottery.retry'
                        : 'page.lottery.loadMore',
                    )
                  }}
                </ElButton>
              </template>
            </ElSelect>
          </template>
          <template #number="{ componentField, disabled }">
            <ElSelect
              v-bind="componentField"
              :disabled="disabled"
              :loading="numberLoading"
              :placeholder="$t('page.lottery.selectNumber')"
            >
              <ElOption
                v-for="number in numbers"
                :key="number.number"
                :value="number.number"
                :label="number.number"
                :disabled="
                  selections.some((item) => item.number === number.number)
                "
              />
              <template #footer>
                <ElButton
                  v-if="numberFailed || !numberFinished"
                  :loading="numberLoading"
                  @click.stop="loadNumbers()"
                >
                  {{
                    $t(
                      numberFailed
                        ? 'page.lottery.retry'
                        : 'page.lottery.loadMore',
                    )
                  }}
                </ElButton>
              </template>
            </ElSelect>
          </template>
        </Form>
        <VbenButton class="mb-5" @click="formApi.validateAndSubmit()">
          {{ $t('page.lottery.addWinner') }}
        </VbenButton>
        <p class="lottery-winners__hint">{{ $t('page.lottery.incomplete') }}</p>
      </template>
      <section
        v-for="prize in detail.prizes"
        :key="prize.tier"
        class="lottery-winners__prize"
      >
        <header class="lottery-winners__heading">
          <h3>{{ $t('page.lottery.tier', { tier: prize.tier }) }}</h3>
          <span>{{
            $t('page.lottery.slotSummary', {
              selected: selections.filter((item) => item.tier === prize.tier)
                .length,
              slots: prize.slotCount,
            })
          }}</span>
        </header>
        <p class="lottery-winners__hint">
          {{ $t('page.lottery.prizeSummary', { amount: prize.amount }) }}
        </p>
        <ul class="lottery-winners__list">
          <li
            v-for="winner in selections.filter(
              (item) => item.tier === prize.tier,
            )"
            :key="winner.key"
            class="lottery-winners__row"
          >
            <div>
              <strong v-text="`+${winner.dialCode} ${winner.phone}`"> </strong>
              <span>{{
                $t(
                  winner.customerId
                    ? 'page.lottery.real'
                    : 'page.lottery.virtual',
                )
              }}</span>
            </div>
            <span>{{ winner.number ?? '—' }}</span>
            <ElButton
              v-if="!readonly"
              text
              type="danger"
              :aria-label="`${$t('page.lottery.remove')} +${winner.dialCode} ${winner.phone}`"
              @click="
                selections = selections.filter(
                  (item) => item.key !== winner.key,
                )
              "
            >
              {{ $t('page.lottery.remove') }}
            </ElButton>
          </li>
        </ul>
      </section>
    </template>
  </Drawer>
</template>

<style scoped lang="scss">
.lottery-winners {
  &__hint {
    margin: 6px 0 12px;
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }

  &__prize {
    padding: 18px 0;
    border-top: 1px solid var(--el-border-color-light);
  }

  &__heading,
  &__row {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
  }

  &__heading h3 {
    margin: 0;
    font-size: 16px;
    font-weight: 600;
  }

  &__heading > span {
    color: var(--el-text-color-secondary);
  }

  &__list {
    padding: 0;
    margin: 0;
    list-style: none;
  }

  &__row {
    padding: 10px 0;
  }

  &__row > div {
    display: grid;
    gap: 4px;
  }

  &__row > div > span {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  &__row strong,
  &__row > span {
    font-variant-numeric: tabular-nums;
    overflow-wrap: anywhere;
  }
}
</style>
