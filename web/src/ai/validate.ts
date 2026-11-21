import type { CueKind, LadderData } from './schemas';

const norm = (s: string) => s.toLowerCase().replace(/[^a-z\s]/g, ' ');

/**
 * A cue must not give the word away. The firstSound cue is a deliberate partial
 * reveal ("starts with 'k'"), so it is only checked for the whole word.
 */
export function cueLeaksWord(cue: string, word: string, kind: CueKind): boolean {
  const w = norm(word).trim();
  const text = norm(cue);
  if (!w) return false;
  if (new RegExp(`\\b${w}`).test(text)) return true;
  if (kind === 'firstSound') return false;
  // Catch obvious stems: "kettl" in "kettles", "tooth" in "toothbrush".
  const stem = w.length > 5 ? w.slice(0, Math.max(4, w.length - 2)) : null;
  return stem ? new RegExp(`\\b${stem}`).test(text) : false;
}

export function ladderLeaks(l: LadderData): boolean {
  return (Object.keys(l.cues) as CueKind[]).some((k) => cueLeaksWord(l.cues[k], l.word, k));
}

/** Deterministic fallback when the model is unavailable or keeps leaking the word. */
export function templateLadder(word: string, category = 'everyday thing'): LadderData {
  const first = word.trim()[0]?.toLowerCase() ?? '';
  return {
    word,
    cues: {
      use: 'Think about what you do with it.',
      category: `It is a ${category}.`,
      firstSound: `It starts with '${first}'.`,
    },
    syllables: estimateSyllables(word),
    sentence: `I need the ${word}.`,
    sentenceAlt: `Where is the ${word}?`,
  };
}

function estimateSyllables(word: string): number {
  const m = word.toLowerCase().match(/[aeiouy]+/g);
  return Math.max(1, (m?.length ?? 1) - (word.toLowerCase().endsWith('e') ? 1 : 0));
}

export function safeParse<T>(text: string): T | null {
  try {
    return JSON.parse(text) as T;
  } catch {
    const m = text.match(/\{[\s\S]*\}/);
    if (!m) return null;
    try {
      return JSON.parse(m[0]) as T;
    } catch {
      return null;
    }
  }
}
