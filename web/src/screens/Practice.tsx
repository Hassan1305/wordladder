import { useEffect, useState } from 'react';
import { buildLadder, InferenceMode } from '../ai/hybrid';
import { generateIllustration, generateSpeech } from '../ai/cloudMedia';
import { Ladder } from '../components/Ladder';
import { SourceBadge } from '../components/SourceBadge';
import {
  loadDeck,
  logMoment,
  resolveDeckAsset,
  saveDeck,
  saveDeckAsset,
  todayKey,
  todaysWords,
  type DeckCard,
} from '../data/store';
import { shrinkImage } from '../lib/image';
import { rc } from '../firebase';
import { playUrl } from '../lib/audio';
import { useProfile } from '../profile';

/**
 * Evening practice deck, built in the cloud from today's stuck words.
 * Illustrations come from a short text description, never from the user's photo.
 * Generated files are saved (Firestore by default) so playback works without regenerating.
 */
async function resolveCards(circleId: string, cards: DeckCard[]) {
  return Promise.all(
    cards.map(async (c) => ({
      ...c,
      imageUrl: await resolveDeckAsset(circleId, c.imageUrl),
      audioUrl: await resolveDeckAsset(circleId, c.audioUrl),
    })),
  );
}

export function Practice({ onBack }: { onBack: () => void }) {
  const { profile } = useProfile();
  const [cards, setCards] = useState<DeckCard[] | null>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [i, setI] = useState(0);

  useEffect(() => {
    if (!profile) return;
    loadDeck(profile.circleId).then(async (d) => setCards(d ? await resolveCards(profile.circleId, d.cards) : []));
  }, [profile]);

  const build = async () => {
    if (!profile) return;
    const date = todayKey();
    const words = await todaysWords(profile.circleId, rc.num('max_deck_size'));
    if (!words.length) {
      setBusy('No stuck words yet today.');
      return;
    }
    const out: DeckCard[] = [];
    for (const w of words) {
      setBusy(`Making a card for word ${out.length + 1} of ${words.length}…`);
      // Richer cloud ladder for practice (not time-critical).
      const { data: ladder } = await buildLadder(w.word, InferenceMode.PREFER_IN_CLOUD);
      const card: DeckCard = { word: w.word, ladder };
      try {
        const img = await generateIllustration(w.word, w.visual ?? w.category ?? '');
        card.imageUrl = await saveDeckAsset(profile.circleId, date, `${w.word}.jpg`, await shrinkImage(img));
      } catch (e) {
        console.warn('image failed', e);
      }
      try {
        const audio = await generateSpeech(`${w.word}. ${ladder.sentence}`);
        card.audioUrl = await saveDeckAsset(profile.circleId, date, `${w.word}.wav`, audio);
      } catch (e) {
        console.warn('tts failed', e);
      }
      out.push(card);
    }
    await saveDeck(profile.circleId, out, date);
    setCards(await resolveCards(profile.circleId, out));
    setI(0);
    setBusy(null);
  };

  const card = cards?.[i];

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onBack}>⬅️ Home</button>
        <SourceBadge source="in_cloud" />
      </header>

      {busy && <p className="cue cue-prompt">{busy}</p>}

      {!busy && cards && cards.length === 0 && (
        <div className="actions">
          <button className="primary big" onClick={build}>✨ Make today’s practice</button>
        </div>
      )}

      {!busy && card && (
        <>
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
