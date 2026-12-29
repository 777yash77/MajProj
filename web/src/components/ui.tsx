import Link from "next/link";
import { label, Load, Named, resolveMedia } from "@/lib/data";
import { ReactNode } from "react";
export { Icon, RankEmblem, ICON_PATHS } from "./icons";
export type { IconName } from "./icons";
import { Icon } from "./icons";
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
  const colors = ["#b53c19", "#146b69", "#6355bc", "#1864a3", "#a1356a"];
  const safe = resolveMedia(src);
  const dim = size ? { width: size, height: size } : undefined;
  if (safe) {
    return (
      <img
        src={safe}
        alt={name}
        className="crest crestImg"
        style={dim}
      />
    );
  }
  return (
    <span
      aria-hidden
      className="crest"
      style={{ backgroundColor: colors[(name?.charCodeAt(0) || 65) % 5], ...dim }}
    >
      {(name || "P")
        .split(/\s+/)
        .map((n) => n.replace(/[^a-zA-Z0-9\u0B80-\u0BFF]/g, ""))
        .filter(Boolean)
        .slice(0, 2)
        .map((n) => n[0])
        .join("")
        .toUpperCase() || "P"}
    </span>
  );
}
export function Tier({ tier }: { tier: string }) {
  const i = ["BRONZE", "SILVER", "GOLD", "PLATINUM", "DIAMOND"].indexOf(tier);
  return (
    <span className="row tier">
      <svg width="28" height="32" viewBox="0 0 32 36" aria-hidden>
        <path
          fill={
            ["#cc7848", "#bdcddb", "#ffbd32", "#4adbbc", "#67c9ff"][i] || "#aaa"
          }
          stroke="#28364a"
          strokeWidth="1.5"
          d="M16 1 30 6 27 24 16 34 5 24 2 6Z"
        />
        <path
          fill="#14202d"
          d={
            [
              "M6 14 16 9 26 14 16 21Z",
              "M6 12 16 7 26 12 16 17ZM7 17l9 5 9-5-9 10Z",
              "M6 11l6 4 4-8 4 8 6-4-4 10H10Zm5 12h10l-5 5Z",
              "M16 5 20 13 27 14 20 19 21 26 16 22 11 26 12 19 5 14 12 13Z",
              "M5 13 11 7H21L27 13 16 28ZM10 14H22L16 21Z",
            ][i]
          }
          fillRule="evenodd"
        />
      </svg>
      {label(tier)}
    </span>
  );
}
