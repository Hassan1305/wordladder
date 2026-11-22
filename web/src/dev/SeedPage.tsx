import { useState } from 'react';
import { seedDemo } from './seed';

/** Dev-only page (open /?seed on the dev server) that creates the judges' demo account. */
export default function SeedPage() {
  const [lines, setLines] = useState<string[]>([]);
  const [running, setRunning] = useState(false);
  const [code, setCode] = useState('');
  const [withDeck, setWithDeck] = useState(true);

  const run = async () => {
    setRunning(true);
    setLines([]);
    try {
      const r = await seedDemo((m) => setLines((l) => [...l, m]), withDeck);
      setCode(r.inviteCode);
    } catch (e) {
      setLines((l) => [...l, `Failed: ${e instanceof Error ? e.message : String(e)}`]);
    } finally {
      setRunning(false);
    }
  };

  return (
    <main className="app">
      <section className="screen">
        <h1>Seed demo account</h1>
        <p className="muted">
          Creates a new circle for a made-up user “Dad” with two weeks of stuck words, wins with family hearts, and a
          practice deck generated in the cloud. It signs in as a fresh anonymous user; reload the app afterwards to get
          your own account back (a new one).
        </p>
        <label className="muted">
          <input type="checkbox" checked={withDeck} onChange={(e) => setWithDeck(e.target.checked)} /> Also build the
          practice deck (needs image generation quota)
        </label>
        <ul className="muted">
          {lines.map((l, i) => (
            <li key={i}>{l}</li>
          ))}
        </ul>
        {code && (
          <p className="cue">
            Invite code: <strong>{code}</strong>
            <br />
            <span className="muted">
              Join with this code to review the live deck. To ship it, export its cards into <code>public/demo</code>.
            </span>
          </p>
        )}
        <div className="actions">
          <button className="primary big" onClick={run} disabled={running}>
            {running ? 'Seeding…' : '🌱 Create demo account'}
          </button>
        </div>
      </section>
    </main>
  );
}
