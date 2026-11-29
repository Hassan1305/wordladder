import { Icon } from '../components/Icon';
import { useCallback, useEffect, useRef, useState } from 'react';
import { buildLadder, identifyObject, InferenceMode, type Mode } from '../ai/hybrid';
import type { IdentifyResult, LadderData } from '../ai/schemas';
import { Ladder } from '../components/Ladder';
import { SourceBadge } from '../components/SourceBadge';
import { logMoment } from '../data/store';
import { rc } from '../firebase';
import { useProfile } from '../profile';
import { shrinkImage } from '../lib/image';
import { libraryLadder } from '../library/words';

type Phase =
  | { k: 'camera' }
  | { k: 'thinking' }
  | { k: 'ladder'; ladder: LadderData; source: string; id: IdentifyResult; idx: number }
  | { k: 'askCloud'; reason: string; cloudTried?: boolean; hasPhoto?: boolean }
  | { k: 'saved'; word: string; found: boolean };

/**
 * Point the webcam at the thing, get a cue ladder. The photo is processed
 * on-device and never saved or uploaded unless the user explicitly asks the cloud.
 */
export function Stuck({ onBack, onDescribe }: { onBack: () => void; onDescribe: () => void }) {
  const { profile } = useProfile();
  const video = useRef<HTMLVideoElement | null>(null);
  const stream = useRef<MediaStream | null>(null);
  const photo = useRef<Blob | null>(null);
  const [photoUrl, setPhotoUrl] = useState<string | null>(null);
  const [phase, setPhase] = useState<Phase>({ k: 'camera' });
  const [camOk, setCamOk] = useState<boolean | null>(() => ('mediaDevices' in navigator ? null : false));

  useEffect(() => {
    let stopped = false;
    if (!('mediaDevices' in navigator)) return;
    navigator.mediaDevices
      .getUserMedia({ video: { facingMode: 'environment' } })
      .then((s) => {
        if (stopped) return s.getTracks().forEach((t) => t.stop());
        stream.current = s;
        if (video.current) video.current.srcObject = s;
        setCamOk(true);
      })
      .catch(() => setCamOk(false));
    return () => {
      stopped = true;
      stream.current?.getTracks().forEach((t) => t.stop());
      stream.current = null;
    };
  }, []);

  // The viewfinder unmounts while thinking; reattach the live stream when it comes back.
  const videoRef = useCallback((el: HTMLVideoElement | null) => {
    video.current = el;
    if (el && stream.current && el.srcObject !== stream.current) el.srcObject = stream.current;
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
      // Straight to hints for the best guess. Never list the words: that would give the answer away.
      // "television" and "tv" are the same word: drop repeats so "That's not it" always moves on.
      const { data: raw } = await identifyObject(photo.current, mode);
      const seen = new Set<string>();
      const candidates = raw.candidates.filter((c) => {
        const key = libraryLadder(c.word)?.word ?? c.word.trim().toLowerCase();
        if (seen.has(key)) return false;
        seen.add(key);
        return true;
      });
      await startLadder({ ...raw, candidates }, 0);
    } catch (e) {
      console.warn(e);
      const reason =
        mode === InferenceMode.ONLY_IN_CLOUD
          ? navigator.onLine
            ? 'The cloud couldn’t read that photo either.'
            : 'You’re offline, so the cloud can’t help right now.'
          : 'I couldn’t read that photo on this device.';
      setPhase({ k: 'askCloud', reason, cloudTried: mode === InferenceMode.ONLY_IN_CLOUD, hasPhoto: true });
    }
  };

  const showPhoto = () => {
    setPhotoUrl((old) => {
      if (old) URL.revokeObjectURL(old);
      return photo.current ? URL.createObjectURL(photo.current) : null;
    });
  };

  const capture = async () => {
    const v = video.current;
    if (!v || !v.videoWidth) return; // camera still starting
    const c = document.createElement('canvas');
    const scale = Math.min(1, 768 / Math.max(v.videoWidth, v.videoHeight));
    c.width = v.videoWidth * scale;
    c.height = v.videoHeight * scale;
    c.getContext('2d')!.drawImage(v, 0, 0, c.width, c.height);
    photo.current = await new Promise<Blob | null>((r) => c.toBlob(r, 'image/jpeg', 0.85));
    showPhoto();
    // Photo stays on device unless the user opted in to cloud fallback.
    void identify(profile?.prefs.cloudPhotoOptIn ? InferenceMode.PREFER_ON_DEVICE : InferenceMode.ONLY_ON_DEVICE);
  };

  const onFile = async (f?: File) => {
    if (!f) return;
    // Phone photos are several MB; a smaller image is faster on-device and in the cloud.
    photo.current = await shrinkImage(f, 768, 0.85).catch(() => f);
    showPhoto();
    void identify(profile?.prefs.cloudPhotoOptIn ? InferenceMode.PREFER_ON_DEVICE : InferenceMode.ONLY_ON_DEVICE);
  };

  const notIt = () => {
    if (phase.k !== 'ladder') return;
    // Quietly try the next guess, still without showing any word.
    const next = phase.idx + 1;
    if (next >= phase.id.candidates.length) {
      setPhase({ k: 'askCloud', reason: "Let's try another way.", cloudTried: true, hasPhoto: true });
    } else {
      void startLadder(phase.id, next);
    }
  };

  const done = (level: number, found: boolean) => {
    if (phase.k !== 'ladder' || !profile) return;
    // Not awaited: saved to the local cache at once, synced when online.
    void logMoment(profile.circleId, {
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
        <button className="quiet" onClick={onBack}><Icon name="back" size={22} /> Home</button>
        {phase.k === 'ladder' && <SourceBadge source={phase.source} />}
      </header>

      {phase.k === 'camera' && (
        <>
          {camOk === false ? (
            <p className="cue cue-prompt">The camera isn’t available here. Pick a photo of the thing instead.</p>
          ) : (
            <video ref={videoRef} className="viewfinder" autoPlay playsInline muted />
          )}
          <div className="actions">
            {camOk !== false && (
              <button className="primary big" onClick={capture}><Icon name="camera" size={22} /> What is this?</button>
            )}
            <label className={camOk === false ? 'button primary big' : 'button'}>
              <Icon name="photos" size={22} /> Pick a photo
              <input type="file" accept="image/*" capture="environment" hidden onChange={(e) => void onFile(e.target.files?.[0])} />
            </label>
          </div>
        </>
      )}

      {phase.k === 'thinking' && <p className="cue cue-prompt thinking">Thinking…</p>}

      {photoUrl && phase.k !== 'camera' && phase.k !== 'saved' && (
        <img className="photo-thumb" src={photoUrl} alt="Your photo" />
      )}

      {phase.k === 'ladder' && (
        <Ladder
          key={phase.ladder.word}
          ladder={phase.ladder}
          cueOrder={profile?.prefs.cueOrder ?? ['use', 'category', 'firstSound']}
          onDone={done}
          onNotIt={notIt}
          skipHints={profile?.prefs.skipHints}
        />
      )}

      {phase.k === 'askCloud' && (
        <>
          <p className="cue">{phase.reason}</p>
          <div className="actions">
            <button className="primary" onClick={onDescribe}><Icon name="puzzle" size={22} /> Describe it</button>
            {rc.bool('cloud_photo_fallback') && !phase.cloudTried && phase.hasPhoto && (
              <button onClick={() => identify(InferenceMode.ONLY_IN_CLOUD)}>
                <Icon name="cloud" size={22} /> Ask the cloud
                <small>This photo will be sent to Google to identify it.</small>
              </button>
            )}
            <button className="quiet" onClick={() => setPhase({ k: 'camera' })}><Icon name="camera" size={22} /> Try again</button>
          </div>
        </>
      )}

      {phase.k === 'saved' && (
        <>
          <p className="word">{phase.word}</p>
          <p className="cue">{phase.found ? 'You found it.' : 'Saved for tonight’s practice.'}</p>
          <div className="actions">
            <button className="primary" onClick={() => setPhase({ k: 'camera' })}><Icon name="camera" size={22} /> Another word</button>
            <button onClick={onBack}><Icon name="home" size={22} /> Home</button>
          </div>
        </>
      )}
    </section>
  );
}
