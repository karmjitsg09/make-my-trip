"use client";

import { useSyncExternalStore } from "react";
import { api } from "./api";
import { getToken } from "./session";

// Notifications that also arrive when this website is closed. The browser gives us an address at its own
// notification service (Google, Mozilla, Microsoft or Apple), and the backend sends flight news to it.
let on = false;
const listeners = new Set<() => void>();

function setOn(next: boolean) {
  on = next;
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function usePush(): boolean {
  return useSyncExternalStore(subscribe, () => on, () => false);
}

const possible = () => "serviceWorker" in navigator && "PushManager" in window && "Notification" in window;

// Runs after "Turn on notifications" and on every visit, so the backend always knows the right address and user.
// It never asks for permission itself. In a new browser the first time can take half a minute, so calls that
// come in the meantime share one answer.
let busy: Promise<void> | null = null;

export function turnOnPush(): Promise<void> {
  busy ??= connect().finally(() => {
    busy = null;
  });
  return busy;
}

async function connect() {
  if (!possible() || Notification.permission !== "granted" || !getToken()) return setOn(false);
  try {
    const { publicKey } = await api<{ publicKey: string }>("/push/key");
    await navigator.serviceWorker.register("/sw.js");
    const { pushManager } = await navigator.serviceWorker.ready;
    let address = await pushManager.getSubscription();
    if (address && keyText(address.options.applicationServerKey) !== publicKey) {
      await address.unsubscribe(); // made for an older key of the backend
      address = null;
    }
    address ??= await pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: publicKey });
    await api("/push/subscriptions", "POST", address);
    setOn(true);
  } catch {
    setOn(false); // Messages still appear while the website is open.
  }
}

// On logging out, so the next person on this computer does not get someone else's flight news.
export async function turnOffPush() {
  if (!possible()) return;
  const worker = await navigator.serviceWorker.getRegistration();
  const address = await worker?.pushManager.getSubscription();
  if (!address) return;
  await Promise.all([address.unsubscribe(), api("/push/subscriptions", "DELETE", { endpoint: address.endpoint })]);
}

// The same way of writing the key as the backend uses (base64url)
function keyText(key: ArrayBuffer | null): string {
  if (!key) return "";
  return btoa(String.fromCharCode(...new Uint8Array(key))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}
