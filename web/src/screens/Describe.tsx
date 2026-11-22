import { useState } from 'react';
import { buildLadder, describeCandidates, type DescribeInput } from '../ai/hybrid';
import type { Candidate, LadderData } from '../ai/schemas';
import { Ladder } from '../components/Ladder';
import { TilePic, WordPic } from '../components/Pic';
import { SourceBadge } from '../components/SourceBadge';
import { logMoment } from '../data/store';
import { useProfile } from '../profile';

// Tiles show bundled pictures (public/library/tile-*.jpg), falling back to emoji.
const ROOMS = [
  ['kitchen', '🍳'],
  ['bathroom', '🛁'],
  ['bedroom', '🛏️'],
  ['living room', '🛋️'],
  ['outside', '🌳'],
];
const KINDS = [
  ['food', '🍎'],
  ['tool', '🔧'],
  ['clothing', '👕'],
  ['person', '🧑'],
  ['place', '📍'],
];

const KIND_ICON: Record<string, string> = Object.fromEntries(KINDS);

type Phase =
  | { k: 'room' }
  | { k: 'kind'; input: DescribeInput }
  | { k: 'thinking' }
  | { k: 'choose'; cands: Candidate[]; source: string; input: DescribeInput }
  | { k: 'ladder'; ladder: LadderData; source: string; category?: string }
  | { k: 'saved'; word: string; found: boolean }
  | { k: 'error' };

/** Text-only, works offline on-device: tap tiles, get candidate words, then the cue ladder. */
export function Describe({ onBack }: { onBack: () => void }) {
  const { profile } = useProfile();
  const [phase, setPhase] = useState<Phase>({ k: 'room' });

  const suggest = async (input: DescribeInput) => {
    setPhase({ k: 'thinking' });
    try {
      const { data, source } = await describeCandidates(input);
      setPhase({ k: 'choose', cands: data.candidates, source, input });
    } catch {
      setPhase({ k: 'error' });
    }
  };

  const pick = async (word: string, category?: string) => {
    setPhase({ k: 'thinking' });
    const { data, source } = await buildLadder(word);
    setPhase({ k: 'ladder', ladder: data, source, category });
  };

  const done = (level: number, found: boolean) => {
    if (phase.k !== 'ladder' || !profile) return;
    void logMoment(profile.circleId, {
      word: phase.ladder.word,
      category: phase.category,
      cueLevelReached: level,
      found,
      source: 'describe',
      inferenceSource: phase.source,
      platform: 'web',
    });
    setPhase({ k: 'saved', word: phase.ladder.word, found });
  };

  return (
    <section className="screen">
      <header className="bar">
        <button className="quiet" onClick={onBack}>⬅️ Home</button>
        {(phase.k === 'ladder' || phase.k === 'choose') && <SourceBadge source={phase.source} />}
      </header>

      {phase.k === 'room' && (
        <>
          <p className="cue">Where is it?</p>
          <div className="tiles">
            {ROOMS.map(([r, icon]) => (
              <button key={r} className="tile" onClick={() => setPhase({ k: 'kind', input: { room: r } })}>
                <TilePic label={r} emoji={icon} />
                {r}
              </button>
            ))}
          </div>
        </>
      )}

      {phase.k === 'kind' && (
        <>
          <p className="cue">What kind of thing?</p>
          <div className="tiles">
            {KINDS.map(([kind, icon]) => (
              <button key={kind} className="tile" onClick={() => suggest({ ...phase.input, kind })}>
                <TilePic label={kind} emoji={icon} />
                {kind}
              </button>
            ))}
          </div>
        </>
      )}

      {phase.k === 'thinking' && <p className="cue cue-prompt thinking">Thinking…</p>}

      {phase.k === 'choose' && (
        <>
          <p className="cue">Is it one of these?</p>
          <div className="actions">
            {phase.cands.map((c) => (
              <button key={c.word} className="choice" onClick={() => pick(c.word, phase.input.kind)}>
                <WordPic word={c.word} fallback={KIND_ICON[phase.input.kind ?? ''] ?? '🔹'} />
                {c.word}
              </button>
            ))}
            <button className="quiet" onClick={() => setPhase({ k: 'room' })}>↩️ None of these</button>
          </div>
        </>
      )}

      {phase.k === 'ladder' && (
        <Ladder
          key={phase.ladder.word}
          ladder={phase.ladder}
          cueOrder={profile?.prefs.cueOrder ?? ['use', 'category', 'firstSound']}
          onDone={done}
        />
      )}

      {phase.k === 'saved' && (
        <>
          <p className="word">{phase.word}</p>
          <p className="cue">{phase.found ? 'You found it. 🎉' : 'Saved for tonight’s practice.'}</p>
          <div className="actions">
            <button className="primary" onClick={() => setPhase({ k: 'room' })}>🧩 Another word</button>
            <button onClick={onBack}>🏠 Home</button>
          </div>
        </>
      )}

      {phase.k === 'error' && (
        <>
          <p className="cue">That didn’t work this time.</p>
          <div className="actions">
            <button className="primary" onClick={() => setPhase({ k: 'room' })}>↩️ Try again</button>
          </div>
        </>
      )}
    </section>
  );
}
