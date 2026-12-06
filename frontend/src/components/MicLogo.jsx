import React from 'react';

export function MicLogo({ size = 28 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 32 32"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-label="SafeVoice Mic Logo"
    >
      <rect width="32" height="32" rx="8" fill="#16A34A" />
      <rect x="12.5" y="6.5" width="7" height="11.5" rx="3.5" fill="#FFFFFF" />
      <path
        d="M9.5 14.5C9.5 18.09 12.41 21 16 21C19.59 21 22.5 18.09 22.5 14.5"
        stroke="#FFFFFF"
        strokeWidth="2"
        strokeLinecap="round"
      />
      <path d="M16 21V25.5" stroke="#FFFFFF" strokeWidth="2" strokeLinecap="round" />
      <path d="M12.5 25.5H19.5" stroke="#FFFFFF" strokeWidth="2" strokeLinecap="round" />
    </svg>
  );
}
