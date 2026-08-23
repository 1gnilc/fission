import './styles/index.css';

async function initApplication() {
  const namespace = import.meta.env.VITE_APP_NAMESPACE || 'fission-mobile';
  const { bootstrap } = await import('./bootstrap');
  await bootstrap(namespace);
}

initApplication();
