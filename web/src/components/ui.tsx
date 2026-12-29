import Link from "next/link";
import { label, Load, Named } from "@/lib/data";
import { ReactNode } from "react";
const paths = {
  FOOTBALL:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM12 7l5 4-2 5H9l-2-5zM12 7V2m5 9 4-2m-6 7 3 4M9 16l-3 4m1-9L3 9",
  CRICKET: "M3 16 14 5l5 5L8 21zM17 7l5-5m-7 16a3 3 0 1 1 6 0 3 3 0 0 1-6 0",
  VOLLEYBALL:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM12 12Q9 5 5 5m7 7q6 0 9-5m-9 5q-2 7-7 7m-3-5 6-5m9-9 1 10m-8 7 9 2",
  BASKETBALL:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM2 12h20M12 2v20M5 5q7 7 0 14M19 5q-7 7 0 14",
  TENNIS:
    "M22 12A10 10 0 1 1 2 12a10 10 0 1 1 20 0ZM3 8q10 2 13-5m-8 18q2-10 13-5",
  BADMINTON:
    "M3 19q-2-4 3-6L9 3l5 1 6 6 1 5-10 3q-2 6-8 1Zm3-6 5 5M8 15l6-11m-4 13 10-7",
  verify: "M12 2 3 6v6q0 6 9 10 9-4 9-10V6zM8 12l3 3 5-6",
  bookmark: "M6 3h12v18l-6-4-6 4z",
  medal: "M4 2h5l3 6 3-6h5l-5 8m-6 0L4 2m14 13a6 6 0 1 1-12 0 6 6 0 1 1 12 0Z",
  pin: "M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0ZM15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
  arrow: "M4 12h16m-6-6 6 6-6 6",
  bolt: "M14 2 3 14h8l-1 8 11-13h-8z",
  moon: "M21 13A9 9 0 1 1 11 3a8 8 0 0 0 10 10Z",
  sun: "M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0M12 1v2m0 18v2M1 12h2m18 0h2M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2",
  bell: "M5 10a7 7 0 0 1 14 0v4l2 4H3l2-4ZM10 21h4",
  menu: "M3 6h18M3 12h18M3 18h18",
  close: "M5 5l14 14M5 19 19 5",
  home: "M3 10 12 3l9 7v11h-6v-7H9v7H3z",
  cup: "M6 3h12v6a6 6 0 0 1-12 0Zm0 2H2q0 7 5 7m11-7h4q0 7-5 7M12 15v6m-5 0h10",
  pitch:
    "M2 5h20v14H2zM12 5v14M2 9h3v6H2m20-6h-3v6h3M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
  calendar: "M4 5h16v16H4zM8 3v4m8-4v4M4 10h16M8 14h2m4 0h2M8 17h2",
  people:
    "M14 8a4 4 0 1 1-8 0 4 4 0 1 1 8 0M2 21v-2a8 5 0 0 1 16 0v2M17 5q5 3 0 6m2 4q3 1 3 5",
  alert: "M12 2 1 21h22ZM12 9v5m0 3v.5",
  camera: "M3 5h13v14H3zM16 10l6-4v12l-6-4",
  chat: "M3 4h18v13H9l-6 4ZM8 9h8m-8 4h5",
  down: "M6 9l6 6 6-6",
  heart: "M12 21 3 12C-2 3 9 0 12 7 15 0 26 3 21 12Z",
};
export function Icon({
  name,
  size = 19,
}: {
  name: keyof typeof paths;
  size?: number;
}) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.9"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden
    >
      <path d={paths[name]} />
    </svg>
  );
}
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
      <span className="skeleton" role="status">
        <span className="sr-only">Loading</span>
      </span>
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
export function Crest({ name }: { name: string }) {
  const colors = ["#b53c19", "#146b69", "#6355bc", "#1864a3", "#a1356a"];
  return (
    <span
      aria-hidden
      className="crest"
      style={{ backgroundColor: colors[name.charCodeAt(0) % 5] }}
    >
      {name
        .split(" ")
        .slice(0, 2)
        .map((n) => n[0])
        .join("")}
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
