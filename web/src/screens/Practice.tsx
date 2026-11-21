import { useEffect, useState } from 'react';
import { Ladder } from '../components/Ladder';
import { SourceBadge } from '../components/SourceBadge';
import { buildDeck, resolveCards } from '../data/deck';
import { loadLatestDeck, logMoment, todayKey, todaysWords, type DeckCard } from '../data/store';
import { rc } from '../firebase';
import { playUrl } from '../lib/audio';
import { useProfile } from '../profile';

const niceDate = (key: string) =>
  new Date(`${key}T12:00:00`).toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });

/**
 * Evening practice deck, built in the cloud from the day's stuck words.
 * Illustrations come from a short text description, never from the user's photo.
 * Generated files are saved, so the latest deck plays without regenerating.
 */
export function Practice({ onBack }: { onBack: () => void }) {
  const { profile } = useProfile();
  const [cards, setCards] = useState<DeckCard[] | null>(null);
  const [deckDate, setDeckDate] = useState<string | null>(null);
  const [todayCount, setTodayCount] = useState(0);
  const [busy, setBusy] = useState<string | null>(null);
  const [i, setI] = useState(0);

  useEffect(() => {
    if (!profile) return;
    const cid = profile.circleId;
    void (async () => {
      const [deck, words] = await Promise.all([loadLatestDeck(cid), todaysWords(cid, rc.num('max_deck_size'))]);
      setTodayCount(words.length);
      setDeckDate(deck?.date ?? null);
      setCards(deck ? await resolveCards(cid, deck.cards) : []);
    })();
  }, [profile]);

  const build = async () => {
    if (!profile) return;
    const words = await todaysWords(profile.circleId, rc.num('max_deck_size'));
    if (!words.length) return;
    try {
      const out = await buildDeck(profile.circleId, words, setBusy);
      setCards(await resolveCards(profile.circleId, out));
      setDeckDate(todayKey());
      setI(0);
    } finally {
      setBusy(null);
    }
  };

  const card = cards?.[i];
  const canBuild = profile?.role !== 'demo' && todayCount > 0 && deckDate !== todayKey();

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onBack}>⬅️ Home</button>
        <SourceBadge source="in_cloud" />
      </header>

      {busy && <p className="cue cue-prompt">{busy}</p>}

      {!busy && cards && cards.length === 0 && !canBuild && (
        <p className="cue cue-prompt">Words you get stuck on today will become tonight’s practice.</p>
      )}

      {!busy && canBuild && (
        <div className={card ? '' : 'actions'}>
          <button className={card ? 'quiet' : 'primary big'} onClick={build}>
            ✨ Make today’s practice ({todayCount} word{todayCount === 1 ? '' : 's'})
          </button>
        </div>
      )}

      {!busy && card && (
        <>
          {deckDate && deckDate !== todayKey() && <p className="muted">Practice from {niceDate(deckDate)}</p>}
          {card.imageUrl && <img className="card-img" src={card.imageUrl} alt="" />}
          {card.audioUrl && (
            <button className="quiet" onClick={() => playUrl(card.audioUrl!)}>🔊 Listen</button>
          )}
          <Ladder
            key={`${i}-${card.word}`}
            ladder={card.ladder}
            cueOrder={profile?.prefs.cueOrder ?? ['use', 'category', 'firstSound']}
            onDone={async (level, found) => {
              if (profile) {
                await logMoment(profile.circleId, {
                  word: card.word,
                  cueLevelReached: level,
                  found,
                  source: 'describe',
                  inferenceSource: 'practice',
                  platform: 'web',
                });
              }
              setI((n) => (n + 1) % cards!.length);
            }}
          />
          <p className="muted">
            Card {i + 1} of {cards!.length}
          </p>
        </>
      )}
    </section>
  );
}
