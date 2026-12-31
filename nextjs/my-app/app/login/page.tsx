import type { Metadata } from "next";
import { Suspense } from "react";
import PhotoPage from "../components/PhotoPage";
import LoginForm from "./LoginForm";

export const metadata: Metadata = { title: "Log in" };

export default function LoginPage() {
  return (
    <PhotoPage>
      <Suspense>
        <LoginForm />
      </Suspense>
    </PhotoPage>
  );
}
