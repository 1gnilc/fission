import type { MaybeRefOrGetter } from 'vue';

import { computed, ref, toValue, watch } from 'vue';
import { useI18n } from 'vue-i18n';
import { useRouter } from 'vue-router';

import QRCode from 'qrcode';
import { showToast } from 'vant';

export function useInvitationSharing(code: MaybeRefOrGetter<string>) {
  const router = useRouter();
  const { t } = useI18n();
  const qrCodeDataUrl = ref('');
  const qrCodeError = ref(false);
  const qrCodeLoading = ref(false);
  const invitationLink = computed(() => {
    const invitationCode = toValue(code);
    if (!invitationCode) return '';
    const href = router.resolve({
      name: 'register',
      query: { inviteCode: invitationCode },
    }).href;
    return new URL(href, window.location.origin).href;
  });

  watch(
    invitationLink,
    async (link, _, onCleanup) => {
      let active = true;
      onCleanup(() => {
        active = false;
      });
      qrCodeDataUrl.value = '';
      qrCodeError.value = false;
      qrCodeLoading.value = Boolean(link);
      if (!link) return;
      try {
        const image = await QRCode.toDataURL(link, {
          color: { dark: '#111827', light: '#ffffff' },
          errorCorrectionLevel: 'H',
          margin: 4,
          width: 512,
        });
        if (active) qrCodeDataUrl.value = image;
      } catch {
        if (active) qrCodeError.value = true;
      } finally {
        if (active) qrCodeLoading.value = false;
      }
    },
    { immediate: true },
  );

  async function copyInvitation(value: string, successMessage: string) {
    try {
      if (!value || !navigator.clipboard?.writeText)
        throw new Error('Clipboard unavailable');
      await navigator.clipboard.writeText(value);
      showToast({ message: successMessage, type: 'success' });
    } catch {
      showToast({ message: t('invite.copyFailure'), type: 'fail' });
    }
  }
  return {
    copyInvitation,
    invitationLink,
    qrCodeDataUrl,
    qrCodeError,
    qrCodeLoading,
  };
}
