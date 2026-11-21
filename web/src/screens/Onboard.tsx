import { useState } from 'react';
import { createCircle, joinCircle, type Profile } from '../data/store';

/** Pseudonyms only ("Dad", "Sam"). No real names or other personal data. */
export function Onboard({ uid, onReady }: { uid: string; onReady: (p: Profile) => void }) {
  const [mode, setMode] = useState<'pick' | 'join'>('pick');
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [err, setErr] = useState('');

  const start = async () => {
    try {
      onReady(await createCircle(uid, 'Me'));
    } catch (e) {
      setErr(String(e));
    }
  };

  const demoCode = import.meta.env.VITE_DEMO_INVITE_CODE as string | undefined;
  const explore = async () => {
    try {
      onReady(await joinCircle(uid, demoCode!, 'Visitor', 'demo'));
    } catch (e) {
      setErr(e instanceof Error ? e.message : String(e));
    }
  };

  const join = async () => {
    try {
      onReady(await joinCircle(uid, code, name.trim() || 'Family'));
    } catch (e) {
      setErr(e instanceof Error ? e.message : String(e));
    }
  };

  return (
    <section className="screen">
      <h1>WordLadder</h1>
      <p className="cue">Help finding words. Practice that remembers.</p>
      {mode === 'pick' ? (
        <div className="actions">
          <button className="primary big" onClick={start}>🙋 I want help finding words</button>
          <button onClick={() => setMode('join')}>👪 I’m family</button>
          {demoCode && (
            <button className="quiet" onClick={explore}>
              👀 Explore a demo account
              <small>Two weeks of a made-up user’s stuck words, wins and a ready practice deck.</small>
            </button>
          )}
        </div>
      ) : (
        <div className="actions">
          <input className="field" placeholder="Invite code" value={code} onChange={(e) => setCode(e.target.value)} />
          <input className="field" placeholder="Nickname, e.g. Sam" value={name} onChange={(e) => setName(e.target.value)} />
          <button className="primary" onClick={join} disabled={code.trim().length < 6}>Join</button>
          <button className="quiet" onClick={() => setMode('pick')}>⬅️ Back</button>
        </div>
      )}
      {err && <p className="muted">{err}</p>}
    </section>
  );
}
