// Cloud-only generation for the evening practice deck: Nano Banana images and Gemini TTS.
// Images are drawn from a short TEXT description, never from the user's photo.
import { getGenerativeModel, ResponseModality } from 'firebase/ai';
import { mediaAi as ai, rc } from '../firebase';
import { pcmToWav } from '../lib/audio';

function b64ToBytes(b64: string): Uint8Array<ArrayBuffer> {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

export async function generateIllustration(word: string, visual: string): Promise<Blob> {
  const model = getGenerativeModel(ai, {
    model: rc.str('image_model'),
    generationConfig: { responseModalities: [ResponseModality.TEXT, ResponseModality.IMAGE] },
  });
  const res = await model.generateContent(
    `A simple, friendly, clearly recognisable illustration of a ${word}: ${visual}. ` +
      `Single object, centred, plain light background, soft colours, no text, no people.`,
  );
  const img = res.response.inlineDataParts()?.find((p) => p.inlineData.mimeType.startsWith('image/'));
  if (!img) throw new Error(`No image returned for ${word}`);
  return new Blob([b64ToBytes(img.inlineData.data)], { type: img.inlineData.mimeType });
}

export async function generateSpeech(text: string): Promise<Blob> {
  const model = getGenerativeModel(ai, {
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
