// JSON Schemas shared by on-device (Chrome Prompt API responseConstraint)
// and cloud (responseJsonSchema). Keep them small: on-device output should stay short.

export type CueKind = 'use' | 'category' | 'firstSound';

export interface Candidate {
  word: string;
  confidence: number;
}

export interface IdentifyResult {
  candidates: Candidate[];
  visual: string; // short description, e.g. "silver electric kettle with black handle"
}

export interface LadderData {
  word: string;
  cues: Record<CueKind, string>;
  syllables: number;
  sentence: string;
  sentenceAlt: string;
  /** Label for the first hint when it isn't "what it's for" (e.g. a family's own hint). */
  useLabel?: string;
  /**
   * Family items only: the exact hints to step through (picked by rotation), ending with
   * the first sound. Never saved to a practice deck. When absent, `cues` + cue order apply.
   */
  steps?: LadderStep[];
  /** Family items only: lets the ladder remember which hints were shown. */
  rotation?: { circleId: string; itemId: string };
}

export interface LadderStep {
  kind: CueKind | 'hint';
  text: string;
  /** The family hint behind this step, for the "last shown" history. */
  hint?: string;
}

export interface DescribeResult {
  candidates: Candidate[];
}

export const identifySchema = {
  type: 'object',
  properties: {
    candidates: {
      type: 'array',
      maxItems: 3,
      items: {
        type: 'object',
        properties: {
          word: { type: 'string' },
          confidence: { type: 'number' },
        },
        required: ['word', 'confidence'],
      },
    },
    visual: { type: 'string' },
  },
  required: ['candidates', 'visual'],
};

export const ladderSchema = {
  type: 'object',
  properties: {
    word: { type: 'string' },
    cues: {
      type: 'object',
      properties: {
        use: { type: 'string' },
        category: { type: 'string' },
        firstSound: { type: 'string' },
      },
      required: ['use', 'category', 'firstSound'],
    },
    syllables: { type: 'integer' },
    sentence: { type: 'string' },
    sentenceAlt: { type: 'string' },
  },
  required: ['word', 'cues', 'syllables', 'sentence', 'sentenceAlt'],
};

export const describeSchema = {
  type: 'object',
  properties: {
    candidates: {
      type: 'array',
      maxItems: 4,
      items: {
        type: 'object',
        properties: {
          word: { type: 'string' },
          confidence: { type: 'number' },
        },
        required: ['word', 'confidence'],
      },
    },
  },
  required: ['candidates'],
};
