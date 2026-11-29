// Hint rotation for family items ("My words"): each time a ladder is built, show the
// hints the person has seen least recently, so repeated practice never feels identical.
// Pure logic first (easy to test), then a tiny localStorage history. Nothing is synced.

export const MAX_HINTS = 20;
export const MAX_HINT_LENGTH = 120;

/** Trimmed, non-blank, de-duplicated (ignoring case), capped at 20 and 120 characters. */
export function cleanHints(hints: readonly string[]): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of hints) {
    const h = raw.trim().slice(0, MAX_HINT_LENGTH).trim();
    const k = h.toLowerCase();
    if (!h || seen.has(k)) continue;
    seen.add(k);
    out.push(h);
    if (out.length === MAX_HINTS) break;
  }
  return out;
}

/** Read hints from an item document: `hints` if present, else the legacy hint and hint2. */
export function readHints(d: { hints?: unknown; hint?: unknown; hint2?: unknown }): string[] {
  const list = Array.isArray(d.hints)
    ? (d.hints as unknown[]).filter((x): x is string => typeof x === 'string')
    : [d.hint, d.hint2].filter((x): x is string => typeof x === 'string');
  return cleanHints(list);
}

/** Fields to write so old app versions keep working: hints plus legacy hint and hint2. */
export function hintFields(hints: readonly string[]) {
  const list = cleanHints(hints);
  return { hints: list, hint: list[0] ?? '', hint2: list[1] ?? '' };
}

/**
 * Pick up to `count` hints for the ladder: least recently shown first. Never-shown hints
 * come first (timestamp 0), ties are broken at random. Never returns the same hint twice.
 * `lastShown` is keyed by hint text; `rand` returns [0, 1).
 */
export function pickHints(
  hints: readonly string[],
  lastShown: Readonly<Record<string, number>>,
  rand: () => number = Math.random,
  count = 2,
): string[] {
  const pool = cleanHints(hints);
  // Shuffle first, then a stable sort by time: equal times keep the random order.
  for (let i = pool.length - 1; i > 0; i--) {
    const j = Math.floor(rand() * (i + 1));
    [pool[i], pool[j]] = [pool[j], pool[i]];
  }
  const t = (h: string) => lastShown[h] ?? 0;
  return pool.sort((a, b) => t(a) - t(b)).slice(0, Math.max(0, count));
}

// ---- local history -------------------------------------------------------------------

const STORE_KEY = 'wordladder.hintShown';

const hash = (s: string) => {
  let h = 5381;
  for (let i = 0; i < s.length; i++) h = ((h << 5) + h + s.charCodeAt(i)) >>> 0;
  return h.toString(36);
};
const keyOf = (circleId: string, itemId: string, hint: string) => `${circleId}:${itemId}:${hash(hint.trim().toLowerCase())}`;

function readStore(): Record<string, number> {
  try {
    const v = JSON.parse(localStorage.getItem(STORE_KEY) ?? '{}');
    return v && typeof v === 'object' ? (v as Record<string, number>) : {};
  } catch {
    return {};
  }
}

/** Last-shown timestamps for these hints (missing = never shown). Works with empty storage. */
export function loadLastShown(circleId: string, itemId: string, hints: readonly string[]): Record<string, number> {
  const store = readStore();
  const out: Record<string, number> = {};
  for (const h of hints) {
    const t = store[keyOf(circleId, itemId, h)];
    if (typeof t === 'number') out[h] = t;
  }
  return out;
}

/** Call when a hint is actually displayed (the step is reached), not when it is picked. */
export function markHintShown(circleId: string, itemId: string, hint: string, now = Date.now()) {
  try {
    const store = readStore();
    store[keyOf(circleId, itemId, hint)] = now;
    localStorage.setItem(STORE_KEY, JSON.stringify(store));
  } catch {
    /* private mode or full storage: rotation just starts over */
  }
}
