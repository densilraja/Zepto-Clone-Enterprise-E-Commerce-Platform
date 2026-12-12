/** Presentation helpers for the catalogue: category artwork and discount maths. */

const CATEGORY_EMOJI: readonly [RegExp, string][] = [
  [/fruit/i, '🍎'],
  [/veg/i, '🥦'],
  [/dairy|milk|egg/i, '🥛'],
  [/bak|bread/i, '🥐'],
  [/snack|chip|namkeen/i, '🍿'],
  [/bever|drink|juice|tea|coffee/i, '🧃'],
  [/meat|fish|chicken/i, '🍗'],
  [/frozen|ice/i, '🧊'],
  [/sweet|choc|candy/i, '🍫'],
  [/rice|atta|grain|dal|staple/i, '🌾'],
  [/spice|masala/i, '🌶️'],
  [/oil|ghee/i, '🫒'],
  [/baby/i, '🍼'],
  [/pet/i, '🐾'],
  [/pharma|health|medic/i, '💊'],
  [/personal|beauty|care|skin|hair/i, '🧴'],
  [/home|house|clean/i, '🧽'],
  [/kitchen/i, '🍳'],
  [/electr/i, '🔌'],
];

/** Emoji that stands in for a category's artwork. */
export function categoryEmoji(name: string | undefined): string {
  if (!name) {
    return '🛍️';
  }
  return CATEGORY_EMOJI.find(([pattern]) => pattern.test(name))?.[1] ?? '🛍️';
}

const TINTS = [
  '#fff1e6',
  '#e9f7ef',
  '#eaf2ff',
  '#fdf0f7',
  '#fff8db',
  '#f0ecff',
  '#e6f7f8',
  '#fdeeee',
];

/** Soft background colour for a category, stable for the same id. */
export function categoryTint(id: number | undefined): string {
  return TINTS[Math.abs(id ?? 0) % TINTS.length] ?? '#f0ecff';
}

/** Whole-number percentage saved, or 0 when there is no discount. */
export function discountPercent(price: number, effectivePrice: number): number {
  if (price <= 0 || effectivePrice >= price) {
    return 0;
  }
  return Math.round(((price - effectivePrice) / price) * 100);
}
