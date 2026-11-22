// Dev-only (open /?library on the dev server): generates the picture library with
// Nano Banana through Firebase AI Logic and saves the files into public/library
// and public/brand via the dev server. Skips pictures that already exist.
import { useState } from 'react';
import { generateIllustration, generateSpeech } from '../ai/cloudMedia';
import { LIBRARY, slug, TILE_PICTURES, type LibraryWord } from '../library/words';
import { shrinkImage } from '../lib/image';

interface Job {
  path: string; // e.g. library/kettle.jpg
  run: () => Promise<Blob>;
  maxSide: number;
}

const BRAND: Job[] = [
  {
    path: 'brand/icon.jpg',
    maxSide: 1024,
    run: () =>
      generateIllustration('', '', {
        aspectRatio: '1:1',
        prompt:
          'App icon for "WordLadder", an app that helps people find words: a simple rounded ladder of three soft steps ' +
          'rising to a small speech bubble. Flat vector style, teal (#1f6f5c) and warm yellow (#f2c14e) on a cream ' +
          'rounded-square background. Centred, bold, readable at small sizes. No text, no letters.',
      }),
  },
  {
    path: 'brand/cover.jpg',
    maxSide: 1500,
    run: () =>
      generateIllustration('', '', {
        aspectRatio: '3:2',
        prompt:
          'Warm, gentle editorial illustration: an older man in a home kitchen holds up a phone toward an electric ' +
          'kettle, looking hopeful; his wife stands beside him smiling. On the phone a single large hint card glows. ' +
          'Soft daylight, cream and teal palette with warm yellow accents, flat modern style. No text, no logos.',
      }),
  },
];

/** People and places need a scene, not the "single object, no people" default. */
const libraryPrompt = (w: LibraryWord) =>
  w.category === 'person'
    ? `A simple, friendly, clearly recognisable illustration of a ${w.word}: ${w.visual}. ` +
      'Head and shoulders, centred, plain warm off-white background, soft colours, warm and respectful, no text.'
    : w.category === 'place'
      ? `A simple, friendly, clearly recognisable illustration of a ${w.word}: ${w.visual}. ` +
        'One clearly recognisable building or spot, shown as a small vignette floating on a plain warm off-white ' +
        'background (no sky, no landscape filling the frame), centred, soft colours, same flat friendly style as a ' +
        'single-object icon, no people, no text, no letters, no signs with words.'
      : undefined;

const exists = async (path: string) => {
  const r = await fetch(`/${path}`, { method: 'HEAD' });
  return r.ok && /^(image|audio)\//.test(r.headers.get('content-type') ?? '');
};

async function save(path: string, body: Blob | string) {
  const r = await fetch(`/__dev/save?path=${encodeURIComponent(path)}`, { method: 'POST', body });
  if (!r.ok) throw new Error(`save ${path}: ${await r.text()}`);
}

export default function LibraryPage() {
  const [log, setLog] = useState<string[]>([]);
  const [running, setRunning] = useState(false);
  const add = (m: string) => setLog((l) => [m, ...l].slice(0, 200));

  const run = async (which: 'words' | 'tiles' | 'brand' | 'voice') => {
    setRunning(true);
    try {
      const jobs: Job[] =
        which === 'voice'
          ? LIBRARY.map((w) => ({
              path: `library/${slug(w.word)}.wav`,
              maxSide: 0,
              run: () => generateSpeech(`${w.word}.`),
            }))
          : which === 'words'
          ? LIBRARY.map((w) => ({
              path: `library/${slug(w.word)}.jpg`,
              maxSide: 640,
              run: () => generateIllustration(w.word, w.visual, { aspectRatio: '1:1', prompt: libraryPrompt(w) }),
            }))
          : which === 'tiles'
            ? Object.entries(TILE_PICTURES).map(([label, desc]) => ({
                path: `library/tile-${slug(label)}.jpg`,
                maxSide: 480,
                run: () =>
                  generateIllustration('', '', {
                    aspectRatio: '1:1',
                    prompt: `A simple, friendly, clearly recognisable illustration of ${desc}. Shown as a small vignette floating on a plain warm off-white background (no sky or landscape filling the frame), centred, soft colours, no people, no text.`,
                  }),
              }))
            : BRAND;

      let done = 0;
      let failed = 0;
      const queue = [...jobs];
      const worker = async () => {
        for (let job = queue.shift(); job; job = queue.shift()) {
          try {
            if (await exists(job.path)) {
              add(`skip ${job.path} (exists)`);
            } else {
              const raw = await job.run();
              const out = job.path.endsWith('.wav')
                ? raw
                : await shrinkImage(raw, job.maxSide, job.path.startsWith('brand/') ? 0.92 : 0.85);
              await save(job.path, out);
              add(`saved ${job.path} (${Math.round(out.size / 1024)} KB)`);
            }
            done++;
          } catch (e) {
            failed++;
            add(`FAILED ${job.path}: ${e instanceof Error ? e.message.slice(0, 160) : e}`);
          }
        }
      };
      await Promise.all([worker(), worker(), worker()]);

      if (which === 'words') {
        const have: string[] = [];
        for (const w of LIBRARY) if (await exists(`library/${slug(w.word)}.jpg`)) have.push(slug(w.word));
        await save('library/index.json', JSON.stringify(have));
        add(`index.json: ${have.length}/${LIBRARY.length} words`);
      }
      add(`Finished ${which}: ${done} ok, ${failed} failed.`);
    } finally {
      setRunning(false);
    }
  };

  return (
    <main className="app">
      <section className="screen">
        <h1>Picture library</h1>
        <p className="muted">
          Generates pictures with Nano Banana (Firebase AI Logic) and saves them into <code>web/public</code>. Existing
          files are skipped, so it is safe to run again.
        </p>
        <div className="actions">
          <button className="primary" disabled={running} onClick={() => run('words')}>
            🖼️ Word pictures ({LIBRARY.length})
          </button>
          <button disabled={running} onClick={() => run('tiles')}>🧩 Describe-it tiles</button>
          <button disabled={running} onClick={() => run('brand')}>✨ App icon + cover</button>
          <button disabled={running} onClick={() => run('voice')}>🔊 Word voice clips (Gemini TTS)</button>
        </div>
        <ul className="muted">
          {log.map((l, i) => (
            <li key={i}>{l}</li>
          ))}
        </ul>
      </section>
    </main>
  );
}
