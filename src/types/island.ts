export type ActivityType = 'music' | 'timer' | 'call' | 'notification';

export type CapsulePosition = 'right' | 'center' | 'left';

export type HandGripMode = 'right' | 'left' | 'auto';

export type ResolvedGripSide = 'right' | 'left';

export interface IslandSettings {
  capsuleWidth: number;
  capsuleHeight: number;
  capsulePosition: CapsulePosition;
  secondaryCallEnabled: boolean;
  handGripMode: HandGripMode;
  edgeGlowEnabled: boolean;
}

export interface MusicTrack {
  id: string;
  title: string;
  artist: string;
  album: string;
  coverUrl: string;
  durationSec: number;
  accentColor: string;
}

export interface CallerProfile {
  id: string;
  name: string;
  subtitle: string;
  phoneNumber: string;
  avatarUrl: string;
}

export type CallPhase = 'idle' | 'incoming' | 'merging' | 'active' | 'declined';

export interface CallState {
  phase: CallPhase;
  caller: CallerProfile;
  durationSec: number;
  muted: boolean;
  speaker: boolean;
}

export interface TimerState {
  active: boolean;
  label: string;
  totalSec: number;
  remainingSec: number;
  paused: boolean;
}

export interface NotificationItem {
  id: string;
  app: string;
  sender: string;
  avatarUrl: string;
  message: string;
  timestamp: string;
  quickReplies: string[];
  replyOpen: boolean;
  replySentText: string | null;
}

export const DEFAULT_SETTINGS: IslandSettings = {
  capsuleWidth: 132,
  capsuleHeight: 34,
  capsulePosition: 'center',
  secondaryCallEnabled: true,
  handGripMode: 'right',
  edgeGlowEnabled: true,
};
