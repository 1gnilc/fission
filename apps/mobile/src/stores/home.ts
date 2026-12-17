import { defineStore } from 'pinia';

export const useHomeStore = defineStore('home', {
  actions: {
    hasAnnouncementBeenShown(announcementId: string) {
      return this.shownAnnouncementIds.includes(announcementId);
    },
    markAnnouncementShown(announcementId: string) {
      if (!this.hasAnnouncementBeenShown(announcementId)) {
        this.shownAnnouncementIds.push(announcementId);
      }
    },
  },
  state: () => ({
    dismissedCashBonusPromotions: new Set<string>(),
    shownAnnouncementIds: [] as string[],
  }),
});
