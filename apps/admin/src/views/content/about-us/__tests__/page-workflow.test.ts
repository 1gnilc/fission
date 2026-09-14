/* eslint-disable vue/one-component-per-file -- Local stubs keep the workflow test focused on page behavior. */
import type { ImageUploadOptions } from '@vben/plugins/tiptap';

import { flushPromises, mount } from '@vue/test-utils';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import AboutUsPage from '../index.vue';

type RouteGuard = () => Promise<boolean>;

const runtime = vi.hoisted(() => ({
  canUpdate: true,
  api: {
    getAboutUsInfo: vi.fn(),
    updateAboutUs: vi.fn(),
  },
  confirm: vi.fn(),
  errorHandler: vi.fn(),
  messages: {
    error: vi.fn(),
    success: vi.fn(),
    warning: vi.fn(),
  },
  routeGuard: undefined as RouteGuard | undefined,
  uploadImage: vi.fn(),
}));

vi.mock('@vben/access', () => ({
  useAccess: () => ({
    hasAccessByCodes: () => runtime.canUpdate,
  }),
}));

vi.mock('vue-router', () => ({
  onBeforeRouteLeave: (guard: RouteGuard) => {
    runtime.routeGuard = guard;
  },
}));

vi.mock('@vben/common-ui', async () => {
  const { defineComponent, h } = await import('vue');
  return {
    Page: defineComponent({
      setup(_, { slots }) {
        return () => h('main', slots.default?.());
      },
    }),
    VbenButton: defineComponent({
      name: 'VbenButton',
      props: { disabled: Boolean, loading: Boolean },
      emits: ['click'],
      setup(props, { emit, slots }) {
        return () =>
          h(
            'button',
            {
              disabled: props.disabled || props.loading,
              onClick: () => emit('click'),
            },
            slots.default?.(),
          );
      },
    }),
  };
});

vi.mock('@vben/icons', async () => {
  const { defineComponent } = await import('vue');
  return { IconifyIcon: defineComponent({ render: () => null }) };
});

vi.mock('@vben/plugins/tiptap', async () => {
  const { defineComponent } = await import('vue');
  return {
    VbenTiptap: defineComponent({
      name: 'VbenTiptap',
      props: {
        editable: { default: true, type: Boolean },
        imageUpload: { default: undefined, type: Object },
        maxHeight: { default: undefined, type: [Number, String] },
        minHeight: { default: undefined, type: [Number, String] },
        modelValue: { default: '', type: String },
      },
      emits: ['update:modelValue'],
      render: () => null,
    }),
  };
});

vi.mock('element-plus', async () => {
  const { defineComponent, h } = await import('vue');
  const SlotContainer = defineComponent({
    setup(_, { slots }) {
      return () => h('div', slots.default?.());
    },
  });
  return {
    ElAlert: SlotContainer,
    ElMessage: runtime.messages,
    ElMessageBox: { confirm: runtime.confirm },
    ElTabPane: SlotContainer,
    ElTabs: SlotContainer,
  };
});

