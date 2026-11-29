import { libraryLadder } from '../library/words';
// Hybrid (on-device + cloud) inference through Firebase AI Logic.
// On-device = Gemini Nano in Chrome (Prompt API). Cloud = Gemini via Firebase AI Logic.
import {
  getGenerativeModel,
  InferenceMode,
  type GenerativeModel,
  type InferenceSource,
  type Part,
} from 'firebase/ai';
import { ai, rc } from '../firebase';
import {
  describeSchema,
  identifySchema,
  ladderSchema,
  type DescribeResult,
  type IdentifyResult,
  type LadderData,
} from './schemas';
import { cueLeaksWord, ladderLeaks, safeParse, templateLadder } from './validate';

export type Mode = (typeof InferenceMode)[keyof typeof InferenceMode];
export { InferenceMode };

export interface Sourced<T> {
  data: T;
  source: InferenceSource | 'template';
}

function hybridModel(mode: Mode, schema: object, withImage: boolean): GenerativeModel {
  return getGenerativeModel(ai, {
    mode,
    onDeviceParams: {
      createOptions: {
        expectedInputs: withImage
          ? [{ type: 'image' }, { type: 'text', languages: ['en'] }]
          : [{ type: 'text', languages: ['en'] }],
        expectedOutputs: [{ type: 'text', languages: ['en'] }],
      },
      promptOptions: { responseConstraint: schema },
    },
    inCloudParams: {
      model: rc.str('cloud_text_model'),
      generationConfig: {
        responseMimeType: 'application/json',
        responseJsonSchema: schema as Record<string, unknown>,
        temperature: 0.4,
      },
    },
  });
}

/** Warm the on-device model (Chrome may need to download it). Call from a user gesture. */
export async function prepareOnDevice(onProgress?: (p: number) => void) {
  const m = hybridModel(InferenceMode.PREFER_ON_DEVICE, ladderSchema, true);
  await m.initializeDeviceModel(onProgress);
}

async function fileToPart(file: Blob): Promise<Part> {
  const buf = new Uint8Array(await file.arrayBuffer());
  let bin = '';
  for (let i = 0; i < buf.length; i += 0x8000) {
    bin += String.fromCharCode(...buf.subarray(i, i + 0x8000));
  }
  return { type: 'inlineData', inlineData: { mimeType: file.type || 'image/jpeg', data: btoa(bin) } };
}

const IDENTIFY_PROMPT = `You help a person with aphasia find the name of an everyday object.
Look at the photo and name the single main object a person would want to say.
Return up to 3 candidate everyday English nouns (most likely first) with a confidence from 0 to 1,
and "visual": a short plain description of how this particular object looks (colour, material, shape), max 12 words.
Use simple common words (e.g. "kettle", not "electric water boiler").`;

/** Step 1: photo -> candidate words. Image + text, single turn, small output. */
export async function identifyObject(photo: Blob, mode: Mode): Promise<Sourced<IdentifyResult>> {
  const model = hybridModel(mode, identifySchema, true);
  for (let attempt = 0; attempt < 2; attempt++) {
    const res = await model.generateContent([IDENTIFY_PROMPT, await fileToPart(photo)]);
    const data = safeParse<IdentifyResult>(res.response.text());
    if (data?.candidates?.length) {
      data.candidates.sort((a, b) => b.confidence - a.confidence);
      return { data, source: res.response.inferenceSource ?? 'in_cloud' };
    }
  }
  throw new Error('Could not read the photo');
}

const ladderPrompt = (word: string) => `You write gentle word-finding cues for a person with aphasia.
Target word: "${word}".
Rules:
- "use": one short sentence about what you do with it, max 8 words.
- "category": one short sentence naming what kind of thing it is, max 6 words.
- "firstSound": exactly "It starts with '<first sound>'." (a letter or sound, never more).
- NEVER include the target word or any part of it in "use" or "category".
- "sentence" and "sentenceAlt": short everyday sentences that use the word, max 8 words.
- Plain, warm, adult language. Full sentences. No lists, no quizzing, no praise.
Example for "kettle":
{"word":"kettle","cues":{"use":"You boil water in it for tea.","category":"It is a kitchen thing.","firstSound":"It starts with 'k'."},"syllables":2,"sentence":"Can you put the kettle on?","sentenceAlt":"I need the kettle."}`;

/** Small models sometimes return just "s"; make the first-sound cue a full sentence. */
function tidy(l: LadderData, word: string): LadderData {
  const fs = l.cues.firstSound?.trim() ?? '';
  const firstSound = fs.length <= 3 ? `It starts with '${(fs || word[0]).replace(/['".]/g, '')}'.` : fs;
  return { ...l, word, cues: { ...l.cues, firstSound } };
}

/** Step 2: word -> cue ladder. Text only, so it runs on-device on every platform. */
export async function buildLadder(
  word: string,
  mode: Mode = InferenceMode.PREFER_ON_DEVICE,
): Promise<Sourced<LadderData>> {
  // Everyday words have hand-written hints in the app: no model, no quota, works offline.
  const built = libraryLadder(word);
  if (built) return { data: built, source: 'template' };
  try {
    const model = hybridModel(mode, ladderSchema, false);
    for (let attempt = 0; attempt < 2; attempt++) {
      const res = await model.generateContent(ladderPrompt(word));
      const data = safeParse<LadderData>(res.response.text());
      if (data?.cues && !ladderLeaks({ ...data, word })) {
        return { data: tidy(data, word), source: res.response.inferenceSource ?? 'in_cloud' };
      }
    }
  } catch (e) {
    console.warn('ladder model failed, using template', e);
  }
  return { data: templateLadder(word), source: 'template' };
}

