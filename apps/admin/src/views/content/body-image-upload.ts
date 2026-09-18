import type {
  ImageUploadOptions,
  ImageUploadResult,
} from '@vben/plugins/tiptap';

import { ref } from 'vue';

import { ElMessage } from 'element-plus';

import {
  IMAGE_MAX_SIZE,
  IMAGE_TYPES,
  uploadImage,
} from '#/composables/use-image-upload';
import { $t } from '#/locales';

/** 富文本正文图片上传反馈的本地化消息键。 */
interface BodyImageUploadMessageKeys {
  /** 正文图片上传失败的提示消息键。 */
  failed: string;
  /** 正文仍有图片正在上传时的校验消息键。 */
  pending: string;
}

/** 跟踪当前编辑会话的正文图片；待上传或失败时阻止提交，旧会话完成不得改变新草稿状态。 */
export function useBodyImageUpload(messageKeys: BodyImageUploadMessageKeys) {
  const pendingUploads = ref(0);
  const uploadFailed = ref(false);
  let editSession = 0;

  const options: ImageUploadOptions = {
    accept: IMAGE_TYPES.join(','),
    maxSize: IMAGE_MAX_SIZE,
    onUploadError: () => ElMessage.error($t(messageKeys.failed)),
    async upload(file): Promise<ImageUploadResult> {
      const currentSession = editSession;
      pendingUploads.value++;
      try {
        const image = await uploadImage(file);
        if (currentSession === editSession) uploadFailed.value = false;
        return { objectKey: image.objectKey, url: image.url };
      } catch (error) {
        if (currentSession === editSession) uploadFailed.value = true;
        throw error;
      } finally {
        if (currentSession === editSession) pendingUploads.value--;
      }
    },
  };

  function validateBeforeSubmit() {
    if (pendingUploads.value > 0) {
      ElMessage.warning($t(messageKeys.pending));
      return false;
    }
    if (uploadFailed.value) {
      ElMessage.error($t(messageKeys.failed));
      return false;
    }
    return true;
  }

  // 重置只隔离编辑会话，不声称已取消远端上传或删除已上传对象。
  function reset() {
    editSession++;
    pendingUploads.value = 0;
    uploadFailed.value = false;
  }

  return { options, reset, validateBeforeSubmit };
}
