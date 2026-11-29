import { Icon } from '../components/Icon';
import { useEffect, useMemo, useState } from 'react';
import { Ladder } from '../components/Ladder';
import { SourceBadge } from '../components/SourceBadge';
import { buildDeck, resolveCards } from '../data/deck';
import { itemLadder, loadItems, type MyItem } from '../data/myWords';
import { loadLatestDeck, logMoment, todayKey, todaysWords, type DeckCard } from '../data/store';
import { rc } from '../firebase';
import { playUrl } from '../lib/audio';
import { useProfile } from '../profile';

const niceDate = (key: string) => {
  const yesterday = new Date(Date.now() - 86_400_000).toLocaleDateString('en-CA');
  if (key === yesterday) return 'last night';
  return new Date(`${key}T12:00:00`).toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' });
};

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
  const [error, setError] = useState('');
  const [i, setI] = useState(0);
  const [foundCount, setFoundCount] = useState(0);
  const [finished, setFinished] = useState(false);
  const [run, setRun] = useState(0);
  const [mine, setMine] = useState<Map<string, MyItem>>(new Map());

  useEffect(() => {
    if (!profile) return;
    const cid = profile.circleId;
    void (async () => {
      try {
        const [deck, words] = await Promise.all([loadLatestDeck(cid), todaysWords(cid, rc.num('max_deck_size'))]);
        setTodayCount(words.length);
        setDeckDate(deck?.date ?? null);
        setMine(new Map((await loadItems(cid).catch(() => [])).map((x) => [x.id, x])));
        setCards(deck ? await resolveCards(cid, deck.cards) : []);
      } catch (e) {
        console.warn(e);
        setError('Practice didn’t load. Please check the connection and try again.');
        setCards([]);
      }
    })();
  }, [profile]);

  const restart = () => {
    setI(0);
    setFoundCount(0);
    setFinished(false);
    setRun((n) => n + 1);
  };

  const build = async () => {
    if (!profile) return;
    setError('');
    setBusy('Getting today’s words…');
    try {
      const words = await todaysWords(profile.circleId, rc.num('max_deck_size'));
      if (!words.length) return;
      const out = await buildDeck(profile.circleId, words, setBusy);
      setCards(await resolveCards(profile.circleId, out));
      setDeckDate(todayKey());
      restart();
    } catch (e) {
      console.warn(e);
      setError(
        navigator.onLine
          ? 'Today’s practice couldn’t be made just now. Please try again later.'
          : 'Making practice needs a connection. Your words are saved, so try again when you’re online.',
      );
    } finally {
      setBusy(null);
    }
  };

  const card = cards?.[i];
  // Family items get fresh hints every time they are played (rotation); other cards keep theirs.
  const ladder = useMemo(() => {
    const own = card?.itemId ? mine.get(card.itemId) : undefined;
    return own && profile ? itemLadder(own, profile.circleId) : card?.ladder;
  }, [card, mine, run, profile]); // eslint-disable-line react-hooks/exhaustive-deps
  const canBuild = todayCount > 0 && deckDate !== todayKey();
  const ladderOrder = profile?.prefs.cueOrder ?? ['use', 'category', 'firstSound'];

  const next = (found: boolean) => {
    if (found) setFoundCount((n) => n + 1);
    if (i + 1 >= cards!.length) setFinished(true);
    else setI(i + 1);
  };

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onBack}><Icon name="back" size={22} /> Home</button>
        <SourceBadge source={card?.itemId && mine.has(card.itemId) && !finished ? 'family' : 'in_cloud'} />
      </header>

      {busy && <p className="cue cue-prompt thinking">{busy}</p>}
      {!busy && cards === null && <p className="cue cue-prompt thinking">Loading practice…</p>}
      {error && !busy && <p className="muted" role="alert">{error}</p>}

      {!busy && cards && cards.length === 0 && !canBuild && !error && (
        <p className="cue cue-prompt">Words you get stuck on today will become tonight’s practice.</p>
      )}

      {!busy && canBuild && (!card || finished) && (
        <div className="actions">
          <button className="primary big" onClick={build}>
            <Icon name="sparkle" /> Make today’s practice ({todayCount} word{todayCount === 1 ? '' : 's'})
            <small>Pictures and voice are made in the cloud from the words, never from your photos.</small>
          </button>
        </div>
      )}

      {!busy && card && finished && (
        <>
          <p className="word"><Icon name="star" size={44} /></p>
          <p className="cue">
            That’s the deck. You found {foundCount} of {cards!.length}.
          </p>
          <div className={canBuild ? '' : 'actions'}>
            <button className={canBuild ? 'quiet' : 'primary'} onClick={restart}><Icon name="undo" size={22} /> Go again</button>
            <button className="quiet" onClick={onBack}><Icon name="home" size={22} /> Home</button>
          </div>
        </>
      )}

      {!busy && card && !finished && (
        <>
          {canBuild && (
            <button className="quiet" onClick={build}>
              <Icon name="sparkle" /> Make today’s practice ({todayCount} word{todayCount === 1 ? '' : 's'})
            </button>
          )}
          <p className="muted">
            {deckDate && deckDate !== todayKey() ? `Practice from ${niceDate(deckDate)} · ` : ''}Card {i + 1} of{' '}
            {cards!.length}
          </p>
          <div className="flash">
            {card.imageUrl && (
              <div className="flash-wrap">
                <img className="flash-img" src={card.imageUrl} alt="" />
                {card.audioUrl && (
                  <button className="round" aria-label="Listen" onClick={() => playUrl(card.audioUrl!)}>
                    <Icon name="volume" />
                  </button>
                )}
              </div>
            )}
            <p className="flash-q">{card.imageUrl ? 'What is this?' : 'What’s the word?'}</p>
          </div>
          <Ladder
            key={`${run}-${i}-${card.word}`}
            ladder={ladder ?? card.ladder}
            cueOrder={ladderOrder}
            onDone={(level, found) => {
              if (profile) {
                void logMoment(profile.circleId, {
                  word: card.word,
                  cueLevelReached: level,
                  found,
                  source: 'practice',
                  inferenceSource: 'practice',
                  platform: 'web',
                });
              }
              next(found);
            }}
          />
        </>
      )}
    </section>
  );
}
