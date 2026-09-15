<script setup lang="ts">
import type {
  TipTapProps,
  ToolbarAction,
  ToolbarMenuItem,
  VbenTiptapChangeEvent,
} from './types';

import { computed, onBeforeUnmount, reactive, watch } from 'vue';

import { Check, ChevronDown, Eye } from '@vben/icons';
import { $t } from '@vben/locales';

import { useVbenModal } from '@vben-core/popup-ui';
import { VbenIconButton, VbenPopover } from '@vben-core/shadcn-ui';
import { cn } from '@vben-core/shared/utils';

import { EditorContent, useEditor } from '@tiptap/vue-3';

import { createDefaultTiptapExtensions } from './extensions';
import Preview from './preview.vue';
import { createToolbarGroups } from './toolbar';
import { useTiptapToolbar } from './use-tiptap-toolbar';

import './style.css';
const props = withDefaults(defineProps<TipTapProps>(), {
  editable: true,
  extensions: undefined,
  imageUpload: undefined,
  minHeight: 240,
  maxHeight: 400,
  placeholder: $t('ui.tiptap.placeholder'),
  previewable: true,
  toolbar: true,
});
const emit = defineEmits<{
  change: [payload: VbenTiptapChangeEvent];
}>();
const modelValue = defineModel<string>({ default: '' });
const contentMinHeight = computed(() =>
  typeof props.minHeight === 'number'
    ? `${props.minHeight}px`
    : props.minHeight,
);
const contentMaxHeight = computed(() =>
  typeof props.maxHeight === 'number'
    ? `${props.maxHeight}px`
    : props.maxHeight,
);
const tiptapContentClass = cn(
  'content-body vben-tiptap-content vben-tiptap__content',
  'text-foreground max-h-(--vben-tiptap-max-height) min-h-(--vben-tiptap-min-height) overflow-auto outline-none',
);
const blobUrlTracker = new Set<string>();

function toStorageHtml(html: string) {
  const template = document.createElement('template');
  template.innerHTML = html;
  for (const image of template.content.querySelectorAll('img')) {
    if (
      image.dataset.objectKey ||
      image.dataset.uploading ||
      image.dataset.uploadProgress
    ) {
      image.removeAttribute('src');
    }
    delete image.dataset.uploadProgress;
    delete image.dataset.uploading;
  }
  return template.innerHTML;
}

const editor = useEditor({
  content: modelValue.value,
  editable: props.editable,
  editorProps: {
    attributes: {
      class: tiptapContentClass,
    },
  },
  extensions:
    props.extensions ??
    createDefaultTiptapExtensions({
      _blobUrlTracker: blobUrlTracker,
      imageUpload: props.imageUpload,
      placeholder: props.placeholder,
    }),
  onUpdate: ({ editor }) => {
    const html = editor.getHTML();
    const storageHtml = toStorageHtml(html);
    if (storageHtml !== modelValue.value) {
      modelValue.value = storageHtml;
    }
    emit('change', {
      html,
      json: editor.getJSON(),
      storageHtml,
      text: editor.getText(),
    });
  },
});
const toolbarGroups = computed<ToolbarAction[][]>(() => {
  // Only show upload toolbar option when using default extensions
  // (custom extensions may not include the uploadImage command)
  const effectiveImageUpload = props.extensions ? undefined : props.imageUpload;
  return createToolbarGroups(effectiveImageUpload);
});
const previewContent = computed(
  () => editor.value?.getHTML() ?? modelValue.value,
);
const [PreviewModal, previewModalApi] = useVbenModal({
  footer: false,
  fullscreenButton: false,
});
const {
  applyPaletteColor,
  canRunAction,
  canRunMenuItem,
  clearPaletteColor,
  getActionIndicatorColor,
  getMenuItemClass,
  getPaletteCurrentColor,
  getPaletteSwatchClass,
  getToolbarButtonClass,
  isMenuItemActive,
  runAction,
  runMenuItem,
} = useTiptapToolbar({
  editable: () => props.editable,
  editor,
});

const menuOpenState = reactive<Record<string, boolean>>({});
const customDrafts = reactive<Record<string, string>>({});

watch(
  editor,
  (currentEditor) => {
    if (!currentEditor) return;
    const storageHtml = toStorageHtml(currentEditor.getHTML());
    if (storageHtml !== modelValue.value) {
      modelValue.value = storageHtml;
    }
  },
  { immediate: true },
);

