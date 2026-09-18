import { ref } from 'vue';

import { defineStore } from 'pinia';

// 确认记录仅在当前前端 Store 生命周期内有效，不写 Server 已读记录，也不持久化到浏览器存储。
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
