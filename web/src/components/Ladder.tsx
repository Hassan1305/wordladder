import { useEffect, useState } from 'react';
import type { CueKind, LadderData, LadderStep } from '../ai/schemas';
import { markHintShown } from '../lib/hints';
import { sayWord, speak } from '../lib/audio';
import { useProfile } from '../profile';
import { Icon, type IconName } from './Icon';
import { WordPic } from './Pic';

const CUE_ICON: Record<CueKind | 'hint', IconName> = { use: 'hand', category: 'shapes', firstSound: 'type', hint: 'bulb' };
const CUE_LABEL: Record<CueKind | 'hint', string> = {
  hint: 'Hint', use: 'What it’s for', category: 'What kind of thing', firstSound: 'First sound' };

interface Props {
  ladder: LadderData;
  cueOrder: CueKind[];
  /** level: 0..3 = found after that many hints, 4 = word revealed. */
  onDone: (level: number, found: boolean) => void;
  onNotIt?: () => void;
  /** Open already revealed (recorded as shown). Not for practice, which is about retrieval. */
  skipHints?: boolean;
}

/**
 * One hint per tap, least help first. The word is shown last.
 * No timers, no scores, no red error states.
 */
export function Ladder({ ladder, cueOrder, onDone, onNotIt, skipHints }: Props) {
  const [step, setStep] = useState(0); // number of cues shown
  const [result, setResult] = useState<{ level: number; found: boolean } | null>(() =>
    skipHints ? { level: 4, found: false } : null,
  );
  // Family items bring their own rotated steps; everything else follows the cue order.
  const cues: LadderStep[] =
    ladder.steps ?? cueOrder.filter((k) => ladder.cues[k]).map((k) => ({ kind: k, text: ladder.cues[k] }));
  const revealed = result !== null;
  const [skipped] = useState(!!skipHints);
  const aloud = useProfile().profile?.prefs.speakHints ?? true;

  useEffect(() => {
    if (aloud && step > 0 && !revealed) speak(cues[step - 1].text);
  }, [step]); // eslint-disable-line react-hooks/exhaustive-deps

  // Remember which family hint was shown (when reached, not when picked), for rotation.
  useEffect(() => {
    const s = cues[step - 1];
    if (step > 0 && s?.hint && ladder.rotation) markHintShown(ladder.rotation.circleId, ladder.rotation.itemId, s.hint);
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
        {cues.map((_, n) => (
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
        {cues.slice(0, step).map((c, n) => (
          <button
            key={n}
            className={'hint' + (!revealed && n === step - 1 ? ' newest' : '')}
            onClick={() => speak(c.text)}
          >
            <Icon name={CUE_ICON[c.kind]} />
            <span>
              <span className="lab">{CUE_LABEL[c.kind]}</span>
              <span className="txt">{c.text}</span>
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
            <div className="row quiet-row">
              {step < cues.length && (
                <button className="quiet" onClick={() => finish(false)}>
                  <Icon name="eye" size={20} /> Show me the word
                </button>
              )}
              {onNotIt && (
                <button className="quiet" onClick={onNotIt}>
                  <Icon name="undo" size={20} /> That’s not it
                </button>
              )}
            </div>
          </>
        ) : (
          <>
            <button className="primary" onClick={() => onDone(result.level, result.found)}>
              <Icon name="check" /> Done
            </button>
            {/* Opened already revealed (skip hints): the guess may be wrong, so it can still be undone. */}
            {skipped && onNotIt && (
              <div className="row quiet-row">
                <button className="quiet" onClick={onNotIt}>
                  <Icon name="undo" size={20} /> That’s not it
                </button>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );
}