function getMenuOpen(action: ToolbarAction): boolean {
  return menuOpenState[action.label] ?? false;
}

function setMenuOpen(action: ToolbarAction, open: boolean) {
  menuOpenState[action.label] = open;
  if (open && action.customInput && editor.value) {
    const selection = action.customInput.current(editor.value);
    customDrafts[action.label] =
      selection.mixed || !selection.value
        ? ''
        : (action.customInput.normalize?.(selection.value) ?? selection.value);
  }
}

function getCustomDraft(action: ToolbarAction) {
  return customDrafts[action.label] ?? '';
}

function setCustomDraft(action: ToolbarAction, value: string) {
  customDrafts[action.label] = value;
}

function canApplyCustomInput(action: ToolbarAction) {
  return Boolean(action.customInput?.validate(getCustomDraft(action)));
}

function getTriggerText(action: ToolbarAction) {
  return typeof action.triggerText === 'function'
    ? action.triggerText(editor.value)
    : action.triggerText;
}

function getIndicatorBackground(action: ToolbarAction) {
  if (
    action.palette &&
    editor.value &&
    action.customInput?.current(editor.value).mixed
  ) {
    return 'linear-gradient(to right, #ef4444, #f59e0b, #eab308, #22c55e, #3b82f6, #8b5cf6)';
  }
  return getActionIndicatorColor(action);
}

function applyCustomInput(action: ToolbarAction) {
  if (!editor.value || !action.customInput || !canApplyCustomInput(action)) {
    return;
  }
  action.customInput.apply(editor.value, getCustomDraft(action));
  setMenuOpen(action, false);
}

function restoreCustomInputDefault(action: ToolbarAction) {
  if (!editor.value || !action.customInput) return;
  action.customInput.clear(editor.value);
  setMenuOpen(action, false);
}

function handleMenuItemClick(action: ToolbarAction, item: ToolbarMenuItem) {
  runMenuItem(item);
  setMenuOpen(action, false);
}

function openPreviewModal() {
  previewModalApi.open();
}
watch(
  () => props.editable,
  (editable) => {
    editor.value?.setEditable(editable);
  },
);
watch(
  () => modelValue.value,
  (nextValue = '') => {
    if (!editor.value) {
      return;
    }
    const currentValue = editor.value.getHTML();
    if (
      nextValue === currentValue ||
      nextValue === toStorageHtml(currentValue)
    ) {
      return;
    }
    editor.value.commands.setContent(nextValue, {
      emitUpdate: false,
    });
    const storageHtml = toStorageHtml(nextValue);
    if (storageHtml !== nextValue) {
      modelValue.value = storageHtml;
    }
  },
);
onBeforeUnmount(() => {
  for (const url of blobUrlTracker) {
    URL.revokeObjectURL(url);
  }
  blobUrlTracker.clear();
  editor.value?.destroy();
});
</script>

