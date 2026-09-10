import type { ContentApi } from '#/api/core';

import { computed, ref } from 'vue';

import { getApplicableAnnouncements } from '#/api/core';
import { useAnnouncementStore } from '#/stores';

export function useAnnouncementQueue() {
  const announcementStore = useAnnouncementStore();
  const queue = ref<ContentApi.AnnouncementDetail[]>([]);
  const failed = ref(false);
  const current = computed(() => queue.value[0] ?? null);

  async function load() {
    queue.value = [];
    failed.value = false;
    try {
      const announcements = await getApplicableAnnouncements();
      queue.value = announcements.filter(
        ({ id }) => !announcementStore.hasAcknowledged(id),
      );
    } catch {
      failed.value = true;
    }
  }

  function acknowledge() {
    const announcement = current.value;
    if (!announcement) return;
    announcementStore.acknowledge(announcement.id);
    queue.value = queue.value.slice(1);
  }

  return { acknowledge, current, failed, load };
}
