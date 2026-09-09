import { getCustomerSupportSettings } from '#/api/core';

let loadPromise: Promise<void> | undefined;

async function requestAndLoadScript() {
  const { thirdPartySupportScriptUrl } = await getCustomerSupportSettings();
  if (!thirdPartySupportScriptUrl) return;

  await new Promise<void>((resolve, reject) => {
    const script = document.createElement('script');
    script.type = 'text/javascript';
    script.src = thirdPartySupportScriptUrl;
    script.addEventListener('load', () => resolve(), { once: true });
    script.addEventListener(
      'error',
      () =>
        reject(
          new Error('Third-party customer support script failed to load.'),
        ),
      { once: true },
    );
    document.body.append(script);
  });
}

export function useThirdPartySupport() {
  function load() {
    loadPromise ??= requestAndLoadScript();
    return loadPromise;
  }

  return { load };
}
