import { useEffect, useState } from 'react';
import { getInviteCode, react, subscribeWins, type Win } from '../data/store';
import { useProfile } from '../profile';

const hints = (n: number) => (n >= 4 ? 'the word shown' : n === 0 ? 'no hints' : `${n} hint${n === 1 ? '' : 's'}`);

/** Family "words found again" wall. Live via Firestore. */
export function Wall({ onBack }: { onBack: () => void }) {
  const { profile } = useProfile();
  const [wins, setWins] = useState<Win[]>([]);
  const [code, setCode] = useState('');

  useEffect(() => {
    if (!profile) return;
    getInviteCode(profile.circleId).then(setCode).catch(() => {});
    return subscribeWins(profile.circleId, setWins);
  }, [profile]);

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onBack}>⬅️ Home</button>
      </header>
      <h2>Words found again</h2>
      {wins.length === 0 && <p className="muted">Nothing yet. Wins show up here when a word comes back with fewer hints.</p>}
      <ul className="wins">
        {wins.map((w) => {
          const hearts = Object.keys(w.reactions ?? {}).length;
          const mine = profile && w.reactions?.[profile.uid];
          return (
            <li key={w.id} className="win">
              <div>
                <p className="win-word">{w.word}</p>
                <p className="muted">
                  found with {hints(w.latestCueLevel)} (was {hints(w.firstCueLevel)})
                </p>
              </div>
              <button
                className={mine ? 'heart on' : 'heart'}
                aria-label="Send a heart"
                onClick={() => profile && react(profile.circleId, w.id, profile.uid)}
              >
                ❤️ {hearts || ''}
              </button>
            </li>
          );
        })}
      </ul>
      {code && (
        <p className="muted invite">
          Family invite code: <strong>{code}</strong>
        </p>
      )}
    </section>
  );
}
