import { useEffect, useState } from 'react';
import { prepareOnDevice } from '../ai/hybrid';
import { startOver } from '../firebase';
import { subscribeWins, todaysWords } from '../data/store';
import { useProfile } from '../profile';

export type Screen = 'home' | 'stuck' | 'describe' | 'practice' | 'wall' | 'mywords';

const hasOnDevice = typeof (globalThis as { LanguageModel?: unknown }).LanguageModel !== 'undefined';

export function Home({ go }: { go: (s: Screen) => void }) {
  const { profile, setPrefs } = useProfile();
  const [model, setModel] = useState<string | null>(null);
  const [showSettings, setShowSettings] = useState(false);
  const [today, setToday] = useState<number | null>(null);
  const [wins, setWins] = useState<number | null>(null);

  useEffect(() => {
    if (!profile) return;
    todaysWords(profile.circleId, 50)
      .then((w) => setToday(w.length))
      .catch(() => {});
    return subscribeWins(profile.circleId, (w) => setWins(w.length));
  }, [profile]);

  if (!profile) return null;
  const p = profile.prefs;
  const survivor = profile.role !== 'family';

  const prepare = async () => {
    setModel('Getting the on-device model ready…');
    try {
      await prepareOnDevice((v) => setModel(`Downloading on-device model ${Math.round(v * 100)}%`));
      setModel('📱 On-device model ready. Works offline.');
    } catch {
      setModel('On-device model not available here. Cloud will be used where you allow it.');
    }
  };

  const confirmStartOver = () => {
    const msg =
      profile.role === 'demo'
        ? 'Leave the demo and start again from the first screen?'
        : 'Start over? This device will forget this account and its history.';
    if (confirm(msg)) void startOver();
  };

  return (
    <section className="screen home">
      <header className="bar">
        <div className="brand">
          <img className="brand-icon" src="/brand/icon.jpg" alt="" />
          <h1>WordLadder</h1>
        </div>
        <button
          className="quiet"
          aria-label="Settings"
          aria-expanded={showSettings}
          onClick={() => setShowSettings(!showSettings)}
        >
          ⚙️
        </button>
      </header>

      {profile.role === 'demo' && (
        <p className="note">👀 Demo account. “Dad” is made up, and this copy is yours alone to try.</p>
      )}

      {showSettings ? (
        <div className="settings">
          <label>
            <input type="checkbox" checked={p.leftHanded} onChange={(e) => setPrefs({ ...p, leftHanded: e.target.checked })} />
            Left-hand layout
          </label>
          <label>
            <input type="checkbox" checked={p.speakHints} onChange={(e) => setPrefs({ ...p, speakHints: e.target.checked })} />
            Read hints aloud
          </label>
          <label>
            <input
              type="checkbox"
              checked={p.cloudPhotoOptIn}
              onChange={(e) => setPrefs({ ...p, cloudPhotoOptIn: e.target.checked })}
            />
            Allow photos to go to the cloud when this device can’t read them
          </label>
          <label>
            <input
              type="checkbox"
              checked={p.showSourceBadge}
              onChange={(e) => setPrefs({ ...p, showSourceBadge: e.target.checked })}
            />
            Show where the AI ran (on device / cloud)
          </label>
          <label>
            Hint order
            <select
              value={p.cueOrder.join(',')}
              onChange={(e) => setPrefs({ ...p, cueOrder: e.target.value.split(',') as typeof p.cueOrder })}
            >
              <option value="use,category,firstSound">Use → category → first sound</option>
              <option value="firstSound,use,category">First sound → use → category</option>
              <option value="category,use,firstSound">Category → use → first sound</option>
            </select>
          </label>
          <button className="quiet" onClick={prepare} disabled={!hasOnDevice}>
            📥 {hasOnDevice ? 'Prepare on-device model' : 'On-device AI not supported in this browser'}
          </button>
          {model && <p className="muted">{model}</p>}
          <button className="quiet" onClick={confirmStartOver}>
            ↺ {profile.role === 'demo' ? 'Leave the demo' : 'Start over'}
          </button>
        </div>
      ) : (
        <div className="summary">
          <p className="greeting">{survivor ? 'Take your time.' : `Hello, ${profile.displayName}.`}</p>
          <div className="stats">
            <button className="stat" onClick={() => go('practice')}>
              <strong>{today ?? '–'}</strong>
              <span>word{today === 1 ? '' : 's'} today</span>
            </button>
            <button className="stat" onClick={() => go('wall')}>
              <strong>{wins ?? '–'}</strong>
              <span>found again</span>
            </button>
          </div>
        </div>
      )}

      <div className="actions">
        {survivor && (
          <>
            <button className="primary big" onClick={() => go('stuck')}>📷 I’m stuck on a word</button>
            <button onClick={() => go('describe')}>🧩 Describe it</button>
          </>
        )}
        <button onClick={() => go('mywords')}>
          📸 My words
          <small>{survivor ? 'Photos of your own people and things' : 'Add photos of their people and things'}</small>
        </button>
        <button onClick={() => go('practice')}>✨ Practice</button>
        <button className={survivor ? '' : 'primary big'} onClick={() => go('wall')}>
          ❤️ Words found again
        </button>
      </div>
    </section>
  );
}
