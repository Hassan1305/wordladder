import { useEffect, useState } from 'react';
import type { CueKind, LadderData } from '../ai/schemas';
import { sayWord, speak } from '../lib/audio';
import { useProfile } from '../profile';

const CUE_ICON: Record<CueKind, string> = { use: '✋', category: '🗂️', firstSound: '🔤' };

interface Props {
  ladder: LadderData;
  cueOrder: CueKind[];
  /** level: 0..3 = found after that many hints, 4 = word revealed. */
  onDone: (level: number, found: boolean) => void;
  onNotIt?: () => void;
}

/**
 * One hint per tap, least help first. The word is shown last.
 * No timers, no scores, no red error states.
 */
export function Ladder({ ladder, cueOrder, onDone, onNotIt }: Props) {
  const [step, setStep] = useState(0); // number of cues shown
  const [result, setResult] = useState<{ level: number; found: boolean } | null>(null);
  const cues = cueOrder.filter((k) => ladder.cues[k]);
  const revealed = result !== null;
  const aloud = useProfile().profile?.prefs.speakHints ?? true;

  useEffect(() => {
    if (aloud && step > 0 && !revealed) speak(ladder.cues[cues[step - 1]]);
  }, [step]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (aloud && revealed) sayWord(ladder.word, ladder.sentence);
  }, [revealed]); // eslint-disable-line react-hooks/exhaustive-deps

  const finish = (found: boolean) => {
    const level = found ? step : 4;
    setResult({ level, found });
  };

  return (
    <div className="ladder">
      <div className="ladder-cues">
        {step === 0 && !revealed && <p className="cue cue-prompt">Take your time. Ready for a hint?</p>}
        {cues.slice(0, step).map((k) => (
          <p key={k} className="cue">
            <span aria-hidden>{CUE_ICON[k]}</span> {ladder.cues[k]}
          </p>
        ))}
        {revealed && (
          <div className="reveal">
            <p className="word">{ladder.word}</p>
            <button className="sentence" onClick={() => speak(ladder.sentence)}>
              🔊 {ladder.sentence}
            </button>
            <button className="sentence alt" onClick={() => speak(ladder.sentenceAlt)}>
              🔊 {ladder.sentenceAlt}
            </button>
          </div>
        )}
      </div>

      <div className="actions">
        {!revealed ? (
          <>
            <button className="primary" onClick={() => finish(true)}>
              <span aria-hidden>✅</span> I got it
            </button>
            {step < cues.length ? (
              <button onClick={() => setStep(step + 1)}>
                <span aria-hidden>💡</span> {step === 0 ? 'Hint' : 'Next hint'}
              </button>
            ) : (
              <button onClick={() => finish(false)}>
                <span aria-hidden>👀</span> Show the word
              </button>
            )}
            {onNotIt && (
              <button className="quiet" onClick={onNotIt}>
                <span aria-hidden>↩️</span> That's not it
              </button>
            )}
          </>
        ) : (
          <button className="primary" onClick={() => onDone(result.level, result.found)}>
            <span aria-hidden>👍</span> Done
          </button>
        )}
      </div>
    </div>
  );
}
