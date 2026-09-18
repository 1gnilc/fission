import 'vue-router';

/** 客户底部导航的五个业务路由名称。 */
export type TabbarRouteName = 'fund' | 'home' | 'market' | 'my' | 'team';

declare module 'vue-router' {
  /** 客户路由的登录提示、底部导航和页面标题配置。 */
  interface RouteMeta {
    /** 是否参与全局登录提示；不是自动重定向的路由守卫。 */
    requiresAuth?: boolean;
    /** 是否显示底部导航；省略时不显示。 */
    tabbar?: boolean;
    /** 底部导航需要高亮的业务入口；省略时沿用路由自身归属。 */
    tabbarActive?: TabbarRouteName;
    /** 页面标题的本地化消息键；省略时不提供路由标题。 */
    title?: string;
  }
}
