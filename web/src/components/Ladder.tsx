import { useEffect, useState } from 'react';
import type { CueKind, LadderData } from '../ai/schemas';
import { sayWord, speak } from '../lib/audio';
import { useProfile } from '../profile';
import { Icon, type IconName } from './Icon';
import { WordPic } from './Pic';

const CUE_ICON: Record<CueKind, IconName> = { use: 'hand', category: 'shapes', firstSound: 'type' };
const CUE_LABEL: Record<CueKind, string> = { use: 'What it’s for', category: 'What kind of thing', firstSound: 'First sound' };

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
      <div className="rungs" aria-hidden>
        {[0, 1, 2, 3].map((n) => (
          <span key={n} className={'rung' + (revealed || n < step ? ' on' : '')} />
        ))}
      </div>
      <p className="eyebrow">
        {revealed ? 'The word' : step === 0 ? `${cues.length} hints ready` : `Hint ${step} of ${cues.length}`}
      </p>
      <div className="ladder-cues">
        {step === 0 && !revealed && (
          <p className="cue cue-prompt">Take your time. Say it if you can. Tap Hint when you’d like a little help.</p>
        )}
        {revealed && (
          <div className="reveal">
            <div className="reveal-card">
              <div className="reveal-top">
                <WordPic word={ladder.word} />
                <button className="round" aria-label="Say the word" onClick={() => speak(ladder.word)}>
                  <Icon name="volume" />
                </button>
              </div>
              <p className="word">{ladder.word.charAt(0).toUpperCase() + ladder.word.slice(1)}</p>
            </div>
            <button className="sentence" onClick={() => speak(ladder.sentence)}>
              <Icon name="volume" /> {ladder.sentence}
            </button>
            <button className="sentence alt" onClick={() => speak(ladder.sentenceAlt)}>
              <Icon name="volume" /> {ladder.sentenceAlt}
            </button>
          </div>
        )}
        {cues.slice(0, step).map((k, n) => (
          <button
            key={k}
            className={'hint' + (!revealed && n === step - 1 ? ' newest' : '')}
            onClick={() => speak(ladder.cues[k])}
          >
            <Icon name={CUE_ICON[k]} />
            <span>
              <span className="lab">{CUE_LABEL[k]}</span>
              <span className="txt">{ladder.cues[k]}</span>
            </span>
            <span className="speak"><Icon name="volume" size={20} /></span>
          </button>
        ))}
      </div>

      <div className="actions">
        {!revealed ? (
          <>
            <div className="row">
              <button className="primary" onClick={() => finish(true)}>
                <Icon name="check" /> Got it
              </button>
              {step < cues.length ? (
                <button onClick={() => setStep(step + 1)}>
                  <Icon name="bulb" /> {step === 0 ? 'Hint' : 'Next hint'}
                </button>
              ) : (
                <button onClick={() => finish(false)}>
                  <Icon name="eye" /> Show word
                </button>
              )}
            </div>
            {onNotIt && (
              <button className="quiet" onClick={onNotIt}>
                <Icon name="undo" size={20} /> That’s not it
              </button>
            )}
          </>
        ) : (
          <button className="primary" onClick={() => onDone(result.level, result.found)}>
            <Icon name="check" /> Done
          </button>
        )}
      </div>
    </div>
  );
}
