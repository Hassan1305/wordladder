import type { LadderData } from '../ai/schemas';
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
  { word: 'oven', category: 'kitchen thing', visual: 'built-in kitchen oven, door slightly open, a roast chicken in a tray glowing inside' },
  { word: 'sink', category: 'kitchen thing', visual: 'steel kitchen sink with a tap' },
  { word: 'bin', category: 'kitchen thing', visual: 'grey pedal rubbish bin' },
  // Food and drink
  { word: 'bread', category: 'food', visual: 'loaf of sliced brown bread' },
  { word: 'apple', category: 'food', visual: 'shiny red apple' },
  { word: 'banana', category: 'food', visual: 'ripe yellow banana' },
  { word: 'orange', category: 'food', visual: 'round orange fruit' },
  { word: 'egg', category: 'food', visual: 'two whole brown hen eggs lying side by side' },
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
  { word: 'jumper', category: 'clothing', visual: 'plain green wool jumper with a round neck and long sleeves, laid flat' },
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
  // Kitchen tools and more food
  { word: 'spatula', category: 'kitchen thing', visual: 'black plastic cooking spatula' },
  { word: 'whisk', category: 'kitchen thing', visual: 'steel balloon whisk' },
  { word: 'tin opener', category: 'kitchen thing', visual: 'hand-held tin opener with red handles' },
  { word: 'saucepan', category: 'kitchen thing', visual: 'steel saucepan with a lid' },
  { word: 'tray', category: 'kitchen thing', visual: 'round wooden serving tray' },
  { word: 'microwave', category: 'kitchen thing', visual: 'white microwave oven' },
  { word: 'biscuit', category: 'food', visual: 'round digestive biscuit' },
  { word: 'soup', category: 'food', visual: 'bowl of tomato soup' },
  { word: 'potato', category: 'food', visual: 'brown potato' },
  { word: 'carrot', category: 'food', visual: 'orange carrot with green leaves' },
  { word: 'rice', category: 'food', visual: 'bowl of white rice' },
  { word: 'juice', category: 'drink', visual: 'glass of orange juice' },
  // More clothes
  { word: 'dress', category: 'clothing', visual: 'blue summer dress' },
  { word: 'scarf', category: 'clothing', visual: 'red knitted scarf' },
  { word: 'gloves', category: 'clothing', visual: 'pair of brown wool gloves' },
  { word: 'belt', category: 'clothing', visual: 'brown leather belt with a buckle' },
  { word: 'pyjamas', category: 'clothing', visual: 'folded striped pyjamas' },
  { word: 'dressing gown', category: 'clothing', visual: 'soft blue dressing gown on a hook' },
  { word: 'tie', category: 'clothing', visual: 'navy striped tie' },
  { word: 'boots', category: 'clothing', visual: 'pair of brown walking boots' },
  // Tools
  { word: 'screwdriver', category: 'tool', visual: 'screwdriver with a yellow handle' },
  { word: 'spade', category: 'tool', visual: 'garden spade with a wooden handle' },
  { word: 'ladder', category: 'tool', visual: 'aluminium step ladder' },
  { word: 'torch', category: 'tool', visual: 'black torch with a beam of light' },
  { word: 'tape measure', category: 'tool', visual: 'yellow tape measure' },
  { word: 'saw', category: 'tool', visual: 'hand saw with a wooden handle' },
  { word: 'watering can', category: 'tool', visual: 'green watering can' },
  { word: 'mop', category: 'tool', visual: 'mop in a bucket' },
  // People
  { word: 'doctor', category: 'person', visual: 'friendly doctor in a white coat with a stethoscope' },
  { word: 'nurse', category: 'person', visual: 'smiling nurse in a blue uniform' },
  { word: 'wife', category: 'person', visual: 'smiling older woman with grey hair' },
  { word: 'husband', category: 'person', visual: 'smiling older man with grey hair and glasses' },
  { word: 'son', category: 'person', visual: 'man in his thirties in a jumper, smiling' },
  { word: 'daughter', category: 'person', visual: 'woman in her thirties, smiling' },
  { word: 'grandchild', category: 'person', visual: 'young child smiling and waving' },
  { word: 'baby', category: 'person', visual: 'happy baby in a yellow blanket' },
  { word: 'neighbour', category: 'person', visual: 'friendly older man waving over a garden fence' },
  { word: 'postman', category: 'person', visual: 'postman in a uniform holding letters' },
  { word: 'friend', category: 'person', visual: 'two older friends laughing together over tea' },
  { word: 'carer', category: 'person', visual: 'carer kindly helping an older woman stand up' },
  // Places
  { word: 'shop', category: 'place', visual: 'friendly corner shop front: big glass window showing shelves of groceries, open door, red awning, a shopping basket by the door' },
  { word: 'park', category: 'place', visual: 'little park with a bench beside a duck pond under a tree' },
  { word: 'church', category: 'place', visual: 'small stone church with a tall spire, a cross on top and an arched wooden door' },
  { word: 'hospital', category: 'place', visual: 'white hospital building with a white ambulance parked at the entrance' },
  { word: 'bank', category: 'place', visual: 'grand bank building with stone pillars and a cash machine in the wall' },
  { word: 'pharmacy', category: 'place', visual: 'pharmacy shop front with a green cross' },
  { word: 'garden', category: 'place', visual: 'small back garden with a lawn, flower beds, a wooden fence and a little shed' },
  { word: 'supermarket', category: 'place', visual: 'supermarket aisle with a trolley' },
  { word: 'post office', category: 'place', visual: 'post office counter building with a big red pillar post box standing in front and a pile of parcels' },
  { word: 'cafe', category: 'place', visual: 'cafe front with a small outdoor table, two chairs and a steaming cup of coffee on the table' },
  { word: 'beach', category: 'place', visual: 'sandy beach with gentle waves, a striped deck chair and a bucket and spade' },
  { word: 'yard', category: 'place', visual: 'small paved back yard with plant pots, a brick wall and a washing line' },
  { word: 'patio', category: 'place', visual: 'stone patio with a garden table, two chairs and a parasol' },
  { word: 'balcony', category: 'place', visual: 'small flat balcony with railings, a chair and potted plants' },
  { word: 'station', category: 'place', visual: 'train station platform with a train' },
  // Outside
  { word: 'tree', category: 'outdoor thing', visual: 'green leafy oak tree' },
  { word: 'bench', category: 'outdoor thing', visual: 'wooden park bench' },
  { word: 'bicycle', category: 'outdoor thing', visual: 'blue bicycle' },
  { word: 'gate', category: 'outdoor thing', visual: 'wooden garden gate' },
  { word: 'bird', category: 'animal', visual: 'small robin on a branch' },
  { word: 'letter', category: 'everyday thing', visual: 'envelope with a stamp' },
  { word: 'money', category: 'everyday thing', visual: 'coins and a banknote' },
  { word: 'grass', category: 'garden', visual: 'patch of green grass' },
];

