"use client";

import { api } from "./api";
import { useApi } from "./hooks";
import { useSession } from "./session";
import type { Preferences } from "./types";

const NONE: Preferences = { seatPosition: null, cabinType: null, roomTypeName: null };

// The user's usual seat, cabin and room. Empty when nobody is logged in.
export function usePreferences() {
  const { session } = useSession();
  const { data, error, setData } = useApi<Preferences>(session ? "/user/preferences" : null);

  // Only the given choices change. The others stay as they were.
  async function save(changes: Partial<Preferences>) {
    setData(await api<Preferences>("/user/preferences", "PUT", { ...(data ?? NONE), ...changes }));
  }

  return { preferences: data ?? NONE, loaded: Boolean(data), error, save };
}
