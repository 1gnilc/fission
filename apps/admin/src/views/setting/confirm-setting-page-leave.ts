import { ElMessageBox } from 'element-plus';

import { $t } from '#/locales';

export async function confirmSettingPageLeave(changed: boolean) {
  if (!changed) return true;

  try {
    await ElMessageBox.confirm(
      $t('page.rbacCommon.unsavedConfirm'),
      $t('page.rbacCommon.unsavedTitle'),
      { type: 'warning' },
    );
    return true;
  } catch {
    return false;
  }
}
