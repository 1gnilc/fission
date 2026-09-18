import { beforeEach, describe, expect, it, vi } from 'vitest';

import { useBodyImageUpload } from '../body-image-upload';

const runtime = vi.hoisted(() => ({
  messages: {
    error: vi.fn(),
    warning: vi.fn(),
  },
  uploadImage: vi.fn(),
}));

vi.mock('element-plus', () => ({ ElMessage: runtime.messages }));
vi.mock('#/composables/use-image-upload', () => ({
  IMAGE_MAX_SIZE: 3 * 1024 * 1024,
  IMAGE_TYPES: ['image/jpeg', 'image/png'],
  uploadImage: runtime.uploadImage,
}));
vi.mock('#/locales', () => ({ $t: (key: string) => key }));

function createBodyImages() {
  return useBodyImageUpload({
    failed: 'body upload failed',
    pending: 'body upload pending',
  });
}

describe('content body image upload', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('正文图片尚在上传时不能提交内容', async () => {
    let finishUpload:
      | ((value: { objectKey: string; url: string }) => void)
      | undefined;
    runtime.uploadImage.mockReturnValueOnce(
      new Promise((resolve) => {
        finishUpload = resolve;
      }),
    );
    const bodyImages = createBodyImages();
    const upload = bodyImages.options.upload(
      new File(['image'], 'body.png', { type: 'image/png' }),
    );

    expect(bodyImages.validateBeforeSubmit()).toBe(false);
    expect(runtime.messages.warning).toHaveBeenCalledWith(
      'body upload pending',
    );

    finishUpload?.({ objectKey: 'images/body.png', url: '/images/body.png' });
    await expect(upload).resolves.toEqual({
      objectKey: 'images/body.png',
      url: '/images/body.png',
    });
    expect(bodyImages.validateBeforeSubmit()).toBe(true);
  });

  it('正文图片上传失败后阻止提交，后续成功上传可恢复', async () => {
    const bodyImages = createBodyImages();
    const image = new File(['image'], 'body.png', { type: 'image/png' });
    runtime.uploadImage.mockRejectedValueOnce(new Error('upload failed'));

    await expect(bodyImages.options.upload(image)).rejects.toThrow(
      'upload failed',
    );
    expect(bodyImages.validateBeforeSubmit()).toBe(false);
    expect(runtime.messages.error).toHaveBeenCalledWith('body upload failed');

    runtime.uploadImage.mockResolvedValueOnce({
      objectKey: 'images/body.png',
      url: '/images/body.png',
    });
    await bodyImages.options.upload(image);
    expect(bodyImages.validateBeforeSubmit()).toBe(true);
  });

  it('新编辑会话不继承旧上传的结束或失败状态', async () => {
    // 先重置编辑会话，再拒绝旧上传；旧 finally 不能扣减新会话计数或留下失败标记。
    let failOldUpload: ((error: Error) => void) | undefined;
    runtime.uploadImage.mockReturnValueOnce(
      new Promise((_, reject) => {
        failOldUpload = reject;
      }),
    );
    const bodyImages = createBodyImages();
    const oldUpload = bodyImages.options.upload(
      new File(['image'], 'old.png', { type: 'image/png' }),
    );

    bodyImages.reset();
    failOldUpload?.(new Error('old upload failed'));
    await expect(oldUpload).rejects.toThrow('old upload failed');

    bodyImages.options.onUploadError?.(new Error('invalid image'));
    expect(runtime.messages.error).toHaveBeenCalledWith('body upload failed');
    expect(bodyImages.validateBeforeSubmit()).toBe(true);
  });
});
