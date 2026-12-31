import type { Metadata } from "next";
import { Suspense } from "react";
import PhotoPage from "../components/PhotoPage";
import SignupForm from "./SignupForm";

export const metadata: Metadata = { title: "Sign up" };

export default function SignupPage() {
  return (
    <PhotoPage>
      <Suspense>
        <SignupForm />
      </Suspense>
    </PhotoPage>
  );
}
