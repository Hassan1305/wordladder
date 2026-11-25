// "My words": a photo and name the family adds themselves (their own kettle, "Sarah").
// Hints come from what they typed, with no AI: their own hint first, then the kind of
// thing, then the first sound of the name. Shared with the family circle only.
import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  getDocs,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
} from 'firebase/firestore';
import { db } from '../firebase';
import type { LadderData } from '../ai/schemas';
import { cueLeaksWord } from '../ai/validate';
import { shrinkImage } from '../lib/image';
import type { Profile } from './store';

export interface MyItem {
  id: string;
  name: string;
  kind: string;
  room: string;
  hint: string;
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

export function itemLadder(i: MyItem): LadderData {
  const n = i.name.trim();
  const person = i.kind === 'person';
  const place = i.kind === 'place';
  const use =
    i.hint.trim() ||
    (person
      ? 'Think about who this is.'
      : place
        ? 'Think about where this is.'
        : i.room
          ? `You keep it in the ${i.room}.`
          : 'Think about what you do with it.');
  return {
    word: n,
    cues: { use, category: CATEGORY[i.kind] ?? 'It is an everyday thing.', firstSound: `It starts with '${firstSound(n)}'.` },
    syllables: Math.max(1, n.toLowerCase().match(/[aeiouy]+/g)?.length ?? 1),
    sentence: person ? `Hello, ${n}.` : place ? `${n} is a place I know.` : `Where is my ${n}?`,
    sentenceAlt: person ? `I'd like to see ${n}.` : place ? `I'd like to go to ${n}.` : `I need the ${n}.`,
    useLabel: 'Hint',
  };
}

/** True if the family's own hint gives the name away. */
export const hintLeaks = (name: string, hint: string) =>
  !!hint.trim() && !!name.trim() && cueLeaksWord(hint, name, 'use');

const items = (circleId: string) => collection(db, 'circles', circleId, 'items');

const fromDoc = (id: string, d: Record<string, unknown>): MyItem => ({
  id,
  name: (d.name as string) ?? '',
  kind: (d.kind as string) ?? 'thing',
  room: (d.room as string) ?? '',
  hint: (d.hint as string) ?? '',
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

export function addItem(circleId: string, p: Profile, v: { name: string; kind: string; room: string; hint: string; photo: string }) {
  // Not awaited: saved to the local cache at once, synced when online.
  return addDoc(items(circleId), {
    name: v.name.trim(),
    kind: v.kind,
    room: hasRoom(v.kind) ? v.room : '',
    hint: v.hint.trim(),
    photo: v.photo,
    addedBy: p.uid,
    addedByName: p.displayName,
    createdAt: serverTimestamp(),
  });
}

export const deleteItem = (circleId: string, id: string) => deleteDoc(doc(db, 'circles', circleId, 'items', id));
