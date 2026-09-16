-- Rename the built-in Market routes without changing menu identities or grants.
-- Exact old-path matches preserve custom paths and make this safe to repeat.
UPDATE az_menu
SET path = CASE name
        WHEN 'MarketManagement' THEN '/market'
        WHEN 'ProductCategory' THEN '/market/category'
        WHEN 'Product' THEN '/market/product'
    END,
    update_time = UTC_TIMESTAMP(6)
WHERE built_in = 1
  AND ((name = 'MarketManagement' AND path = '/market-management')
    OR (name = 'ProductCategory' AND path = '/market-management/category')
    OR (name = 'Product' AND path = '/market-management/product'));
