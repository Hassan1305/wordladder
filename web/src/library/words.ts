// Picture library: everyday words with a short visual description.
// Pictures in public/library/<slug>.jpg were generated once with Nano Banana
// through Firebase AI Logic (see src/dev/libraryGen.ts) and ship as static files,
// so practice cards and picture choices work offline and without cloud quota.

export interface LibraryWord {
  word: string;
  category: string;
  visual: string;
}

export const LIBRARY: LibraryWord[] = [
  // Kitchen
  { word: 'kettle', category: 'kitchen thing', visual: 'silver electric kettle with a black handle' },
  { word: 'teapot', category: 'kitchen thing', visual: 'round white china teapot' },
  { word: 'mug', category: 'kitchen thing', visual: 'white mug with a green stripe' },
  { word: 'cup', category: 'kitchen thing', visual: 'blue cup on a saucer' },
  { word: 'glass', category: 'kitchen thing', visual: 'clear drinking glass of water' },
  { word: 'plate', category: 'kitchen thing', visual: 'plain white dinner plate' },
  { word: 'bowl', category: 'kitchen thing', visual: 'cream ceramic bowl' },
  { word: 'spoon', category: 'kitchen thing', visual: 'silver teaspoon' },
  { word: 'fork', category: 'kitchen thing', visual: 'silver dinner fork' },
  { word: 'knife', category: 'kitchen thing', visual: 'table knife with a wooden handle' },
  { word: 'pan', category: 'kitchen thing', visual: 'black frying pan' },
  { word: 'toaster', category: 'kitchen thing', visual: 'silver two-slice toaster' },
  { word: 'fridge', category: 'kitchen thing', visual: 'tall white fridge' },
  { word: 'oven', category: 'kitchen thing', visual: 'white kitchen oven with a glass door' },
  { word: 'sink', category: 'kitchen thing', visual: 'steel kitchen sink with a tap' },
  { word: 'bin', category: 'kitchen thing', visual: 'grey pedal rubbish bin' },
  // Food and drink
  { word: 'bread', category: 'food', visual: 'loaf of sliced brown bread' },
  { word: 'apple', category: 'food', visual: 'shiny red apple' },
  { word: 'banana', category: 'food', visual: 'ripe yellow banana' },
  { word: 'orange', category: 'food', visual: 'round orange fruit' },
  { word: 'egg', category: 'food', visual: 'brown egg in an egg cup' },
  { word: 'cheese', category: 'food', visual: 'wedge of yellow cheese' },
  { word: 'milk', category: 'drink', visual: 'glass bottle of milk' },
  { word: 'tea', category: 'drink', visual: 'cup of hot tea with steam' },
  { word: 'coffee', category: 'drink', visual: 'cup of black coffee' },
  { word: 'water', category: 'drink', visual: 'bottle of water' },
  { word: 'sugar', category: 'food', visual: 'bowl of white sugar cubes' },
  // Bathroom
  { word: 'toothbrush', category: 'bathroom thing', visual: 'blue toothbrush with white bristles' },
  { word: 'toothpaste', category: 'bathroom thing', visual: 'tube of toothpaste' },
  { word: 'soap', category: 'bathroom thing', visual: 'bar of pink soap' },
  { word: 'towel', category: 'bathroom thing', visual: 'folded blue towel' },
  { word: 'comb', category: 'bathroom thing', visual: 'black plastic comb' },
  { word: 'hairbrush', category: 'bathroom thing', visual: 'wooden hairbrush' },
  { word: 'razor', category: 'bathroom thing', visual: 'blue shaving razor' },
  { word: 'mirror', category: 'bathroom thing', visual: 'round wall mirror' },
  { word: 'toilet', category: 'bathroom thing', visual: 'white toilet' },
  { word: 'bath', category: 'bathroom thing', visual: 'white bathtub' },
  // Bedroom and clothes
  { word: 'bed', category: 'furniture', visual: 'single bed with a blue duvet' },
  { word: 'pillow', category: 'bedroom thing', visual: 'white pillow' },
  { word: 'blanket', category: 'bedroom thing', visual: 'folded red wool blanket' },
  { word: 'slippers', category: 'clothing', visual: 'pair of grey wool slippers' },
  { word: 'shoes', category: 'clothing', visual: 'pair of brown lace-up shoes' },
  { word: 'socks', category: 'clothing', visual: 'pair of navy socks' },
  { word: 'shirt', category: 'clothing', visual: 'light blue shirt with buttons' },
  { word: 'jumper', category: 'clothing', visual: 'green knitted jumper' },
  { word: 'trousers', category: 'clothing', visual: 'pair of grey trousers' },
  { word: 'coat', category: 'clothing', visual: 'long navy winter coat' },
  { word: 'hat', category: 'clothing', visual: 'brown flat cap' },
  { word: 'watch', category: 'everyday thing', visual: 'wristwatch with a leather strap' },
  // Living room
  { word: 'remote', category: 'living room thing', visual: 'black TV remote control with grey buttons' },
  { word: 'television', category: 'living room thing', visual: 'flat screen television' },
  { word: 'sofa', category: 'furniture', visual: 'grey three-seat sofa' },
  { word: 'chair', category: 'furniture', visual: 'wooden armchair' },
  { word: 'table', category: 'furniture', visual: 'small wooden table' },
  { word: 'lamp', category: 'living room thing', visual: 'table lamp with a cream shade' },
  { word: 'clock', category: 'living room thing', visual: 'round wall clock' },
  { word: 'book', category: 'everyday thing', visual: 'closed hardback book' },
  { word: 'newspaper', category: 'everyday thing', visual: 'folded newspaper' },
  { word: 'phone', category: 'everyday thing', visual: 'black smartphone' },
  { word: 'glasses', category: 'everyday thing', visual: 'reading glasses with round brown frames' },
  { word: 'pen', category: 'everyday thing', visual: 'blue ballpoint pen' },
  // Out and about
  { word: 'keys', category: 'everyday thing', visual: 'bunch of brass house keys on a red key ring' },
  { word: 'wallet', category: 'everyday thing', visual: 'brown leather wallet' },
  { word: 'bag', category: 'everyday thing', visual: 'canvas shopping bag' },
  { word: 'umbrella', category: 'outdoor thing', visual: 'navy blue folding umbrella' },
  { word: 'walking stick', category: 'everyday thing', visual: 'wooden walking stick' },
  { word: 'medicine', category: 'everyday thing', visual: 'white pill bottle' },
  { word: 'door', category: 'house', visual: 'green front door' },
  { word: 'window', category: 'house', visual: 'white window with curtains' },
  { word: 'car', category: 'outdoor thing', visual: 'small red car' },
  { word: 'bus', category: 'outdoor thing', visual: 'red double-decker bus' },
  { word: 'dog', category: 'animal', visual: 'friendly brown dog' },
  { word: 'cat', category: 'animal', visual: 'grey tabby cat' },
  { word: 'flower', category: 'garden', visual: 'yellow sunflower' },
  { word: 'scissors', category: 'tool', visual: 'pair of scissors with orange handles' },
  { word: 'hammer', category: 'tool', visual: 'hammer with a wooden handle' },
  { word: 'broom', category: 'tool', visual: 'long broom' },
];

