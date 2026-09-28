<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { LotteryApi } from '#/api';

import { computed, nextTick, ref } from 'vue';

import { useAccess } from '@vben/access';
import { useVbenDrawer } from '@vben/common-ui';
import { isEqual } from '@vben/utils';

import {
  ElAlert,
  ElButton,
  ElMessage,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
} from 'element-plus';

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
const detail = ref<LotteryApi.Detail>();
const selections = ref<Selection[]>([]);
const activeTier = ref(1);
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
    detail.value.progressStatus === 'SETTLED',
);

const prizes = computed(
  () =>
    detail.value?.prizes.map((prize) => ({
      ...prize,
      winners: selections.value.filter((winner) => winner.tier === prize.tier),
    })) ?? [],
);
const activePrize = computed(() =>
  prizes.value.find((prize) => prize.tier === activeTier.value),
);
const prizeFull = computed(() =>
  activePrize.value
    ? activePrize.value.winners.length >= activePrize.value.slotCount
    : false,
);
const totalSlots = computed(() =>
  prizes.value.reduce((total, prize) => total + prize.slotCount, 0),
);

const schema: VbenFormSchema<WinnerForm>[] = [
  {
    component: 'RadioGroup',
    fieldName: 'kind',
    label: $t('page.lottery.winnerType'),
    hideLabel: true,
    formItemClass: 'col-span-2',
    rules: 'required',
    componentProps: {
      'aria-label': $t('page.lottery.winnerType'),
      isButton: true,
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
    formItemClass: 'col-span-2',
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
    formItemClass: 'col-span-2',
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
  layout: 'vertical',
  wrapperClass: 'grid-cols-[104px_minmax(0,1fr)] gap-x-3 gap-y-4',
  commonConfig: {
    componentProps: { class: 'w-full' },
    formItemClass: 'lottery-winners__field min-w-0 pb-0',
  },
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
  const prize = activePrize.value;
  if (!prize || prize.winners.length >= prize.slotCount) {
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
      tier: prize.tier,
      customerId: values.customer.customerId,
      number: values.number,
      dialCode: values.customer.dialCode,
      phone: values.customer.phone,
    });
  } else {
    selections.value.push({
      key: crypto.randomUUID(),
      tier: prize.tier,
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
        { kind: 'CUSTOMER', dialCode: '234', phone: '' },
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
    activeTier.value = 1;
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
      <header class="mb-5">
        <div class="flex flex-wrap items-baseline justify-between gap-2">
          <h3 class="min-w-0 break-all font-medium">{{ detail.code }}</h3>
          <span class="text-muted-foreground text-sm tabular-nums">
            {{
              $t('page.lottery.totalSlotSummary', {
                selected: selections.length,
                slots: totalSlots,
              })
            }}
          </span>
        </div>
        <p class="text-muted-foreground mt-2 text-sm">
          {{ $t('page.lottery.progress') }}:
          {{ $t(lotteryProgressMessageKeys[detail.progressStatus]) }} ·
          {{ $t('page.lottery.activity') }}:
          {{ $t(lotteryActivityMessageKeys[detail.activityStatus]) }}
        </p>
      </header>
      <ElAlert
        v-if="detail.progressStatus === 'SETTLED'"
        class="mb-4"
        :title="$t('page.lottery.locked')"
        type="info"
        :closable="false"
      />
      <ElTabs
        v-model="activeTier"
        class="lottery-winners__tabs"
        :aria-label="$t('page.lottery.prizes')"
        stretch
      >
        <div
          v-if="activePrize"
          class="lottery-winners__workspace"
          :class="{
            'lottery-winners__workspace--list-only': readonly || prizeFull,
          }"
        >
          <section
            v-if="!readonly"
            v-show="!prizeFull"
            class="lottery-winners__composer"
            aria-labelledby="lottery-winner-add-title"
          >
            <h3 id="lottery-winner-add-title" class="mb-4 font-medium">
              {{ $t('page.lottery.addWinner') }}
            </h3>
            <Form :disabled="prizeFull">
              <template #customer="{ componentField, disabled }">
                <ElSelect
                  :model-value="componentField.modelValue"
                  @update:model-value="componentField['onUpdate:modelValue']"
                  @blur="componentField.onBlur"
                  value-key="customerId"
                  :disabled="disabled"
                  filterable
                  remote
                  :remote-method="searchCustomers"
                  :loading="customerLoading"
                  :placeholder="$t('page.lottery.searchPhone')"
                  :no-data-text="$t('page.lottery.noParticipants')"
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
                  :model-value="componentField.modelValue"
                  @update:model-value="componentField['onUpdate:modelValue']"
                  @blur="componentField.onBlur"
                  :disabled="disabled"
                  :loading="numberLoading"
                  :placeholder="$t('page.lottery.selectNumber')"
                  :no-data-text="$t('page.lottery.noNumbers')"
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
            <ElButton
              class="mt-4 w-full"
              type="primary"
              plain
              :disabled="prizeFull"
              @click="formApi.validateAndSubmit()"
            >
              {{ $t('page.lottery.addWinner') }}
            </ElButton>
          </section>

          <div class="min-w-0">
            <ElTabPane
              v-for="prize in prizes"
              :key="prize.tier"
              :name="prize.tier"
            >
              <template #label>
                <span class="lottery-winners__tier">
                  <span>{{
                    $t('page.lottery.tier', { tier: prize.tier })
                  }}</span>
                  <span
                    class="text-muted-foreground text-xs font-normal tabular-nums"
                  >
                    {{ prize.winners.length }}/{{ prize.slotCount }}
                  </span>
                </span>
              </template>
              <div
                class="mb-4 flex flex-wrap items-baseline justify-between gap-2"
              >
                <h3 class="font-medium">
                  {{ $t('page.lottery.selectedWinners') }}
                </h3>
                <span class="text-muted-foreground text-sm tabular-nums">{{
                  $t('page.lottery.prizeSummary', { amount: prize.amount })
                }}</span>
              </div>
              <p
                v-if="!readonly && prizeFull"
                class="text-muted-foreground mb-3 text-sm"
                role="status"
              >
                {{ $t('page.lottery.prizeFull') }}
              </p>
              <ElTable
                :data="prize.winners"
                row-key="key"
                :empty-text="
                  $t(
                    readonly
                      ? 'page.lottery.noWinners'
                      : 'page.lottery.noWinnersHelp',
                  )
                "
              >
                <ElTableColumn
                  :label="$t('page.lottery.phone')"
                  min-width="140"
                >
                  <template #default="{ row }">
                    <span class="block break-all tabular-nums">{{
                      `+${row.dialCode} ${row.phone}`
                    }}</span>
                    <span class="text-muted-foreground block text-xs">
                      {{
                        $t(
                          row.customerId
                            ? 'page.lottery.real'
                            : 'page.lottery.virtual',
                        )
                      }}
                    </span>
                  </template>
                </ElTableColumn>
                <ElTableColumn
                  :label="$t('page.lottery.number')"
                  min-width="110"
                >
                  <template #default="{ row }">
                    <span
                      class="block break-all"
                      :class="
                        row.number ? 'tabular-nums' : 'text-muted-foreground'
                      "
                    >
                      {{ row.number ?? $t('page.lottery.numberPending') }}
                    </span>
                  </template>
                </ElTableColumn>
                <ElTableColumn
                  v-if="!readonly"
                  :label="$t('page.lottery.actions')"
                  width="88"
                >
                  <template #default="{ row }">
                    <ElButton
                      link
                      type="danger"
                      :aria-label="`${$t('page.lottery.remove')} +${row.dialCode} ${row.phone}`"
                      @click="
                        selections = selections.filter(
                          (item) => item.key !== row.key,
                        )
                      "
                    >
                      {{ $t('page.lottery.remove') }}
                    </ElButton>
                  </template>
                </ElTableColumn>
              </ElTable>
            </ElTabPane>
          </div>
        </div>
      </ElTabs>
      <p
        v-if="!readonly"
        class="text-muted-foreground mt-5 border-t pt-4 text-sm leading-relaxed"
      >
        {{ $t('page.lottery.incomplete') }}
      </p>
    </template>
  </Drawer>
</template>

<style scoped>
.lottery-winners__workspace {
  display: grid;
  gap: 24px;
}

.lottery-winners__composer {
  min-width: 0;
  padding-bottom: 24px;
  border-bottom: 1px solid var(--el-border-color-light);
}

@media (min-width: 768px) {
  .lottery-winners__workspace {
    grid-template-columns: 20rem minmax(0, 1fr);
  }

  .lottery-winners__workspace--list-only {
    grid-template-columns: minmax(0, 1fr);
  }

  .lottery-winners__composer {
    padding-right: 24px;
    padding-bottom: 0;
    border-right: 1px solid var(--el-border-color-light);
    border-bottom: 0;
  }
}

.lottery-winners__tier {
  display: flex;
  flex-direction: column;
  gap: 4px;
  align-items: center;
  line-height: 1.25;
}

:deep(.lottery-winners__tabs .el-tabs__item) {
  height: 56px;
}

:deep(.lottery-winners__tabs .el-tabs__header) {
  margin-bottom: 20px;
}

:deep(.lottery-winners__field [data-slot='form-message']) {
  position: static;
}
</style>
