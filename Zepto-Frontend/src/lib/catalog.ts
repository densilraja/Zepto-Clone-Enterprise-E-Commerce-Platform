/** Presentation helpers for the catalogue: product & category artwork and discount maths. */

const PRODUCT_EMOJI: readonly [RegExp, string][] = [
  [/banana/i, '🍌'],
  [/mango/i, '🥭'],
  [/apple/i, '🍎'],
  [/orange|citrus|mandarin/i, '🍊'],
  [/grape/i, '🍇'],
  [/strawberr|berr/i, '🍓'],
  [/watermelon|melon/i, '🍉'],
  [/avocado/i, '🥑'],
  [/tomato/i, '🍅'],
  [/onion|shallot/i, '🧅'],
  [/potato/i, '🥔'],
  [/carrot/i, '🥕'],
  [/broccoli/i, '🥦'],
  [/spinach|lettuce|leaf|green|coriander/i, '🥬'],
  [/chilli|pepper|capsicum/i, '🌶️'],
  [/garlic/i, '🧄'],
  [/corn/i, '🌽'],
  [/cucumber/i, '🥒'],
  [/egg/i, '🥚'],
  [/croissant/i, '🥐'],
  [/\b(milk|taaza|curd|yogurt|lassi|buttermilk)\b/i, '🥛'],
  [/\b(cheese|paneer|butter)\b/i, '🧀'],
  [/bread|loaf|pav|bun/i, '🍞'],
  [/cake|pastry|muffin|brownie/i, '🧁'],
  [/cookie|biscuit/i, '🍪'],
  [/chocolat|cocoa/i, '🍫'],
  [/chip|lays|crisp|nachos|namkeen|bhujia/i, '🥨'],
  [/popcorn/i, '🍿'],
  [/coffee|espresso|latte|cappuccino/i, '☕'],
  [/tea|chai|matcha/i, '🍵'],
  [/coconut/i, '🥥'],
  [/juice|soda|cola|drink|water/i, '🧃'],
  [/ice\s*cream|kulfi|gelato/i, '🍨'],
  [/chicken|meat|mutton/i, '🍗'],
  [/fish|prawn|salmon/i, '🐟'],
  [/rice|atta|flour|dal|lentil|oats|grain/i, '🌾'],
  [/oil|ghee/i, '🫒'],
  [/honey|jam|spread/i, '🍯'],
  [/noodle|pasta|maggi/i, '🍜'],
  [/toothpaste|brush/i, '🪥'],
  [/shampoo|soap|lotion|wash|serum|cream|dove/i, '🧴'],
  [/dish|detergent|clean|sponge|scrub/i, '🧽'],
  [/paper|towel|tissue|napkin|roll/i, '🧻'],
];

const CATEGORY_EMOJI: readonly [RegExp, string][] = [
  [/fruit/i, '🍎'],
  [/veg/i, '🥦'],
  [/dairy|milk|egg/i, '🥛'],
  [/bak|bread/i, '🥐'],
  [/snack|chip|namkeen/i, '🥨'],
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

/** Product-specific artwork emoji, falling back to category artwork. */
export function productEmoji(productName: string | undefined, categoryName?: string): string {
  if (productName) {
    const match = PRODUCT_EMOJI.find(([pattern]) => pattern.test(productName));
    if (match) {
      return match[1];
    }
  }
  return categoryEmoji(categoryName);
}

const TINTS = [
  '#fff3e6',
  '#eaf9f0',
  '#ecf3ff',
  '#fef0f6',
  '#fff9db',
  '#f2ecff',
  '#e7f9f9',
  '#fef0f0',
];

/** Soft background colour for a category, stable for the same id. */
export function categoryTint(id: number | undefined): string {
  return TINTS[Math.abs(id ?? 0) % TINTS.length] ?? '#f2ecff';
}

/** Whole-number percentage saved, or 0 when there is no discount. */
export function discountPercent(price: number, effectivePrice: number): number {
  if (price <= 0 || effectivePrice >= price) {
    return 0;
  }
  return Math.round(((price - effectivePrice) / price) * 100);
}
