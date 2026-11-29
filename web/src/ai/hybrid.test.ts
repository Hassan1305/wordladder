import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

// The model is faked: PREFER_ON_DEVICE never answers (like a slow on-device model),
// the cloud answers at once. No Firebase is started.
const calls: string[] = [];
let cloudReply = '{"hints":["You boil water in it.","It is in the kitchen."]}';

vi.mock('../firebase', () => ({ ai: {}, rc: { str: () => 'model', bool: () => true, num: () => 0 } }));
vi.mock('firebase/ai', () => ({
  InferenceMode: { PREFER_ON_DEVICE: 'prefer_on_device', ONLY_ON_DEVICE: 'only_on_device', ONLY_IN_CLOUD: 'only_in_cloud' },
  getGenerativeModel: (_ai: unknown, opts: { mode: string }) => ({
    generateContent: () => {
      calls.push(opts.mode);
      if (opts.mode === 'only_in_cloud') {
        return Promise.resolve({ response: { text: () => cloudReply, inferenceSource: 'in_cloud' } });
      }
      return new Promise(() => {}); // hangs
    },
  }),
}));

const { suggestItemHints, InferenceMode } = await import('./hybrid');

describe('suggestItemHints timeout', () => {
  beforeEach(() => {
    calls.length = 0;
    vi.useFakeTimers();
  });
  afterEach(() => vi.useRealTimers());

  it('falls back to the cloud when on-device takes too long', async () => {
    const onCloudFallback = vi.fn();
    const p = suggestItemHints({ name: 'kettle', kind: 'thing', existing: [], mode: InferenceMode.PREFER_ON_DEVICE, onCloudFallback });
    await vi.advanceTimersByTimeAsync(25_000);
    await expect(p).resolves.toEqual({ data: ['You boil water in it.', 'It is in the kitchen.'], source: 'in_cloud' });
    expect(onCloudFallback).toHaveBeenCalledOnce();
    expect(calls).toEqual(['prefer_on_device', 'only_in_cloud']);
  });

  it('gives up (rejects) instead of hanging when only on-device is allowed', async () => {
    const p = suggestItemHints({ name: 'kettle', kind: 'thing', existing: [], mode: InferenceMode.ONLY_ON_DEVICE });
    const check = expect(p).rejects.toThrow();
    await vi.advanceTimersByTimeAsync(25_000);
    await check;
    expect(calls).toEqual(['only_on_device']);
  });

  it('drops cloud hints that give the word away', async () => {
    cloudReply = '{"hints":["The kettle is hot.","You boil water in it."]}';
    const p = suggestItemHints({ name: 'kettle', kind: 'thing', existing: [], mode: InferenceMode.ONLY_IN_CLOUD });
    await expect(p).resolves.toMatchObject({ data: ['You boil water in it.'] });
  });
});
