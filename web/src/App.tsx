import { useEffect, useState } from 'react';
import { ensureSignedIn, initRemoteConfig } from './firebase';
import { loadLibraryIndex } from './library/words';
import { loadProfile, savePrefs, type Prefs, type Profile } from './data/store';
import { ProfileContext } from './profile';
import { Home, type Screen } from './screens/Home';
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
      await Promise.all([initRemoteConfig(), loadLibraryIndex()]);
      const user = await ensureSignedIn();
      setUid(user.uid);
      // A brand-new anonymous user can race Firestore's auth token on first load; retry once.
      const load = () => loadProfile(user.uid);
      setProfile(
        await load().catch(async (e) => {
          if (e?.code !== 'permission-denied') throw e;
          await new Promise((r) => setTimeout(r, 800));
          return load();
        }),
      );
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
  if (loading) body = <p className="cue cue-prompt">Loading…</p>;
  else if (error) body = <p className="cue">Something went wrong: {error}</p>;
  else if (!profile && uid) body = <Onboard uid={uid} onReady={setProfile} />;
  else if (screen === 'stuck') body = <Stuck onBack={home} onDescribe={() => setScreen('describe')} />;
  else if (screen === 'describe') body = <Describe onBack={home} />;
  else if (screen === 'practice') body = <Practice onBack={home} />;
  else if (screen === 'wall') body = <Wall onBack={home} />;
  else body = <Home go={setScreen} />;

  return (
    <ProfileContext.Provider value={{ profile, setPrefs }}>
      <main className={left ? 'app left-hand' : 'app'}>{body}</main>
    </ProfileContext.Provider>
  );
}
