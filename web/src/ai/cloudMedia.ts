// Cloud-only generation for the evening practice deck: Nano Banana images and Gemini TTS.
// Images are drawn from a short TEXT description, never from the user's photo.
import { getGenerativeModel, ResponseModality, type ImageConfigAspectRatio } from 'firebase/ai';
import { ai as mainAi, mediaAi as ai, rc } from '../firebase';
import { pcmToWav } from '../lib/audio';

function b64ToBytes(b64: string): Uint8Array<ArrayBuffer> {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

export const illustrationPrompt = (word: string, visual: string) =>
  `A simple, friendly, clearly recognisable illustration of a ${word}: ${visual}. ` +
  `Single object, centred, plain warm off-white background, soft colours, no text, no people.`;

export async function generateIllustration(
  word: string,
  visual: string,
  opts: { prompt?: string; aspectRatio?: ImageConfigAspectRatio } = {},
): Promise<Blob> {
  const model = getGenerativeModel(ai, {
    model: rc.str('image_model'),
    generationConfig: {
      responseModalities: [ResponseModality.TEXT, ResponseModality.IMAGE],
      ...(opts.aspectRatio ? { imageConfig: { aspectRatio: opts.aspectRatio } } : {}),
    },
  });
  const res = await model.generateContent(opts.prompt ?? illustrationPrompt(word, visual));
  const img = res.response.inlineDataParts()?.find((p) => p.inlineData.mimeType.startsWith('image/'));
  if (!img) throw new Error(`No image returned for ${word}`);
  return new Blob([b64ToBytes(img.inlineData.data)], { type: img.inlineData.mimeType });
}

/**
 * Gemini TTS. Tries the media (quota) project first, then the main project,
 * whose free tier also covers TTS, so voice keeps working after the quota ends.
 */
export async function generateSpeech(text: string): Promise<Blob> {
  try {
    return await speechFrom(ai, text);
  } catch (e) {
    if (ai === mainAi) throw e;
    console.warn('TTS on media project failed, using main project', e);
    return speechFrom(mainAi, text);
  }
}

async function speechFrom(target: typeof ai, text: string): Promise<Blob> {
  const model = getGenerativeModel(target, {
    model: rc.str('tts_model'),
    generationConfig: {
      responseModalities: [ResponseModality.AUDIO],
      speechConfig: { voiceConfig: { prebuiltVoiceConfig: { voiceName: rc.str('tts_voice') } } },
    },
  });
  const res = await model.generateContent(`Say slowly, warmly and clearly: ${text}`);
  const audio = res.response.inlineDataParts()?.[0]?.inlineData;
  if (!audio) throw new Error('No audio returned');
  const bytes = b64ToBytes(audio.data);
  if (audio.mimeType.includes('wav')) return new Blob([bytes], { type: 'audio/wav' });
  // Gemini TTS returns raw 16-bit PCM, e.g. "audio/L16;codec=pcm;rate=24000".
  const rate = Number(/rate=(\d+)/.exec(audio.mimeType)?.[1] ?? 24000);
  return pcmToWav(bytes, rate);
}
