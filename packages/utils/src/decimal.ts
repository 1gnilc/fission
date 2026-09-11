import DecimalJs from 'decimal.js';

// Covers SQL DECIMAL aggregates (65 digits) and the current percentage products.
export const Decimal = DecimalJs.clone({ precision: 80 });
export type Decimal = DecimalJs;
