"use client";

import { useState } from "react";
import { Field, SelectField } from "../../components/Field";
import { Empty, ErrorBox, Loading } from "../../components/Messages";
import Pager from "../../components/Pager";
import { plural } from "../../lib/format";
import { useApi } from "../../lib/hooks";
import type { Page, User } from "../../lib/types";

export default function AdminUsers() {
  const [filters, setFilters] = useState({ search: "", role: "", page: "0" });
  const [typed, setTyped] = useState("");
  const query = new URLSearchParams(Object.entries(filters).filter(([, value]) => value));
  const { data, error, reload } = useApi<Page<User>>(`/admin/users?${query}`);

  function search(event: React.FormEvent) {
    event.preventDefault();
    setFilters({ ...filters, search: typed.trim(), page: "0" });
  }

  return (
    <>
      <h1 className="text-3xl font-bold">Users</h1>
      <form onSubmit={search} className="card my-5 grid items-end gap-4 p-5 sm:grid-cols-[1fr_12rem_auto]">
        <Field label="Name or email" type="search" maxLength={60} value={typed} onChange={(e) => setTyped(e.target.value)} />
        <SelectField label="Account type" value={filters.role} onChange={(e) => setFilters({ ...filters, role: e.target.value, page: "0" })}>
          <option value="">Everyone</option>
          <option value="USER">Travellers</option>
          <option value="ADMIN">Admins</option>
        </SelectField>
        <button className="btn">Search</button>
      </form>
      {error && <ErrorBox error={error} onRetry={reload} />}
      {!error && !data && <Loading text="Loading users…" />}
      {data && data.items.length === 0 && <Empty title="No users found" />}
      {data && data.items.length > 0 && (
        <>
          <p role="status" className="mb-3 text-muted">{plural(data.totalItems, "user")}</p>
          <ul className="grid gap-3">
            {data.items.map((user) => (
              <li key={user.id} className="card flex flex-wrap items-center justify-between gap-3 p-4">
                <div className="min-w-0">
                  <p className="font-bold wrap-anywhere">{[user.firstname, user.lastname].filter(Boolean).join(" ")}</p>
                  <p className="text-sm text-muted wrap-anywhere">
                    {user.email} · {user.phoneNumber || "no phone"}
                  </p>
                </div>
                <span className={`rounded-full px-3 py-1 text-sm font-semibold ${user.role === "ADMIN" ? "bg-marigold-soft" : "bg-mist"}`}>
                  {user.role === "ADMIN" ? "Admin" : "Traveller"}
                </span>
              </li>
            ))}
          </ul>
          <Pager page={data} onChange={(page) => setFilters({ ...filters, page: String(page) })} />
        </>
      )}
    </>
  );
}
