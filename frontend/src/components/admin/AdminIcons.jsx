/**
 * Íconos SVG del panel de administración. Decorativos (aria-hidden): el texto a su lado o el
 * aria-label del botón dicen qué hacen. Usan currentColor.
 */

function Svg({ size = 18, children, ...rest }) {
    return (
        <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"
            strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" focusable="false" {...rest}>
            {children}
        </svg>
    );
}

export const UsersIcon = (p) => (
    <Svg {...p}><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" />
        <path d="M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75" /></Svg>
);
export const UserCheckIcon = (p) => (
    <Svg {...p}><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" />
        <path d="M16 11l2 2 4-4" /></Svg>
);
export const StarIcon = (p) => (
    <Svg {...p}><path d="M12 2l3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z" /></Svg>
);
export const CalendarIcon = (p) => (
    <Svg {...p}><rect x="3" y="4" width="18" height="18" rx="2" /><path d="M16 2v4M8 2v4M3 10h18" /></Svg>
);
export const ActivityIcon = (p) => (
    <Svg {...p}><path d="M22 12h-4l-3 9L9 3l-3 9H2" /></Svg>
);
export const PulseIcon = (p) => (
    <Svg {...p}><circle cx="12" cy="12" r="3" /><path d="M5.6 5.6a9 9 0 0 0 0 12.8M18.4 5.6a9 9 0 0 1 0 12.8" /></Svg>
);
export const AverageIcon = (p) => (
    <Svg {...p}><path d="M3 3v18h18" /><path d="M7 14h13" strokeDasharray="2 3" /><path d="M7 17l4-6 3 3 5-7" /></Svg>
);
export const TrophyIcon = (p) => (
    <Svg {...p}><path d="M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0z" /><path d="M17 5h3v2a3 3 0 0 1-3 3M7 5H4v2a3 3 0 0 0 3 3" /></Svg>
);
export const ChartLineIcon = (p) => (
    <Svg {...p}><path d="M3 3v18h18" /><path d="M7 15l4-4 3 3 6-6" /></Svg>
);
export const SearchIcon = (p) => (
    <Svg {...p}><circle cx="11" cy="11" r="7" /><path d="M21 21l-4.3-4.3" /></Svg>
);
export const DownloadIcon = (p) => (
    <Svg {...p}><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3" /></Svg>
);
export const PlusIcon = (p) => (
    <Svg {...p}><path d="M12 5v14M5 12h14" /></Svg>
);
export const MoreIcon = (p) => (
    <Svg {...p}><circle cx="5" cy="12" r="1.2" fill="currentColor" /><circle cx="12" cy="12" r="1.2" fill="currentColor" />
        <circle cx="19" cy="12" r="1.2" fill="currentColor" /></Svg>
);
export const EditIcon = (p) => (
    <Svg {...p}><path d="M12 20h9" /><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z" /></Svg>
);
export const HistoryIcon = (p) => (
    <Svg {...p}><path d="M3 12a9 9 0 1 0 3-6.7L3 8" /><path d="M3 3v5h5M12 7v5l3 3" /></Svg>
);
export const PowerIcon = (p) => (
    <Svg {...p}><path d="M18.4 6.6a9 9 0 1 1-12.8 0M12 2v10" /></Svg>
);
export const TrashIcon = (p) => (
    <Svg {...p}><path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6M10 11v6M14 11v6" /></Svg>
);
export const RefreshIcon = (p) => (
    <Svg {...p}><path d="M21 12a9 9 0 0 1-15.5 6.2L3 16M3 12a9 9 0 0 1 15.5-6.2L21 8" /><path d="M21 3v5h-5M3 21v-5h5" /></Svg>
);
export const StoreIcon = (p) => (
    <Svg {...p}><path d="M3 9l1.5-5h15L21 9M3 9h18v2a3 3 0 0 1-6 0 3 3 0 0 1-6 0 3 3 0 0 1-6 0zM5 13v8h14v-8" /></Svg>
);
export const TagIcon = (p) => (
    <Svg {...p}><path d="M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L3 13V3h10l7.6 7.6a2 2 0 0 1 0 2.8z" /><circle cx="7.5" cy="7.5" r="1.5" /></Svg>
);
export const TrendDownIcon = (p) => (
    <Svg {...p}><path d="M23 18l-9.5-9.5-5 5L1 6" /><path d="M17 18h6v-6" /></Svg>
);
export const TrendUpIcon = (p) => (
    <Svg {...p}><path d="M23 6l-9.5 9.5-5-5L1 18" /><path d="M17 6h6v6" /></Svg>
);
export const MinusIcon = (p) => (
    <Svg {...p}><path d="M5 12h14" /></Svg>
);
export const ArrowRightIcon = (p) => (
    <Svg {...p}><path d="M5 12h14M13 6l6 6-6 6" /></Svg>
);
export const GoogleIcon = (p) => (
    <Svg {...p}><path d="M21 12.2c0-.7-.1-1.3-.2-1.9H12v3.6h5.1a4.4 4.4 0 0 1-1.9 2.9v2.4h3.1c1.8-1.7 2.7-4.1 2.7-7z" />
        <path d="M12 21c2.6 0 4.7-.9 6.3-2.4l-3.1-2.4c-.9.6-2 .9-3.2.9-2.5 0-4.6-1.7-5.3-3.9H3.5v2.5A9.5 9.5 0 0 0 12 21z" /></Svg>
);
export const LayersIcon = (p) => (
    <Svg {...p}><path d="M12 2l10 5-10 5L2 7z" /><path d="M2 17l10 5 10-5M2 12l10 5 10-5" /></Svg>
);
export const BadgeIcon = (p) => (
    <Svg {...p}><circle cx="12" cy="9" r="6" /><path d="M8.5 14L7 22l5-3 5 3-1.5-8" /></Svg>
);
