import {RotateCcw, Hand, Sparkles} from 'lucide-react';
import {
  CapsulePosition,
  HandGripMode,
  IslandSettings,
  ResolvedGripSide,
} from '../types/island';

interface SettingsPanelProps {
  settings: IslandSettings;
  resolvedGripSide: ResolvedGripSide;
  onUpdate: (partial: Partial<IslandSettings>) => void;
  onReset: () => void;
}

const POSITION_OPTIONS: {value: CapsulePosition; label: string}[] = [
  {value: 'right', label: 'يمين'},
  {value: 'center', label: 'وسط'},
  {value: 'left', label: 'يسار'},
];

const GRIP_OPTIONS: {value: HandGripMode; label: string}[] = [
  {value: 'right', label: 'يمين'},
  {value: 'left', label: 'يسار'},
  {value: 'auto', label: 'تلقائي'},
];

export function SettingsPanel({
  settings,
  resolvedGripSide,
  onUpdate,
  onReset,
}: SettingsPanelProps) {
  return (
    <section
      id="settings-panel"
      aria-label="إعدادات الجزيرة التفاعلية"
      className="flex flex-col gap-6 rounded-3xl border border-white/[0.08] bg-[#0E1219] p-5 lg:p-6"
    >
      <div className="flex items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-lg font-bold text-white">
            الإعدادات والتخصيص
          </h2>
          <p className="mt-1 text-xs leading-relaxed text-slate-400">
            اضبط أبعاد وموقع الكبسولة بما يتوافق مع الكاميرا الأمامية، وتحكم في
            سلوك مسكة اليد الواحدة.
          </p>
        </div>
        <button
          type="button"
          onClick={onReset}
          title="استعادة الإعدادات الافتراضية"
          aria-label="استعادة الإعدادات الافتراضية"
          className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-white/10 text-slate-300 hover:bg-white/10 hover:text-white transition-colors cursor-pointer"
        >
          <RotateCcw className="w-4 h-4" />
        </button>
      </div>

      {/* Capsule Dimensions */}
      <div className="space-y-4 border-t border-white/[0.06] pt-5">
        <h3 className="font-display text-sm font-semibold text-slate-200">
          الكبسولة الرئيسية
        </h3>

        <div className="space-y-2">
          <div className="flex items-center justify-between text-xs">
            <label htmlFor="capsule-width" className="text-slate-300">
              عرض الكبسولة
            </label>
            <span className="font-mono text-slate-200 tabular-nums">
              {settings.capsuleWidth}px
            </span>
          </div>
          <input
            id="capsule-width"
            type="range"
            min={108}
            max={212}
            step={2}
            value={settings.capsuleWidth}
            onChange={(e) => onUpdate({capsuleWidth: Number(e.target.value)})}
            className="studio-slider w-full"
          />
        </div>

        <div className="space-y-2">
          <div className="flex items-center justify-between text-xs">
            <label htmlFor="capsule-height" className="text-slate-300">
              ارتفاع الكبسولة
            </label>
            <span className="font-mono text-slate-200 tabular-nums">
              {settings.capsuleHeight}px
            </span>
          </div>
          <input
            id="capsule-height"
            type="range"
            min={28}
            max={46}
            step={1}
            value={settings.capsuleHeight}
            onChange={(e) => onUpdate({capsuleHeight: Number(e.target.value)})}
            className="studio-slider w-full"
          />
        </div>

        <div className="space-y-2 pt-1">
          <span className="block text-xs text-slate-300">
            موضع الكاميرا الأمامية
          </span>
          <div className="grid grid-cols-3 gap-1 rounded-2xl bg-white/[0.05] p-1">
            {POSITION_OPTIONS.map((opt) => {
              const active = settings.capsulePosition === opt.value;
              return (
                <button
                  key={opt.value}
                  type="button"
                  onClick={() => onUpdate({capsulePosition: opt.value})}
                  className={`min-h-[38px] rounded-xl text-xs font-semibold transition-all whitespace-nowrap cursor-pointer ${
                    active
                      ? 'bg-white text-slate-950 shadow-sm'
                      : 'text-slate-300 hover:text-white'
                  }`}
                >
                  {opt.label}
                </button>
              );
            })}
          </div>
        </div>
      </div>

      {/* HarmonyOS Secondary Adaptive Call Island Settings */}
      <div className="space-y-4 border-t border-white/[0.06] pt-5">
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Hand className="w-4 h-4 text-emerald-400" />
            <h3 className="font-display text-sm font-semibold text-slate-200">
              الجزيرة الثانوية للمكالمات
            </h3>
          </div>
          <ToggleSwitch
            checked={settings.secondaryCallEnabled}
            onChange={(val) => onUpdate({secondaryCallEnabled: val})}
            label="تفعيل الجزيرة الثانوية للمكالمات"
          />
        </div>

        <p className="text-xs leading-relaxed text-slate-400">
          مستوحاة من HarmonyOS: تُظهر المكالمة الواردة قرب الإبهام لسهولة الرد
          بيد واحدة ثم تندمج مع الجزيرة العلوية.
        </p>

        <div
          className={`space-y-2 transition-opacity ${
            settings.secondaryCallEnabled ? 'opacity-100' : 'opacity-45 pointer-events-none'
          }`}
        >
          <div className="flex items-center justify-between text-xs">
            <span className="text-slate-300">وضع مسكة اليد</span>
            {settings.handGripMode === 'auto' && (
              <span className="text-[11px] text-emerald-300">
                المتوقعة: {resolvedGripSide === 'right' ? 'اليمنى' : 'اليسرى'}
              </span>
            )}
          </div>
          <div className="grid grid-cols-3 gap-1 rounded-2xl bg-white/[0.05] p-1">
            {GRIP_OPTIONS.map((opt) => {
              const active = settings.handGripMode === opt.value;
              return (
                <button
                  key={opt.value}
                  type="button"
                  onClick={() => onUpdate({handGripMode: opt.value})}
                  className={`min-h-[38px] rounded-xl text-xs font-semibold transition-all whitespace-nowrap cursor-pointer ${
                    active
                      ? 'bg-emerald-500 text-slate-950 shadow-sm'
                      : 'text-slate-300 hover:text-white'
                  }`}
                >
                  {opt.label}
                </button>
              );
            })}
          </div>
          {settings.handGripMode === 'auto' && (
            <p className="text-[11px] text-slate-500 pt-0.5">
              المس يمين أو يسار شاشة الهاتف لتنتقل الجزيرة تلقائياً نحو إبهامك.
            </p>
          )}
        </div>
      </div>

      {/* Edge Glow Toggle */}
      <div className="border-t border-white/[0.06] pt-5">
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <Sparkles className="w-4 h-4 text-amber-300" />
            <div>
              <p className="font-display text-sm font-semibold text-slate-200">
                التأثيرات الضوئية حول الحواف
              </p>
              <p className="text-[11px] text-slate-400">
                توهج ناعم متغير حسب نوع النشاط النشط
              </p>
            </div>
          </div>
          <ToggleSwitch
            checked={settings.edgeGlowEnabled}
            onChange={(val) => onUpdate({edgeGlowEnabled: val})}
            label="تفعيل التأثيرات الضوئية حول الحواف"
          />
        </div>
      </div>
    </section>
  );
}

interface ToggleSwitchProps {
  checked: boolean;
  onChange: (value: boolean) => void;
  label: string;
}

function ToggleSwitch({checked, onChange, label}: ToggleSwitchProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      onClick={() => onChange(!checked)}
      dir="ltr"
      className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full p-0.5 transition-colors cursor-pointer ${
        checked ? 'bg-emerald-500' : 'bg-white/15'
      }`}
    >
      <span
        className={`inline-block h-6 w-6 rounded-full bg-white shadow-sm transition-transform duration-200 ${
          checked ? 'translate-x-5' : 'translate-x-0'
        }`}
      />
    </button>
  );
}
