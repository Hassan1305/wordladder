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
