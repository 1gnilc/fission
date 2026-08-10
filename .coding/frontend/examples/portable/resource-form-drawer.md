# 资源表单 Drawer

该案例展示创建/编辑共享表单、初始快照、规范化、提交锁、失败保留输入和成功关闭，遵循 `FRM-001` 至 `FRM-018`。

```vue
<script setup lang="ts">
import type { CatalogItemApi } from './resource-api';
import type { FormSchema } from '@portable/contracts';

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
} from '@portable/contracts';
import { createCatalogItem, updateCatalogItem } from './resource-api';
import { normalizeOptionalText } from './validation';

export interface CatalogItemDrawerData {
  row?: CatalogItemApi.CatalogItem;
}

interface CatalogItemForm {
  description: string;
  id?: string;
  name: string;
  status: CatalogItemApi.CatalogItem['status'];
}

const emit = defineEmits<{ success: [] }>();

const initialValues = ref<CatalogItemForm>();
const saved = ref(false);

function createCatalogItemForm(
  row?: CatalogItemApi.CatalogItem,
): CatalogItemForm {
  return {
    description: row?.description ?? '',
    id: row?.id,
    name: row?.name ?? '',
    status: row?.status ?? 'ACTIVE',
  };
}

const schema: Array<FormSchema<CatalogItemForm>> = [
  { component: 'Input', fieldName: 'id', hide: true },
  {
    component: 'Input',
    fieldName: 'name',
    label: t('catalogItem.form.name'),
    rules: trimmedRequiredRule(t('catalogItem.validation.nameRequired')),
  },
  {
    component: 'Textarea',
    fieldName: 'description',
    label: t('catalogItem.form.description'),
  },
  {
    component: 'Select',
    fieldName: 'status',
    label: t('catalogItem.form.status'),
    rules: 'selectRequired',
  },
];

const [Form, formApi] = useForm<CatalogItemForm>({ schema });

const [Drawer, drawerApi] = useDrawer<CatalogItemDrawerData>({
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
        ? updateCatalogItem({ id: values.id, ...data })
        : createCatalogItem(data));
      saved.value = true;
      notify.success(t('catalogItem.messages.saveSuccess'));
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
    const values = createCatalogItemForm(row);
    drawerApi.setTitle(
      t(
        row ? 'catalogItem.drawer.editTitle' : 'catalogItem.drawer.createTitle',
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
  <Drawer class="catalog-item-form">
    <Form />
  </Drawer>
</template>
```

案例没有捕获持久化失败。统一请求边界负责错误提示，`finally` 负责解锁，异常继续传播，表单不会执行成功事件或关闭，参见 `ERR-001` 至 `ERR-007`。
