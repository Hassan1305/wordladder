import { useEffect, useState } from 'react';
import { ensureSignedIn, initRemoteConfig } from './firebase';
import { loadLibraryIndex } from './library/words';
import { loadProfile, savePrefs, warmCache, type Prefs, type Profile } from './data/store';
import { ProfileContext } from './profile';
import { Home, type Screen } from './screens/Home';
import { MyWords } from './screens/MyWords';
import { Onboard } from './screens/Onboard';
import { Stuck } from './screens/Stuck';
import { Describe } from './screens/Describe';
import { Practice } from './screens/Practice';
import { Wall } from './screens/Wall';

export default function App() {
  const [uid, setUid] = useState<string | null>(null);
  const [profile, setProfile] = useState<Profile | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [screen, setScreen] = useState<Screen>('home');

  useEffect(() => {
    (async () => {
      const [user] = await Promise.all([ensureSignedIn(), initRemoteConfig(), loadLibraryIndex()]);
      setUid(user.uid);
      // A brand-new anonymous user can race Firestore's auth token on first load; retry once.
      const load = () => loadProfile(user.uid);
      const p = await load().catch(async (e) => {
        if (e?.code !== 'permission-denied') throw e;
        await new Promise((r) => setTimeout(r, 800));
        return load();
      });
      setProfile(p);
      if (p) void warmCache(p.circleId);
    })()
      .catch((e) => setError(e instanceof Error ? e.message : String(e)))
      .finally(() => setLoading(false));
  }, []);

  const setPrefs = (prefs: Prefs) => {
    if (!profile) return;
    setProfile({ ...profile, prefs });
    void savePrefs(profile.uid, prefs);
  };

  const home = () => setScreen('home');
  const left = profile?.prefs.leftHanded ?? true;

  let body;
  if (loading)
    body = (
      <section className="screen center">
        <img className="hero-icon" src="/brand/icon.jpg" alt="" />
        <p className="cue cue-prompt thinking">Loading…</p>
      </section>
    );
  else if (error)
    body = (
      <section className="screen center">
        <p className="cue">That didn’t load this time.</p>
        <p className="muted">{navigator.onLine ? error : 'You seem to be offline. Connect once to set up WordLadder.'}</p>
        <div className="actions">
          <button className="primary" onClick={() => location.reload()}>↻ Try again</button>
        </div>
      </section>
    );
  else if (!profile && uid) body = <Onboard uid={uid} onReady={setProfile} />;
  else if (screen === 'stuck') body = <Stuck onBack={home} onDescribe={() => setScreen('describe')} />;
  else if (screen === 'describe') body = <Describe onBack={home} onCamera={() => setScreen('stuck')} />;
  else if (screen === 'practice') body = <Practice onBack={home} />;
  else if (screen === 'wall') body = <Wall onBack={home} />;
  else if (screen === 'mywords') body = <MyWords onBack={home} />;
  else body = <Home go={setScreen} />;

  return (
    <ProfileContext.Provider value={{ profile, setPrefs }}>
      <main className={left ? 'app left-hand' : 'app'}>{body}</main>
    </ProfileContext.Provider>
  );
}