export const slug = (w: string) => w.trim().toLowerCase().replace(/[^a-z0-9]+/g, '-');

const BY_SLUG = new Map(LIBRARY.map((w) => [slug(w.word), w]));
/** Words whose picture has been generated (filled from public/library/index.json). */
let available = new Set<string>();

interface Entry {
  rooms: string[];
  kinds: string[];
  ladder: LadderData;
}
/** Hand-written hints for every library word (public/library/ladders.json): no AI call needed. */
let entries = new Map<string, Entry>();

export async function loadLibraryIndex() {
  try {
    const [idx, lad] = await Promise.all([fetch('/library/index.json'), fetch('/library/ladders.json')]);
    if (idx.ok) available = new Set((await idx.json()) as string[]);
    if (lad.ok) {
      const raw = (await lad.json()) as Record<string, string[] | string>;
      entries = new Map(
        Object.entries(raw)
          .filter(([k, v]) => !k.startsWith('_') && Array.isArray(v))
          .map(([key, v]) => {
            const [rooms, kinds, use, category, fs, sentence, sentenceAlt] = v as string[];
            const word = key.replace(/-/g, ' ');
            const syllables = Math.max(1, (word.match(/[aeiouy]+/g)?.length ?? 1) - (word.endsWith('e') ? 1 : 0));
            const ladder: LadderData = {
              word,
              cues: { use, category, firstSound: `It starts with '${fs}'.` },
              syllables,
              sentence,
              sentenceAlt,
            };
            return [key, { rooms: rooms.split('|'), kinds: kinds.split('|'), ladder }];
          }),
      );
    }
  } catch {
    /* offline or not generated yet */
  }
}

