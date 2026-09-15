import { afterEach, beforeAll, describe, expect, it, vi } from 'vitest';

declare global {
  interface Window {
    __thirdPartySupportLoads?: number;
    happyDOM: {
      settings: {
        disableJavaScriptFileLoading: boolean;
        enableJavaScriptEvaluation: boolean;
      };
    };
  }
}

const api = vi.hoisted(() => ({
  getCustomerSupportSettings: vi.fn(),
}));

vi.mock('#/api/core', () => api);

describe('useThirdPartySupport', () => {
  const scriptUrl =
    'data:text/javascript,window.__thirdPartySupportLoads%20%3D%20(window.__thirdPartySupportLoads%20%7C%7C%200)%20%2B%201%3B';

  beforeAll(() => {
    window.happyDOM.settings.disableJavaScriptFileLoading = false;
    window.happyDOM.settings.enableJavaScriptEvaluation = true;
  });

  afterEach(() => {
    document.body
      .querySelectorAll('script')
      .forEach((script) => script.remove());
    vi.clearAllMocks();
    vi.resetModules();
    delete window.__thirdPartySupportLoads;
  });

  it('requests anonymous settings once and executes the configured URL once', async () => {
    api.getCustomerSupportSettings.mockResolvedValue({
      supportHours: '24 hours',
      telegramBotLink: null,
      telegramChannelLink: null,
      telegramSupportLink: 'https://t.me/QualitySupport',
      thirdPartySupportScriptUrl: scriptUrl,
    });
    const { useThirdPartySupport } =
      await import('#/composables/use-third-party-support');
    const support = useThirdPartySupport();

    const first = support.load();
    const second = support.load();
    await Promise.all([first, second]);

    await support.load();
    expect(api.getCustomerSupportSettings).toHaveBeenCalledOnce();
    expect(document.body.querySelectorAll('script')).toHaveLength(1);
    expect(document.body.querySelector('script')?.src).toBe(scriptUrl);
    expect(window.__thirdPartySupportLoads).toBe(1);
  });

  it('does not create a script when the optional URL is absent', async () => {
    api.getCustomerSupportSettings.mockResolvedValue({
      supportHours: '24 hours',
      telegramBotLink: null,
      telegramChannelLink: null,
      telegramSupportLink: 'https://t.me/QualitySupport',
      thirdPartySupportScriptUrl: null,
    });
    const { useThirdPartySupport } =
      await import('#/composables/use-third-party-support');

    await useThirdPartySupport().load();

    expect(api.getCustomerSupportSettings).toHaveBeenCalledOnce();
    expect(document.body.querySelector('script')).toBeNull();
  });
});
