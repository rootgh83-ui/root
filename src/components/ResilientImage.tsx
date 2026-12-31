import {useState} from 'react';
import {User, Disc3} from 'lucide-react';

interface ResilientImageProps {
  src: string;
  alt: string;
  className?: string;
  fallbackType?: 'avatar' | 'album' | 'wallpaper';
  initials?: string;
}

export function ResilientImage({
  src,
  alt,
  className = '',
  fallbackType = 'avatar',
  initials,
}: ResilientImageProps) {
  const [failed, setFailed] = useState(false);

  if (failed || !src) {
    if (fallbackType === 'wallpaper') {
      return (
        <div
          className={`bg-gradient-to-br from-[#0B111D] via-[#07090F] to-[#131A29] ${className}`}
          aria-hidden="true"
        />
      );
    }

    return (
      <div
        className={`flex items-center justify-center bg-gradient-to-br from-slate-700 to-slate-900 text-slate-200 select-none ${className}`}
        role="img"
        aria-label={alt}
      >
        {fallbackType === 'album' ? (
          <Disc3 className="w-1/2 h-1/2 opacity-75" />
        ) : initials ? (
          <span className="font-display font-bold text-xs">{initials}</span>
        ) : (
          <User className="w-1/2 h-1/2 opacity-75" />
        )}
      </div>
    );
  }

  return (
    <img
      src={src}
      alt={alt}
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
      className={className}
      draggable={false}
    />
  );
}
