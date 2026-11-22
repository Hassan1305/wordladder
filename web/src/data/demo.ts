// Demo account for judges and visitors: a made-up user ("Dad") with two weeks of
// stuck words, "words found again" wins with family hearts, and a practice deck.
//
// Every visitor gets a PRIVATE copy in their own circle, so visitors never see
// each other's activity and can use every feature (camera, practice, wall).
// The deck's pictures (Nano Banana) and voice (Gemini TTS) were generated once
// through Firebase AI Logic and ship as static files in public/demo, so creating
// a demo account needs no cloud generation. All names are fictional.
import { collection, doc, Timestamp, writeBatch } from 'firebase/firestore';
import { db } from '../firebase';
import { createCircle, saveDeck, type DeckCard, type Profile } from './store';

export interface SeedWord {
  word: string;
  category: string;
  visual: string;
  /** Hints needed each time the word came up, oldest first (4 = word had to be shown). */
  history: number[];
}

export const DEMO_WORDS: SeedWord[] = [
  { word: 'kettle', category: 'kitchen thing', visual: 'silver electric kettle with a black handle', history: [3, 3, 2, 1] },
  { word: 'remote', category: 'living room thing', visual: 'black TV remote control with grey buttons', history: [4, 2, 2, 1] },
  { word: 'glasses', category: 'everyday thing', visual: 'reading glasses with round brown frames', history: [4, 4, 3, 2] },
  { word: 'keys', category: 'everyday thing', visual: 'bunch of brass house keys on a red key ring', history: [3, 2, 1] },
  { word: 'toothbrush', category: 'bathroom thing', visual: 'blue toothbrush with white bristles', history: [2, 1] },
  { word: 'umbrella', category: 'outdoor thing', visual: 'navy blue folding umbrella', history: [4, 3] },
  { word: 'scissors', category: 'tool', visual: 'pair of scissors with orange handles', history: [4, 4] },
  { word: 'mug', category: 'kitchen thing', visual: 'white mug with a green stripe', history: [2, 1, 1] },
  { word: 'wallet', category: 'everyday thing', visual: 'brown leather wallet', history: [3, 3] },
  { word: 'slippers', category: 'clothing', visual: 'pair of grey wool slippers', history: [3, 2] },
  { word: 'comb', category: 'bathroom thing', visual: 'black plastic comb', history: [4] },
  { word: 'spoon', category: 'kitchen thing', visual: 'silver teaspoon', history: [1] },
];

/** Practice deck words: the ones still needing the most help. */
export const DEMO_DECK_WORDS = ['glasses', 'scissors', 'umbrella', 'wallet', 'kettle', 'keys'];
const HEARTED = new Set(['kettle', 'remote', 'keys', 'mug']);
const DAYS = 14;

const wordId = (w: string) => w.trim().toLowerCase().replace(/[^a-z0-9]+/g, '-');

/** Spread a word's history across the last two weeks, ending in the last few days. */
function timesFor(n: number, salt: number): Date[] {
  const now = Date.now();
  return Array.from({ length: n }, (_, i) => {
    const daysAgo = Math.round(((n - i) / (n + 1)) * DAYS) - (salt % 2);
    const d = new Date(now - Math.max(1, daysAgo) * 86_400_000);
    d.setHours(9 + ((salt * 3 + i * 5) % 11), (salt * 7 + i * 13) % 60, 0, 0);
    return d;
  });
}

/** Write the two-week history into a circle. */
export async function writeDemoHistory(cid: string) {
  const batch = writeBatch(db);
  let moments = 0;
  let wins = 0;
  DEMO_WORDS.forEach((w, salt) => {
    const times = timesFor(w.history.length, salt);
    w.history.forEach((level, i) => {
      batch.set(doc(collection(db, 'circles', cid, 'moments')), {
        word: w.word,
        category: w.category,
        visual: w.visual,
        cueLevelReached: level,
        found: level < 4,
        source: i % 3 === 0 ? 'describe' : 'camera',
        inferenceSource: i % 4 === 3 ? 'in_cloud' : 'on_device',
        platform: 'web',
        createdAt: Timestamp.fromDate(times[i]),
      });
      moments++;
    });
    const first = w.history[0];
    const last = w.history[w.history.length - 1];
    batch.set(doc(db, 'circles', cid, 'words', wordId(w.word)), {
      word: w.word,
      category: w.category,
      visual: w.visual,
      firstCueLevel: first,
      bestCueLevel: Math.min(...w.history),
      timesSeen: w.history.length,
      lastAt: Timestamp.fromDate(times[times.length - 1]),
      lastStuckAt: Timestamp.fromDate(times[times.length - 1]),
    });
    if (last < first && last < 4) {
      batch.set(doc(db, 'circles', cid, 'wins', wordId(w.word)), {
        word: w.word,
        firstCueLevel: first,
        latestCueLevel: last,
        foundAgainAt: Timestamp.fromDate(times[times.length - 1]),
        reactions: HEARTED.has(w.word) ? { 'sam-demo': 'heart', 'priya-demo': 'heart' } : {},
      });
      wins++;
    }
  });
  await batch.commit();
  return { moments, wins };
}

const yesterdayKey = () => new Date(Date.now() - 86_400_000).toLocaleDateString('en-CA');

/** Create a private demo account for this visitor, ready to explore. */
export async function createDemoAccount(uid: string): Promise<Profile> {
  const profile = await createCircle(uid, 'Dad', 'demo');
  const [deck] = await Promise.all([
    fetch('/demo/deck.json').then((r) => r.json() as Promise<{ cards: DeckCard[] }>),
    writeDemoHistory(profile.circleId),
  ]);
  // Last night's deck, so today's stuck words can still become a new deck.
  await saveDeck(profile.circleId, deck.cards, yesterdayKey());
  return profile;
}
