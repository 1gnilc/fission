import 'vue-router';

export type TabbarRouteName = 'fund' | 'home' | 'market' | 'my' | 'team';

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean;
    tabbar?: boolean;
    tabbarActive?: TabbarRouteName;
    title?: string;
  }
}
