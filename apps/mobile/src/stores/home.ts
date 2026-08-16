import { defineStore } from 'pinia';

export const useHomeStore = defineStore('home', {
  actions: {
    markAnnouncementShown() {
      this.announcementShown = true;
    },
  },
  state: () => ({
    announcementShown: false,
  }),
});
