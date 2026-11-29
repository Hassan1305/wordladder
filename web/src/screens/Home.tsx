import { useEffect, useState } from 'react';
import { prepareOnDevice } from '../ai/hybrid';
import { startOver } from '../firebase';
import { subscribeWins, todaysWords } from '../data/store';
import { useProfile } from '../profile';
import { Icon } from '../components/Icon';

export type Screen = 'home' | 'stuck' | 'describe' | 'practice' | 'wall' | 'mywords';

const hasOnDevice = typeof (globalThis as { LanguageModel?: unknown }).LanguageModel !== 'undefined';

export function Home({ go }: { go: (s: Screen) => void }) {
  const { profile, setPrefs } = useProfile();
  const [model, setModel] = useState<string | null>(null);
  const [showSettings, setShowSettings] = useState(false);
  const [askStartOver, setAskStartOver] = useState(false);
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


  const date = new Date().toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });
  const hour = new Date().getHours();
  const hello = hour < 12 ? 'Good morning.' : hour < 18 ? 'Good afternoon.' : 'Good evening.';

  return (
    <section className="screen home">
      <header className="top">
        <div>
          <p className="date">{date}</p>
          <h1 className="greeting">{survivor ? hello : `Hello, ${profile.displayName}.`}</h1>
        </div>
        <button className="gear" aria-label="Settings" aria-expanded={showSettings} onClick={() => setShowSettings(!showSettings)}>
          <Icon name="gear" size={24} />
        </button>
      </header>

      {profile.role === 'demo' && (
        <p className="note">
          <Icon name="eye" size={18} /> Demo account. “Dad” is made up, and this copy is yours alone to try.
        </p>
      )}

      {showSettings ? (
        <div className="settings">
          <label className="check">
            <input type="checkbox" checked={p.leftHanded} onChange={(e) => setPrefs({ ...p, leftHanded: e.target.checked })} />
            <span>Left-hand layout</span>
          </label>
          <label className="check">
            <input type="checkbox" checked={p.speakHints} onChange={(e) => setPrefs({ ...p, speakHints: e.target.checked })} />
            <span>Read hints aloud</span>
          </label>
          <label className="check">
            <input type="checkbox" checked={p.skipHints} onChange={(e) => setPrefs({ ...p, skipHints: e.target.checked })} />
            <span>Skip hints, show the word straight away</span>
            <small className="muted">Scan and Describe it open with the word already shown. Practice still gives hints.</small>
          </label>
          <label className="check">
            <input
              type="checkbox"
              checked={p.cloudPhotoOptIn}
              onChange={(e) => setPrefs({ ...p, cloudPhotoOptIn: e.target.checked })}
            />
            <span>Allow photos to go to the cloud when this device can’t read them</span>
          </label>
          <label className="check">
            <input
              type="checkbox"
              checked={p.showSourceBadge}
              onChange={(e) => setPrefs({ ...p, showSourceBadge: e.target.checked })}
            />
            <span>Show where the AI ran (on device / cloud)</span>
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
            <Icon name="phone" size={20} /> {hasOnDevice ? 'Prepare on-device model' : 'On-device AI not supported in this browser'}
          </button>
          {model && <p className="muted">{model}</p>}
          {askStartOver ? (
            <div className="confirm" role="group" aria-labelledby="confirm-start-over">
              <p id="confirm-start-over" className="muted">
                {profile.role === 'demo'
                  ? 'Leave the demo and start again from the first screen?'
                  : 'Start over? This device will forget this account and its history.'}
              </p>
              <div className="row">
                <button autoFocus onClick={() => setAskStartOver(false)}>Stay</button>
                <button className="primary" onClick={() => void startOver()}>
                  {profile.role === 'demo' ? 'Leave' : 'Start over'}
                </button>
              </div>
            </div>
          ) : (
            <button className="quiet" onClick={() => setAskStartOver(true)}>
              <Icon name="undo" size={20} /> {profile.role === 'demo' ? 'Leave the demo' : 'Start over'}
            </button>
          )}
        </div>
      ) : (
        <>
          {survivor && (
            <button className="hero-card" onClick={() => go('stuck')}>
              <span className="glyph"><Icon name="camera" size={26} /></span>
              <span className="hero-row">
                <span>
                  <h3>Stuck on a word?</h3>
                  <p>Point the camera at the thing</p>
                </span>
                <span className="go"><Icon name="arrow" size={24} /></span>
              </span>
            </button>
          )}
          {survivor && (
            <button className="row-card" onClick={() => go('describe')}>
              <span className="thumb"><Icon name="puzzle" size={26} /></span>
              <span className="grow">
                <strong>Describe it</strong>
                <span className="sub">Tap where it is and what kind of thing</span>
              </span>
              <Icon name="chevron" size={22} />
            </button>
          )}
          <button className="row-card" onClick={() => go('mywords')}>
            <span className="thumb"><Icon name="photos" size={26} /></span>
            <span className="grow">
              <strong>My words</strong>
              <span className="sub">{survivor ? 'Photos of your own people and things' : 'Add photos of their people and things'}</span>
            </span>
            <Icon name="chevron" size={22} />
          </button>

          <p className="eyebrow" style={{ marginTop: 6 }}>Your progress</p>
          <div className="stats">
            <button className="stat" onClick={() => go('practice')}>
              <Icon name="sparkle" size={22} />
              <strong>{today ?? '–'}</strong>
              <span>word{today === 1 ? '' : 's'} to practise</span>
              <span className="more">Practice →</span>
            </button>
            <button className="stat" onClick={() => go('wall')}>
              <span className="heart-ic"><Icon name="heart" size={22} /></span>
              <strong>{wins ?? '–'}</strong>
              <span>found again</span>
              <span className="more">See them →</span>
            </button>
          </div>
        </>
      )}
    </section>
  );
}
