-- Operational statistics permissions and bootstrap Admin Users.
-- Depends on scripts 01 through 19.

SET NAMES utf8mb4;

DROP TEMPORARY TABLE IF EXISTS statistics_permission_seed;
CREATE TEMPORARY TABLE statistics_permission_seed (
    code varchar(255) NOT NULL PRIMARY KEY,
    target_identifier varchar(500) NOT NULL,
    target_qualifier varchar(255) NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO statistics_permission_seed (
    code, target_identifier, target_qualifier
)
VALUES
    ('POST:/statistics/overview', '/statistics/overview', 'POST'),
    ('POST:/statistics/range', '/statistics/range', 'POST');

INSERT INTO az_permission (
    del, create_time, update_time, code, name, target_identifier,
    target_qualifier, public_access, built_in
)
SELECT 0, UTC_TIMESTAMP(6), NULL, seed.code, seed.code,
       seed.target_identifier, seed.target_qualifier, 0, 1
FROM statistics_permission_seed seed
WHERE NOT EXISTS (
    SELECT 1 FROM az_permission permission WHERE permission.code = seed.code
);

UPDATE az_permission permission
JOIN statistics_permission_seed seed ON seed.code = permission.code
SET permission.del = 0,
    permission.name = seed.code,
    permission.target_identifier = seed.target_identifier,
    permission.target_qualifier = seed.target_qualifier,
    permission.public_access = 0,
    permission.built_in = 1,
    permission.update_time = UTC_TIMESTAMP(6);

UPDATE az_role_menu binding
JOIN az_menu menu ON menu.id = binding.menu_id
SET binding.del = 1,
    binding.update_time = UTC_TIMESTAMP(6)
WHERE menu.name = 'Statistics'
  AND binding.del = 0;

UPDATE az_menu
SET del = 1,
    update_time = UTC_TIMESTAMP(6)
WHERE name = 'Statistics'
  AND del = 0;

DELETE FROM sys_i18n
WHERE message_key = 'menu.statistics.title';

SET @qi176531_existing_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'qi176531' LIMIT 1
);

INSERT INTO az_user (id, del, create_time, update_time)
SELECT @qi176531_existing_user_id, 0, UTC_TIMESTAMP(6), NULL
WHERE @qi176531_existing_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user WHERE id = @qi176531_existing_user_id
  );

INSERT INTO az_user (del, create_time, update_time)
SELECT 0, UTC_TIMESTAMP(6), NULL
WHERE @qi176531_existing_user_id IS NULL;

SET @qi176531_user_id := COALESCE(@qi176531_existing_user_id, LAST_INSERT_ID());

INSERT INTO sys_admin (
    del, create_time, update_time, user_id, username, password, nickname,
    avatar, description, home_path, status
)
SELECT
    0, UTC_TIMESTAMP(6), NULL, @qi176531_user_id, 'qi176531',
    '$2y$10$J.V81oNdH4p.rr6XG5htbeeDm131bLwRYUOI3kFo1wZJaVx5emA1q',
    'qi176531', NULL, '业务管理员', '/dashboard', 1
WHERE @qi176531_existing_user_id IS NULL;

UPDATE az_user
SET del = 0
WHERE id = @qi176531_user_id
  AND del <> 0;

UPDATE sys_admin
SET del = 0,
    status = 1
WHERE username = 'qi176531'
  AND (del <> 0 OR status <> 1);

SET @qi298743_existing_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'qi298743' LIMIT 1
);

INSERT INTO az_user (id, del, create_time, update_time)
SELECT @qi298743_existing_user_id, 0, UTC_TIMESTAMP(6), NULL
WHERE @qi298743_existing_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user WHERE id = @qi298743_existing_user_id
  );

INSERT INTO az_user (del, create_time, update_time)
SELECT 0, UTC_TIMESTAMP(6), NULL
WHERE @qi298743_existing_user_id IS NULL;

SET @qi298743_user_id := COALESCE(@qi298743_existing_user_id, LAST_INSERT_ID());

INSERT INTO sys_admin (
    del, create_time, update_time, user_id, username, password, nickname,
    avatar, description, home_path, status
)
SELECT
    0, UTC_TIMESTAMP(6), NULL, @qi298743_user_id, 'qi298743',
    '$2y$10$QAJoSdOmzTf5NjoZo3qxQ.sHlOfvZ2t1USkPknyhBgyOk3WFcFFNy',
    'qi298743', NULL, '业务员', '/dashboard', 1
WHERE @qi298743_existing_user_id IS NULL;

UPDATE az_user
SET del = 0
WHERE id = @qi298743_user_id
  AND del <> 0;

UPDATE sys_admin
SET del = 0,
    status = 1
WHERE username = 'qi298743'
  AND (del <> 0 OR status <> 1);

SET @qi1767643_existing_user_id := (
    SELECT user_id FROM sys_admin WHERE username = 'qi1767643' LIMIT 1
);

INSERT INTO az_user (id, del, create_time, update_time)
SELECT @qi1767643_existing_user_id, 0, UTC_TIMESTAMP(6), NULL
WHERE @qi1767643_existing_user_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM az_user WHERE id = @qi1767643_existing_user_id
  );

INSERT INTO az_user (del, create_time, update_time)
SELECT 0, UTC_TIMESTAMP(6), NULL
WHERE @qi1767643_existing_user_id IS NULL;

SET @qi1767643_user_id := COALESCE(@qi1767643_existing_user_id, LAST_INSERT_ID());

INSERT INTO sys_admin (
    del, create_time, update_time, user_id, username, password, nickname,
    avatar, description, home_path, status
)
SELECT
    0, UTC_TIMESTAMP(6), NULL, @qi1767643_user_id, 'qi1767643',
    '$2y$10$pUUgswjqaEdTn6Cy5hllCecp6d4oYziSEaX0BOYR7Dxoy/9g/YCOm',
    'qi1767643', NULL, '运营管理员', '/dashboard', 1
WHERE @qi1767643_existing_user_id IS NULL;

UPDATE az_user
SET del = 0
WHERE id = @qi1767643_user_id
  AND del <> 0;

UPDATE sys_admin
SET del = 0,
    status = 1
WHERE username = 'qi1767643'
  AND (del <> 0 OR status <> 1);

INSERT INTO az_user_role (del, create_time, update_time, user_id, role_id)
SELECT 0, UTC_TIMESTAMP(6), NULL, admin.user_id, role.id
FROM sys_admin admin
JOIN az_role role ON role.code = 'admin' AND role.del = 0
WHERE admin.username IN ('qi176531', 'qi298743', 'qi1767643')
  AND admin.del = 0
  AND NOT EXISTS (
    SELECT 1
    FROM az_user_role binding
    WHERE binding.user_id = admin.user_id
      AND binding.role_id = role.id
      AND binding.del = 0
  );

UPDATE sys_admin
SET home_path = '/dashboard',
    update_time = UTC_TIMESTAMP(6)
WHERE username IN ('admin', 'qi176531', 'qi298743', 'qi1767643')
  AND del = 0
  AND home_path <> '/dashboard';

DROP TEMPORARY TABLE statistics_permission_seed;
