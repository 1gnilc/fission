import type { ContentApi } from '#/api/core';

import { computed, ref } from 'vue';

import { getApplicableAnnouncements } from '#/api/core';
import { useAnnouncementStore } from '#/stores';

/** 仅排除当前前端 Store 中已确认的公告；读取失败显示失败状态，不代表 Server 没有适用公告。 */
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
