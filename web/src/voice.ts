import { AppLanguage, VoiceGender } from './types';

const LOCALE_MAP: Record<AppLanguage, string> = {
  bn: 'bn-BD',
  en: 'en-US',
  ar: 'ar-SA'
};

export function speakText(text: string, lang: AppLanguage, gender: VoiceGender): void {
  if (!('speechSynthesis' in window) || !text.trim()) return;
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(text);
  const bcp47 = LOCALE_MAP[lang];
  utterance.lang = bcp47;

  const voices = window.speechSynthesis.getVoices();
  const langVoices = voices.filter((v) => v.lang.toLowerCase().startsWith(lang));
  const hints = gender === 'MALE' ? ['male', 'david', 'daniel', 'guy'] : ['female', 'zira', 'samantha', 'aria'];
  const preferred = langVoices.find((v) => hints.some((h) => v.name.toLowerCase().includes(h))) || langVoices[0];

  if (preferred) {
    utterance.voice = preferred;
  } else {
    utterance.pitch = gender === 'MALE' ? 0.88 : 1.12;
  }
  utterance.rate = 0.96;
  window.speechSynthesis.speak(utterance);
}

export async function requestBrowserNotificationPermission(): Promise<NotificationPermission> {
  if (!('Notification' in window)) return 'denied';
  if (Notification.permission === 'granted') return 'granted';
  return await Notification.requestPermission();
}

export function showBrowserNotification(title: string, body: string): void {
  if (!('Notification' in window) || Notification.permission !== 'granted') return;
  new Notification(title, { body, icon: '/icon-192.png' });
}
