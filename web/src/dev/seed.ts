// Demo data for judges: a made-up user ("Dad") with two weeks of stuck words,
// "words found again" wins with family hearts, and a practice deck generated in
// the cloud (Nano Banana images + Gemini TTS) through Firebase AI Logic.
//
// Run it from the dev server: npm run dev, then open http://localhost:5180/?seed
// It signs in as a fresh anonymous user, so it never touches your own account.
// All names are fictional; no real personal data is written.
import { signInAnonymously } from 'firebase/auth';
import { collection, doc, Timestamp, writeBatch } from 'firebase/firestore';
import { auth, db } from '../firebase';
import { createCircle, getInviteCode, todayKey } from '../data/store';
import { buildDeck } from '../data/deck';

interface SeedWord {
  word: string;
  category: string;
  visual: string;
  /** Hints needed each time the word came up, oldest first (4 = word had to be shown). */
  history: number[];
}

const WORDS: SeedWord[] = [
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
const DECK_WORDS = ['glasses', 'scissors', 'umbrella', 'wallet', 'kettle', 'keys'];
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

export async function seedDemo(log: (msg: string) => void, withDeck = true) {
  log('Signing in as a fresh anonymous demo user…');
  await auth.signOut();
  const { user } = await signInAnonymously(auth);
  const profile = await createCircle(user.uid, 'Dad');
  const cid = profile.circleId;
  log(`Created demo circle ${cid}.`);

  const batch = writeBatch(db);
  let moments = 0;
  let wins = 0;
  WORDS.forEach((w, salt) => {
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
  log(`Wrote ${moments} stuck moments, ${WORDS.length} words, ${wins} wins.`);

  if (withDeck) {
    log('Building the practice deck in the cloud (images + voice). This takes about a minute…');
    const deckWords = DECK_WORDS.map((d) => WORDS.find((w) => w.word === d)!);
    const cards = await buildDeck(cid, deckWords, log, todayKey());
    const missing = cards.filter((c) => !c.imageUrl || !c.audioUrl).map((c) => c.word);
    log(
      missing.length
        ? `Deck saved, but these cards are missing an image or audio: ${missing.join(', ')}.`
        : `Deck saved: ${cards.length} cards, all with images and audio.`,
    );
  }

  const inviteCode = await getInviteCode(cid);
  log(`Done. Demo invite code: ${inviteCode}`);
  return { circleId: cid, inviteCode };
}
