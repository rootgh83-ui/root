import {CallerProfile, MusicTrack, NotificationItem} from '../types/island';

export const WALLPAPER_URL = '/src/assets/images/android_wallpaper_dark_1798726671522.jpg';

export const MUSIC_TRACKS: MusicTrack[] = [
  {
    id: 'track-1',
    title: 'نسيم الغسق',
    artist: 'ليالي الشرق',
    album: 'أصداء الرمال',
    coverUrl: '/src/assets/images/album_cover_oud_1798726671795.jpg',
    durationSec: 234,
    accentColor: '#F59E0B',
  },
  {
    id: 'track-2',
    title: 'أضواء الميناء',
    artist: 'سكون الليل',
    album: 'أمواج هادئة',
    coverUrl: '/src/assets/images/album_cover_night_1798726671759.jpg',
    durationSec: 198,
    accentColor: '#38BDF8',
  },
];

export const CALLER_PROFILES: CallerProfile[] = [
  {
    id: 'caller-tariq',
    name: 'طارق المنصور',
    subtitle: 'مكالمة هاتفية · الجوال',
    phoneNumber: '+966 50 482 1930',
    avatarUrl: '/src/assets/images/caller_avatar_tariq_1798726672181.jpg',
  },
  {
    id: 'caller-sara',
    name: 'سارة الأحمد',
    subtitle: 'مكالمة واتساب · صوتية',
    phoneNumber: '+971 55 710 3842',
    avatarUrl: '/src/assets/images/sender_avatar_sara_1798726672622.jpg',
  },
];

export const SAMPLE_NOTIFICATIONS: Omit<NotificationItem, 'replyOpen' | 'replySentText'>[] = [
  {
    id: 'notif-1',
    app: 'واتساب',
    sender: 'سارة الأحمد',
    avatarUrl: '/src/assets/images/sender_avatar_sara_1798726672622.jpg',
    message: 'هل سنلتقي الساعة السابعة مساءً لمراجعة النموذج الجديد؟',
    timestamp: 'الآن',
    quickReplies: ['نعم بالتأكيد', 'دقائق وأرد عليك', 'نؤجلها قليلاً؟'],
  },
  {
    id: 'notif-2',
    app: 'واتساب',
    sender: 'طارق المنصور',
    avatarUrl: '/src/assets/images/caller_avatar_tariq_1798726672181.jpg',
    message: 'أرسلت لك ملفات التصميم المحدّثة، أخبرني برأيك حين تنتهي.',
    timestamp: 'الآن',
    quickReplies: ['تم الاستلام، شكراً', 'سأطلع عليها الآن', 'ممتاز جداً'],
  },
];

export function formatTimeMMSS(totalSeconds: number): string {
  const safe = Math.max(0, Math.floor(totalSeconds));
  const mins = Math.floor(safe / 60);
  const secs = safe % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}
