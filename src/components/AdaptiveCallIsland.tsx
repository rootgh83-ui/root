import {Phone, PhoneOff, Hand} from 'lucide-react';
import {CallState, IslandSettings, ResolvedGripSide} from '../types/island';
import {ResilientImage} from './ResilientImage';

interface AdaptiveCallIslandProps {
  call: CallState;
  settings: IslandSettings;
  resolvedGripSide: ResolvedGripSide;
  onAccept: () => void;
  onDecline: () => void;
}

export function AdaptiveCallIsland({
  call,
  settings,
  resolvedGripSide,
  onAccept,
  onDecline,
}: AdaptiveCallIslandProps) {
  const isVisible =
    settings.secondaryCallEnabled &&
    (call.phase === 'incoming' ||
      call.phase === 'merging' ||
      call.phase === 'declined');

  if (!isVisible) return null;

  const isRightThumb = resolvedGripSide === 'right';
  const callerFirstName = call.caller.name.trim().split(' ')[0] || call.caller.name;

  // Flush against the outermost screen edge matching the holding hand
  const edgeAnchorClass = isRightThumb ? 'right-0' : 'left-0';
  const edgeShapeClass = isRightThumb
    ? 'rounded-l-[30px] rounded-r-none border-r-0'
    : 'rounded-r-[30px] rounded-l-none border-l-0';

  // Physical horizontal travel vector from outer edge (width 78px, center 39px from edge)
  // straight toward the top Dynamic Island (inner screen width 342px)
  const mergeOffsetX = (() => {
    if (settings.capsulePosition === 'center') {
      return isRightThumb ? '-132px' : '132px';
    }
    if (settings.capsulePosition === 'left') {
      return isRightThumb ? '-221px' : '43px';
    }
    // right capsule
    return isRightThumb ? '-43px' : '221px';
  })();

  const transformStyle =
    call.phase === 'merging'
      ? `translate3d(${mergeOffsetX}, -446px, 0) scale(0.24)`
      : call.phase === 'declined'
        ? `translate3d(${isRightThumb ? '100%' : '-100%'}, 0, 0) scale(0.9)`
        : 'translate3d(0, 0, 0) scale(1)';

  const opacityStyle = call.phase === 'merging' || call.phase === 'declined' ? 0 : 1;

  const enterAnimClass =
    call.phase === 'incoming'
      ? isRightThumb
        ? 'animate-edge-in-right'
        : 'animate-edge-in-left'
      : '';

  return (
    <div
      className="pointer-events-none absolute inset-x-0 bottom-[118px] z-40"
      dir="ltr"
    >
      {/* Subtle Ergonomic Edge Glow Arc along outer edge */}
      {call.phase === 'incoming' && (
        <div
          aria-hidden="true"
          className={`pointer-events-none absolute bottom-1/2 translate-y-1/2 ${
            isRightThumb ? '-right-12' : '-left-12'
          } h-64 w-32 rounded-full bg-emerald-500/[0.11] blur-2xl transition-all duration-500`}
        />
      )}

      {/* Vertical Edge-Docked Glassmorphic Call Island */}
      <div
        key={resolvedGripSide}
        dir="rtl"
        role="region"
        aria-label="الجزيرة الثانوية العمودية للمكالمة الواردة"
        className={`pointer-events-auto absolute bottom-0 ${edgeAnchorClass} w-[78px] flex flex-col items-center gap-3 border border-white/18 bg-[#0E131E]/82 px-2.5 py-3.5 backdrop-blur-2xl ${edgeShapeClass} ${enterAnimClass}`}
        style={{
          transform: transformStyle,
          opacity: opacityStyle,
          transitionProperty: 'transform, opacity, right, left, border-radius',
          transitionDuration: call.phase === 'merging' ? '520ms' : '380ms',
          transitionTimingFunction:
            call.phase === 'merging'
              ? 'cubic-bezier(0.32, 0.04, 0.25, 1)'
              : 'cubic-bezier(0.28, 1.24, 0.42, 1)',
          boxShadow: settings.edgeGlowEnabled
            ? `${
                isRightThumb ? '-8px' : '8px'
              } 16px 42px rgba(0,0,0,0.72), 0 0 0 1px rgba(16,185,129,0.26), 0 0 24px rgba(16,185,129,0.18)`
            : `${
                isRightThumb ? '-8px' : '8px'
              } 16px 42px rgba(0,0,0,0.72), 0 0 0 1px rgba(255,255,255,0.12)`,
        }}
      >
        {/* Vertical Glass Specular Rim Highlight facing inward */}
        <div
          aria-hidden="true"
          className={`pointer-events-none absolute inset-y-5 ${
            isRightThumb ? 'left-0' : 'right-0'
          } w-[1px] bg-gradient-to-b from-transparent via-white/35 to-transparent`}
        />

        {/* Subtle Edge Grip Handle Indicator */}
        <div
          aria-hidden="true"
          className={`pointer-events-none absolute top-1/2 -translate-y-1/2 ${
            isRightThumb ? 'right-[3px]' : 'left-[3px]'
          } h-10 w-[2.5px] rounded-full bg-white/22`}
        />

        {/* Caller Avatar with Ring Wave */}
        <div className="relative shrink-0">
          {call.phase === 'incoming' && (
            <span
              aria-hidden="true"
              className="pointer-events-none absolute -inset-1 rounded-full border border-emerald-400/60 call-ring-wave"
            />
          )}
          <ResilientImage
            src={call.caller.avatarUrl}
            alt={call.caller.name}
            fallbackType="avatar"
            initials={callerFirstName.slice(0, 1)}
            className="w-11 h-11 rounded-full object-cover ring-1 ring-white/25"
          />
        </div>

        {/* Caller First Name & Incoming Status */}
        <div className="w-full text-center leading-tight">
          <p
            title={call.caller.name}
            className="font-display text-[11px] font-bold text-white truncate"
          >
            {callerFirstName}
          </p>
          <p className="mt-0.5 flex items-center justify-center gap-0.5 text-[9.5px] text-emerald-300">
            <Hand className="w-2.5 h-2.5 shrink-0" />
            <span className="truncate">واردة</span>
          </p>
        </div>

        {/* Hairline Divider */}
        <div aria-hidden="true" className="h-[1px] w-9 bg-white/12" />

        {/* Vertical Thumb-Reach Call Buttons (46px+ hitboxes) */}
        <div className="flex flex-col items-center gap-2.5">
          <button
            type="button"
            onClick={onAccept}
            aria-label="رد على المكالمة"
            className="group flex flex-col items-center gap-1 cursor-pointer"
          >
            <span className="flex h-[48px] w-[48px] items-center justify-center rounded-full bg-emerald-500 group-hover:bg-emerald-400 text-slate-950 shadow-[0_8px_20px_rgba(16,185,129,0.34)] transition-transform group-active:scale-92">
              <Phone className="w-5 h-5 fill-current" />
            </span>
            <span className="text-[10px] font-display font-semibold text-emerald-200">
              رد
            </span>
          </button>

          <button
            type="button"
            onClick={onDecline}
            aria-label="رفض المكالمة"
            className="group flex flex-col items-center gap-1 cursor-pointer"
          >
            <span className="flex h-[48px] w-[48px] items-center justify-center rounded-full bg-rose-500 group-hover:bg-rose-400 text-white shadow-[0_8px_20px_rgba(244,63,94,0.3)] transition-transform group-active:scale-92">
              <PhoneOff className="w-5 h-5 fill-current" />
            </span>
            <span className="text-[10px] font-display font-semibold text-rose-200">
              رفض
            </span>
          </button>
        </div>
      </div>
    </div>
  );
}
