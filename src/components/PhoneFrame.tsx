import React, {useState, useEffect} from 'react';
import {
  Wifi,
  SignalHigh,
  BatteryMedium,
  Phone,
  MessageCircle,
  Music2,
  Camera,
  SlidersHorizontal,
  Bell,
  Clock,
  Globe,
  Hand,
} from 'lucide-react';
import {
  ActivityType,
  CallState,
  IslandSettings,
  MusicTrack,
  NotificationItem,
  ResolvedGripSide,
  TimerState,
} from '../types/island';
import {WALLPAPER_URL} from '../data/mockData';
import {ResilientImage} from './ResilientImage';
import {DynamicIsland} from './DynamicIsland';
import {AdaptiveCallIsland} from './AdaptiveCallIsland';

interface PhoneFrameProps {
  settings: IslandSettings;
  resolvedGripSide: ResolvedGripSide;
  onAutoDetectGrip: (side: ResolvedGripSide) => void;
  activeActivities: ActivityType[];
  primaryActivity: ActivityType | null;
  secondaryActivity: ActivityType | null;
  expanded: boolean;
  onToggleExpand: () => void;
  onCycleActivity: () => void;
  onSelectActivity: (activity: ActivityType) => void;
  // Music
  musicActive: boolean;
  musicPlaying: boolean;
  currentTrack: MusicTrack;
  trackProgressSec: number;
  onToggleMusicPlay: () => void;
  onNextTrack: () => void;
  onPrevTrack: () => void;
  onSeekTrack: (sec: number) => void;
  // Timer
  timer: TimerState;
  onToggleTimerPause: () => void;
  onCancelTimer: () => void;
  onAddTimerMinute: () => void;
  // Call
  call: CallState;
  onToggleCallMute: () => void;
  onToggleCallSpeaker: () => void;
  onAcceptCall: () => void;
  onDeclineCall: () => void;
  onEndCall: () => void;
  // Notification
  notification: NotificationItem | null;
  onToggleReplyOpen: () => void;
  onSendQuickReply: (text: string) => void;
  onDismissNotification: () => void;
  // Feedback
  mergeFlash: boolean;
  statusBanner: string | null;
  // Quick launchers from home screen icons
  onTriggerCall: () => void;
  onTriggerMusic: () => void;
  onTriggerTimer: () => void;
  onTriggerNotification: () => void;
}

