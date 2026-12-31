import {
  PhoneIncoming,
  Music2,
  Timer,
  MessageCircle,
  ArrowLeftRight,
  Trash2,
} from 'lucide-react';
import {ActivityType, CallerProfile} from '../types/island';
import {ResilientImage} from './ResilientImage';

interface SimulatorControlsProps {
  callers: CallerProfile[];
  selectedCallerId: string;
  onSelectCaller: (id: string) => void;
  activeActivities: ActivityType[];
  primaryActivity: ActivityType | null;
  onTriggerCall: () => void;
  onTriggerMusic: () => void;
  onTriggerTimer: (seconds: number, label: string) => void;
  onTriggerNotification: () => void;
  onCycleActivity: () => void;
  onClearAll: () => void;
  onSelectActivity: (activity: ActivityType) => void;
}

const ACTIVITY_LABELS: Record<ActivityType, string> = {
  call: 'مكالمة',
  music: 'موسيقى',
  timer: 'مؤقت',
  notification: 'رسالة',
};

export function SimulatorControls({
  callers,
  selectedCallerId,
  onSelectCaller,
  activeActivities,
  primaryActivity,
  onTriggerCall,
  onTriggerMusic,
  onTriggerTimer,
  onTriggerNotification,
  onCycleActivity,
  onClearAll,
  onSelectActivity,
}: SimulatorControlsProps) {
  const isMusicActive = activeActivities.includes('music');
  const isTimerActive = activeActivities.includes('timer');
  const isCallActive = activeActivities.includes('call');
  const isNotifActive = activeActivities.includes('notification');

  return (
    <section
      aria-label="تجربة الأنشطة التفاعلية"
      className="flex flex-col gap-6 rounded-3xl border border-white/[0.08] bg-[#0E1219] p-5 lg:p-6"
    >
      <div>
        <h2 className="font-display text-lg font-bold text-white">
          محاكاة الأنشطة
        </h2>
        <p className="mt-1 text-xs leading-relaxed text-slate-400">
          شغّل أكثر من نشاط في نفس الوقت، ثم انقر على الجزيرة العلوية لتوسيعها أو
          اضغط مطولاً للتبديل بينها.
        </p>
      </div>

      {/* Incoming Call Trigger + Caller Choice */}
      <div className="space-y-3 border-t border-white/[0.06] pt-5">
        <div className="flex items-center justify-between">
          <span className="text-xs font-medium text-slate-300">
            اختر المتصل للمكالمة الواردة
          </span>
        </div>
        <div className="grid grid-cols-2 gap-2">
          {callers.map((caller) => {
            const selected = caller.id === selectedCallerId;
            return (
              <button
                key={caller.id}
                type="button"
                onClick={() => onSelectCaller(caller.id)}
                className={`flex items-center gap-2 rounded-2xl border p-2 text-right transition-all cursor-pointer ${
                  selected
                    ? 'border-emerald-400/50 bg-emerald-500/12 text-white'
                    : 'border-white/[0.08] bg-white/[0.02] text-slate-300 hover:bg-white/[0.06]'
                }`}
              >
                <ResilientImage
                  src={caller.avatarUrl}
                  alt={caller.name}
                  fallbackType="avatar"
                  initials={caller.name.slice(0, 1)}
                  className="h-8 w-8 rounded-full object-cover shrink-0"
                />
                <span className="text-xs font-medium truncate">{caller.name}</span>
              </button>
            );
          })}
        </div>

        <button
          type="button"
          onClick={onTriggerCall}
          className="flex w-full min-h-[44px] items-center justify-center gap-2 rounded-2xl bg-emerald-500 hover:bg-emerald-400 px-4 py-2.5 text-sm font-display font-bold text-slate-950 transition-transform active:scale-[0.98] cursor-pointer"
        >
          <PhoneIncoming className="w-4 h-4" />
          <span>{isCallActive ? 'إعادة محاكاة مكالمة واردة' : 'محاكاة مكالمة واردة'}</span>
        </button>
      </div>

      {/* Other Activity Launchers */}
      <div className="space-y-2.5 border-t border-white/[0.06] pt-5">
        <button
          type="button"
          onClick={onTriggerMusic}
          className={`flex w-full min-h-[48px] items-center justify-between rounded-2xl border px-4 py-3 text-right transition-all active:scale-[0.98] cursor-pointer ${
            isMusicActive
              ? 'border-amber-400/45 bg-amber-500/12 text-white'
              : 'border-white/[0.08] bg-white/[0.03] text-slate-200 hover:bg-white/[0.07]'
          }`}
        >
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-500/18 text-amber-300">
              <Music2 className="w-4 h-4" />
            </div>
            <div>
              <p className="text-sm font-semibold">مشغل الموسيقى</p>
              <p className="text-[11px] text-slate-400">
                {isMusicActive ? 'نشط حالياً · اضغط للتبديل أو الإيقاف' : 'أغنية وموجات صوتية متحركة'}
              </p>
            </div>
          </div>
          <span className="text-xs text-amber-300 font-medium whitespace-nowrap">
            {isMusicActive ? 'عرض' : 'تشغيل'}
          </span>
        </button>

        {/* Timer Row with Quick Presets */}
        <div
          className={`rounded-2xl border p-3.5 transition-all ${
            isTimerActive
              ? 'border-sky-400/45 bg-sky-500/10'
              : 'border-white/[0.08] bg-white/[0.03]'
          }`}
        >
          <div className="flex items-center gap-3 mb-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-sky-500/18 text-sky-300">
              <Timer className="w-4 h-4" />
            </div>
            <div>
              <p className="text-sm font-semibold text-white">المؤقت التنازلي</p>
              <p className="text-[11px] text-slate-400">اختر مدة لبدء العداد المباشر</p>
            </div>
          </div>
          <div className="grid grid-cols-3 gap-2">
            <button
              type="button"
              onClick={() => onTriggerTimer(30, 'مؤقت سريع')}
              className="min-h-[36px] rounded-xl bg-white/[0.07] hover:bg-sky-500/25 hover:text-sky-200 text-xs font-medium text-slate-200 transition-colors cursor-pointer"
            >
              30 ثانية
            </button>
            <button
              type="button"
              onClick={() => onTriggerTimer(90, 'استراحة')}
              className="min-h-[36px] rounded-xl bg-white/[0.07] hover:bg-sky-500/25 hover:text-sky-200 text-xs font-medium text-slate-200 transition-colors cursor-pointer"
            >
              1:30 دقيقة
            </button>
            <button
              type="button"
              onClick={() => onTriggerTimer(300, 'تركيز')}
              className="min-h-[36px] rounded-xl bg-white/[0.07] hover:bg-sky-500/25 hover:text-sky-200 text-xs font-medium text-slate-200 transition-colors cursor-pointer"
            >
              5 دقائق
            </button>
          </div>
        </div>

        <button
          type="button"
          onClick={onTriggerNotification}
          className={`flex w-full min-h-[48px] items-center justify-between rounded-2xl border px-4 py-3 text-right transition-all active:scale-[0.98] cursor-pointer ${
            isNotifActive
              ? 'border-emerald-400/45 bg-emerald-500/12 text-white'
              : 'border-white/[0.08] bg-white/[0.03] text-slate-200 hover:bg-white/[0.07]'
          }`}
        >
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-500/18 text-emerald-300">
              <MessageCircle className="w-4 h-4" />
            </div>
            <div>
              <p className="text-sm font-semibold">رسالة واتساب تجريبية</p>
              <p className="text-[11px] text-slate-400">مع إمكانية الرد السريع أو الإغلاق</p>
            </div>
          </div>
          <span className="text-xs text-emerald-300 font-medium whitespace-nowrap">
            إرسال
          </span>
        </button>
      </div>

      {/* Active Activities Switcher */}
      <div className="border-t border-white/[0.06] pt-4 space-y-3">
        <div className="flex items-center justify-between">
          <span className="text-xs text-slate-400">
            الأنشطة النشطة ({activeActivities.length})
          </span>
          {activeActivities.length > 0 && (
            <button
              type="button"
              onClick={onClearAll}
              className="flex items-center gap-1 text-xs text-slate-400 hover:text-rose-300 transition-colors cursor-pointer"
            >
              <Trash2 className="w-3.5 h-3.5" />
              <span>مسح الكل</span>
            </button>
          )}
        </div>

        {activeActivities.length === 0 ? (
          <p className="text-xs text-slate-500">
            لا توجد أنشطة نشطة حالياً — الجزيرة في الوضع المدمج الافتراضي.
          </p>
        ) : (
          <div className="flex flex-wrap items-center gap-2">
            {activeActivities.map((act) => {
              const isPrimary = act === primaryActivity;
              return (
                <button
                  key={act}
                  type="button"
                  onClick={() => onSelectActivity(act)}
                  className={`rounded-xl px-3 py-1.5 text-xs font-medium transition-colors cursor-pointer ${
                    isPrimary
                      ? 'bg-white text-slate-950'
                      : 'bg-white/[0.07] text-slate-300 hover:bg-white/[0.14]'
                  }`}
                >
                  {ACTIVITY_LABELS[act]}
                </button>
              );
            })}
            {activeActivities.length > 1 && (
              <button
                type="button"
                onClick={onCycleActivity}
                className="flex items-center gap-1 rounded-xl border border-white/15 px-3 py-1.5 text-xs text-slate-200 hover:bg-white/10 transition-colors cursor-pointer"
              >
                <ArrowLeftRight className="w-3 h-3" />
                <span>تبديل</span>
              </button>
            )}
          </div>
        )}
      </div>
    </section>
  );
}
