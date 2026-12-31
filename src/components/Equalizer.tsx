interface EqualizerProps {
  active: boolean;
  colorClass?: string;
  bars?: number;
  heightClass?: string;
  barWidthClass?: string;
}

const DELAYS = [0, 180, 90, 260, 140];
const BASE_SCALES = [0.62, 1, 0.78, 0.92, 0.55];

export function Equalizer({
  active,
  colorClass = 'bg-amber-400',
  bars = 4,
  heightClass = 'h-4',
  barWidthClass = 'w-[2.5px]',
}: EqualizerProps) {
  return (
    <div
      className={`flex items-end gap-[2.5px] ${heightClass} shrink-0`}
      aria-hidden="true"
    >
      {Array.from({length: bars}).map((_, i) => (
        <span
          key={i}
          className={`${barWidthClass} h-full rounded-full ${colorClass} ${
            active ? 'eq-bar' : 'eq-bar-paused opacity-55'
          }`}
          style={{
            animationDelay: `${DELAYS[i % DELAYS.length]}ms`,
            animationDuration: `${760 + (i % 3) * 140}ms`,
            opacity: active ? 0.75 + (BASE_SCALES[i % BASE_SCALES.length] * 0.25) : 0.45,
          }}
        />
      ))}
    </div>
  );
}
