import { Icon } from '../components/Icon';
import { useState } from 'react';
import { createDemoAccount } from '../data/demo';
import { createCircle, joinCircle, type Profile } from '../data/store';

/** Pseudonyms only ("Dad", "Sam"). No real names or other personal data. */
export function Onboard({ uid, onReady }: { uid: string; onReady: (p: Profile) => void }) {
  const [mode, setMode] = useState<'pick' | 'join'>('pick');
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [err, setErr] = useState('');
  const [busy, setBusy] = useState<string | null>(null);

  const run = (label: string, fn: () => Promise<Profile>) => async () => {
    setErr('');
    setBusy(label);
    try {
      onReady(await fn());
    } catch (e) {
      const msg = e instanceof Error ? e.message : String(e);
      setErr(msg.includes('not found') ? 'That invite code wasn’t found. Please check it and try again.' : 'That didn’t work. Please try again.');
      console.warn(e);
    } finally {
      setBusy(null);
    }
  };

  const start = run('Setting up…', () => createCircle(uid, 'Me'));
  const explore = run('Opening the demo…', () => createDemoAccount(uid));
  const join = run('Joining…', () => joinCircle(uid, code, name.trim() || 'Family'));

  return (
    <section className="screen onboard">
      <div className="hero">
        <img className="hero-icon" src="/brand/icon.jpg" alt="" />
        <h1>WordLadder</h1>
        <p className="cue">When a word won’t come, get one gentle hint at a time.</p>
        <p className="muted">Photos stay on this device. A support for speech therapy, not a replacement.</p>
      </div>
      {busy ? (
        <p className="cue cue-prompt thinking">{busy}</p>
      ) : mode === 'pick' ? (
        <div className="actions">
          <button className="primary big" onClick={start}>I want help finding words</button>
          <button onClick={() => setMode('join')}>I’m family</button>
          <button className="quiet" onClick={explore}>
            <Icon name="eye" size={22} /> Explore a demo account
            <small>Two weeks of a made-up user’s stuck words, wins and a ready practice deck. Yours alone to try.</small>
          </button>
        </div>
      ) : (
        <div className="actions">
          <p className="muted">Ask for the invite code shown on their “Words found again” screen.</p>
          <input
            className="field"
            placeholder="Invite code"
            autoCapitalize="characters"
            autoComplete="off"
            value={code}
            onChange={(e) => setCode(e.target.value)}
          />
          <input className="field" placeholder="Nickname, e.g. Sam" value={name} onChange={(e) => setName(e.target.value)} />
          <button className="primary" onClick={join} disabled={code.trim().length < 6}>Join</button>
          <button className="quiet" onClick={() => setMode('pick')}><Icon name="back" size={22} /> Back</button>
        </div>
      )}
      {err && <p className="muted" role="alert">{err}</p>}
    </section>
  );
}
