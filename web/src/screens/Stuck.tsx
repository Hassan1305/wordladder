import { useEffect, useRef, useState } from 'react';
import { buildLadder, identifyObject, InferenceMode, type Mode } from '../ai/hybrid';
import type { Candidate, IdentifyResult, LadderData } from '../ai/schemas';
import { Ladder } from '../components/Ladder';
import { SourceBadge } from '../components/SourceBadge';
import { logMoment } from '../data/store';
import { rc } from '../firebase';
import { useProfile } from '../profile';
import { shrinkImage } from '../lib/image';
import { WordPic } from '../components/Pic';

type Phase =
  | { k: 'camera' }
  | { k: 'thinking' }
  | { k: 'choose'; id: IdentifyResult; source: string }
  | { k: 'ladder'; ladder: LadderData; source: string; id: IdentifyResult; idx: number }
  | { k: 'askCloud'; reason: string }
  | { k: 'saved'; word: string; found: boolean };

/**
 * Point the webcam at the thing, get a cue ladder. The photo is processed
 * on-device and never saved or uploaded unless the user explicitly asks the cloud.
 */
export function Stuck({ onBack, onDescribe }: { onBack: () => void; onDescribe: () => void }) {
  const { profile } = useProfile();
  const video = useRef<HTMLVideoElement>(null);
  const photo = useRef<Blob | null>(null);
  const misses = useRef(0);
  const [phase, setPhase] = useState<Phase>({ k: 'camera' });
  const [camOk, setCamOk] = useState<boolean | null>(null);

  useEffect(() => {
    let stream: MediaStream | undefined;
    navigator.mediaDevices
      ?.getUserMedia({ video: { facingMode: 'environment' } })
      .then((s) => {
        stream = s;
        if (video.current) video.current.srcObject = s;
        setCamOk(true);
      })
      .catch(() => setCamOk(false));
    return () => stream?.getTracks().forEach((t) => t.stop());
  }, []);

  const startLadder = async (id: IdentifyResult, idx: number) => {
    setPhase({ k: 'thinking' });
    const { data, source } = await buildLadder(id.candidates[idx].word);
    setPhase({ k: 'ladder', ladder: data, source, id, idx });
  };

  const identify = async (mode: Mode) => {
    if (!photo.current) return;
    setPhase({ k: 'thinking' });
    try {
      const { data, source } = await identifyObject(photo.current, mode);
      const [top, second] = data.candidates;
      const threshold = rc.num('confidence_threshold');
      if (top.confidence >= threshold && (!second || top.confidence - second.confidence > 0.2)) {
        await startLadder(data, 0);
      } else {
        setPhase({ k: 'choose', id: data, source });
      }
    } catch (e) {
      console.warn(e);
      setPhase({ k: 'askCloud', reason: "I couldn't read that photo on this device." });
    }
  };

  const capture = async () => {
    const v = video.current;
    if (!v || !v.videoWidth) return;
    const c = document.createElement('canvas');
    const scale = Math.min(1, 768 / Math.max(v.videoWidth, v.videoHeight));
    c.width = v.videoWidth * scale;
    c.height = v.videoHeight * scale;
    c.getContext('2d')!.drawImage(v, 0, 0, c.width, c.height);
    photo.current = await new Promise<Blob | null>((r) => c.toBlob(r, 'image/jpeg', 0.85));
    misses.current = 0;
    // Photo stays on device unless the user opted in to cloud fallback.
    void identify(profile?.prefs.cloudPhotoOptIn ? InferenceMode.PREFER_ON_DEVICE : InferenceMode.ONLY_ON_DEVICE);
  };

  const onFile = async (f?: File) => {
    if (!f) return;
    // Phone photos are several MB; a smaller image is faster on-device and in the cloud.
    photo.current = await shrinkImage(f, 768, 0.85).catch(() => f);
    misses.current = 0;
    void identify(profile?.prefs.cloudPhotoOptIn ? InferenceMode.PREFER_ON_DEVICE : InferenceMode.ONLY_ON_DEVICE);
  };

  const notIt = () => {
    if (phase.k !== 'ladder') return;
    misses.current += 1;
    const next = phase.idx + 1;
    if (misses.current >= 2 || next >= phase.id.candidates.length) {
      setPhase({ k: 'askCloud', reason: "Let's try another way." });
    } else {
      void startLadder(phase.id, next);
    }
  };

  const done = async (level: number, found: boolean) => {
    if (phase.k !== 'ladder' || !profile) return;
    await logMoment(profile.circleId, {
      word: phase.ladder.word,
      visual: phase.id.visual,
      cueLevelReached: level,
      found,
      source: 'camera',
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

      {phase.k === 'camera' && (
        <>
          {camOk === false ? (
            <p className="cue cue-prompt">The camera isn’t available here. Pick a photo of the thing instead.</p>
          ) : (
            <video ref={video} className="viewfinder" autoPlay playsInline muted />
          )}
          <div className="actions">
            {camOk !== false && (
              <button className="primary big" onClick={capture}>📷 What is this?</button>
            )}
            <label className={camOk === false ? 'button primary big' : 'button'}>
              🖼️ Pick a photo
              <input type="file" accept="image/*" capture="environment" hidden onChange={(e) => void onFile(e.target.files?.[0])} />
            </label>
          </div>
        </>
      )}

      {phase.k === 'thinking' && <p className="cue cue-prompt">Thinking…</p>}

      {phase.k === 'choose' && (
        <>
          <p className="cue">Is it one of these?</p>
          <div className="actions">
            {phase.id.candidates.map((c: Candidate, i) => (
              <button key={c.word} className="choice" onClick={() => startLadder(phase.id, i)}>
                <WordPic word={c.word} />
                {c.word}
              </button>
            ))}
            <button className="quiet" onClick={onDescribe}>🧩 Describe it instead</button>
          </div>
        </>
      )}

      {phase.k === 'ladder' && (
        <Ladder
          key={phase.ladder.word}
          ladder={phase.ladder}
          cueOrder={profile?.prefs.cueOrder ?? ['use', 'category', 'firstSound']}
          onDone={done}
          onNotIt={notIt}
        />
      )}

      {phase.k === 'askCloud' && (
        <>
          <p className="cue">{phase.reason}</p>
          <div className="actions">
            <button className="primary" onClick={onDescribe}>🧩 Describe it</button>
            {rc.bool('cloud_photo_fallback') && (
              <button onClick={() => identify(InferenceMode.ONLY_IN_CLOUD)}>
                ☁️ Ask the cloud
                <small>This photo will be sent to Google to identify it.</small>
              </button>
            )}
            <button className="quiet" onClick={() => setPhase({ k: 'camera' })}>📷 Try again</button>
          </div>
        </>
      )}

      {phase.k === 'saved' && (
        <>
          <p className="word">{phase.word}</p>
          <p className="cue">{phase.found ? 'You found it.' : 'Saved for tonight’s practice.'}</p>
          <div className="actions">
            <button className="primary" onClick={() => setPhase({ k: 'camera' })}>📷 Another word</button>
            <button onClick={onBack}>🏠 Home</button>
          </div>
        </>
      )}
    </section>
  );
}
