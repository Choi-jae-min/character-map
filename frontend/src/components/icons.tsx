// 선으로 그린 작은 아이콘들. 장식용이라 모두 aria-hidden.
const s = { fill: 'none', stroke: 'currentColor', strokeLinecap: 'round', strokeLinejoin: 'round' } as const

export const PhotoIcon = ({ size = 20 }: { size?: number }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true">
    <rect x="3" y="5" width="18" height="14" rx="3" {...s} strokeWidth="1.6" />
    <circle cx="9" cy="10" r="1.8" fill="currentColor" />
    <path d="M4 17l5-4 4 3 3-2 4 3" {...s} strokeWidth="1.6" />
  </svg>
)
export const FlagIcon = ({ size = 11 }: { size?: number }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true">
    <path d="M5 21V4m0 0h11l-2 4 2 4H5" {...s} strokeWidth="2.2" />
  </svg>
)
export const SunIcon = () => (
  <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
    <circle cx="12" cy="12" r="4.5" {...s} strokeWidth="1.8" />
    <path d="M12 2v2.5M12 19.5V22M2 12h2.5M19.5 12H22M4.9 4.9l1.8 1.8M17.3 17.3l1.8 1.8M4.9 19.1l1.8-1.8M17.3 6.7l1.8-1.8" {...s} strokeWidth="1.8" />
  </svg>
)
export const MoonIcon = () => (
  <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
    <path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z" {...s} strokeWidth="1.8" />
  </svg>
)
export const DownloadIcon = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
    <path d="M12 4v11m0 0l-4-4m4 4l4-4M5 19h14" {...s} strokeWidth="1.8" />
  </svg>
)
export const ChevronIcon = () => (
  <svg width="12" height="12" viewBox="0 0 12 12" aria-hidden="true">
    <path d="M3 4.5l3 3 3-3" {...s} strokeWidth="1.5" />
  </svg>
)
export const StarIcon = ({ on }: { on: boolean }) => (
  <svg width="17" height="17" viewBox="0 0 24 24" aria-hidden="true">
    <path
      d="M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8L3.5 9.7l5.9-.9z"
      fill={on ? '#f5a524' : 'none'}
      stroke={on ? '#b97500' : 'currentColor'}
      strokeWidth="1.5"
      strokeLinejoin="round"
    />
  </svg>
)
export const EditIcon = () => (
  <svg width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
    <path d="M4 20h4L19 9l-4-4L4 16v4z" {...s} strokeWidth="1.8" />
  </svg>
)
export const TrashIcon = () => (
  <svg width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
    <path d="M5 7h14M10 7V5h4v2M7 7l1 12h8l1-12" {...s} strokeWidth="1.8" />
  </svg>
)
export const CloseIcon = ({ size = 14 }: { size?: number }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true">
    <path d="M6 6l12 12M18 6L6 18" {...s} strokeWidth="2.2" />
  </svg>
)
export const FitIcon = () => (
  <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
    <path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5" {...s} strokeWidth="1.8" />
  </svg>
)