vi.mock('#/api/content', () => ({
  ContentApi: { Locales: ['en-US', 'ha-NG', 'yo-NG'] },
  getAboutUsInfo: runtime.api.getAboutUsInfo,
  updateAboutUs: runtime.api.updateAboutUs,
}));
vi.mock('#/composables/use-image-upload', () => ({
  IMAGE_MAX_SIZE: 3 * 1024 * 1024,
  IMAGE_TYPES: ['image/png'],
  uploadImage: runtime.uploadImage,
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

function mountPage() {
  return mount(AboutUsPage, {
    global: {
      config: { errorHandler: runtime.errorHandler },
      directives: {
        access: () => undefined,
        loading: (element, binding) => {
          element.dataset.loading = String(binding.value);
        },
      },
    },
  });
}

function button(wrapper: ReturnType<typeof mount>, text: string) {
  const result = wrapper
    .findAll('button')
    .find((candidate) => candidate.text() === text);
  if (!result) throw new Error(`Missing button: ${text}`);
  return result;
}

describe('about us content page workflow', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    runtime.canUpdate = true;
    runtime.routeGuard = undefined;
    runtime.api.getAboutUsInfo.mockResolvedValue([]);
    runtime.api.updateAboutUs.mockResolvedValue(undefined);
    runtime.confirm.mockResolvedValue(undefined);
  });

  it('keeps every rich text editor read-only without update access', async () => {
    runtime.canUpdate = false;
    const wrapper = mountPage();
    await flushPromises();

    expect(
      wrapper
        .findAllComponents({ name: 'VbenTiptap' })
        .map((editor) => editor.props('editable')),
    ).toEqual([false, false, false]);
  });

  it('makes every editor read-only during saving and restores the draft after failure', async () => {
    runtime.api.getAboutUsInfo.mockResolvedValue([
      { body: '<p>Original</p>', locale: 'en-US' },
    ]);
    const request = Promise.withResolvers<undefined>();
    runtime.api.updateAboutUs.mockReturnValueOnce(request.promise);
    const wrapper = mountPage();
    await flushPromises();
    const editors = wrapper.findAllComponents({ name: 'VbenTiptap' });
    editors[0]?.vm.$emit('update:modelValue', '<p>Changed</p>');
    await wrapper.vm.$nextTick();
    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');
    await flushPromises();
    expect(editors.map((editor) => editor.props('editable'))).toEqual([
      false,
      false,
      false,
    ]);
    expect(
      wrapper.get('.about-us-management__editor').attributes('data-loading'),
    ).toBe('true');
    expect(runtime.api.updateAboutUs).toHaveBeenCalledWith({
      variants: [{ body: '<p>Changed</p>', locale: 'en-US' }],
    });
    wrapper.findComponent({ name: 'VbenButton' }).vm.$emit('click');
    await flushPromises();
    expect(runtime.api.updateAboutUs).toHaveBeenCalledOnce();

    request.reject(new Error('save failed'));
    await flushPromises();
    expect(runtime.errorHandler).toHaveBeenCalledOnce();
    expect(editors.map((editor) => editor.props('editable'))).toEqual([
      true,
      true,
      true,
    ]);
    expect(
      wrapper.get('.about-us-management__editor').attributes('data-loading'),
    ).toBe('false');
    expect(editors[0]?.props('modelValue')).toBe('<p>Changed</p>');
    await runtime.routeGuard?.();
    expect(runtime.confirm).toHaveBeenCalledOnce();

    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');
    await flushPromises();
    expect(runtime.api.updateAboutUs).toHaveBeenCalledTimes(2);
    expect(editors.map((editor) => editor.props('editable'))).toEqual([
      true,
      true,
      true,
    ]);
    await runtime.routeGuard?.();
    expect(runtime.confirm).toHaveBeenCalledOnce();
    wrapper.unmount();
  });

  it('uses a taller editing area for every locale', async () => {
    const wrapper = mountPage();
    await flushPromises();

    const expectedHeight =
      'clamp(360px, calc(var(--vben-content-height) - 280px), 580px)';
    const editors = wrapper.findAllComponents({ name: 'VbenTiptap' });
    expect(editors.map((editor) => editor.props('minHeight'))).toEqual([
      expectedHeight,
      expectedHeight,
      expectedHeight,
    ]);
    expect(editors.map((editor) => editor.props('maxHeight'))).toEqual([
      expectedHeight,
      expectedHeight,
      expectedHeight,
    ]);
  });

  it('loads the unconfigured singleton as an empty form and requires English Body', async () => {
    const wrapper = mountPage();
    await flushPromises();

    expect(runtime.api.getAboutUsInfo).toHaveBeenCalledOnce();
    expect(
      wrapper
        .findAllComponents({ name: 'VbenTiptap' })
        .map((editor) => editor.props('modelValue')),
    ).toEqual(['', '', '']);

    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');

    expect(runtime.messages.error).toHaveBeenCalledWith(
      'page.aboutUs.validation.englishRequired',
    );
    expect(runtime.api.updateAboutUs).not.toHaveBeenCalled();
  });

  it('leaves directly when the loaded form has not changed', async () => {
    const wrapper = mountPage();
    await flushPromises();
    const guard = runtime.routeGuard;
    if (!guard) throw new Error('Route guard was not registered');

    await expect(guard()).resolves.toBe(true);

    expect(runtime.confirm).not.toHaveBeenCalled();
    wrapper.unmount();
  });

  it('leaves after confirming that dirty rich text should be discarded', async () => {
    runtime.api.getAboutUsInfo.mockResolvedValueOnce([
      { body: '<p>Original</p>', locale: 'en-US' },
    ]);
    const wrapper = mountPage();
    await flushPromises();
    wrapper
      .findComponent({ name: 'VbenTiptap' })
      .vm.$emit('update:modelValue', '<p>Changed</p>');
    await wrapper.vm.$nextTick();
    const guard = runtime.routeGuard;
    if (!guard) throw new Error('Route guard was not registered');

    await expect(guard()).resolves.toBe(true);

    expect(runtime.confirm).toHaveBeenCalledOnce();
    wrapper.unmount();
  });

  it('saves exact rich text, omits empty translations, and resets dirty state', async () => {
    runtime.api.getAboutUsInfo.mockResolvedValueOnce([
      { body: '<p>Original</p>', locale: 'en-US' },
      { body: '<p>Game da mu</p>', locale: 'ha-NG' },
    ]);
    const wrapper = mountPage();
    await flushPromises();
    wrapper
      .findAllComponents({ name: 'VbenTiptap' })[0]
      ?.vm.$emit('update:modelValue', '<p> Exact body </p>');
    await wrapper.vm.$nextTick();

    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');
    await flushPromises();

    expect(runtime.api.updateAboutUs).toHaveBeenCalledWith({
      variants: [
        { body: '<p> Exact body </p>', locale: 'en-US' },
        { body: '<p>Game da mu</p>', locale: 'ha-NG' },
      ],
    });
    expect(runtime.messages.success).toHaveBeenCalledWith(
      'page.aboutUs.messages.saveSuccess',
    );
    const guard = runtime.routeGuard;
    if (!guard) throw new Error('Route guard was not registered');
    await expect(guard()).resolves.toBe(true);
    expect(runtime.confirm).not.toHaveBeenCalled();
  });

  it('protects unsaved rich text and keeps edits after a failed save for retry', async () => {
    runtime.api.getAboutUsInfo.mockResolvedValueOnce([
      { body: '<p>Original</p>', locale: 'en-US' },
    ]);
    runtime.api.updateAboutUs.mockRejectedValueOnce(new Error('save failed'));
    const wrapper = mountPage();
    await flushPromises();
    wrapper
      .findAllComponents({ name: 'VbenTiptap' })[0]
      ?.vm.$emit('update:modelValue', '<p>Changed</p>');
    await wrapper.vm.$nextTick();

    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');
    await vi.waitFor(() =>
      expect(runtime.api.updateAboutUs).toHaveBeenCalledOnce(),
    );
    expect(runtime.messages.success).not.toHaveBeenCalled();

    runtime.confirm.mockRejectedValueOnce(new Error('keep editing'));
    const guard = runtime.routeGuard;
    if (!guard) throw new Error('Route guard was not registered');
    await expect(guard()).resolves.toBe(false);

    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');
    await vi.waitFor(() =>
      expect(runtime.api.updateAboutUs).toHaveBeenCalledTimes(2),
    );
    expect(runtime.messages.success).toHaveBeenCalledOnce();
  });

  it('blocks save after a Managed Image upload failure until another upload succeeds', async () => {
    runtime.api.getAboutUsInfo.mockResolvedValueOnce([
      { body: '<p>About us</p>', locale: 'en-US' },
    ]);
    const wrapper = mountPage();
    await flushPromises();
    const imageUpload = wrapper
      .findComponent({ name: 'VbenTiptap' })
      .props('imageUpload') as ImageUploadOptions;
    const image = new File(['image'], 'body.png', { type: 'image/png' });

    runtime.uploadImage.mockRejectedValueOnce(new Error('upload failed'));
    await expect(imageUpload.upload(image)).rejects.toThrow('upload failed');
    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');
    expect(runtime.api.updateAboutUs).not.toHaveBeenCalled();

    runtime.uploadImage.mockResolvedValueOnce({
      objectKey: 'images/body.png',
      url: 'https://images.example.test/images/body.png',
    });
    await imageUpload.upload(image);
    wrapper
      .findComponent({ name: 'VbenTiptap' })
      .vm.$emit(
        'update:modelValue',
        '<p>About us</p><img data-object-key="images/body.png">',
      );
    await wrapper.vm.$nextTick();
    await button(wrapper, 'page.aboutUs.actions.save').trigger('click');
    await vi.waitFor(() =>
      expect(runtime.api.updateAboutUs).toHaveBeenCalledOnce(),
    );
  });

  it('shows a retry path when initial loading fails', async () => {
    runtime.api.getAboutUsInfo
      .mockRejectedValueOnce(new Error('load failed'))
      .mockResolvedValueOnce([{ body: '<p>Recovered</p>', locale: 'en-US' }]);
    const wrapper = mountPage();
    await flushPromises();

    await button(wrapper, 'page.aboutUs.actions.retry').trigger('click');
    await flushPromises();

    expect(runtime.api.getAboutUsInfo).toHaveBeenCalledTimes(2);
    expect(
      wrapper.findComponent({ name: 'VbenTiptap' }).props('modelValue'),
    ).toBe('<p>Recovered</p>');
  });
});
