import { Icon } from '../components/Icon';
import { useEffect, useState } from 'react';
import type { LadderData } from '../ai/schemas';
import { templateLadder } from '../ai/validate';
import { Ladder } from '../components/Ladder';
import { TilePic } from '../components/Pic';
import { SourceBadge } from '../components/SourceBadge';
import { logMoment } from '../data/store';
import { libraryImage, libraryLadder, wordsFor } from '../library/words';
import { hasRoom, itemLadder, subscribeItems, type MyItem } from '../data/myWords';
import { useProfile } from '../profile';

// Tiles show bundled pictures (public/library/tile-*.jpg), falling back to emoji.
const ROOMS = [
  ['kitchen', '🍳', 'Kitchen'],
  ['bathroom', '🛁', 'Bathroom'],
  ['bedroom', '🛏️', 'Bedroom'],
  ['living room', '🛋️', 'Living room'],
  ['outside', '🌳', 'Outside'],
];
const KINDS = [
  ['food', '🍎', 'Food or drink'],
  ['tool', '🔧', 'Tool'],
  ['clothing', '👕', 'Clothes'],
  ['thing', '💡', 'Other thing'],
  ['person', '🧑', 'Person'],
  ['place', '📍', 'Place'],
];

type Phase =
  | { k: 'room' }
  | { k: 'kind'; room: string }
  | { k: 'pick'; room: string; kind: string }
  | { k: 'ladder'; ladder: LadderData; room: string; kind: string; pic?: string; family?: boolean }
  | { k: 'saved'; word: string; found: boolean };

/**
 * Where is it, what kind of thing, then pick its picture. Pictures only, never the
 * words: the person knows the thing, it is the name that won't come. Every picture is
 * a library word with hand-written hints, so this needs no AI and works offline.
 */
export function Describe({ onBack, onCamera }: { onBack: () => void; onCamera?: () => void }) {
  const { profile } = useProfile();
  const [phase, setPhase] = useState<Phase>({ k: 'room' });
  // The family's own photos ("My words") come first in the picture grid.
  const [mine, setMine] = useState<MyItem[]>([]);
  useEffect(() => {
    if (!profile) return;
    return subscribeItems(profile.circleId, setMine);
  }, [profile]);

  const pick = (word: string, room: string, kind: string) =>
    setPhase({ k: 'ladder', ladder: libraryLadder(word) ?? templateLadder(word), room, kind, pic: libraryImage(word) });
  const pickMine = (i: MyItem, room: string, kind: string) =>
    setPhase({ k: 'ladder', ladder: itemLadder(i, profile?.circleId), room, kind, pic: i.photo, family: true });

  const done = (level: number, found: boolean) => {
    if (phase.k !== 'ladder' || !profile) return;
    void logMoment(profile.circleId, {
      word: phase.ladder.word,
      category: phase.kind,
      cueLevelReached: level,
      found,
      source: 'describe',
      inferenceSource: 'template',
      platform: 'web',
    });
    setPhase({ k: 'saved', word: phase.ladder.word, found });
  };

  const back = () => {
    if (phase.k === 'kind') setPhase({ k: 'room' });
    else if (phase.k === 'pick') setPhase({ k: 'kind', room: phase.room });
    else if (phase.k === 'ladder') setPhase({ k: 'pick', room: phase.room, kind: phase.kind });
    else onBack();
  };

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={back}><Icon name="back" size={22} /> Back</button>
        {phase.k === 'ladder' && <SourceBadge source={phase.family ? 'family' : 'template'} />}
      </header>

      {phase.k === 'room' && (
        <>
          <p className="cue">Where is it?</p>
          <div className="tiles">
            {ROOMS.map(([r, icon, label]) => (
              <button key={r} className="tile" onClick={() => setPhase({ k: 'kind', room: r })}>
                <TilePic label={r} emoji={icon} />
                {label}
              </button>
            ))}
          </div>
        </>
      )}

      {phase.k === 'kind' && (
        <>
          <p className="cue">What kind of thing?</p>
          <div className="tiles">
            {KINDS.map(([kind, icon, label]) => (
              <button key={kind} className="tile" onClick={() => setPhase({ k: 'pick', room: phase.room, kind })}>
                <TilePic label={kind} emoji={icon} />
                {label}
              </button>
            ))}
          </div>
        </>
      )}

      {phase.k === 'pick' && (
        <>
          <p className="cue">Which one is it?</p>
          <p className="muted">Tap its picture. The hints come next.</p>
          <div className="pic-grid">
            {mine
              .filter((i) => i.kind === phase.kind && (!hasRoom(i.kind) || !i.room || i.room === phase.room))
              .map((i, n) => (
                <button key={i.id} aria-label={`Your picture ${n + 1}`} onClick={() => pickMine(i, phase.room, phase.kind)}>
                  <img src={i.photo} alt="" />
                </button>
              ))}
            {wordsFor(phase.room, phase.kind).map((w, i) => (
              <button key={w} aria-label={`Picture ${i + 1}`} onClick={() => pick(w, phase.room, phase.kind)}>
                <img src={libraryImage(w)} alt="" />
              </button>
            ))}
          </div>
          <div className="actions">
            {onCamera && <button onClick={onCamera}><Icon name="camera" size={22} /> Take a photo instead</button>}
            <button className="quiet" onClick={() => setPhase({ k: 'room' })}><Icon name="undo" size={20} /> Start again</button>
          </div>
        </>
      )}

      {phase.k === 'ladder' && (
        <>
          {phase.pic && <img className="chosen-pic" src={phase.pic} alt="" />}
          <Ladder
            key={phase.ladder.word}
            ladder={phase.ladder}
            cueOrder={profile?.prefs.cueOrder ?? ['use', 'category', 'firstSound']}
            skipHints={profile?.prefs.skipHints}
            onDone={done}
            onNotIt={() => setPhase({ k: 'pick', room: phase.room, kind: phase.kind })}
          />
        </>
      )}

      {phase.k === 'saved' && (
        <>
          <p className="word">{phase.word}</p>
          <p className="cue">{phase.found ? 'You found it.' : 'Saved for tonight’s practice.'}</p>
          <div className="actions">
            <button className="primary" onClick={() => setPhase({ k: 'room' })}><Icon name="puzzle" size={22} /> Another word</button>
            <button onClick={onBack}><Icon name="home" size={22} /> Home</button>
          </div>
        </>
      )}
    </section>
  );
}