export const slug = (w: string) => w.trim().toLowerCase().replace(/[^a-z0-9]+/g, '-');

const BY_SLUG = new Map(LIBRARY.map((w) => [slug(w.word), w]));
/** Words whose picture has been generated (filled from public/library/index.json). */
let available = new Set<string>();

export async function loadLibraryIndex() {
  try {
    const res = await fetch('/library/index.json');
    if (res.ok) available = new Set((await res.json()) as string[]);
  } catch {
    /* offline or not generated yet */
  }
}

export function libraryEntry(word: string) {
  return BY_SLUG.get(slug(word));
}

/** URL of the library picture for a word, if one exists. */
export function libraryImage(word: string): string | undefined {
  const s = slug(word);
  if (available.has(s)) return `/library/${s}.jpg`;
  // Simple plural/singular match: "spoons" -> "spoon", "key" -> "keys".
  for (const alt of [s.replace(/s$/, ''), `${s}s`]) if (available.has(alt)) return `/library/${alt}.jpg`;
  return undefined;
}

/** Pictures for the "Describe it" tiles, keyed by tile label. */
export const TILE_PICTURES: Record<string, string> = {
  kitchen: 'a cosy kitchen corner with a kettle and cupboards',
  bathroom: 'a clean bathroom with a sink and mirror',
  bedroom: 'a tidy bedroom with a bed and lamp',
  'living room': 'a living room with a sofa and television',
  outside: 'a garden path with a tree and blue sky',
  food: 'a bowl of fruit with bread beside it',
  tool: 'a hammer and screwdriver side by side',
  clothing: 'a folded jumper with a pair of shoes',
  person: 'a friendly older man and woman waving',
  place: 'a small high street with shops',
};
export const tileImage = (label: string) => `/library/tile-${slug(label)}.jpg`;
