// "My words": a photo and name the family adds themselves (their own kettle, "Sarah").
// Hints come from what they typed, with no AI: their own hint first, then the kind of
// thing, then the first sound of the name. Shared with the family circle only.
import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  getDocs,
  updateDoc,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
} from 'firebase/firestore';
import { db } from '../firebase';
import type { LadderData, LadderStep } from '../ai/schemas';
import { hintFields, loadLastShown, pickHints, readHints } from '../lib/hints';
import { cueLeaksWord } from '../ai/validate';
import { shrinkImage } from '../lib/image';
import type { Profile } from './store';

export interface MyItem {
  id: string;
  name: string;
  kind: string;
  room: string;
  /** The family's own hints, any number (1..20 saved). Legacy hint and hint2 are folded in on read. */
  hints: string[];
  /** Small JPEG as a data: URL. */
  photo: string;
  addedByName: string;
}

export const KINDS: [string, string][] = [
  ['person', 'Person'],
  ['thing', 'Thing at home'],
  ['food', 'Food or drink'],
  ['tool', 'Tool'],
  ['clothing', 'Clothes'],
  ['place', 'Place'],
];
export const ROOMS = ['kitchen', 'bathroom', 'bedroom', 'living room', 'outside'];

/** People and places are not in a room. */
export const hasRoom = (kind: string) => kind !== 'person' && kind !== 'place';

const CATEGORY: Record<string, string> = {
  person: 'It is someone you know.',
  thing: 'It is a thing at home.',
  food: 'It is food or drink.',
  tool: 'It is a tool.',
  clothing: 'It is something to wear.',
  place: 'It is a place you go.',
};

function firstSound(name: string) {
  const n = name.trim().toLowerCase();
  const two = n.slice(0, 2);
  if (two === 'ph') return 'f';
  if (['ch', 'sh', 'th'].includes(two)) return two;
  return n.slice(0, 1);
}

/**
 * The ladder for a family item. With hints: two of them (least recently shown first),
 * then the first sound. Without hints: the first sound alone (same as Android).
 * Pass `circleId` to use and update the local "last shown" history.
 */
export function itemLadder(i: MyItem, circleId?: string, rand: () => number = Math.random): LadderData {
  const n = i.name.trim();
  const person = i.kind === 'person';
  const place = i.kind === 'place';
  const picked = pickHints(i.hints, circleId ? loadLastShown(circleId, i.id, i.hints) : {}, rand);
  const firstSoundCue = `It starts with '${firstSound(n)}'.`;
  const category = CATEGORY[i.kind] ?? 'It is an everyday thing.';
  const steps: LadderStep[] = picked.length
    ? [...picked.map((h): LadderStep => ({ kind: 'hint', text: h, hint: h })), { kind: 'firstSound', text: firstSoundCue }]
    : [{ kind: 'firstSound', text: firstSoundCue }];
  const use =
    picked[0] ||
    (person
      ? 'Think about who this is.'
      : place
        ? 'Think about where this is.'
        : i.room
          ? `You keep it in the ${i.room}.`
          : 'Think about what you do with it.');
  return {
    word: n,
    cues: { use, category, firstSound: firstSoundCue },
    syllables: Math.max(1, n.toLowerCase().match(/[aeiouy]+/g)?.length ?? 1),
    sentence: person ? `Hello, ${n}.` : place ? `${n} is a place I know.` : `Where is my ${n}?`,
    sentenceAlt: person ? `I'd like to see ${n}.` : place ? `I'd like to go to ${n}.` : `I need the ${n}.`,
    useLabel: 'Hint',
    steps,
    ...(circleId ? { rotation: { circleId, itemId: i.id } } : {}),
  };
}

/** True if a hint gives the name away. */
export const hintLeaks = (name: string, hint: string) =>
  !!hint.trim() && !!name.trim() && cueLeaksWord(hint, name, 'use');

const items = (circleId: string) => collection(db, 'circles', circleId, 'items');

const fromDoc = (id: string, d: Record<string, unknown>): MyItem => ({
  id,
  name: (d.name as string) ?? '',
  kind: (d.kind as string) ?? 'thing',
  room: (d.room as string) ?? '',
  hints: readHints(d),
  photo: (d.photo as string) ?? '',
  addedByName: (d.addedByName as string) ?? '',
});

export function subscribeItems(circleId: string, cb: (items: MyItem[]) => void) {
  return onSnapshot(query(items(circleId), orderBy('createdAt', 'desc')), (s) =>
    cb(s.docs.map((d) => fromDoc(d.id, d.data())).filter((i) => i.name)),
  );
}

export async function loadItems(circleId: string) {
  const s = await getDocs(items(circleId));
  return s.docs.map((d) => fromDoc(d.id, d.data())).filter((i) => i.name);
}

/** Small JPEG as a data: URL, kept well under the Firestore document limit. */
export async function photoDataUrl(file: Blob): Promise<string> {
  let q = 0.75;
  let blob = await shrinkImage(file, 512, q);
  while (blob.size > 180_000 && q > 0.3) {
    q -= 0.15;
    blob = await shrinkImage(file, 512, q);
  }
  return new Promise((res, rej) => {
    const r = new FileReader();
    r.onload = () => res(r.result as string);
    r.onerror = rej;
    r.readAsDataURL(blob);
  });
}

export interface ItemInput {
  name: string;
  kind: string;
  room: string;
  hints: string[];
  photo: string;
}

const itemFields = (v: ItemInput) => ({
  name: v.name.trim(),
  kind: v.kind,
  room: hasRoom(v.kind) ? v.room : '',
  // hints plus the legacy hint / hint2 so older app versions keep working.
  ...hintFields(v.hints),
  photo: v.photo,
});

export function addItem(circleId: string, p: Profile, v: ItemInput) {
  // Not awaited: saved to the local cache at once, synced when online.
  return addDoc(items(circleId), {
    ...itemFields(v),
    addedBy: p.uid,
    addedByName: p.displayName,
    createdAt: serverTimestamp(),
  });
}

/** Rules let the person who saves an item own it, so an edit also records who made it. */
export function updateItem(circleId: string, id: string, p: Profile, v: ItemInput) {
  return updateDoc(doc(db, 'circles', circleId, 'items', id), {
    ...itemFields(v),
    addedBy: p.uid,
    addedByName: p.displayName,
  });
}

export const deleteItem = (circleId: string, id: string) => deleteDoc(doc(db, 'circles', circleId, 'items', id));
