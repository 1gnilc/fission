-- Rename stored Admin menu translation keys after removing the page namespace.
-- Exact matches preserve operator-defined titles; repeating this is a no-op.
UPDATE az_menu
SET title = 'dashboard.title', update_time = UTC_TIMESTAMP(6)
WHERE title = 'page.dashboard.title';

UPDATE az_menu
SET title = 'auth.profile', update_time = UTC_TIMESTAMP(6)
WHERE title = 'page.auth.profile';
