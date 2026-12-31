import {useState, useEffect, useCallback, useRef} from 'react';
import {
  PhoneIncoming,
  Music2,
  Timer,
  MessageCircle,
  Hand,
  Maximize2,
  ArrowLeftRight,
} from 'lucide-react';
import {
  ActivityType,
  CallState,
  DEFAULT_SETTINGS,
  IslandSettings,
  NotificationItem,
  ResolvedGripSide,
  TimerState,
} from './types/island';
import {
  CALLER_PROFILES,
  MUSIC_TRACKS,
  SAMPLE_NOTIFICATIONS,
} from './data/mockData';
import {PhoneFrame} from './components/PhoneFrame';
import {SimulatorControls} from './components/SimulatorControls';
import {SettingsPanel} from './components/SettingsPanel';

const SETTINGS_STORAGE_KEY = 'dynamic_island_android_settings_v1';

function loadSavedSettings(): IslandSettings {
  try {
    const raw = window.localStorage.getItem(SETTINGS_STORAGE_KEY);
    if (!raw) return DEFAULT_SETTINGS;
    const parsed = JSON.parse(raw) as Partial<IslandSettings>;
    return {
      capsuleWidth:
        typeof parsed.capsuleWidth === 'number'
          ? Math.min(212, Math.max(108, parsed.capsuleWidth))
          : DEFAULT_SETTINGS.capsuleWidth,
      capsuleHeight:
        typeof parsed.capsuleHeight === 'number'
          ? Math.min(46, Math.max(28, parsed.capsuleHeight))
          : DEFAULT_SETTINGS.capsuleHeight,
      capsulePosition:
        parsed.capsulePosition === 'left' ||
        parsed.capsulePosition === 'right' ||
        parsed.capsulePosition === 'center'
          ? parsed.capsulePosition
          : DEFAULT_SETTINGS.capsulePosition,
      secondaryCallEnabled:
        typeof parsed.secondaryCallEnabled === 'boolean'
          ? parsed.secondaryCallEnabled
          : DEFAULT_SETTINGS.secondaryCallEnabled,
      handGripMode:
        parsed.handGripMode === 'left' ||
        parsed.handGripMode === 'right' ||
        parsed.handGripMode === 'auto'
          ? parsed.handGripMode
          : DEFAULT_SETTINGS.handGripMode,
      edgeGlowEnabled:
        typeof parsed.edgeGlowEnabled === 'boolean'
          ? parsed.edgeGlowEnabled
          : DEFAULT_SETTINGS.edgeGlowEnabled,
    };
  } catch {
    return DEFAULT_SETTINGS;
  }
}

