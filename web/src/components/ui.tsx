import Link from "next/link";
import { label, Load, Named, resolveMedia } from "@/lib/data";
import { ReactNode } from "react";
export { Icon, RankEmblem, ICON_PATHS } from "./icons";
export type { IconName } from "./icons";
import { Icon } from "./icons";
import { TierBadge } from "./TierEmblem";
import { SkeletonCard } from "./motion";
export function Heading({
  title,
  kicker,
  children,
}: {
  title: string;
  kicker: string;
  children?: ReactNode;
}) {
  return (
    <header className="between pageHead">
      <div>
        <span className="eyebrow">{kicker}</span>
        <h1>{title}</h1>
      </div>
      {children}
    </header>
  );
}
export function Section({
  title,
  href,
  action = "View all",
}: {
  title: string;
  href?: string;
  action?: string;
}) {
  return (
    <div className="between section">
      <h2>{title}</h2>
      {href && (
        <Link prefetch={false} className="inline" href={href}>
          {action} <Icon name="arrow" size={16} />
        </Link>
      )}
    </div>
  );
}
export function Feedback({
  state,
}: {
  state: { error?: string; note?: string };
}) {
  return state.error ? (
    <p className="error" role="alert">
      {state.error}
    </p>
  ) : state.note ? (
    <p className="notice" role="status">
      {state.note}
    </p>
  ) : null;
}
export function Empty({ children }: { children: ReactNode }) {
  return <div className="empty">{children}</div>;
}
export function Result<T>({
  load,
  children,
  empty = "Nothing here yet.",
}: {
  load: Load<T>;
  children: (data: T) => ReactNode;
  empty?: ReactNode;
}) {
  if (load.error)
    return (
      <div role="alert" className="error between">
        {load.error}
        <button className="btn secondary" onClick={load.reload}>
          Retry
        </button>
      </div>
    );
  if (load.data === undefined)
    return (
      <div role="status" className="flow">
        <span className="sr-only">Loading</span>
        <SkeletonCard variant="row" />
      </div>
    );
  return Array.isArray(load.data) && !load.data.length ? (
    <Empty>{empty}</Empty>
  ) : (
    children(load.data)
  );
}
export function Options({ items }: { items?: Named[] }) {
  return items?.map((v) => (
    <option key={v.id} value={v.id}>
      {v.name}
    </option>
  ));
}
export function Status({ value }: { value: string }) {
  return (
    <span className="badge" data-state={value}>
      {label(value)}
    </span>
  );
}
export function Crest({
  name,
  src,
  size,
}: {
  name: string;
  src?: string | null;
  size?: number;
}) {
  const palettes = [
    ["#d65126", "#8c260d"],
    ["#1d8f8a", "#0d4a49"],
    ["#7b6ce0", "#41348f"],
    ["#2583cc", "#114675"],
    ["#c74884", "#701d47"],
  ];
  const safe = resolveMedia(src);
  const px = size || 40;
  const dim = size ? { width: size, height: size } : undefined;
  if (safe) {
    return (
      <img
        src={safe}
        alt={name}
        className="crest crestImg"
        style={{
          ...dim,
          borderRadius: Math.round(px * 0.28),
        }}
      />
    );
  }
  const [a, b] = palettes[(name?.charCodeAt(0) || 65) % palettes.length];
  const initials =
    (name || "P")
      .split(/\s+/)
      .map((n) => n.replace(/[^a-zA-Z0-9\u0B80-\u0BFF]/g, ""))
      .filter(Boolean)
      .slice(0, 2)
      .map((n) => n[0])
      .join("")
      .toUpperCase() || "P";
  return (
    <span
      aria-hidden
      className="crest pgCrestV2"
      style={{
        background: `linear-gradient(145deg, ${a} 0%, ${b} 100%)`,
        borderRadius: Math.round(px * 0.28),
        fontSize: Math.max(12, Math.round(px * 0.37)),
        ...dim,
      }}
    >
      {initials}
    </span>
  );
}
export function Tier({ tier, size = 28 }: { tier: string; size?: number }) {
  return <TierBadge tier={tier} size={size} />;
}
