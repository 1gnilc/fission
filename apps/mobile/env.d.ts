interface ImportMetaEnv {
  readonly VITE_APP_API_URL: string;
  readonly VITE_APP_BASE: string;
  readonly VITE_APP_NAMESPACE: string;
  readonly VITE_APP_PORT?: string;
  readonly VITE_APP_PROXY_TARGET_PORT?: string;
  readonly VITE_APP_STORE_SECURE_KEY: string;
  readonly VITE_APP_TITLE: string;
  readonly VITE_ROUTER_HISTORY: 'hash' | 'history';
}
