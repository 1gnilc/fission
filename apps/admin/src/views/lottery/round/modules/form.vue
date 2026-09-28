<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { LotteryApi } from '#/api';

import { computed, nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import {
  formatDateTime,
  getCurrentTimezone,
  isEqual,
  toUtcInstant,
} from '@vben/utils';

import { ElAlert, ElButton, ElMessage } from 'element-plus';

import { createRequiredNumberRule, useVbenForm, z } from '#/adapter/form';
import {
  createLotteryRound,
  getLotteryRound,
  LotteryApi as Lottery,
  updateLotteryRound,
} from '#/api';
import { $t } from '#/locales';
import { POSITIVE_AMOUNT_PATTERN } from '#/utils/amount';
import { confirmDrawerClose } from '#/views/system/components/dirty';

import {
  lotteryActivityMessageKeys,
  lotteryProgressMessageKeys,
} from '../message-keys';

const emit = defineEmits<{ success: [] }>();
const id = ref<string>();
const copyFromId = ref<string>();
const detail = ref<LotteryApi.Detail>();
const timeZone = ref<string>();
const readonly = computed(() => detail.value?.progressStatus === 'SETTLED');
const timesLocked = computed(
  () => !!detail.value && detail.value.progressStatus !== 'NOT_STARTED',
);
const failed = ref(false);
const saved = ref(false);
const initial = ref<LotteryApi.RoundInput>();

const timeMessageKeys = {
  startTime: 'page.lottery.startTime',
  drawTime: 'page.lottery.drawTime',
} as const;

type RoundBasics = Omit<LotteryApi.RoundInput, 'prizes'>;
type RoundPrizes = Pick<LotteryApi.RoundInput, 'prizes'>;

const basicSchema: VbenFormSchema<RoundBasics>[] = [
  {
    component: 'Input',
    fieldName: 'code',
    label: $t('page.lottery.code'),
    rules: z
      .string({ error: () => $t('page.lottery.validation.code') })
      .min(1, { error: () => $t('page.lottery.validation.code') })
      .max(100, { error: () => $t('page.lottery.validation.code') })
      .refine((value) => value === value.trim(), {
        error: () => $t('page.lottery.validation.code'),
      }),
    componentProps: () => ({ disabled: readonly.value, maxlength: 100 }),
  },
  ...(['startTime', 'drawTime'] as const).map(
    (fieldName): VbenFormSchema<RoundBasics> => ({
      component: 'DatePicker',
      fieldName,
      label: $t(timeMessageKeys[fieldName]),
      description:
        fieldName === 'drawTime'
          ? () => $t('page.lottery.timeZone', { zone: timeZone.value })
          : undefined,
      rules: 'required',
      componentProps: () => ({
        type: 'datetime',
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
        disabled: timesLocked.value,
      }),
    }),
  ),
  {
    component: 'Input',
    fieldName: 'virtualEntryCount',
    label: $t('page.lottery.virtualEntryCount'),
    rules: z
      .string({ error: () => $t('page.lottery.validation.virtualEntryCount') })
      .regex(/^\d+$/u, {
        error: () => $t('page.lottery.validation.virtualEntryCount'),
      }),
    defaultValue: '0',
    description: $t('page.lottery.virtualEntryHelp'),
    componentProps: () => ({ disabled: readonly.value, inputmode: 'numeric' }),
  },
];
function getTierFieldName(index: number) {
  return `prizes[${index}].tier`;
}

const prizeSchema: VbenFormSchema<RoundPrizes>[] = Lottery.PrizeTiers.flatMap(
  (tier, index): VbenFormSchema<RoundPrizes>[] => [
    {
      component: 'Input',
      fieldName: getTierFieldName(index),
      defaultValue: tier,
      hideLabel: true,
    },
    {
      component: 'InputNumber',
      fieldName: `prizes[${index}].slotCount`,
      defaultValue: 1,
      label: $t('page.lottery.slotLabel', { tier }),
      rules: createRequiredNumberRule({
        integer: true,
        min: 1,
        max: 2_147_483_647,
        message: $t('page.lottery.validation.slotCount'),
      }),
      componentProps: () => ({
        min: 1,
        max: 2_147_483_647,
        step: 1,
        precision: 0,
        controls: false,
        disabled: readonly.value,
      }),
    },
    {
      component: 'Input',
      fieldName: `prizes[${index}].amount`,
      defaultValue: '',
      label: $t('page.lottery.amountLabel', { tier }),
      rules: z
        .string({ error: () => $t('page.lottery.validation.amount') })
        .regex(POSITIVE_AMOUNT_PATTERN, {
          error: () => $t('page.lottery.validation.amount'),
        }),
      componentProps: () => ({
        inputmode: 'decimal',
        placeholder: '0.00',
        disabled: readonly.value,
      }),
    },
  ],
);
const [BasicForm, basicFormApi] = useVbenForm<RoundBasics>({
  schema: basicSchema,
  showDefaultActions: false,
  layout: 'vertical',
  wrapperClass: 'grid-cols-1',
  commonConfig: {
    componentProps: { class: 'w-full' },
    formItemClass: 'lottery-round-form__field min-w-0',
  },
});
const [PrizeForm, prizeFormApi] = useVbenForm<RoundPrizes>({
  schema: prizeSchema,
  showDefaultActions: false,
  layout: 'vertical',
  wrapperClass: 'lottery-round-form__prize-grid',
  commonConfig: {
    componentProps: { class: 'w-full' },
    formItemClass: 'lottery-round-form__prize-cell min-w-0 pb-0',
    labelClass: 'sr-only',
    hideRequiredMark: true,
  },
});

async function getValues(): Promise<LotteryApi.RoundInput> {
  const [basics, prizes] = await Promise.all([
    basicFormApi.getValues(),
    prizeFormApi.getValues(),
  ]);
  return { ...basics, ...prizes };
}

async function load() {
  failed.value = false;
  drawerApi.setState({ loading: true, showConfirmButton: false });
  try {
    const sourceId = id.value ?? copyFromId.value;
    timeZone.value = getCurrentTimezone();
    const round = sourceId ? await getLotteryRound(sourceId) : undefined;
    detail.value = id.value ? round : undefined;
    const values: LotteryApi.RoundInput = {
      code: detail.value?.code ?? '',
      virtualEntryCount: round?.virtualEntryCount ?? '0',
      startTime: detail.value
        ? formatDateTime(detail.value.startTime, timeZone.value)
        : '',
      drawTime: detail.value
        ? formatDateTime(detail.value.drawTime, timeZone.value)
        : '',
      prizes:
        round?.prizes.map((prize) => ({ ...prize })) ??
        Lottery.PrizeTiers.map((tier) => ({ tier, slotCount: 1, amount: '' })),
    };
    const { prizes, ...basics } = values;
    await Promise.all([
      basicFormApi.reset({ values: basics }, { force: true }),
      prizeFormApi.reset({ values: { prizes } }, { force: true }),
    ]);
    await nextTick();
    initial.value = await getValues();
    let title = id.value ? 'page.lottery.edit' : 'page.lottery.create';
    if (copyFromId.value) title = 'page.lottery.copyRound';
    if (readonly.value) title = 'page.lottery.details';
    drawerApi.setState({
      showConfirmButton: !readonly.value,
      title: $t(title),
    });
  } catch {
    failed.value = true;
  } finally {
    drawerApi.setState({ loading: false });
  }
}

const [Drawer, drawerApi] = useVbenDrawer({
  async onBeforeClose() {
    return (
      saved.value ||
      !initial.value ||
      confirmDrawerClose(!isEqual(await getValues(), initial.value))
    );
  },
  async onConfirm() {
    if (readonly.value || failed.value || !timeZone.value) return;
    const results = await Promise.all([
      basicFormApi.validate(),
      prizeFormApi.validate(),
    ]);
    if (results.some(({ valid }) => !valid)) return;
    const values = await getValues();
    const startTime =
      timesLocked.value || values.startTime === initial.value?.startTime
        ? detail.value?.startTime
        : toUtcInstant(values.startTime, timeZone.value);
    const drawTime =
      timesLocked.value || values.drawTime === initial.value?.drawTime
        ? detail.value?.drawTime
        : toUtcInstant(values.drawTime, timeZone.value);
    if (!startTime || !drawTime) {
      ElMessage.error($t('page.lottery.dateInvalid'));
      return;
    }
    if (Date.parse(startTime) >= Date.parse(drawTime)) {
      ElMessage.error($t('page.lottery.dateOrder'));
      return;
    }
    const input: LotteryApi.RoundInput = { ...values, startTime, drawTime };
    drawerApi.lock();
    try {
      await (id.value
        ? updateLotteryRound(id.value, input)
        : createLotteryRound(input));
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
    const data = drawerApi.getData<{ copyFromId?: string; id?: string }>();
    id.value = data.id;
    copyFromId.value = data.copyFromId;
    initial.value = undefined;
    saved.value = false;
    drawerApi.setState({
      title: $t(id.value ? 'page.lottery.edit' : 'page.lottery.create'),
    });
    await load();
  },
});
</script>

<template>
  <Drawer
    class="w-full md:max-w-4xl"
    :confirm-text="$t(id ? 'page.lottery.saveChanges' : 'page.lottery.create')"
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
    <template v-else>
      <ElAlert
        v-if="copyFromId"
        class="mb-4"
        type="info"
        :title="$t('page.lottery.copyHint')"
        :closable="false"
      />
      <dl v-if="detail" class="lottery-round-form__status">
        <div>
          <dt>{{ $t('page.lottery.progress') }}</dt>
          <dd>
            {{ $t(lotteryProgressMessageKeys[detail.progressStatus]) }}
          </dd>
        </div>
        <div>
          <dt>{{ $t('page.lottery.activity') }}</dt>
          <dd>
            {{ $t(lotteryActivityMessageKeys[detail.activityStatus]) }}
          </dd>
        </div>
        <div>
          <dt>{{ $t('page.lottery.actualEntryCount') }}</dt>
          <dd>{{ detail.actualEntryCount }}</dd>
        </div>
      </dl>
      <div class="lottery-round-form__layout">
        <section aria-labelledby="lottery-round-basics-title">
          <header class="mb-4">
            <h3 id="lottery-round-basics-title" class="font-medium">
              {{ $t('page.lottery.basicInformation') }}
            </h3>
          </header>
          <BasicForm />
          <p v-if="timesLocked" class="text-muted-foreground mt-2 text-sm">
            {{ $t('page.lottery.scheduleLocked') }}
          </p>
        </section>
        <section aria-labelledby="lottery-round-prizes-title">
          <header class="mb-4">
            <h3 id="lottery-round-prizes-title" class="font-medium">
              {{ $t('page.lottery.prizeConfiguration') }}
            </h3>
            <p class="text-muted-foreground mt-2 text-sm leading-relaxed">
              {{ $t('page.lottery.prizeHelp') }}
            </p>
          </header>
          <p v-if="readonly" class="text-muted-foreground mb-4 text-sm">
            {{ $t('page.lottery.prizesLocked') }}
          </p>
          <div
            class="lottery-round-form__prize-heading text-muted-foreground mb-3 border-b pb-2 text-sm"
            aria-hidden="true"
          >
            <span>{{ $t('page.lottery.prizes') }}</span>
            <span>{{ $t('page.lottery.slotCount') }}</span>
            <span>{{ $t('page.lottery.amount') }}</span>
          </div>
          <PrizeForm>
            <template
              v-for="(tier, index) in Lottery.PrizeTiers"
              :key="tier"
              #[getTierFieldName(index)]
            >
              <span class="text-muted-foreground leading-8 tabular-nums">{{
                $t('page.lottery.tier', { tier })
              }}</span>
            </template>
          </PrizeForm>
        </section>
      </div>
    </template>
  </Drawer>
</template>

<style scoped>
.lottery-round-form__layout {
  display: grid;
  gap: 24px;
}

.lottery-round-form__layout > section {
  min-width: 0;
}

@media (min-width: 768px) {
  .lottery-round-form__layout {
    grid-template-columns: minmax(0, 5fr) minmax(0, 7fr);
    gap: 32px;
  }
}

.lottery-round-form__prize-heading,
:deep(.lottery-round-form__prize-grid) {
  display: grid;
  grid-template-columns: 3rem minmax(0, 1fr) minmax(0, 1.4fr);
  column-gap: 1rem;
}

:deep(.lottery-round-form__prize-grid) {
  row-gap: 8px;
}

:deep(.lottery-round-form__field [data-slot='form-message']),
:deep(.lottery-round-form__prize-cell [data-slot='form-message']) {
  position: static;
}

.lottery-round-form__status {
  display: flex;
  flex-wrap: wrap;
  gap: 16px 32px;
  margin-bottom: 16px;
}

.lottery-round-form__status dt {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.lottery-round-form__status dd {
  margin: 4px 0 0;
}
</style>
