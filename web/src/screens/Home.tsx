import { useState } from 'react';
import { prepareOnDevice } from '../ai/hybrid';
import { useProfile } from '../profile';

export type Screen = 'home' | 'stuck' | 'describe' | 'practice' | 'wall';

const hasOnDevice = typeof (globalThis as { LanguageModel?: unknown }).LanguageModel !== 'undefined';

export function Home({ go }: { go: (s: Screen) => void }) {
  const { profile, setPrefs } = useProfile();
  const [model, setModel] = useState<string | null>(null);
  const [showSettings, setShowSettings] = useState(false);
  if (!profile) return null;
  const p = profile.prefs;
  const survivor = profile.role === 'survivor';

  const prepare = async () => {
    setModel('Getting the on-device model ready…');
    try {
      await prepareOnDevice((v) => setModel(`Downloading on-device model ${Math.round(v * 100)}%`));
      setModel('📱 On-device model ready. Works offline.');
    } catch {
      setModel('On-device model not available here. Cloud will be used where you allow it.');
    }
  };

  return (
    <section className="screen home">
      <header className="bar">
        <h1>WordLadder</h1>
        <button className="quiet" aria-label="Settings" onClick={() => setShowSettings(!showSettings)}>
          ⚙️
        </button>
      </header>

      {showSettings && (
        <div className="settings">
          <label>
            <input type="checkbox" checked={p.leftHanded} onChange={(e) => setPrefs({ ...p, leftHanded: e.target.checked })} />
            Left-hand layout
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
        </div>
      )}

      <div className="actions">
        {survivor && (
          <>
            <button className="primary big" onClick={() => go('stuck')}>📷 I’m stuck on a word</button>
            <button onClick={() => go('describe')}>🧩 Describe it</button>
          </>
        )}
        <button onClick={() => go('practice')}>✨ Today’s practice</button>
        <button className={survivor ? '' : 'primary big'} onClick={() => go('wall')}>
          ❤️ Words found again
        </button>
      </div>
    </section>
  );
}
