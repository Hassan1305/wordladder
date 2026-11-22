import { useState } from 'react';
import { libraryImage, tileImage } from '../library/words';

/** Library picture for a word, or the fallback (e.g. an emoji) if there is none. */
export function WordPic({ word, fallback }: { word: string; fallback?: string }) {
  const src = libraryImage(word);
  const [ok, setOk] = useState(true);
  if (src && ok) return <img className="pic" src={src} alt="" onError={() => setOk(false)} />;
  return fallback ? <span className="pic pic-emoji" aria-hidden>{fallback}</span> : null;
}

/** Picture for a "Describe it" tile, falling back to its emoji. */
export function TilePic({ label, emoji }: { label: string; emoji: string }) {
  const [ok, setOk] = useState(true);
  return ok ? (
    <img className="tile-pic" src={tileImage(label)} alt="" onError={() => setOk(false)} />
  ) : (
    <span aria-hidden>{emoji}</span>
  );
}