<template>
  <div
    :style="{
      '--vben-tiptap-min-height': contentMinHeight,
      '--vben-tiptap-max-height': contentMaxHeight,
    }"
    class="vben-tiptap overflow-hidden rounded-xl border border-border bg-card"
  >
    <div
      v-if="toolbar"
      class="sticky top-0 z-10 flex flex-wrap items-center gap-2 border-b border-border p-2 backdrop-blur-[14px]"
    >
      <div
        v-for="(group, groupIndex) in toolbarGroups"
        :key="groupIndex"
        class="flex items-center gap-1"
      >
        <template v-for="action in group" :key="action.label">
          <VbenPopover
            v-if="action.menu || action.palette"
            :open="getMenuOpen(action)"
            :content-props="{ align: 'start', side: 'bottom', sideOffset: 8 }"
            :content-class="
              action.customInput?.inputType === 'number'
                ? 'w-36 p-2'
                : 'w-auto p-2'
            "
            @update:open="setMenuOpen(action, $event)"
          >
            <template #trigger>
              <VbenIconButton
                :aria-label="action.label"
                tabindex="0"
                @mousedown.prevent
                :class="getToolbarButtonClass(action)"
                :disabled="!canRunAction(action)"
                :tooltip="action.label"
                tooltip-side="top"
                variant="ghost"
              >
                <span
                  v-if="getTriggerText(action)"
                  class="text-xs font-semibold tabular-nums"
                >
                  {{ getTriggerText(action) }}
                </span>
                <component
                  v-else-if="action.icon"
                  :is="action.icon"
                  class="size-4"
                />
                <ChevronDown v-if="action.menu" class="size-3 opacity-70" />
                <span
                  v-if="getIndicatorBackground(action)"
                  :style="{ background: getIndicatorBackground(action) }"
                  class="absolute bottom-1 left-1/2 h-1 w-4 -translate-x-1/2 rounded-full shadow-[0_0_0_1px_hsl(var(--card)/0.7)]"
                ></span>
              </VbenIconButton>
            </template>
            <div
              v-if="action.palette"
              class="flex max-w-52 flex-wrap items-center gap-2"
            >
              <button
                v-for="color in action.palette.colors"
                :key="color"
                :aria-label="`${action.label}-${color}`"
                :class="getPaletteSwatchClass(action, color)"
                :style="{ backgroundColor: color }"
                type="button"
                @click="applyPaletteColor(action, color)"
              >
                <Check
                  v-if="getPaletteCurrentColor(action) === color"
                  class="size-4 text-white drop-shadow-sm"
                />
              </button>
              <button
                v-if="action.palette.clear"
                class="h-8 w-full rounded-xl border border-border bg-secondary text-muted-foreground transition-colors hover:bg-accent hover:text-foreground"
                type="button"
                @click="clearPaletteColor(action)"
              >
                {{ $t('ui.tiptap.toolbar.restoreDefault') }}
              </button>
              <div
                v-if="action.customInput"
                class="mt-1 flex w-full flex-col gap-2 border-t border-border pt-2"
              >
                <div class="flex items-center gap-2">
                  <input
                    v-if="action.customInput.inputType === 'color'"
                    :aria-label="action.customInput.placeholder"
                    :value="
                      action.customInput.validate(getCustomDraft(action))
                        ? getCustomDraft(action)
                        : '#000000'
                    "
                    class="h-8 w-10 cursor-pointer rounded border border-border bg-transparent p-1"
                    type="color"
                    @input="
                      setCustomDraft(
                        action,
                        ($event.target as HTMLInputElement).value.toUpperCase(),
                      )
                    "
                  />
                  <input
                    :aria-label="action.customInput.placeholder"
                    :placeholder="action.customInput.placeholder"
                    :type="
                      action.customInput.inputType === 'number'
                        ? 'number'
                        : 'text'
                    "
                    :value="getCustomDraft(action)"
                    class="h-8 min-w-0 flex-1 rounded border border-border bg-background px-2 text-sm text-foreground"
                    @input="
                      setCustomDraft(
                        action,
                        ($event.target as HTMLInputElement).value,
                      )
                    "
                    @keydown.enter.prevent="applyCustomInput(action)"
                  />
                </div>
                <div class="flex justify-end gap-2">
                  <button
                    class="rounded border border-border px-2 py-1 text-xs"
                    type="button"
                    @click="setMenuOpen(action, false)"
                  >
                    {{ $t('ui.tiptap.toolbar.cancel') }}
                  </button>
                  <button
                    class="rounded bg-primary px-2 py-1 text-xs text-primary-foreground disabled:opacity-45"
                    :disabled="!canApplyCustomInput(action)"
                    type="button"
                    @click="applyCustomInput(action)"
                  >
                    {{ $t('ui.tiptap.toolbar.apply') }}
                  </button>
                </div>
              </div>
            </div>
            <div
              v-else-if="action.menu"
              class="flex flex-col"
              :class="action.customInput ? 'gap-0' : 'min-w-32 gap-1'"
            >
              <div
                class="vben-tiptap__menu-list flex max-h-64 flex-col overflow-y-auto"
              >
                <button
                  v-for="item in action.menu.items"
                  :key="item.shortLabel"
                  :class="[
                    getMenuItemClass(item),
                    action.customInput && 'px-2 py-1',
                  ]"
                  :disabled="!canRunMenuItem(item)"
                  type="button"
                  @click="handleMenuItemClick(action, item)"
                >
                  <span
                    v-if="item.shortLabel !== item.label"
                    class="w-7 text-xs font-semibold tracking-wide"
                  >
                    {{ item.shortLabel }}
                  </span>
                  <span class="flex-1">{{ item.label }}</span>
                  <Check
                    v-if="isMenuItemActive(item)"
                    class="size-4 text-primary"
                  />
                </button>
              </div>
              <div
                v-if="action.customInput"
                class="mt-1 flex flex-col gap-2 border-t border-border pt-2"
              >
                <div class="flex items-center gap-2">
                  <input
                    :aria-label="action.customInput.placeholder"
                    :placeholder="action.customInput.placeholder"
                    :type="action.customInput.inputType"
                    :value="getCustomDraft(action)"
                    class="h-8 min-w-0 flex-1 rounded border border-border bg-background px-2 text-sm text-foreground"
                    @input="
                      setCustomDraft(
                        action,
                        ($event.target as HTMLInputElement).value,
                      )
                    "
                    @keydown.enter.prevent="applyCustomInput(action)"
                  />
                </div>
                <div class="flex justify-end gap-2">
                  <button
                    class="mr-auto rounded border border-border px-2 py-1 text-xs"
                    type="button"
                    @click="restoreCustomInputDefault(action)"
                  >
                    {{ $t('ui.tiptap.toolbar.restoreDefault') }}
                  </button>
                  <button
                    class="rounded bg-primary px-2 py-1 text-xs text-primary-foreground disabled:opacity-45"
                    :disabled="!canApplyCustomInput(action)"
                    type="button"
                    @click="applyCustomInput(action)"
                  >
                    {{ $t('ui.tiptap.toolbar.apply') }}
                  </button>
                </div>
              </div>
            </div>
          </VbenPopover>
          <VbenIconButton
            v-else
            :aria-label="action.label"
            tabindex="0"
            @mousedown.prevent
            :class="getToolbarButtonClass(action)"
            :disabled="!canRunAction(action)"
            :tooltip="action.label"
            tooltip-side="top"
            @click="runAction(action)"
          >
            <component :is="action.icon" class="size-4" />
            <span
              v-if="getIndicatorBackground(action)"
              :style="{ background: getIndicatorBackground(action) }"
              class="absolute bottom-1 left-1/2 h-1 w-4 -translate-x-1/2 rounded-full shadow-[0_0_0_1px_hsl(var(--card)/0.7)]"
            ></span>
          </VbenIconButton>
        </template>
        <div
          v-if="groupIndex < toolbarGroups.length - 1"
          class="ml-1 h-5 w-px bg-border"
        ></div>
      </div>
      <div v-if="previewable" class="ml-auto flex items-center">
        <VbenIconButton
          :aria-label="$t('ui.tiptap.toolbar.preview')"
          :class="
            getToolbarButtonClass({
              action: () => {},
              label: $t('ui.tiptap.toolbar.preview'),
            })
          "
          :tooltip="$t('ui.tiptap.toolbar.preview')"
          tooltip-side="top"
          variant="ghost"
          @click="openPreviewModal"
        >
          <Eye class="size-4" />
        </VbenIconButton>
      </div>
    </div>
    <EditorContent v-if="editor" :editor="editor" class="p-4" />
    <PreviewModal
      v-if="previewable"
      :title="$t('ui.tiptap.toolbar.preview')"
      class="w-4/5"
    >
      <Preview :content="previewContent" :min-height="320" />
    </PreviewModal>
  </div>
</template>

<style scoped>
.vben-tiptap__menu-list {
  scrollbar-width: thin;
}

@supports selector(::-webkit-scrollbar) {
  .vben-tiptap__menu-list {
    /* Native `thin` overrides explicit scrollbar sizing in Chromium. */
    scrollbar-width: auto;
  }

  .vben-tiptap__menu-list::-webkit-scrollbar {
    width: 4px;
  }

  .vben-tiptap__menu-list::-webkit-scrollbar-track {
    background: transparent;
  }

  .vben-tiptap__menu-list::-webkit-scrollbar-thumb {
    background: hsl(var(--muted-foreground) / 35%);
    border-radius: 999px;
  }

  .vben-tiptap__menu-list::-webkit-scrollbar-button {
    display: none;
  }
}

.vben-tiptap
  :deep(.vben-tiptap__content p.is-editor-empty:first-child::before) {
  float: left;
  height: 0;
  color: hsl(var(--input-placeholder));
  pointer-events: none;
  content: attr(data-placeholder);
}
</style>
