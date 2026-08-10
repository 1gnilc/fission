<script setup lang="ts">
import type { FormSchema } from '@/ui';
import type { __RESOURCE_API_NAMESPACE__ } from '@/api';

import { ref } from 'vue';

import {
  confirmDiscardChanges,
  deepEqual,
  nextRender,
  notify,
  t,
  trimmedRequiredRule,
  useDrawer,
  useForm,
} from '@/ui';
import {
  create__RESOURCE_NAME__,
  update__RESOURCE_NAME__,
} from '@/api';

import { normalizeOptionalText } from '../validation';

export interface __RESOURCE_NAME__DrawerData {
  row?: __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__;
}

interface __RESOURCE_NAME__Form {
  description: string;
  id?: string;
  name: string;
  status: __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__['status'];
}

const emit = defineEmits<{ success: [] }>();

const initialValues = ref<__RESOURCE_NAME__Form>();
const saved = ref(false);

function create__RESOURCE_NAME__Form(
  row?: __RESOURCE_API_NAMESPACE__.__RESOURCE_NAME__,
): __RESOURCE_NAME__Form {
  return {
    description: row?.description ?? '',
    id: row?.id,
    name: row?.name ?? '',
    status: row?.status ?? 'ACTIVE',
  };
}

const schema: Array<FormSchema<__RESOURCE_NAME__Form>> = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    fieldName: 'name',
    label: t('__MESSAGE_PREFIX__.form.name'),
    rules: trimmedRequiredRule(t('__MESSAGE_PREFIX__.validation.nameRequired')),
  },
  {
    component: 'Textarea',
    fieldName: 'description',
    label: t('__MESSAGE_PREFIX__.form.description'),
  },
  {
    component: 'Select',
    fieldName: 'status',
    label: t('__MESSAGE_PREFIX__.form.status'),
    rules: 'selectRequired',
  },
];

const [Form, formApi] = useForm<__RESOURCE_NAME__Form>({ schema });

const [Drawer, drawerApi] = useDrawer<__RESOURCE_NAME__DrawerData>({
  async onBeforeClose() {
    if (saved.value) return true;
    return confirmDiscardChanges(
      !deepEqual(await formApi.getValues(), initialValues.value),
    );
  },
  async onConfirm() {
    const { valid } = await formApi.validate();
    if (!valid) return;
    const values = await formApi.getValues();
    const data = {
      description: normalizeOptionalText(values.description),
      name: values.name.trim(),
      status: values.status,
    };

    drawerApi.lock();
    try {
      await (values.id
        ? update__RESOURCE_NAME__({ id: values.id, ...data })
        : create__RESOURCE_NAME__(data));
      saved.value = true;
      notify.success(t('__MESSAGE_PREFIX__.messages.saveSuccess'));
      emit('success');
      await drawerApi.close();
    } finally {
      drawerApi.unlock();
    }
  },
  async onOpenChange(open) {
    if (!open) return;
    saved.value = false;
    const { row } = drawerApi.getData();
    const values = create__RESOURCE_NAME__Form(row);
    drawerApi.setTitle(
      t(
        row
          ? '__MESSAGE_PREFIX__.drawer.editTitle'
          : '__MESSAGE_PREFIX__.drawer.createTitle',
      ),
    );
    await formApi.reset();
    await nextRender();
    await formApi.setValues(values, false);
    initialValues.value = structuredClone(await formApi.getValues());
  },
});
</script>

<template>
  <Drawer class="__RESOURCE_KEBAB__-form">
    <Form />
  </Drawer>
</template>