/** Library slug for a word, following aliases and simple plurals. */
function resolve(word: string): string | undefined {
  const raw = slug(word);
  const s = ALIASES[raw] ?? raw;
  return [s, s.replace(/s$/, ''), `${s}s`].find((x) => available.has(x));
}

/** Built-in hints for a word, if it is in the library. */
export function libraryLadder(word: string): LadderData | undefined {
  const s = resolve(word);
  return s ? entries.get(s)?.ladder : undefined;
}

/** Library words for a "Describe it" room and kind. People and places fit any room. */
export function wordsFor(room: string, kind: string): string[] {
  const ofKind = [...entries].filter(([, e]) => e.kinds.includes(kind));
  const inRoom = ofKind.filter(([, e]) => e.rooms.includes('*') || e.rooms.includes(room));
  return (inRoom.length ? inRoom : ofKind).map(([k]) => k);
}

export function libraryEntry(word: string) {
  return BY_SLUG.get(slug(word));
}

/** Other common names (often US English) that should show an existing picture. */
const ALIASES: Record<string, string> = {
  pants: 'trousers', jacket: 'coat', sweater: 'jumper', pullover: 'jumper',
  flashlight: 'torch', 'trash-can': 'bin', garbage: 'bin', 'can-opener': 'tin-opener', cookie: 'biscuit',
  couch: 'sofa', tv: 'television', cellphone: 'phone', mobile: 'phone', spectacles: 'glasses', purse: 'wallet',
  refrigerator: 'fridge', bathtub: 'bath', sneakers: 'shoes', trainers: 'shoes', mailman: 'postman',
  'drugstore': 'pharmacy', chemist: 'pharmacy', store: 'shop', bike: 'bicycle', pot: 'saucepan', pills: 'medicine',
  grandson: 'grandchild', granddaughter: 'grandchild', caregiver: 'carer', mail: 'letter',
};

/** URL of the library picture for a word, if one exists. */
export function libraryImage(word: string): string | undefined {
  const s = resolve(word);
  return s ? `/library/${s}.jpg` : undefined;
}

/** Pictures for the "Describe it" tiles, keyed by tile label. */
export const TILE_PICTURES: Record<string, string> = {
  kitchen: 'a cosy kitchen corner with a kettle and cupboards',
  bathroom: 'a clean bathroom with a sink and mirror',
  bedroom: 'a tidy bedroom with a bed and lamp',
  'living room': 'a living room with a sofa and television',
  outside: 'an open front door seen from inside the house, with a sunny garden path, green grass and a tree beyond it',
  food: 'a bowl of fruit with bread beside it',
  tool: 'a hammer and screwdriver side by side',
  clothing: 'a folded jumper with a pair of shoes',
  person: 'a friendly older man and woman waving',
  place: 'a big red map location pin standing above a tiny town of a house, a shop and a church',
};
export const tileImage = (label: string) =>
  label === 'thing' ? '/library/lamp.jpg' : `/library/tile-${slug(label)}.jpg`;
