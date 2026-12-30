import { useId } from "react";

export function PlayGridLogo({
  size = 34,
  withWordmark = true,
  className = "",
}: {
  size?: number;
  withWordmark?: boolean;
  className?: string;
}) {
  const uid = useId().replace(/[:]/g, "");
  return (
    <span className={`pgBrand ${className}`}>
      <svg
        width={size}
        height={size}
        viewBox="0 0 64 64"
        className="pgBrandMark"
        aria-hidden
        focusable="false"
      >
        <defs>
          <linearGradient id={`${uid}-bg`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#3e3e3e" />
            <stop offset="55%" stopColor="#222222" />
            <stop offset="100%" stopColor="#0d0d0d" />
          </linearGradient>
          <linearGradient id={`${uid}-rim`} x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#ffdbc1" stopOpacity="0.88" />
            <stop offset="48%" stopColor="#9e4851" stopOpacity="0.55" />
            <stop offset="100%" stopColor="#f07a62" stopOpacity="0.6" />
          </linearGradient>
          <linearGradient id={`${uid}-volt`} x1="15%" y1="0%" x2="85%" y2="100%">
            <stop offset="0%" stopColor="#fff2d5" />
            <stop offset="50%" stopColor="#ff856c" />
            <stop offset="100%" stopColor="#e64b35" />
          </linearGradient>
        </defs>
        <rect
          x="2"
          y="2"
          width="60"
          height="60"
          rx="16"
          fill={`url(#${uid}-bg)`}
          stroke={`url(#${uid}-rim)`}
          strokeWidth="2.4"
        />
        {/* Precision pitch-grid hairline texture */}
        <path
          d="M12 22h40M12 42h40M32 12v40"
          stroke="#ff856c"
          strokeOpacity="0.11"
          strokeWidth="1.4"
        />
        {/* Kinetic geometric P-bolt emblem */}
        <path
          fill={`url(#${uid}-volt)`}
          d="M22 14h18.5c8.4 0 13 5.2 10.6 13.4-2.1 7.1-8.3 11.4-16.8 11.4H26.8l2.5-8.6h5.8c3.6 0 5.9-1.8 6.8-4.7.8-2.8-1-4.8-4.6-4.8H19.6z"
        />
        <path fill={`url(#${uid}-volt)`} d="M17.5 31.5h10.2L21.4 51h-10z" />
        {/* Crisp top specular edge */}
        <path
          fill="#ffffff"
          fillOpacity="0.28"
          d="M22 14h18.5c3.5 0 6.4.9 8.3 2.7H21.2z"
        />
      </svg>
      {withWordmark && (
        <span className="pgWordmark">
          Play<span>Grid</span>
        </span>
      )}
    </span>
  );
}