export interface DescribeInput {
  room?: string;
  kind?: string;
  colour?: string;
}

/** "Describe it" tiles -> candidate words. Text only, offline-capable. */
export async function describeCandidates(input: DescribeInput): Promise<Sourced<DescribeResult>> {
  const model = hybridModel(InferenceMode.PREFER_ON_DEVICE, describeSchema, false);
  const prompt = `A person with aphasia is trying to say the name of a thing.
They told us: room = ${input.room ?? 'unknown'}, type = ${input.kind ?? 'unknown'}, colour = ${input.colour ?? 'unknown'}.
Suggest the 4 most likely everyday English nouns, most likely first, with confidence 0 to 1.`;
  const res = await model.generateContent(prompt);
  const data = safeParse<DescribeResult>(res.response.text());
  if (!data?.candidates?.length) throw new Error('No suggestions');
  return { data, source: res.response.inferenceSource ?? 'in_cloud' };
}

const itemHintsSchema = {
  type: 'object',
  properties: { hints: { type: 'array', maxItems: 3, items: { type: 'string' } } },
  required: ['hints'],
};

export interface ItemHintRequest {
  name: string;
  kind: string;
  existing: string[];
  /** Only for people, and only when the person allowed cloud photos: the AI needs the picture. */
  photo?: Blob;
  mode: Mode;
  /** Give up on one attempt after this long (default 25 s), so the editor never stays on "Thinking…". */
  timeoutMs?: number;
  /** Called when the on-device attempt took too long and the cloud is being tried instead. */
  onCloudFallback?: () => void;
}

export const SUGGEST_TIMEOUT_MS = 25_000;

class TimedOut extends Error {}

/** Runs `run` with an abort signal; rejects with TimedOut after `ms` even if the model ignores the signal. */
function withTimeout<T>(run: (signal: AbortSignal) => Promise<T>, ms: number): Promise<T> {
  const ctl = new AbortController();
  let timer: ReturnType<typeof setTimeout> | undefined;
  const timeout = new Promise<never>((_, reject) => {
    timer = setTimeout(() => {
      ctl.abort();
      reject(new TimedOut('timed out'));
    }, ms);
  });
  return Promise.race([run(ctl.signal), timeout]).finally(() => clearTimeout(timer));
}

/**
 * "Suggest 3 more" for a family item: new hints that differ from the existing ones.
 * Anything that gives the name away, or repeats a hint, is dropped. The family edits
 * the result before saving. On-device first for things: if that takes too long, the
 * cloud model is tried (the same fallback PREFER_ON_DEVICE already allows), else it fails.
 */
export async function suggestItemHints(req: ItemHintRequest): Promise<Sourced<string[]>> {
  const ms = req.timeoutMs ?? SUGGEST_TIMEOUT_MS;
  const run = (mode: Mode) => withTimeout((signal) => askItemHints(req, mode, signal), ms);
  if (req.mode !== InferenceMode.PREFER_ON_DEVICE) return run(req.mode);
  try {
    return await run(req.mode);
  } catch (e) {
    if (!(e instanceof TimedOut) || navigator.onLine === false) throw e;
    req.onCloudFallback?.();
    return run(InferenceMode.ONLY_IN_CLOUD);
  }
}

async function askItemHints(req: ItemHintRequest, mode: Mode, signal: AbortSignal): Promise<Sourced<string[]>> {
  const model = hybridModel(mode, itemHintsSchema, !!req.photo);
  const known = req.existing.length ? `Hints already written (do not repeat them):\n- ${req.existing.join('\n- ')}\n` : '';
  const prompt = `You help a family write gentle word-finding hints for a person with aphasia.
The word is "${req.name}" (${req.kind === 'person' ? 'a person they know' : req.kind}).${req.photo ? ' A photo of it is attached.' : ''}
${known}Write 3 NEW hints that each describe it differently (what it is for, where it is, what it looks like, who it is, a memory).
Rules: one short plain sentence each, max 10 words, warm adult language. NEVER include the word "${req.name}" or any part of it.`;
  for (let attempt = 0; attempt < 2 && !signal.aborted; attempt++) {
    const res = await model.generateContent(req.photo ? [prompt, await fileToPart(req.photo)] : prompt, { signal });
    const data = safeParse<{ hints?: unknown }>(res.response.text());
    const seen = new Set(req.existing.map((h) => h.trim().toLowerCase()));
    const hints = (Array.isArray(data?.hints) ? (data.hints as unknown[]) : [])
      .filter((h): h is string => typeof h === 'string')
      .map((h) => h.trim().slice(0, 120))
      .filter((h) => {
        const k = h.toLowerCase();
        if (!h || seen.has(k) || cueLeaksWord(h, req.name, 'use')) return false;
        seen.add(k);
        return true;
      })
      .slice(0, 3);
    if (hints.length) return { data: hints, source: res.response.inferenceSource ?? 'in_cloud' };
  }
  throw new Error('No hints');
}
