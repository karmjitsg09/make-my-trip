"use client";

import { useSyncExternalStore } from "react";
import { api } from "./api";
import { getToken } from "./session";
import type { FlightStatusInfo, StatusUpdate, TrackedFlight } from "./types";

// The flights the user follows, shared by the header, the alerts and the flight status page.
export type Alert = { id: string; title: string; text: string; href: string; link: string };

type State = { flights: TrackedFlight[]; alerts: Alert[] };
const NOTHING: State = { flights: [], alerts: [] };
const LAST_ALERT = "travel_last_alert";
const MOST_ALERTS = 3;

let state = NOTHING;
const listeners = new Set<() => void>();

function setState(next: Partial<State>) {
  state = { ...state, ...next };
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function useTracking(): State {
  return useSyncExternalStore(subscribe, () => state, () => NOTHING);
}

export async function refreshTracking() {
  if (!getToken()) {
    if (state !== NOTHING) setState(NOTHING);
    return;
  }
  const flights = await api<TrackedFlight[]>("/tracking");
  setState({ flights });
  announce(flights);
}

export async function trackFlight(flightId: string) {
  await api("/tracking", "POST", { flightId });
  await refreshTracking();
}

export async function startDemoFlight() {
  await api("/tracking/demo", "POST");
  await refreshTracking();
}

export async function stopTracking(flightId: string) {
  await api(`/tracking/${encodeURIComponent(flightId)}`, "DELETE");
  await refreshTracking();
}

export async function markSeen() {
  await api("/tracking/seen", "POST");
  setState({ flights: state.flights.map((tracked) => ({ ...tracked, unseen: 0 })) });
}

// A message in the corner. lib/saved.ts also uses it for price drops.
export function showAlert(alert: Alert) {
  setState({ alerts: [...state.alerts.filter((old) => old.id !== alert.id), alert].slice(-MOST_ALERTS) });
  showNotification(alert);
}

export function closeAlert(id: string) {
  setState({ alerts: state.alerts.filter((alert) => alert.id !== id) });
}

// Shows each piece of news once, also when several tabs are open.
function announce(flights: TrackedFlight[]) {
  const last = Number(localStorage.getItem(LAST_ALERT)) || 0;
  const news: { at: number; flight: FlightStatusInfo; update: StatusUpdate }[] = [];
  for (const { flight, unseen } of flights) {
    for (const update of flight.updates.filter((u) => u.important).slice(0, unseen)) {
      const at = Date.parse(update.at);
      if (at > last) news.push({ at, flight, update });
    }
  }
  if (news.length === 0) return;
  news.sort((a, b) => a.at - b.at);
  localStorage.setItem(LAST_ALERT, String(news[news.length - 1].at));

  const alerts = news.map(({ flight, update }) => ({
    id: `${flight.flightId}-${update.at}`, // the same as the tag in PushServices.java, so nothing shows twice
    title: `${flight.flightNumber}: ${update.title}`,
    text: [update.reason, `${flight.fromCode} to ${flight.toCode}, ${arrivalText(update)}`].filter(Boolean).join(". "),
    href: "/status",
    link: "See the flight",
  }));
  alerts.slice(-MOST_ALERTS).forEach(showAlert);
}

function arrivalText(update: StatusUpdate): string {
  if (update.status === "CANCELLED") return "this flight will not leave";
  const clock = (iso: string) =>
    new Intl.DateTimeFormat("en-GB", { timeZone: "Asia/Kolkata", hour: "2-digit", minute: "2-digit" }).format(new Date(iso));
  if (update.status === "LANDED") return `landed at ${clock(update.expectedArrival)}`;
  if (update.status === "DEPARTED") return `arrives at ${clock(update.expectedArrival)}`;
  return `leaves at ${clock(update.expectedDeparture)}, arrives at ${clock(update.expectedArrival)}`;
}

// The small message from the browser itself. It also appears while another tab or program is in front.
// When the website is closed, public/sw.js shows it (see lib/push.ts).
async function showNotification(alert: Alert) {
  if (!("Notification" in window) || Notification.permission !== "granted") return;
  try {
    const worker = await navigator.serviceWorker.register("/sw.js");
    await navigator.serviceWorker.ready;
    await worker.showNotification(alert.title, { body: alert.text, tag: alert.id, icon: "/icon.svg", data: { url: alert.href } });
  } catch {
    // The message inside the page is still shown.
  }
}
