import { rc } from '../firebase';

/** Wrap raw little-endian 16-bit mono PCM in a WAV container. */
export function pcmToWav(pcm: Uint8Array<ArrayBuffer>, sampleRate: number): Blob {
  const header = new ArrayBuffer(44);
  const v = new DataView(header);
  const w = (o: number, s: string) => [...s].forEach((c, i) => v.setUint8(o + i, c.charCodeAt(0)));
  w(0, 'RIFF');
  v.setUint32(4, 36 + pcm.length, true);
  w(8, 'WAVE');
  w(12, 'fmt ');
  v.setUint32(16, 16, true);
  v.setUint16(20, 1, true); // PCM
  v.setUint16(22, 1, true); // mono
  v.setUint32(24, sampleRate, true);
  v.setUint32(28, sampleRate * 2, true);
  v.setUint16(32, 2, true);
  v.setUint16(34, 16, true);
  w(36, 'data');
  v.setUint32(40, pcm.length, true);
  return new Blob([header, pcm], { type: 'audio/wav' });
}

/**
 * Speak text with the OS voice for instant, offline playback.
 * Gated by Remote Config until organisers confirm OS TTS is allowed.
 */
export function speak(text: string) {
  if (!rc.bool('use_os_tts') || !('speechSynthesis' in window)) return;
  speechSynthesis.cancel();
  const u = new SpeechSynthesisUtterance(text);
  u.rate = 0.85;
  u.lang = 'en-US';
  speechSynthesis.speak(u);
}

export function playUrl(url: string) {
  void new Audio(url).play();
}

/**
 * Say a word in the bundled Gemini TTS voice (public/library/<word>.wav, generated
 * once through Firebase AI Logic), then optionally a sentence. Falls back to the
 * OS voice when there is no clip for the word.
 */
export function sayWord(word: string, then?: string) {
  const slug = word.trim().toLowerCase().replace(/[^a-z0-9]+/g, '-');
  const a = new Audio(`/library/${slug}.wav`);
  let fellBack = false;
  const fallback = () => {
    if (fellBack) return;
    fellBack = true;
    speak(then ? `${word}. ${then}` : word);
  };
  a.onerror = fallback;
  if (then) a.onended = () => speak(then);
  a.play().catch(fallback);
}
