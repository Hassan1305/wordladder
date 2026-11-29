// Firestore data layer. Moments store TEXT only (word, category, visual description):
// camera photos never leave the device. The one exception is "My words" (data/myWords.ts),
// where the family deliberately shares a small photo with their circle.
import {
  addDoc,
  collection,
  doc,
  getDoc,
  getDocFromCache,
  getDocs,
  limit,
  onSnapshot,
  orderBy,
  query,
    serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import { app, db } from '../firebase';
import type { CueKind, LadderData } from '../ai/schemas';

/** 'demo' = a visitor exploring the seeded demo circle (acts like the survivor). */
export type Role = 'survivor' | 'family' | 'demo';

export interface Prefs {
  cueOrder: CueKind[];
  leftHanded: boolean;
  cloudPhotoOptIn: boolean;
  showSourceBadge: boolean;
  /** Read each hint and the found word aloud automatically. Tapped sentences always play. */
  speakHints: boolean;
  /** Open the result already revealed (recorded as shown). Practice ignores it. */
  skipHints: boolean;
}

export interface Profile {
  uid: string;
  role: Role;
  displayName: string; // pseudonym only, never a real name
  circleId: string;
  prefs: Prefs;
}

export interface Moment {
  word: string;
  category?: string;
  visual?: string;
  cueLevelReached: number; // 0..3 = found after that many hints, 4 = word revealed
  found: boolean;
  source: 'camera' | 'describe' | 'practice';
  inferenceSource: string;
  platform: 'web';
}

export interface Win {
  id: string;
  word: string;
  firstCueLevel: number;
  latestCueLevel: number;
  foundAgainAt?: Timestamp;
  reactions?: Record<string, string>;
}

export interface DeckCard {
  word: string;
  ladder: LadderData;
  imageUrl?: string;
  /** Set when played (from an "item:" picture), never saved. */
  itemId?: string;
  audioUrl?: string;
}

export const DEFAULT_PREFS: Prefs = {
  cueOrder: ['use', 'category', 'firstSound'],
  leftHanded: true,
  cloudPhotoOptIn: false,
  showSourceBadge: true,
  speakHints: true,
  skipHints: false,
};

const code6 = () =>
  Array.from(crypto.getRandomValues(new Uint8Array(6)), (b) => 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'[b % 31]).join('');

export async function loadProfile(uid: string): Promise<Profile | null> {
  const snap = await getDoc(doc(db, 'users', uid));
  if (!snap.exists()) return null;
  const data = snap.data() as Omit<Profile, 'uid'>;
  // Older profiles miss newer prefs; fill them from the defaults.
  return { uid, ...data, prefs: { ...DEFAULT_PREFS, ...data.prefs } };
}

/** First launch on the survivor's device: create a private circle. */
export async function createCircle(
  uid: string,
  displayName: string,
  role: 'survivor' | 'demo' = 'survivor',
): Promise<Profile> {
  const circleRef = doc(collection(db, 'circles'));
  const inviteCode = code6();
  // Circle doc must exist before the rules can check createdBy for the other writes.
  await setDoc(circleRef, { createdBy: uid, inviteCode, createdAt: serverTimestamp() });
  const batch = writeBatch(db);
  batch.set(doc(db, 'invites', inviteCode), { circleId: circleRef.id });
  batch.set(doc(db, 'circles', circleRef.id, 'members', uid), { role: 'survivor', displayName });
  // A demo visitor owns a private copy of the demo data and acts as the survivor.
  const profile: Omit<Profile, 'uid'> = {
    role,
    displayName,
    circleId: circleRef.id,
    prefs: DEFAULT_PREFS,
  };
  batch.set(doc(db, 'users', uid), profile);
  await batch.commit();
  return { uid, ...profile };
}

/** Family member joins with the 6-character invite code. */
export async function joinCircle(
  uid: string,
  code: string,
  displayName: string,
  role: 'family' | 'demo' = 'family',
): Promise<Profile> {
  const inv = await getDoc(doc(db, 'invites', code.trim().toUpperCase()));
  if (!inv.exists()) throw new Error('Invite code not found');
  const circleId = inv.data().circleId as string;
  await setDoc(doc(db, 'circles', circleId, 'members', uid), {
    role,
    displayName,
    inviteCode: code.trim().toUpperCase(),
  });
  const profile: Omit<Profile, 'uid'> = { role, displayName, circleId, prefs: DEFAULT_PREFS };
  await setDoc(doc(db, 'users', uid), profile);
  return { uid, ...profile };
}

export async function getInviteCode(circleId: string): Promise<string> {
  const snap = await getDoc(doc(db, 'circles', circleId));
  return (snap.data()?.inviteCode as string) ?? '';
}

export async function savePrefs(uid: string, prefs: Prefs) {
  await updateDoc(doc(db, 'users', uid), { prefs });
}

const wordId = (w: string) => w.trim().toLowerCase().replace(/[^a-z0-9]+/g, '-');

/**
 * Log a stuck moment and update the per-word summary. A word moves to the
 * "words found again" wall when it is found with fewer hints than the first time.
 *
 * Works offline: writes are applied to the local cache at once and sync later,
 * so callers should not wait for this (server acks never arrive while offline).
 * No transaction, because transactions need a connection.
 */
export async function logMoment(circleId: string, m: Moment) {
  const warn = (e: unknown) => console.warn('logMoment sync failed', e);
  addDoc(collection(db, 'circles', circleId, 'moments'), { ...m, createdAt: serverTimestamp() }).catch(warn);
  const id = wordId(m.word);
  const wordRef = doc(db, 'circles', circleId, 'words', id);
  const winRef = doc(db, 'circles', circleId, 'wins', id);
  const prev = await getDoc(wordRef).catch(() => getDocFromCache(wordRef).catch(() => null));
  if (!prev?.exists()) {
    setDoc(wordRef, {
      word: m.word,
      category: m.category ?? null,
      visual: m.visual ?? null,
      firstCueLevel: m.cueLevelReached,
      bestCueLevel: m.cueLevelReached,
      timesSeen: 1,
      lastAt: serverTimestamp(),
      ...(m.source !== 'practice' ? { lastStuckAt: Timestamp.now() } : {}),
    }).catch(warn);
    return;
  }
  const p = prev.data();
  updateDoc(wordRef, {
    bestCueLevel: Math.min(p.bestCueLevel, m.cueLevelReached),
    timesSeen: (p.timesSeen ?? 0) + 1,
    lastAt: serverTimestamp(),
    // Only real stuck moments (not practice runs) put a word in today's deck.
    ...(m.source !== 'practice' ? { lastStuckAt: Timestamp.now() } : {}),
    ...(m.visual ? { visual: m.visual } : {}),
  }).catch(warn);
  if (m.found && m.cueLevelReached < p.firstCueLevel) {
    setDoc(
      winRef,
      { word: m.word, firstCueLevel: p.firstCueLevel, latestCueLevel: m.cueLevelReached, foundAgainAt: serverTimestamp() },
      { merge: true },
    ).catch(warn);
  }
}

/** Read the word summaries once so they are in the offline cache. */
export async function warmCache(circleId: string) {
  await getDocs(collection(db, 'circles', circleId, 'words')).catch(() => {});
}

export async function todaysWords(circleId: string, max: number) {
  const start = new Date();
  start.setHours(0, 0, 0, 0);
  const q = query(
    collection(db, 'circles', circleId, 'words'),
    where('lastStuckAt', '>=', Timestamp.fromDate(start)),
  );
  const snap = await getDocs(q);
  return snap.docs
    .map((d) => d.data() as { word: string; visual?: string; category?: string; bestCueLevel: number })
    .sort((a, b) => b.bestCueLevel - a.bestCueLevel) // hardest first
    .slice(0, max);
}

export function subscribeWins(circleId: string, cb: (wins: Win[]) => void) {
  const q = query(collection(db, 'circles', circleId, 'wins'), orderBy('foundAgainAt', 'desc'));
  return onSnapshot(q, (s) => cb(s.docs.map((d) => ({ id: d.id, ...d.data() }) as Win)));
}

export async function react(circleId: string, winId: string, uid: string) {
  await updateDoc(doc(db, 'circles', circleId, 'wins', winId), { [`reactions.${uid}`]: 'heart' });
}

export const todayKey = () => new Date().toLocaleDateString('en-CA'); // yyyy-mm-dd

/** Decks made on Android keep cards as one JSON text field ("cardsJson"); web decks use nested maps. */
function deckData(data: Record<string, unknown>): { status: string; cards: DeckCard[] } {
  let cards = (data.cards as DeckCard[] | undefined) ?? [];
  if (typeof data.cardsJson === 'string') {
    try {
      cards = JSON.parse(data.cardsJson) as DeckCard[];
    } catch {
      /* keep nested cards */
    }
  }
  return { status: (data.status as string) ?? 'ready', cards };
}

export async function loadDeck(circleId: string, date = todayKey()) {
  const snap = await getDoc(doc(db, 'circles', circleId, 'decks', date));
  return snap.exists() ? deckData(snap.data()) : null;
}

/** Most recent deck (today's if it exists), so an older deck still shows on a quiet day. */
export async function loadLatestDeck(circleId: string) {
  const q = query(collection(db, 'circles', circleId, 'decks'), orderBy('createdAt', 'desc'), limit(1));
  const snap = await getDocs(q);
  const d = snap.docs[0];
  return d ? { date: d.id, ...deckData(d.data()) } : null;
}

/** Per-run ladder fields (rotation steps) are rebuilt when played, never stored. */
function stripRuntime({ steps: _s, rotation: _r, ...rest }: LadderData): LadderData {
  return rest;
}

export async function saveDeck(circleId: string, cards: DeckCard[], date = todayKey()) {
  await setDoc(doc(db, 'circles', circleId, 'decks', date), {
    status: 'ready',
    // Firestore rejects undefined fields: a card without a picture or voice simply omits them.
    cards: cards.map((c) =>
      Object.fromEntries(
        Object.entries({ ...c, ladder: stripRuntime(c.ladder) }).filter(([, v]) => v !== undefined),
      ),
    ),
    createdAt: serverTimestamp(),
  });
}

const blobToDataUrl = (b: Blob) =>
  new Promise<string>((resolve, reject) => {
    const r = new FileReader();
    r.onload = () => resolve(r.result as string);
    r.onerror = reject;
    r.readAsDataURL(b);
  });

/**
 * Save a generated deck file (image or audio) and return a URL to play/show it.
 * Firestore is used by default (works on the free plan; each file must stay well
 * under the 1 MB document limit). Set VITE_DECK_STORAGE=storage to use Cloud Storage.
 */
export async function saveDeckAsset(circleId: string, date: string, name: string, blob: Blob) {
  if (import.meta.env.VITE_DECK_STORAGE === 'storage') {
    const { getStorage, getDownloadURL, ref, uploadBytes } = await import('firebase/storage');
    const r = ref(getStorage(app), `circles/${circleId}/deck/${date}/${name}`);
    await uploadBytes(r, blob, { contentType: blob.type });
    return getDownloadURL(r);
  }
  const dataUrl = await blobToDataUrl(blob);
  if (dataUrl.length > 900_000) throw new Error(`${name} is too large to save (${dataUrl.length} bytes)`);
  const id = `${date}_${name}`.replace(/[^a-zA-Z0-9_.-]/g, '-');
  await setDoc(doc(db, 'circles', circleId, 'deckAssets', id), { dataUrl, createdAt: serverTimestamp() });
  return `asset:${id}`;
}

/** Resolve a saved deck file reference to something an <img>/<audio> can use. */
export async function resolveDeckAsset(circleId: string, url?: string) {
  if (url?.startsWith('item:')) {
    const s = await getDoc(doc(db, 'circles', circleId, 'items', url.slice(5)));
    return (s.data()?.photo as string | undefined) ?? undefined;
  }
  if (!url?.startsWith('asset:')) return url;
  const snap = await getDoc(doc(db, 'circles', circleId, 'deckAssets', url.slice(6)));
  return (snap.data()?.dataUrl as string | undefined) ?? undefined;
}
