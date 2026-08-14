import { defineComponent, h, onUnmounted } from 'vue';

interface RouteStubOptions {
  className?: string;
  name?: string;
  onMounted?: () => void;
  onUnmounted?: () => void;
  text?: string;
}

export function createRouteStub(options: RouteStubOptions = {}) {
  return defineComponent({
    name: options.name ?? 'RouteStub',
    setup() {
      options.onMounted?.();
      if (options.onUnmounted) {
        onUnmounted(options.onUnmounted);
      }
      return () => h('main', { class: options.className }, options.text);
    },
  });
}

export const RouteStub = createRouteStub();
