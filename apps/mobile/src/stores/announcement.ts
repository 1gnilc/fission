import { ref } from 'vue';

import { defineStore } from 'pinia';

export const useAnnouncementStore = defineStore('announcement', () => {
  const acknowledgedAnnouncementIds = ref<string[]>([]);

  function hasAcknowledged(announcementId: string) {
    return acknowledgedAnnouncementIds.value.includes(announcementId);
  }

  function acknowledge(announcementId: string) {
    if (!hasAcknowledged(announcementId)) {
      acknowledgedAnnouncementIds.value.push(announcementId);
    }
  }

  return { acknowledge, acknowledgedAnnouncementIds, hasAcknowledged };
});
