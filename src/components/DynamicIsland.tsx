import React, {useRef, useState, useEffect} from 'react';
import {
  Phone,
  PhoneOff,
  Mic,
  MicOff,
  Volume2,
  Play,
  Pause,
  SkipBack,
  SkipForward,
  Timer,
  MessageCircle,
  Send,
  X,
  ArrowLeftRight,
  Plus,
} from 'lucide-react';
import {
  ActivityType,
  CallState,
  IslandSettings,
  MusicTrack,
  NotificationItem,
  TimerState,
} from '../types/island';
import {formatTimeMMSS} from '../data/mockData';
import {ResilientImage} from './ResilientImage';
import {Equalizer} from './Equalizer';

interface DynamicIslandProps {
  settings: IslandSettings;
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
  onEndCall: () => void;
  // Notification
  notification: NotificationItem | null;
  onToggleReplyOpen: () => void;
  onSendQuickReply: (text: string) => void;
  onDismissNotification: () => void;
  // Merge pulse visual when HarmonyOS call island flies into main capsule
  mergeFlash: boolean;
}

export function DynamicIsland({
  settings,
  activeActivities,
  primaryActivity,
  secondaryActivity,
  expanded,
  onToggleExpand,
  onCycleActivity,
  onSelectActivity,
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
  onEndCall,
  notification,
  onToggleReplyOpen,
  onSendQuickReply,
  onDismissNotification,
  mergeFlash,
}: DynamicIslandProps) {
  const [replyDraft, setReplyDraft] = useState('');
  const [pressing, setPressing] = useState(false);
  const longPressTimerRef = useRef<number | null>(null);
  const longPressTriggeredRef = useRef(false);

  useEffect(() => {
    if (!notification?.replyOpen) {
      setReplyDraft('');
    }
  }, [notification?.replyOpen, notification?.id]);

  // Alignment relative to Android screen physical coordinates (LTR positioning inside phone screen)
  const positionClass =
    settings.capsulePosition === 'left'
      ? 'left-4 translate-x-0'
      : settings.capsulePosition === 'right'
        ? 'right-4 translate-x-0'
        : 'left-1/2 -translate-x-1/2';

  // Compute glow accent matching current primary activity
  const glowColor = (() => {
    if (!settings.edgeGlowEnabled || !primaryActivity) return null;
    if (primaryActivity === 'call') return 'rgba(16, 185, 129, 0.42)';
    if (primaryActivity === 'music') {
      return musicPlaying ? 'rgba(245, 158, 11, 0.36)' : 'rgba(148, 163, 184, 0.18)';
    }
    if (primaryActivity === 'timer') {
      return timer.paused ? 'rgba(148, 163, 184, 0.2)' : 'rgba(56, 189, 248, 0.38)';
    }
    if (primaryActivity === 'notification') return 'rgba(34, 197, 94, 0.38)';
    return null;
  })();

  // Dimensions for compact & expanded states
  const hasAnyActivity = primaryActivity !== null;
  const compactWidth = hasAnyActivity
    ? Math.max(settings.capsuleWidth, 168)
    : settings.capsuleWidth;
  const compactHeight = hasAnyActivity
    ? Math.max(settings.capsuleHeight, 36)
    : settings.capsuleHeight;

  const expandedWidth = 318;
  const expandedHeight = (() => {
    if (!primaryActivity) return 96;
    if (primaryActivity === 'music') return 174;
    if (primaryActivity === 'timer') return 134;
    if (primaryActivity === 'call') return 146;
    if (primaryActivity === 'notification') {
      return notification?.replyOpen ? 212 : 162;
    }
    return 120;
  })();

  const currentWidth = expanded ? expandedWidth : compactWidth;
  const currentHeight = expanded ? expandedHeight : compactHeight;

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    // Ignore long-press initiation if clicking an inner button/input
    const target = e.target as HTMLElement;
    if (target.closest('button, input, a')) return;

    longPressTriggeredRef.current = false;
    setPressing(true);

    if (activeActivities.length > 1) {
      longPressTimerRef.current = window.setTimeout(() => {
        longPressTriggeredRef.current = true;
        setPressing(false);
        onCycleActivity();
      }, 480);
    }
  };

  const clearLongPress = () => {
    setPressing(false);
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const handleSurfaceClick = (e: React.MouseEvent<HTMLDivElement>) => {
    const target = e.target as HTMLElement;
    if (target.closest('button, input, a')) return;
    if (longPressTriggeredRef.current) {
      longPressTriggeredRef.current = false;
      return;
    }
    onToggleExpand();
  };

  // Position the secondary split bubble alongside the main capsule when collapsed & 2+ activities exist
  const showSplitBubble = !expanded && secondaryActivity !== null;
  const splitBubbleSideClass =
    settings.capsulePosition === 'left'
      ? 'right-4'
      : settings.capsulePosition === 'right'
        ? 'left-4'
        : 'left-4';

  const progressRatio =
    currentTrack.durationSec > 0
      ? Math.min(100, (trackProgressSec / currentTrack.durationSec) * 100)
      : 0;

  const timerRatio =
    timer.totalSec > 0
      ? Math.max(0, Math.min(1, timer.remainingSec / timer.totalSec))
      : 0;
  const ringRadius = 19;
  const ringCircumference = 2 * Math.PI * ringRadius;
  const ringOffset = ringCircumference * (1 - timerRatio);

  const handleReplySubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = replyDraft.trim();
    if (!trimmed) return;
    onSendQuickReply(trimmed);
    setReplyDraft('');
  };

  const renderSecondaryIcon = (activity: ActivityType) => {
    if (activity === 'call') {
      return <Phone className="w-3.5 h-3.5 text-emerald-400" />;
    }
    if (activity === 'music') {
      return (
        <Equalizer
          active={musicPlaying}
          colorClass="bg-amber-400"
          bars={3}
          heightClass="h-3"
          barWidthClass="w-[2px]"
        />
      );
    }
    if (activity === 'timer') {
      return <Timer className="w-3.5 h-3.5 text-sky-400" />;
    }
    return <MessageCircle className="w-3.5 h-3.5 text-emerald-400" />;
  };

  return (
    <div
      className="pointer-events-none absolute inset-x-0 top-[11px] z-30 flex items-start"
      dir="ltr"
    >
      {/* Secondary Split Bubble (appears when collapsed & 2+ activities are active) */}
      {showSplitBubble && secondaryActivity && (
        <button
          type="button"
          onClick={() => onSelectActivity(secondaryActivity)}
          aria-label="التبديل إلى النشاط الثانوي"
          title="اضغط للتبديل إلى هذا النشاط"
          className={`pointer-events-auto absolute ${splitBubbleSideClass} top-0 flex items-center justify-center rounded-full bg-black text-white border border-white/10 shadow-[0_8px_24px_rgba(0,0,0,0.65)] spring-island hover:scale-105 active:scale-95 cursor-pointer`}
          style={{
            width: `${Math.max(compactHeight, 34)}px`,
            height: `${Math.max(compactHeight, 34)}px`,
            boxShadow:
              settings.edgeGlowEnabled && glowColor
                ? `0 0 0 1px rgba(255,255,255,0.12), 0 6px 20px rgba(0,0,0,0.7)`
                : '0 6px 20px rgba(0,0,0,0.7)',
          }}
        >
          {renderSecondaryIcon(secondaryActivity)}
        </button>
      )}

      {/* Main Dynamic Island Capsule */}
      <div
        role="button"
        tabIndex={0}
        aria-expanded={expanded}
        aria-label={expanded ? 'الجزيرة التفاعلية موسعة' : 'الجزيرة التفاعلية'}
        onClick={handleSurfaceClick}
        onKeyDown={(e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            const target = e.target as HTMLElement;
            if (target.closest('button, input')) return;
            e.preventDefault();
            onToggleExpand();
          }
        }}
        onPointerDown={handlePointerDown}
        onPointerUp={clearLongPress}
        onPointerLeave={clearLongPress}
        onPointerCancel={clearLongPress}
        dir="rtl"
        className={`pointer-events-auto absolute top-0 ${
          expanded ? 'left-1/2 -translate-x-1/2' : positionClass
        } overflow-hidden bg-[#050507] text-white cursor-pointer select-none spring-island ${
          pressing ? 'scale-[0.96]' : mergeFlash ? 'scale-[1.06]' : 'scale-100'
        }`}
        style={{
          width: `${currentWidth}px`,
          height: `${currentHeight}px`,
          borderRadius: expanded ? '30px' : `${currentHeight / 2}px`,
          boxShadow: glowColor
            ? `0 0 0 1px ${glowColor}, 0 0 22px ${glowColor}, 0 14px 36px rgba(0,0,0,0.78)`
            : '0 0 0 1px rgba(255,255,255,0.1), 0 14px 34px rgba(0,0,0,0.72)',
        }}
      >
        {/* Subtle inner optical glow rim */}
        {settings.edgeGlowEnabled && primaryActivity && (
          <div
            className="pointer-events-none absolute inset-0 rounded-[inherit] island-rim-glow"
            style={{
              background:
                primaryActivity === 'call'
                  ? 'radial-gradient(120% 80% at 50% 0%, rgba(16,185,129,0.22), transparent 68%)'
                  : primaryActivity === 'music'
                    ? 'radial-gradient(120% 80% at 50% 0%, rgba(245,158,11,0.2), transparent 68%)'
                    : primaryActivity === 'timer'
                      ? 'radial-gradient(120% 80% at 50% 0%, rgba(56,189,248,0.2), transparent 68%)'
                      : 'radial-gradient(120% 80% at 50% 0%, rgba(34,197,94,0.22), transparent 68%)',
            }}
            aria-hidden="true"
          />
        )}

        {/* Long-press progress hairline indicator */}
        {pressing && activeActivities.length > 1 && (
          <div
            className="pointer-events-none absolute inset-x-3 bottom-0.5 h-[2px] rounded-full bg-white/60 animate-hold-bar"
            aria-hidden="true"
          />
        )}

        {/* Front camera optical lens dot (visible when compact & centered/idle) */}
        {!expanded && (
          <div
            className="pointer-events-none absolute top-1/2 -translate-y-1/2 left-1/2 -translate-x-1/2 w-[11px] h-[11px] rounded-full bg-[#0E1117] ring-1 ring-white/[0.06] opacity-80"
            style={{
              display: primaryActivity ? 'none' : 'block',
            }}
            aria-hidden="true"
          >
            <div className="w-[4px] h-[4px] rounded-full bg-[#1C2C4A] mx-auto mt-[2.5px] opacity-80" />
          </div>
        )}

        {/* COMPACT CONTENT */}
        {!expanded && primaryActivity && (
          <div className="relative z-10 flex h-full w-full items-center justify-between px-2.5 gap-2">
            {primaryActivity === 'call' && (
              <>
                <div className="flex items-center gap-1.5 min-w-0">
                  <Phone className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
                  <span className="font-mono text-[11px] font-medium text-emerald-300 tabular-nums">
                    {call.phase === 'incoming' ? 'واردة' : formatTimeMMSS(call.durationSec)}
                  </span>
                </div>
                <Equalizer
                  active={call.phase === 'active'}
                  colorClass="bg-emerald-400"
                  bars={4}
                  heightClass="h-3.5"
                />
              </>
            )}

            {primaryActivity === 'music' && (
              <>
                <div className="flex items-center gap-1.5 min-w-0">
                  <ResilientImage
                    src={currentTrack.coverUrl}
                    alt={currentTrack.title}
                    fallbackType="album"
                    className="w-[22px] h-[22px] rounded-[6px] object-cover shrink-0 ring-1 ring-white/15"
                  />
                  <span className="text-[11px] font-medium text-slate-100 truncate max-w-[78px]">
                    {currentTrack.title}
                  </span>
                </div>
                <Equalizer
                  active={musicPlaying}
                  colorClass="bg-amber-400"
                  bars={4}
                  heightClass="h-3.5"
                />
              </>
            )}

            {primaryActivity === 'timer' && (
              <>
                <div className="flex items-center gap-1.5 min-w-0">
                  <Timer
                    className={`w-3.5 h-3.5 shrink-0 ${
                      timer.paused ? 'text-slate-400' : 'text-sky-400'
                    }`}
                  />
                  <span className="text-[11px] text-slate-300 truncate">{timer.label}</span>
                </div>
                <span className="font-mono text-[11px] font-semibold text-sky-300 tabular-nums">
                  {formatTimeMMSS(timer.remainingSec)}
                </span>
              </>
            )}

            {primaryActivity === 'notification' && notification && (
              <>
                <div className="flex items-center gap-1.5 min-w-0">
                  <ResilientImage
                    src={notification.avatarUrl}
                    alt={notification.sender}
                    fallbackType="avatar"
                    initials={notification.sender.slice(0, 1)}
                    className="w-[22px] h-[22px] rounded-full object-cover shrink-0 ring-1 ring-emerald-400/50"
                  />
                  <span className="text-[11px] font-medium text-slate-100 truncate max-w-[92px]">
                    {notification.sender}
                  </span>
                </div>
                <MessageCircle className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
              </>
            )}
          </div>
        )}

        {/* EXPANDED CONTENT */}
        {expanded && (
          <div className="relative z-10 flex h-full w-full flex-col justify-between p-4 animate-content-in">
            {/* Switch activity top button when 2+ activities exist */}
            {activeActivities.length > 1 && (
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  onCycleActivity();
                }}
                aria-label="تبديل النشاط الحالي"
                className="absolute top-3 left-3 flex items-center gap-1 rounded-full bg-white/10 hover:bg-white/18 px-2.5 py-1 text-[11px] font-medium text-slate-200 transition-colors cursor-pointer"
              >
                <ArrowLeftRight className="w-3 h-3" />
                <span>تبديل</span>
              </button>
            )}

            {/* IDLE EXPANDED */}
            {!primaryActivity && (
              <div className="flex h-full flex-col items-center justify-center text-center gap-1">
                <p className="font-display text-sm font-semibold text-white">
                  الجزيرة التفاعلية جاهزة
                </p>
                <p className="text-xs text-slate-400">
                  اختر نشاطاً من أزرار المحاكاة لتجربة التفاعل
                </p>
              </div>
            )}

            {/* ACTIVE CALL EXPANDED */}
            {primaryActivity === 'call' && (
              <>
                <div className="flex items-center gap-3 pl-16">
                  <div className="relative shrink-0">
                    <ResilientImage
                      src={call.caller.avatarUrl}
                      alt={call.caller.name}
                      fallbackType="avatar"
                      initials={call.caller.name.slice(0, 1)}
                      className="w-12 h-12 rounded-full object-cover ring-2 ring-emerald-500/40"
                    />
                  </div>
                  <div className="min-w-0 flex-1">
                    <p className="font-display text-sm font-bold text-white truncate">
                      {call.caller.name}
                    </p>
                    <div className="flex items-center gap-2 text-xs text-emerald-300 mt-0.5">
                      <span>
                        {call.phase === 'incoming' ? 'مكالمة واردة' : 'مكالمة نشطة'}
                      </span>
                      <span aria-hidden="true">·</span>
                      <span className="font-mono tabular-nums">
                        {call.phase === 'incoming'
                          ? 'رنين'
                          : formatTimeMMSS(call.durationSec)}
                      </span>
                    </div>
                  </div>
                </div>

                {call.phase === 'incoming' ? (
                  <div className="flex items-center gap-2.5 pt-1">
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onAcceptCall();
                      }}
                      className="flex-1 flex items-center justify-center gap-1.5 h-10 rounded-full bg-emerald-500 hover:bg-emerald-400 text-slate-950 font-semibold text-xs transition-transform active:scale-95 cursor-pointer"
                    >
                      <Phone className="w-4 h-4" />
                      <span>رد</span>
                    </button>
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onEndCall();
                      }}
                      className="flex-1 flex items-center justify-center gap-1.5 h-10 rounded-full bg-rose-500 hover:bg-rose-400 text-white font-semibold text-xs transition-transform active:scale-95 cursor-pointer"
                    >
                      <PhoneOff className="w-4 h-4" />
                      <span>رفض</span>
                    </button>
                  </div>
                ) : (
                  <div className="flex items-center justify-between gap-2 pt-1">
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleCallMute();
                        }}
                        aria-label={call.muted ? 'إلغاء كتم الصوت' : 'كتم الصوت'}
                        className={`flex h-10 w-10 items-center justify-center rounded-full transition-colors cursor-pointer ${
                          call.muted
                            ? 'bg-white text-slate-950'
                            : 'bg-white/12 text-white hover:bg-white/20'
                        }`}
                      >
                        {call.muted ? (
                          <MicOff className="w-4 h-4" />
                        ) : (
                          <Mic className="w-4 h-4" />
                        )}
                      </button>
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleCallSpeaker();
                        }}
                        aria-label={call.speaker ? 'إيقاف مكبر الصوت' : 'مكبر الصوت'}
                        className={`flex h-10 w-10 items-center justify-center rounded-full transition-colors cursor-pointer ${
                          call.speaker
                            ? 'bg-sky-400 text-slate-950'
                            : 'bg-white/12 text-white hover:bg-white/20'
                        }`}
                      >
                        <Volume2 className="w-4 h-4" />
                      </button>
                    </div>
                    <Equalizer
                      active={!call.muted}
                      colorClass="bg-emerald-400"
                      bars={5}
                      heightClass="h-5"
                    />
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onEndCall();
                      }}
                      className="flex h-10 items-center gap-1.5 rounded-full bg-rose-500 hover:bg-rose-400 px-4 text-xs font-semibold text-white transition-transform active:scale-95 cursor-pointer"
                    >
                      <PhoneOff className="w-4 h-4" />
                      <span>إنهاء</span>
                    </button>
                  </div>
                )}
              </>
            )}

            {/* MUSIC PLAYER EXPANDED */}
            {primaryActivity === 'music' && (
              <>
                <div className="flex items-center gap-3 pl-14">
                  <ResilientImage
                    src={currentTrack.coverUrl}
                    alt={currentTrack.title}
                    fallbackType="album"
                    className="w-12 h-12 rounded-xl object-cover shrink-0 ring-1 ring-white/15"
                  />
                  <div className="min-w-0 flex-1">
                    <p className="font-display text-sm font-bold text-white truncate">
                      {currentTrack.title}
                    </p>
                    <p className="text-xs text-slate-400 truncate mt-0.5">
                      {currentTrack.artist} · {currentTrack.album}
                    </p>
                  </div>
                  <Equalizer
                    active={musicPlaying}
                    colorClass="bg-amber-400"
                    bars={4}
                    heightClass="h-5"
                  />
                </div>

                {/* Progress bar */}
                <div className="flex items-center gap-2.5 mt-1" dir="ltr">
                  <span className="font-mono text-[10px] text-slate-400 tabular-nums w-8 text-left">
                    {formatTimeMMSS(trackProgressSec)}
                  </span>
                  <div
                    className="relative flex-1 h-1.5 rounded-full bg-white/15 cursor-pointer overflow-hidden"
                    onClick={(e) => {
                      e.stopPropagation();
                      const rect = e.currentTarget.getBoundingClientRect();
                      const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
                      onSeekTrack(Math.floor(ratio * currentTrack.durationSec));
                    }}
                  >
                    <div
                      className="h-full rounded-full bg-amber-400 transition-[width] duration-200"
                      style={{width: `${progressRatio}%`}}
                    />
                  </div>
                  <span className="font-mono text-[10px] text-slate-400 tabular-nums w-8 text-right">
                    {formatTimeMMSS(currentTrack.durationSec)}
                  </span>
                </div>

                {/* Playback Controls */}
                <div className="flex items-center justify-center gap-6" dir="ltr">
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onPrevTrack();
                    }}
                    aria-label="المقطع السابق"
                    className="flex h-9 w-9 items-center justify-center rounded-full text-slate-300 hover:bg-white/10 hover:text-white transition-colors cursor-pointer"
                  >
                    <SkipBack className="w-4 h-4 fill-current" />
                  </button>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onToggleMusicPlay();
                    }}
                    aria-label={musicPlaying ? 'إيقاف مؤقت' : 'تشغيل'}
                    className="flex h-11 w-11 items-center justify-center rounded-full bg-white text-slate-950 hover:bg-slate-200 transition-transform active:scale-95 cursor-pointer"
                  >
                    {musicPlaying ? (
                      <Pause className="w-5 h-5 fill-current" />
                    ) : (
                      <Play className="w-5 h-5 fill-current ml-0.5" />
                    )}
                  </button>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onNextTrack();
                    }}
                    aria-label="المقطع التالي"
                    className="flex h-9 w-9 items-center justify-center rounded-full text-slate-300 hover:bg-white/10 hover:text-white transition-colors cursor-pointer"
                  >
                    <SkipForward className="w-4 h-4 fill-current" />
                  </button>
                </div>
              </>
            )}

            {/* TIMER EXPANDED */}
            {primaryActivity === 'timer' && (
              <div className="flex h-full flex-col justify-between">
                <div className="flex items-center justify-between gap-3 pl-14">
                  <div className="flex items-center gap-3">
                    <div className="relative w-11 h-11 flex items-center justify-center shrink-0">
                      <svg className="w-11 h-11 -rotate-90" viewBox="0 0 44 44">
                        <circle
                          cx="22"
                          cy="22"
                          r={ringRadius}
                          stroke="rgba(255,255,255,0.12)"
                          strokeWidth="3.5"
                          fill="none"
                        />
                        <circle
                          cx="22"
                          cy="22"
                          r={ringRadius}
                          stroke="#38BDF8"
                          strokeWidth="3.5"
                          fill="none"
                          strokeLinecap="round"
                          strokeDasharray={ringCircumference}
                          strokeDashoffset={ringOffset}
                          className="transition-[stroke-dashoffset] duration-300"
                        />
                      </svg>
                      <Timer className="w-4 h-4 text-sky-400 absolute" />
                    </div>
                    <div>
                      <p className="text-xs text-slate-400">{timer.label}</p>
                      <p className="font-mono text-2xl font-semibold text-white tabular-nums leading-tight">
                        {formatTimeMMSS(timer.remainingSec)}
                      </p>
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2 pt-1">
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onToggleTimerPause();
                    }}
                    className={`flex-1 flex items-center justify-center gap-1.5 h-9 rounded-full text-xs font-semibold transition-transform active:scale-95 cursor-pointer ${
                      timer.paused
                        ? 'bg-sky-400 text-slate-950 hover:bg-sky-300'
                        : 'bg-white/14 text-white hover:bg-white/22'
                    }`}
                  >
                    {timer.paused ? (
                      <>
                        <Play className="w-3.5 h-3.5 fill-current" />
                        <span>استئناف</span>
                      </>
                    ) : (
                      <>
                        <Pause className="w-3.5 h-3.5 fill-current" />
                        <span>إيقاف مؤقت</span>
                      </>
                    )}
                  </button>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onAddTimerMinute();
                    }}
                    aria-label="إضافة دقيقة"
                    className="flex items-center justify-center gap-1 h-9 px-3 rounded-full bg-white/10 hover:bg-white/18 text-xs text-slate-200 transition-colors cursor-pointer"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    <span>1 د</span>
                  </button>
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onCancelTimer();
                    }}
                    aria-label="إلغاء المؤقت"
                    className="flex items-center justify-center h-9 px-3.5 rounded-full bg-rose-500/20 hover:bg-rose-500/35 text-xs font-medium text-rose-300 transition-colors cursor-pointer"
                  >
                    إلغاء
                  </button>
                </div>
              </div>
            )}

            {/* NOTIFICATION EXPANDED */}
            {primaryActivity === 'notification' && notification && (
              <div className="flex h-full flex-col justify-between gap-2">
                <div className="flex items-start gap-2.5 pl-14">
                  <ResilientImage
                    src={notification.avatarUrl}
                    alt={notification.sender}
                    fallbackType="avatar"
                    initials={notification.sender.slice(0, 1)}
                    className="w-10 h-10 rounded-full object-cover shrink-0 ring-1 ring-emerald-400/50"
                  />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-1.5 text-[11px] text-emerald-300">
                      <span className="font-semibold text-white truncate">
                        {notification.sender}
                      </span>
                      <span aria-hidden="true">·</span>
                      <span className="text-slate-400">{notification.app}</span>
                    </div>
                    <p className="text-xs text-slate-200 leading-relaxed line-clamp-2 mt-0.5">
                      {notification.replySentText
                        ? `تم إرسال ردك: "${notification.replySentText}"`
                        : notification.message}
                    </p>
                  </div>
                </div>

                {notification.replyOpen && !notification.replySentText ? (
                  <div className="flex flex-col gap-1.5" onClick={(e) => e.stopPropagation()}>
                    <div className="flex items-center gap-1.5 overflow-x-auto no-scrollbar">
                      {notification.quickReplies.map((preset) => (
                        <button
                          key={preset}
                          type="button"
                          onClick={() => onSendQuickReply(preset)}
                          className="whitespace-nowrap shrink-0 rounded-full bg-white/10 hover:bg-emerald-500/25 hover:text-emerald-200 px-2.5 py-1 text-[10px] text-slate-200 transition-colors cursor-pointer"
                        >
                          {preset}
                        </button>
                      ))}
                    </div>
                    <form onSubmit={handleReplySubmit} className="flex items-center gap-1.5">
                      <input
                        type="text"
                        value={replyDraft}
                        onChange={(e) => setReplyDraft(e.target.value)}
                        placeholder="اكتب ردك السريع..."
                        className="flex-1 h-8 rounded-full bg-white/10 px-3 text-xs text-white placeholder:text-slate-400 outline-none focus:ring-1 focus:ring-emerald-400"
                      />
                      <button
                        type="submit"
                        aria-label="إرسال الرد"
                        className="flex h-8 w-8 items-center justify-center rounded-full bg-emerald-500 hover:bg-emerald-400 text-slate-950 transition-transform active:scale-95 cursor-pointer shrink-0"
                      >
                        <Send className="w-3.5 h-3.5 rotate-180" />
                      </button>
                    </form>
                  </div>
                ) : (
                  <div className="flex items-center gap-2 pt-0.5">
                    {!notification.replySentText && (
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleReplyOpen();
                        }}
                        className="flex-1 flex items-center justify-center gap-1.5 h-9 rounded-full bg-emerald-500 hover:bg-emerald-400 text-slate-950 text-xs font-semibold transition-transform active:scale-95 cursor-pointer"
                      >
                        <MessageCircle className="w-3.5 h-3.5" />
                        <span>رد سريع</span>
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onDismissNotification();
                      }}
                      className="flex items-center justify-center gap-1 h-9 px-4 rounded-full bg-white/12 hover:bg-white/20 text-xs font-medium text-slate-200 transition-colors cursor-pointer flex-1"
                    >
                      <X className="w-3.5 h-3.5" />
                      <span>إغلاق</span>
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
