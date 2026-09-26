<script setup lang="ts">
import type { VbenFormSchema } from '#/adapter/form';
import type { LotteryApi } from '#/api';

import { nextTick, ref } from 'vue';

import { useVbenDrawer } from '@vben/common-ui';
import {
  formatDateTime,
  getCurrentTimezone,
  isEqual,
  toUtcInstant,
} from '@vben/utils';

import { ElAlert, ElButton, ElMessage } from 'element-plus';

import { useVbenForm, z } from '#/adapter/form';
import {
  createLotteryRound,
  getLotteryRound,
  LotteryApi as Lottery,
  updateLotteryRound,
} from '#/api';
import { $t } from '#/locales';
import { confirmDrawerClose } from '#/views/system/components/dirty';

import {
  lotteryActivityMessageKeys,
  lotteryProgressMessageKeys,
} from '../message-keys';

const emit = defineEmits<{ success: [] }>();
const id = ref<string>();
const detail = ref<LotteryApi.Detail>();
const readonly = ref(false);
const timesLocked = ref(false);
const prizesLocked = ref(false);
const failed = ref(false);
const saved = ref(false);
const initial = ref<LotteryApi.RoundInput>();

const timeMessageKeys = {
  startTime: 'page.lottery.startTime',
  drawTime: 'page.lottery.drawTime',
} as const;

const schema: VbenFormSchema<LotteryApi.RoundInput>[] = [
  {
    component: 'Input',
    fieldName: 'name',
    label: $t('page.lottery.name'),
    rules: z.string().min(1).max(100),
    componentProps: () => ({ disabled: readonly.value, maxlength: 100 }),
  },
  {
    component: 'Input',
    fieldName: 'virtualEntryCount',
    label: $t('page.lottery.virtualEntryCount'),
    rules: z.string().regex(/^\d+$/u),
    componentProps: () => ({ disabled: readonly.value, inputmode: 'numeric' }),
  },
  ...(['startTime', 'drawTime'] as const).map(
    (fieldName): VbenFormSchema<LotteryApi.RoundInput> => ({
      component: 'DatePicker',
      fieldName,
      label: $t(timeMessageKeys[fieldName]),
      rules: 'required',
      componentProps: () => ({
        type: 'datetime',
        valueFormat: 'YYYY-MM-DD HH:mm:ss',
        disabled: timesLocked.value,
      }),
    }),
  ),
  ...Lottery.PrizeTiers.flatMap(
    (tier, index): VbenFormSchema<LotteryApi.RoundInput>[] => [
      {
        component: 'InputNumber',
        fieldName: `prizes.${index}.slotCount`,
        label: `${$t('page.lottery.tier', { tier })} · ${$t('page.lottery.slotCount')}`,
        rules: z.number().int().min(1),
        componentProps: () => ({
          min: 1,
          step: 1,
          precision: 0,
          disabled: prizesLocked.value,
        }),
      },
      {
        component: 'Input',
        fieldName: `prizes.${index}.amount`,
        label: `${$t('page.lottery.tier', { tier })} · ${$t('page.lottery.amount')}`,
        rules: z.string().min(1),
        componentProps: () => ({
          inputmode: 'decimal',
          disabled: prizesLocked.value,
        }),
      },
    ],
  ),
];
const [Form, formApi] = useVbenForm<LotteryApi.RoundInput>({
  schema,
  showDefaultActions: false,
  wrapperClass: 'grid-cols-1 md:grid-cols-2',
  commonConfig: { componentProps: { class: 'w-full' }, labelWidth: 160 },
});

async function load() {
  failed.value = false;
  drawerApi.setState({ loading: true, showConfirmButton: false });
  try {
    detail.value = id.value ? await getLotteryRound(id.value) : undefined;
    readonly.value = detail.value?.progressStatus === 'SETTLED';
    timesLocked.value =
      !!detail.value && detail.value.progressStatus !== 'NOT_STARTED';
    prizesLocked.value =
      readonly.value ||
      (!!detail.value && Date.now() >= Date.parse(detail.value.drawTime));
    const values: LotteryApi.RoundInput = {
      name: detail.value?.name ?? '',
      virtualEntryCount: detail.value?.virtualEntryCount ?? '0',
      startTime: detail.value ? formatDateTime(detail.value.startTime) : '',
      drawTime: detail.value ? formatDateTime(detail.value.drawTime) : '',
      prizes:
        detail.value?.prizes.map((prize) => ({ ...prize })) ??
        Lottery.PrizeTiers.map((tier) => ({ tier, slotCount: 1, amount: '' })),
    };
    await formApi.reset();
    await nextTick();
    await formApi.setValues(values, false);
    initial.value = structuredClone(values);
    drawerApi.setState({ showConfirmButton: !readonly.value });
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
      confirmDrawerClose(!isEqual(await formApi.getValues(), initial.value))
    );
  },
  async onConfirm() {
    if (readonly.value || failed.value) return;
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues();
    const startTime =
      timesLocked.value || values.startTime === initial.value?.startTime
        ? detail.value?.startTime
        : toUtcInstant(values.startTime);
    const drawTime =
      timesLocked.value || values.drawTime === initial.value?.drawTime
        ? detail.value?.drawTime
        : toUtcInstant(values.drawTime);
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
    id.value = drawerApi.getData<{ id?: string }>().id;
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
  <Drawer class="w-full md:max-w-4xl">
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
      <p class="lottery-round-form__timezone">
        {{ $t('page.lottery.timeZone', { zone: getCurrentTimezone() }) }}
      </p>
      <Form />
    </template>
  </Drawer>
</template>

<style scoped>
.lottery-round-form__timezone {
  margin-bottom: 16px;
  color: var(--el-text-color-secondary);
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
