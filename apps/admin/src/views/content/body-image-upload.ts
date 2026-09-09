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

interface BodyImageUploadMessageKeys {
  failed: string;
  pending: string;
}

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

  function reset() {
    editSession++;
    pendingUploads.value = 0;
    uploadFailed.value = false;
  }

  return { options, reset, validateBeforeSubmit };
}