export function PhoneFrame({
  settings,
  resolvedGripSide,
  onAutoDetectGrip,
  activeActivities,
  primaryActivity,
  secondaryActivity,
  expanded,
  onToggleExpand,
  onCycleActivity,
  onSelectActivity,
  musicActive,
  musicPlaying,
  currentTrack,
  trackProgressSec,
  onToggleMusicPlay,
  onNextTrack,
  onPrevTrack,
  onSeekTrack,
  timer,
  onToggleTimerPause,
  onCancelTimer,
  onAddTimerMinute,
  call,
  onToggleCallMute,
  onToggleCallSpeaker,
  onAcceptCall,
  onDeclineCall,
  onEndCall,
  notification,
  onToggleReplyOpen,
  onSendQuickReply,
  onDismissNotification,
  mergeFlash,
  statusBanner,
  onTriggerCall,
  onTriggerMusic,
  onTriggerTimer,
  onTriggerNotification,
}: PhoneFrameProps) {
  const [clockText, setClockText] = useState('09:41');
  const [dateLabel, setDateLabel] = useState('الخميس، 31 ديسمبر');

  useEffect(() => {
    const updateClock = () => {
      const now = new Date();
      const hours = String(now.getHours()).padStart(2, '0');
      const mins = String(now.getMinutes()).padStart(2, '0');
      setClockText(`${hours}:${mins}`);
      try {
        const formatted = new Intl.DateTimeFormat('ar-EG-u-nu-latn', {
          weekday: 'long',
          day: 'numeric',
          month: 'long',
        }).format(now);
        setDateLabel(formatted);
      } catch {
        setDateLabel('الخميس، 31 ديسمبر');
      }
    };
    updateClock();
    const id = window.setInterval(updateClock, 15000);
    return () => window.clearInterval(id);
  }, []);

  // Automatically sense which side of the screen the user taps when grip mode is 'auto'
  const handleScreenPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (settings.handGripMode !== 'auto') return;
    const rect = e.currentTarget.getBoundingClientRect();
    const relX = e.clientX - rect.left;
    onAutoDetectGrip(relX >= rect.width / 2 ? 'right' : 'left');
  };

  // Status bar layout shifts slightly to avoid colliding with left/right punch-hole Dynamic Island
  const statusLeftVisible = settings.capsulePosition !== 'left';
  const statusRightVisible = settings.capsulePosition !== 'right';

  return (
    <div className="relative mx-auto w-[362px] max-w-full select-none" dir="ltr">
      {/* Hardware Side Buttons */}
      <div
        aria-hidden="true"
        className="absolute -right-[3px] top-[148px] h-[54px] w-[3px] rounded-r-sm bg-gradient-to-b from-slate-500 via-slate-700 to-slate-500"
      />
      <div
        aria-hidden="true"
        className="absolute -right-[3px] top-[224px] h-[88px] w-[3px] rounded-r-sm bg-gradient-to-b from-slate-500 via-slate-700 to-slate-500"
      />
      <div
        aria-hidden="true"
        className="absolute -left-[3px] top-[185px] h-[44px] w-[3px] rounded-l-sm bg-gradient-to-b from-slate-600 via-slate-800 to-slate-600"
      />

      {/* Ambient Back Glow behind phone (subtle, reacts when edgeGlowEnabled) */}
      {settings.edgeGlowEnabled && primaryActivity && (
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -inset-6 rounded-[64px] opacity-35 blur-3xl transition-colors duration-700"
          style={{
            background:
              primaryActivity === 'call'
                ? 'radial-gradient(circle at 50% 18%, rgba(16,185,129,0.5), transparent 62%)'
                : primaryActivity === 'music'
                  ? 'radial-gradient(circle at 50% 18%, rgba(245,158,11,0.4), transparent 62%)'
                  : primaryActivity === 'timer'
                    ? 'radial-gradient(circle at 50% 18%, rgba(56,189,248,0.42), transparent 62%)'
                    : 'radial-gradient(circle at 50% 18%, rgba(34,197,94,0.42), transparent 62%)',
          }}
        />
      )}

      {/* Outer Titanium Bezel */}
      <div className="relative rounded-[52px] bg-gradient-to-b from-[#2A303C] via-[#131720] to-[#232833] p-[10px] shadow-[0_32px_90px_rgba(0,0,0,0.85),inset_0_1px_1px_rgba(255,255,255,0.22)]">
        {/* Inner OLED Screen */}
        <div
          onPointerDown={handleScreenPointerDown}
          className="relative h-[726px] w-full overflow-hidden rounded-[42px] bg-[#06080E] ring-1 ring-white/10"
        >
          {/* Wallpaper Background */}
          <ResilientImage
            src={WALLPAPER_URL}
            alt="خلفية هاتف أندرويد داكنة"
            fallbackType="wallpaper"
            className="absolute inset-0 h-full w-full object-cover scale-[1.01]"
          />

          {/* Subtle scrim for crisp icon & typography legibility */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 bg-gradient-to-b from-black/45 via-transparent to-black/65"
          />

          {/* Subtle Screen Edge Glow around the bezel frame when active */}
          {settings.edgeGlowEnabled &&
            (primaryActivity !== null || call.phase === 'incoming') && (
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0 rounded-[42px] transition-opacity duration-500"
                style={{
                  boxShadow:
                    call.phase === 'incoming' || primaryActivity === 'call'
                      ? 'inset 0 0 26px rgba(16,185,129,0.22)'
                      : primaryActivity === 'music' && musicPlaying
                        ? 'inset 0 0 24px rgba(245,158,11,0.16)'
                        : primaryActivity === 'timer' && !timer.paused
                          ? 'inset 0 0 24px rgba(56,189,248,0.18)'
                          : primaryActivity === 'notification'
                            ? 'inset 0 0 24px rgba(34,197,94,0.18)'
                            : 'none',
                }}
              />
            )}

          {/* ANDROID STATUS BAR */}
          <div className="pointer-events-none relative z-20 flex h-[54px] items-start justify-between px-6 pt-[17px] text-white/90">
            <span
              className={`font-mono text-[13px] font-semibold tracking-tight tabular-nums transition-opacity duration-300 ${
                statusLeftVisible && !expanded ? 'opacity-100' : 'opacity-0'
              }`}
            >
              {clockText}
            </span>
            <div
              className={`flex items-center gap-1.5 transition-opacity duration-300 ${
                statusRightVisible && !expanded ? 'opacity-100' : 'opacity-0'
              }`}
            >
              <SignalHigh className="w-3.5 h-3.5" />
              <Wifi className="w-3.5 h-3.5" />
              <BatteryMedium className="w-4 h-4" />
            </div>
          </div>

          {/* FLAGSHIP DYNAMIC ISLAND */}
          <DynamicIsland
            settings={settings}
            activeActivities={activeActivities}
            primaryActivity={primaryActivity}
            secondaryActivity={secondaryActivity}
            expanded={expanded}
            onToggleExpand={onToggleExpand}
            onCycleActivity={onCycleActivity}
            onSelectActivity={onSelectActivity}
            musicActive={musicActive}
            musicPlaying={musicPlaying}
            currentTrack={currentTrack}
            trackProgressSec={trackProgressSec}
            onToggleMusicPlay={onToggleMusicPlay}
            onNextTrack={onNextTrack}
            onPrevTrack={onPrevTrack}
            onSeekTrack={onSeekTrack}
            timer={timer}
            onToggleTimerPause={onToggleTimerPause}
            onCancelTimer={onCancelTimer}
            onAddTimerMinute={onAddTimerMinute}
            call={call}
            onToggleCallMute={onToggleCallMute}
            onToggleCallSpeaker={onToggleCallSpeaker}
            onAcceptCall={onAcceptCall}
            onEndCall={onEndCall}
            notification={notification}
            onToggleReplyOpen={onToggleReplyOpen}
            onSendQuickReply={onSendQuickReply}
            onDismissNotification={onDismissNotification}
            mergeFlash={mergeFlash}
          />

          {/* HOME SCREEN CLOCK & CLEAN WIDGET CONTENT */}
          <div
            dir="rtl"
            className="relative z-10 flex h-[calc(100%-54px)] flex-col justify-between px-5 pt-28 pb-4"
          >
            {/* Minimal Lock/Home Clock Widget */}
            <div className="text-center">
              <p className="font-mono text-[62px] font-medium leading-none tracking-tight text-white/95 tabular-nums drop-shadow-[0_6px_24px_rgba(0,0,0,0.45)]">
                {clockText}
              </p>
              <p className="mt-2 text-sm text-slate-300/90 drop-shadow">
                {dateLabel}
              </p>

              {/* Brief transient feedback toast when call declined / merged */}
              {statusBanner && (
                <div className="mt-5 inline-flex items-center gap-1.5 rounded-full bg-black/55 px-3.5 py-1.5 text-xs text-slate-100 backdrop-blur-md border border-white/10 animate-content-in">
                  <span>{statusBanner}</span>
                </div>
              )}

              {/* Subtle grip sense hint when auto mode is active */}
              {settings.handGripMode === 'auto' && call.phase === 'idle' && (
                <div className="mt-6 inline-flex items-center gap-1.5 rounded-full bg-white/[0.06] px-3 py-1 text-[11px] text-slate-300 backdrop-blur-md">
                  <Hand className="w-3 h-3 text-emerald-400" />
                  <span>
                    اللمسة الأخيرة: {resolvedGripSide === 'right' ? 'يمين الشاشة' : 'يسار الشاشة'}
                  </span>
                </div>
              )}
            </div>

            {/* Interactive Android Home Screen App Shortcuts (2 clean rows, direct triggers) */}
            <div className="space-y-5 mb-2">
              <div className="grid grid-cols-4 gap-3 text-center">
                <HomeIconButton
                  label="الموسيقى"
                  icon={<Music2 className="w-5 h-5 text-amber-300" />}
                  bgClass="bg-amber-500/20 border-amber-400/25"
                  active={musicActive}
                  onClick={onTriggerMusic}
                />
                <HomeIconButton
                  label="المؤقت"
                  icon={<Clock className="w-5 h-5 text-sky-300" />}
                  bgClass="bg-sky-500/20 border-sky-400/25"
                  active={timer.active}
                  onClick={onTriggerTimer}
                />
                <HomeIconButton
                  label="تنبيه"
                  icon={<Bell className="w-5 h-5 text-emerald-300" />}
                  bgClass="bg-emerald-500/20 border-emerald-400/25"
                  active={Boolean(notification)}
                  onClick={onTriggerNotification}
                />
                <HomeIconButton
                  label="الإعدادات"
                  icon={<SlidersHorizontal className="w-5 h-5 text-slate-200" />}
                  bgClass="bg-white/10 border-white/15"
                  onClick={() => {
                    const el = document.getElementById('settings-panel');
                    el?.scrollIntoView({behavior: 'smooth', block: 'start'});
                  }}
                />
              </div>

              {/* Translucent Bottom Dock */}
              <div className="flex items-center justify-around rounded-[26px] border border-white/10 bg-black/40 px-3 py-2.5 backdrop-blur-xl">
                <button
                  type="button"
                  onClick={onTriggerCall}
                  aria-label="محاكاة مكالمة"
                  className="flex h-12 w-12 items-center justify-center rounded-[15px] bg-emerald-500/25 border border-emerald-400/30 text-emerald-300 hover:bg-emerald-500/35 active:scale-95 transition-all cursor-pointer"
                >
                  <Phone className="w-5 h-5" />
                </button>
                <button
                  type="button"
                  onClick={onTriggerNotification}
                  aria-label="رسالة واتساب تجريبية"
                  className="flex h-12 w-12 items-center justify-center rounded-[15px] bg-white/10 border border-white/15 text-emerald-300 hover:bg-white/18 active:scale-95 transition-all cursor-pointer"
                >
                  <MessageCircle className="w-5 h-5" />
                </button>
                <button
                  type="button"
                  onClick={onTriggerMusic}
                  aria-label="تشغيل الموسيقى"
                  className="flex h-12 w-12 items-center justify-center rounded-[15px] bg-white/10 border border-white/15 text-amber-300 hover:bg-white/18 active:scale-95 transition-all cursor-pointer"
                >
                  <Globe className="w-5 h-5 text-sky-300" />
                </button>
                <button
                  type="button"
                  onClick={onToggleExpand}
                  aria-label="توسيع الجزيرة"
                  className="flex h-12 w-12 items-center justify-center rounded-[15px] bg-white/10 border border-white/15 text-slate-200 hover:bg-white/18 active:scale-95 transition-all cursor-pointer"
                >
                  <Camera className="w-5 h-5" />
                </button>
              </div>
            </div>
          </div>

          {/* EXCLUSIVE HARMONYOS ADAPTIVE SECONDARY CALL ISLAND */}
          <AdaptiveCallIsland
            call={call}
            settings={settings}
            resolvedGripSide={resolvedGripSide}
            onAccept={onAcceptCall}
            onDecline={onDeclineCall}
          />

          {/* Android Gesture Navigation Indicator */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute bottom-2 left-1/2 z-30 h-[4px] w-[112px] -translate-x-1/2 rounded-full bg-white/55"
          />

          {/* Subtle Diagonal Glass Reflection */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 bg-gradient-to-tr from-transparent via-white/[0.015] to-white/[0.04]"
          />
        </div>
      </div>
    </div>
  );
}

interface HomeIconButtonProps {
  label: string;
  icon: React.ReactNode;
  bgClass: string;
  active?: boolean;
  onClick: () => void;
}

function HomeIconButton({label, icon, bgClass, active, onClick}: HomeIconButtonProps) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="group flex flex-col items-center gap-1.5 cursor-pointer"
    >
      <div
        className={`relative flex h-[54px] w-[54px] items-center justify-center rounded-[16px] border backdrop-blur-md transition-transform group-hover:scale-105 group-active:scale-95 ${bgClass} ${
          active ? 'ring-1 ring-white/45' : ''
        }`}
      >
        {icon}
      </div>
      <span className="text-[11px] text-slate-200/90 drop-shadow-sm whitespace-nowrap">
        {label}
      </span>
    </button>
  );
}
