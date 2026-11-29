import { describe, expect, it } from 'vitest';
import { cleanHints, hintFields, pickHints, readHints } from './hints';

const seeded = (seed = 1) => () => {
  seed = (seed * 16807) % 2147483647;
  return (seed - 1) / 2147483646;
};
const names = (n: number) => Array.from({ length: n }, (_, i) => `hint ${i + 1}`);

describe('pickHints', () => {
  it('picks the least recently shown first', () => {
    const last = { a: 300, b: 100, c: 200 };
    expect(pickHints(['a', 'b', 'c'], last, seeded())).toEqual(['b', 'c']);
  });
  it('puts never-shown hints before shown ones', () => {
    expect(pickHints(['a', 'b', 'c'], { a: 5, b: 9 }, seeded())).toEqual(['c', 'a']);
  });
  it('breaks ties at random but only among equals', () => {
    const seen = new Set<string>();
    for (let s = 1; s < 60; s++) {
      const p = pickHints(['a', 'b', 'c', 'd'], { d: 9 }, seeded(s));
      expect(p).not.toContain('d');
      seen.add(p.join());
    }
    expect(seen.size).toBeGreaterThan(1);
  });
  it('handles N = 0, 1, 2 and 20', () => {
    expect(pickHints([], {}, seeded())).toEqual([]);
    expect(pickHints(['only'], {}, seeded())).toEqual(['only']);
    expect(pickHints(['a', 'b'], { a: 2, b: 1 }, seeded())).toEqual(['b', 'a']);
    expect(pickHints(names(20), {}, seeded())).toHaveLength(2);
  });
  it('never duplicates, even with repeated or blank hints', () => {
    const p = pickHints(['x', 'X ', 'x', '', '  ', 'y'], {}, seeded(), 5);
    expect(new Set(p.map((h) => h.toLowerCase())).size).toBe(p.length);
    expect(p).toHaveLength(2);
  });
  it('is stable for a given random source when everything is equal', () => {
    expect(pickHints(names(5), {}, seeded(7))).toEqual(pickHints(names(5), {}, seeded(7)));
  });
  it('cycles through all hints over repeated rounds', () => {
    const shown: Record<string, number> = {};
    const seen = new Set<string>();
    for (let t = 1; t <= 5; t++) {
      for (const h of pickHints(names(10), shown, seeded(t))) {
        shown[h] = t;
        seen.add(h);
      }
    }
    expect(seen.size).toBe(10);
  });
});

describe('storage helpers', () => {
  it('cleanHints trims, drops blanks, caps length and count', () => {
    expect(cleanHints([' a ', '', 'b'])).toEqual(['a', 'b']);
    expect(cleanHints(['x'.repeat(200)])[0]).toHaveLength(120);
    expect(cleanHints(names(30))).toHaveLength(20);
  });
  it('readHints prefers hints and falls back to hint and hint2', () => {
    expect(readHints({ hints: ['a', 'b', 'c'], hint: 'z' })).toEqual(['a', 'b', 'c']);
    expect(readHints({ hint: 'a', hint2: '' })).toEqual(['a']);
    expect(readHints({ hint: 'a', hint2: 'b' })).toEqual(['a', 'b']);
    expect(readHints({})).toEqual([]);
  });
  it('hintFields always writes the legacy fields', () => {
    expect(hintFields(['a', 'b', 'c'])).toEqual({ hints: ['a', 'b', 'c'], hint: 'a', hint2: 'b' });
    expect(hintFields([])).toEqual({ hints: [], hint: '', hint2: '' });
    expect(hintFields(['a'])).toEqual({ hints: ['a'], hint: 'a', hint2: '' });
  });
});