export default function App() {
  const [settings, setSettings] = useState<IslandSettings>(() =>
    loadSavedSettings()
  );
  const [autoGripSide, setAutoGripSide] = useState<ResolvedGripSide>('right');

  // Activity queue — first item is the primary activity displayed in the top capsule
  const [activityOrder, setActivityOrder] = useState<ActivityType[]>(['music']);
  const [expanded, setExpanded] = useState(false);

  // Music state
  const [musicActive, setMusicActive] = useState(true);
  const [musicPlaying, setMusicPlaying] = useState(true);
  const [trackIndex, setTrackIndex] = useState(0);
  const [trackProgressSec, setTrackProgressSec] = useState(64);

  // Timer state
  const [timer, setTimer] = useState<TimerState>({
    active: false,
    label: 'تركيز',
    totalSec: 90,
    remainingSec: 90,
    paused: false,
  });

  // Call state
  const [selectedCallerId, setSelectedCallerId] = useState(CALLER_PROFILES[0].id);
  const [call, setCall] = useState<CallState>({
    phase: 'idle',
    caller: CALLER_PROFILES[0],
    durationSec: 0,
    muted: false,
    speaker: false,
  });

  // Notification state
  const [notifIndex, setNotifIndex] = useState(0);
  const [notification, setNotification] = useState<NotificationItem | null>(null);

  // Feedback & animation coordination
  const [mergeFlash, setMergeFlash] = useState(false);
  const [statusBanner, setStatusBanner] = useState<string | null>(null);
  const bannerTimeoutRef = useRef<number | null>(null);
  const mergeTimeoutRef = useRef<number | null>(null);

  const showStatusBanner = useCallback((text: string) => {
    setStatusBanner(text);
    if (bannerTimeoutRef.current !== null) {
      window.clearTimeout(bannerTimeoutRef.current);
    }
    bannerTimeoutRef.current = window.setTimeout(() => {
      setStatusBanner(null);
    }, 2600);
  }, []);

  // Persist user settings in localStorage
  useEffect(() => {
    try {
      window.localStorage.setItem(SETTINGS_STORAGE_KEY, JSON.stringify(settings));
    } catch {
      // Ignore storage quota errors
    }
  }, [settings]);

  // Cleanup timeouts on unmount
  useEffect(() => {
    return () => {
      if (bannerTimeoutRef.current !== null) {
        window.clearTimeout(bannerTimeoutRef.current);
      }
      if (mergeTimeoutRef.current !== null) {
        window.clearTimeout(mergeTimeoutRef.current);
      }
    };
  }, []);

  const currentTrack = MUSIC_TRACKS[trackIndex % MUSIC_TRACKS.length];
  const resolvedGripSide: ResolvedGripSide =
    settings.handGripMode === 'auto' ? autoGripSide : settings.handGripMode;

  // Derived active activities list
  const activeActivities: ActivityType[] = activityOrder.filter((act) => {
    if (act === 'music') return musicActive;
    if (act === 'timer') return timer.active;
    if (act === 'call') {
      if (call.phase === 'active') return true;
      // Show incoming call inside top island only if secondary adaptive call island is disabled
      if (call.phase === 'incoming' && !settings.secondaryCallEnabled) return true;
      return false;
    }
    if (act === 'notification') return notification !== null;
    return false;
  });

  const primaryActivity = activeActivities[0] ?? null;
  const secondaryActivity = activeActivities[1] ?? null;

  const promoteActivity = useCallback((act: ActivityType) => {
    setActivityOrder((prev) => [act, ...prev.filter((item) => item !== act)]);
  }, []);

  // Music progress tick
  useEffect(() => {
    if (!musicActive || !musicPlaying) return;
    const id = window.setInterval(() => {
      setTrackProgressSec((prev) => {
        if (prev + 1 >= currentTrack.durationSec) {
          setTrackIndex((idx) => (idx + 1) % MUSIC_TRACKS.length);
          return 0;
        }
        return prev + 1;
      });
    }, 1000);
    return () => window.clearInterval(id);
  }, [musicActive, musicPlaying, currentTrack.durationSec]);

  // Timer countdown tick
  useEffect(() => {
    if (!timer.active || timer.paused) return;
    const id = window.setInterval(() => {
      setTimer((prev) => {
        if (!prev.active || prev.paused) return prev;
        if (prev.remainingSec <= 1) {
          showStatusBanner(`انتهى مؤقت "${prev.label}"`);
          return {...prev, active: false, remainingSec: 0};
        }
        return {...prev, remainingSec: prev.remainingSec - 1};
      });
    }, 1000);
    return () => window.clearInterval(id);
  }, [timer.active, timer.paused, showStatusBanner]);

  // Active call duration counter
  useEffect(() => {
    if (call.phase !== 'active') return;
    const id = window.setInterval(() => {
      setCall((prev) =>
        prev.phase === 'active'
          ? {...prev, durationSec: prev.durationSec + 1}
          : prev
      );
    }, 1000);
    return () => window.clearInterval(id);
  }, [call.phase]);

  // Update settings helper
  const updateSettings = useCallback((partial: Partial<IslandSettings>) => {
    setSettings((prev) => ({...prev, ...partial}));
  }, []);

  // Actions
  const handleTriggerCall = useCallback(() => {
    const caller =
      CALLER_PROFILES.find((c) => c.id === selectedCallerId) ?? CALLER_PROFILES[0];
    setCall({
      phase: 'incoming',
      caller,
      durationSec: 0,
      muted: false,
      speaker: false,
    });
    promoteActivity('call');
    // If secondary HarmonyOS island is enabled, keep top capsule compact so focus stays on thumb island
    if (settings.secondaryCallEnabled) {
      setExpanded(false);
    } else {
      setExpanded(true);
    }
  }, [selectedCallerId, promoteActivity, settings.secondaryCallEnabled]);

  const handleAcceptCall = useCallback(() => {
    if (call.phase !== 'incoming') return;
    if (settings.secondaryCallEnabled) {
      setCall((prev) => ({...prev, phase: 'merging'}));
      if (mergeTimeoutRef.current !== null) {
        window.clearTimeout(mergeTimeoutRef.current);
      }
      mergeTimeoutRef.current = window.setTimeout(() => {
        setCall((prev) => ({...prev, phase: 'active', durationSec: 0}));
        promoteActivity('call');
        setMergeFlash(true);
        showStatusBanner('تم دمج المكالمة مع الجزيرة الرئيسية');
        window.setTimeout(() => setMergeFlash(false), 520);
      }, 480);
    } else {
      setCall((prev) => ({...prev, phase: 'active', durationSec: 0}));
      promoteActivity('call');
    }
  }, [call.phase, settings.secondaryCallEnabled, promoteActivity, showStatusBanner]);

  const handleDeclineCall = useCallback(() => {
    if (call.phase !== 'incoming') return;
    if (settings.secondaryCallEnabled) {
      setCall((prev) => ({...prev, phase: 'declined'}));
      if (mergeTimeoutRef.current !== null) {
        window.clearTimeout(mergeTimeoutRef.current);
      }
      mergeTimeoutRef.current = window.setTimeout(() => {
        setCall((prev) => ({...prev, phase: 'idle', durationSec: 0}));
        showStatusBanner('تم رفض المكالمة');
      }, 360);
    } else {
      setCall((prev) => ({...prev, phase: 'idle', durationSec: 0}));
      setExpanded(false);
      showStatusBanner('تم رفض المكالمة');
    }
  }, [call.phase, settings.secondaryCallEnabled, showStatusBanner]);

  const handleEndCall = useCallback(() => {
    setCall((prev) => ({...prev, phase: 'idle', durationSec: 0, muted: false, speaker: false}));
    setExpanded(false);
    showStatusBanner('انتهت المكالمة');
  }, [showStatusBanner]);

  const handleTriggerMusic = useCallback(() => {
    if (!musicActive) {
      setMusicActive(true);
      setMusicPlaying(true);
      promoteActivity('music');
      setExpanded(true);
      return;
    }
    if (primaryActivity !== 'music') {
      promoteActivity('music');
      setExpanded(true);
      return;
    }
    setMusicPlaying((p) => !p);
  }, [musicActive, primaryActivity, promoteActivity]);

  const handleTriggerTimer = useCallback(
    (seconds: number, label: string) => {
      setTimer({
        active: true,
        label,
        totalSec: seconds,
        remainingSec: seconds,
        paused: false,
      });
      promoteActivity('timer');
      setExpanded(true);
    },
    [promoteActivity]
  );

  const handleTriggerNotification = useCallback(() => {
    const sample = SAMPLE_NOTIFICATIONS[notifIndex % SAMPLE_NOTIFICATIONS.length];
    setNotifIndex((idx) => idx + 1);
    setNotification({
      ...sample,
      replyOpen: false,
      replySentText: null,
    });
    promoteActivity('notification');
    setExpanded(true);
  }, [notifIndex, promoteActivity]);

  const handleSendQuickReply = useCallback(
    (text: string) => {
      setNotification((prev) =>
        prev ? {...prev, replyOpen: false, replySentText: text} : null
      );
      showStatusBanner('تم إرسال الرد السريع');
      window.setTimeout(() => {
        setNotification(null);
        setExpanded(false);
      }, 2200);
    },
    [showStatusBanner]
  );

  const handleCycleActivity = useCallback(() => {
    if (activeActivities.length <= 1) return;
    const current = activeActivities[0];
    const next = activeActivities[1];
    setActivityOrder((prev) => {
      const rest = prev.filter((item) => item !== next && item !== current);
      return [next, ...rest, current];
    });
    showStatusBanner('تم التبديل بين الأنشطة');
  }, [activeActivities, showStatusBanner]);

  const handleClearAll = useCallback(() => {
    setMusicActive(false);
    setMusicPlaying(false);
    setTimer((prev) => ({...prev, active: false}));
    setCall((prev) => ({...prev, phase: 'idle', durationSec: 0}));
    setNotification(null);
    setExpanded(false);
  }, []);

  return (
    <div className="min-h-screen bg-[#07090D] text-slate-100" dir="rtl">
      {/* Subtle Top Studio Bar (Clean 3-zone header contract) */}
      <header className="sticky top-0 z-50 border-b border-white/[0.07] bg-[#07090D]/85 backdrop-blur-xl">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-8 px-4 py-3.5 sm:px-6 lg:px-8">
          <a
            href="#top"
            className="font-display text-lg font-extrabold tracking-tight text-white whitespace-nowrap shrink-0"
          >
            الجزيرة التفاعلية
          </a>

          <nav className="hidden md:flex items-center gap-7 text-sm font-medium text-slate-400">
            <a
              href="#simulator"
              className="hover:text-white transition-colors whitespace-nowrap shrink-0"
            >
              المحاكي
            </a>
            <a
              href="#settings-panel"
              className="hover:text-white transition-colors whitespace-nowrap shrink-0"
            >
              الإعدادات
            </a>
            <a
              href="#guide"
              className="hover:text-white transition-colors whitespace-nowrap shrink-0"
            >
              طريقة الاستخدام
            </a>
          </nav>

          <button
            type="button"
            onClick={handleTriggerCall}
            className="flex items-center gap-2 rounded-full bg-emerald-500 hover:bg-emerald-400 px-4 py-2 text-xs font-display font-bold text-slate-950 transition-transform active:scale-95 whitespace-nowrap shrink-0 cursor-pointer"
          >
            <PhoneIncoming className="w-3.5 h-3.5" />
            <span>تجربة مكالمة</span>
          </button>
        </div>
      </header>

      {/* Main Studio Workspace */}
      <main id="top" className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8 lg:py-10">
        {/* Compact Intro Heading */}
        <div className="mx-auto mb-8 max-w-2xl text-center">
          <h1 className="font-display text-2xl font-extrabold tracking-tight text-white sm:text-4xl text-balance">
            تجربة Dynamic Island لهواتف أندرويد مع لمسة HarmonyOS
          </h1>
          <p className="mt-2.5 text-sm leading-relaxed text-slate-400 sm:text-base">
            كبسولة تفاعلية مرنة أعلى الشاشة، وميزة حصرية لنقل المكالمات الواردة
            إلى منطقة إبهام اليد التي تمسك بها الهاتف.
          </p>
        </div>

        {/* 3-Column Studio Grid on Desktop — Phone anchored dead center */}
        <div
          id="simulator"
          className="grid grid-cols-1 items-start gap-8 lg:grid-cols-[minmax(280px,330px)_1fr_minmax(280px,330px)]"
        >
          {/* Right Column (RTL first): Activity Simulation Controls */}
          <div className="order-2 lg:order-1">
            <SimulatorControls
              callers={CALLER_PROFILES}
              selectedCallerId={selectedCallerId}
              onSelectCaller={setSelectedCallerId}
              activeActivities={activeActivities}
              primaryActivity={primaryActivity}
              onTriggerCall={handleTriggerCall}
              onTriggerMusic={handleTriggerMusic}
              onTriggerTimer={handleTriggerTimer}
              onTriggerNotification={handleTriggerNotification}
              onCycleActivity={handleCycleActivity}
              onClearAll={handleClearAll}
              onSelectActivity={(act) => {
                promoteActivity(act);
                setExpanded(true);
              }}
            />
          </div>

          {/* Center Column: Realistic Android Phone Showcase */}
          <div className="order-1 flex flex-col items-center lg:order-2">
            <PhoneFrame
              settings={settings}
              resolvedGripSide={resolvedGripSide}
              onAutoDetectGrip={setAutoGripSide}
              activeActivities={activeActivities}
              primaryActivity={primaryActivity}
              secondaryActivity={secondaryActivity}
              expanded={expanded}
              onToggleExpand={() => setExpanded((prev) => !prev)}
              onCycleActivity={handleCycleActivity}
              onSelectActivity={(act) => promoteActivity(act)}
              musicActive={musicActive}
              musicPlaying={musicPlaying}
              currentTrack={currentTrack}
              trackProgressSec={trackProgressSec}
              onToggleMusicPlay={() => setMusicPlaying((p) => !p)}
              onNextTrack={() => {
                setTrackIndex((i) => (i + 1) % MUSIC_TRACKS.length);
                setTrackProgressSec(0);
              }}
              onPrevTrack={() => {
                setTrackIndex(
                  (i) => (i - 1 + MUSIC_TRACKS.length) % MUSIC_TRACKS.length
                );
                setTrackProgressSec(0);
              }}
              onSeekTrack={(sec) => setTrackProgressSec(sec)}
              timer={timer}
              onToggleTimerPause={() =>
                setTimer((prev) => ({...prev, paused: !prev.paused}))
              }
              onCancelTimer={() => {
                setTimer((prev) => ({...prev, active: false}));
                setExpanded(false);
              }}
              onAddTimerMinute={() =>
                setTimer((prev) => ({
                  ...prev,
                  totalSec: prev.totalSec + 60,
                  remainingSec: prev.remainingSec + 60,
                }))
              }
              call={call}
              onToggleCallMute={() =>
                setCall((prev) => ({...prev, muted: !prev.muted}))
              }
              onToggleCallSpeaker={() =>
                setCall((prev) => ({...prev, speaker: !prev.speaker}))
              }
              onAcceptCall={handleAcceptCall}
              onDeclineCall={handleDeclineCall}
              onEndCall={handleEndCall}
              notification={notification}
              onToggleReplyOpen={() =>
                setNotification((prev) =>
                  prev ? {...prev, replyOpen: !prev.replyOpen} : null
                )
              }
              onSendQuickReply={handleSendQuickReply}
              onDismissNotification={() => {
                setNotification(null);
                setExpanded(false);
              }}
              mergeFlash={mergeFlash}
              statusBanner={statusBanner}
              onTriggerCall={handleTriggerCall}
              onTriggerMusic={handleTriggerMusic}
              onTriggerTimer={() => handleTriggerTimer(90, 'استراحة')}
              onTriggerNotification={handleTriggerNotification}
            />

            {/* Quick Simulation Bar Directly Below Phone */}
            <div className="mt-6 flex flex-wrap items-center justify-center gap-2">
              <button
                type="button"
                onClick={handleTriggerCall}
                className="flex min-h-[40px] items-center gap-1.5 rounded-full border border-emerald-400/35 bg-emerald-500/12 px-3.5 py-2 text-xs font-medium text-emerald-200 hover:bg-emerald-500/22 transition-colors whitespace-nowrap cursor-pointer"
              >
                <PhoneIncoming className="w-3.5 h-3.5" />
                <span>مكالمة واردة</span>
              </button>
              <button
                type="button"
                onClick={handleTriggerMusic}
                className="flex min-h-[40px] items-center gap-1.5 rounded-full border border-amber-400/30 bg-amber-500/10 px-3.5 py-2 text-xs font-medium text-amber-200 hover:bg-amber-500/20 transition-colors whitespace-nowrap cursor-pointer"
              >
                <Music2 className="w-3.5 h-3.5" />
                <span>موسيقى</span>
              </button>
              <button
                type="button"
                onClick={() => handleTriggerTimer(60, 'مؤقت دقيقة')}
                className="flex min-h-[40px] items-center gap-1.5 rounded-full border border-sky-400/30 bg-sky-500/10 px-3.5 py-2 text-xs font-medium text-sky-200 hover:bg-sky-500/20 transition-colors whitespace-nowrap cursor-pointer"
              >
                <Timer className="w-3.5 h-3.5" />
                <span>مؤقت</span>
              </button>
              <button
                type="button"
                onClick={handleTriggerNotification}
                className="flex min-h-[40px] items-center gap-1.5 rounded-full border border-white/15 bg-white/[0.06] px-3.5 py-2 text-xs font-medium text-slate-200 hover:bg-white/[0.12] transition-colors whitespace-nowrap cursor-pointer"
              >
                <MessageCircle className="w-3.5 h-3.5" />
                <span>رسالة واتساب</span>
              </button>
            </div>
          </div>

          {/* Left Column (RTL last): Settings & Customization Panel */}
          <div className="order-3">
            <SettingsPanel
              settings={settings}
              resolvedGripSide={resolvedGripSide}
              onUpdate={updateSettings}
              onReset={() => setSettings(DEFAULT_SETTINGS)}
            />
          </div>
        </div>

        {/* Concise Interaction Guide Strip */}
        <section
          id="guide"
          aria-label="دليل التفاعل"
          className="mt-14 border-t border-white/[0.07] pt-8"
        >
          <div className="grid grid-cols-1 gap-6 md:grid-cols-3">
            <div className="flex items-start gap-3.5">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-white/[0.06] text-slate-200">
                <Maximize2 className="w-4 h-4" />
              </div>
              <div>
                <h3 className="font-display text-sm font-bold text-white">
                  نقر بسيط للتوسيع
                </h3>
                <p className="mt-1 text-xs leading-relaxed text-slate-400">
                  اضغط مرة واحدة على الكبسولة السوداء في أعلى الهاتف لعرض أزرار
                  الموسيقى أو المؤقت أو المكالمة النشطة.
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3.5">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-white/[0.06] text-slate-200">
                <ArrowLeftRight className="w-4 h-4" />
              </div>
              <div>
                <h3 className="font-display text-sm font-bold text-white">
                  نقر مطوّل للتبديل
                </h3>
                <p className="mt-1 text-xs leading-relaxed text-slate-400">
                  عند تشغيل نشاطين معاً، اضغط مطولاً على الكبسولة أو اضغط أيقونة
                  النشاط الجانبي للتبديل بسلاسة.
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3.5">
              <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-emerald-500/15 text-emerald-300">
                <Hand className="w-4 h-4" />
              </div>
              <div>
                <h3 className="font-display text-sm font-bold text-white">
                  ميزة HarmonyOS التكيفية
                </h3>
                <p className="mt-1 text-xs leading-relaxed text-slate-400">
                  تظهر المكالمة الواردة ببطاقة زجاجية قرب الإبهام يميناً أو
                  يساراً، وعند الرد تندمج للأعلى مع الجزيرة الرئيسية.
                </p>
              </div>
            </div>
          </div>
        </section>
      </main>
    </div>
  );
}
