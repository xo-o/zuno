"use client";

import { Toggle } from "@base-ui/react/toggle";
import { ToggleGroup } from "@base-ui/react/toggle-group";
import { ArrowRight, Check, Sparkles } from "lucide-react";
import { useState } from "react";
import { Field, Input } from "@/components/site/form";
import { Button, buttonVariants } from "@/components/ui/button";
import { joinBeta } from "@/lib/api";
import { cn } from "@/lib/utils";
import { Logo } from "./brand";

type Platform = "android" | "ios";

export function EarlyAccessForm({
  className,
  defaultPlatform = "android",
}: {
  className?: string;
  defaultPlatform?: Platform;
}) {
  const [platform, setPlatform] = useState<Platform>(defaultPlatform);
  const [email, setEmail] = useState("");
  const [status, setStatus] = useState<
    "idle" | "loading" | "success" | "error"
  >("idle");
  const [errorMessage, setErrorMessage] = useState("");

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setStatus("loading");
    setErrorMessage("");

    try {
      await joinBeta({ email, platform });
      setStatus("success");
    } catch (err: any) {
      setErrorMessage(err.message || "Something went wrong.");
      setStatus("error");
    }
  };

  if (status === "success") {
    return (
      <div className={cn("flex flex-col items-center text-center", className)}>
        <Logo className="mb-6 size-12" />
        <h2 className="mb-2 text-2xl font-semibold tracking-tight text-foreground md:text-[28px]">
          {platform === "android" ? "You're in." : "You're on the list."}
        </h2>
        <p className="mb-8 text-body text-muted-foreground">
          {platform === "android"
            ? "We just sent you an email with the setup steps. Or get started right now:"
            : "We'll email you a TestFlight invitation as soon as it's ready. You'll get 1 year of Zuno Pro free when we launch publicly."}
        </p>

        {platform === "android" && (
          <div className="flex w-full flex-col gap-3">
            <a
              href="https://groups.google.com/g/zuno-beta"
              target="_blank"
              rel="noreferrer"
              className={cn(buttonVariants({ size: "pill-lg" }), "w-full")}
            >
              1. Join Beta Group
            </a>
            <a
              href="https://play.google.com/apps/testing/com.zuno.ai"
              target="_blank"
              rel="noreferrer"
              className={cn(
                buttonVariants({ variant: "outline", size: "pill-lg" }),
                "w-full",
              )}
            >
              2. Install on Google Play
            </a>
            <p className="mt-4 text-footnote text-faint">
              Sign in with {email} to unlock 1 year of Pro free.
            </p>
          </div>
        )}
      </div>
    );
  }

  const toggleClass =
    "flex w-full cursor-pointer items-center justify-center gap-2 rounded-full px-4 py-2.5 text-sm font-medium transition-colors hover:bg-muted/50 data-pressed:bg-primary data-pressed:text-primary-foreground text-muted-foreground outline-none focus-visible:ring-3 focus-visible:ring-ring/50";

  return (
    <div className={cn("flex flex-col", className)}>
      <div className="mb-6 flex flex-col gap-2">
        <span className="flex w-fit items-center gap-1.5 rounded-full border border-border bg-muted/50 px-3 py-1 text-xs font-medium text-foreground">
          <Sparkles className="size-3" />
          Test Zuno free
        </span>
        <h2 className="text-[28px]/[34px] font-semibold tracking-[-0.8px] text-foreground">
          Join the closed beta
        </h2>
        <p className="text-body text-muted-foreground">
          Test Zuno early and get{" "}
          <strong className="font-medium text-foreground">
            1 year of Pro free
          </strong>{" "}
          when we launch publicly.
        </p>
      </div>

      <form onSubmit={handleSubmit} className="flex flex-col gap-6">
        <ToggleGroup
          value={[platform]}
          onValueChange={(next) => {
            const p = next[0];
            if (p === "android" || p === "ios") setPlatform(p);
          }}
          className="flex w-full items-center gap-1 rounded-full border border-input bg-card p-1"
        >
          <Toggle value="android" className={toggleClass}>
            Android
          </Toggle>
          <Toggle value="ios" className={toggleClass}>
            iOS{" "}
            <span className="text-[11px] font-normal text-muted-foreground opacity-80">
              (soon)
            </span>
          </Toggle>
        </ToggleGroup>

        <Field
          label={platform === "android" ? "Google Play email" : "Email address"}
          helper={
            platform === "android"
              ? "Use the email signed into Google Play on your phone."
              : "We'll send your TestFlight invite here."
          }
          error={status === "error" ? errorMessage : null}
        >
          <Input
            type="email"
            required
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@gmail.com"
            disabled={status === "loading"}
          />
        </Field>

        <Button
          type="submit"
          size="pill-lg"
          className="w-full"
          disabled={status === "loading" || !email}
        >
          {platform === "android" ? "Join Android Beta" : "Join iOS Waitlist"}
          <ArrowRight className="ml-2 size-4" />
        </Button>
      </form>

      <ul className="mt-8 flex flex-col gap-3">
        <li className="flex items-start gap-2.5 text-sm text-muted-foreground">
          <Check className="mt-0.5 size-4 shrink-0 text-foreground" />
          Unlimited voice and video practice
        </li>
        <li className="flex items-start gap-2.5 text-sm text-muted-foreground">
          <Check className="mt-0.5 size-4 shrink-0 text-foreground" />1 year of
          Pro automatically unlocked at launch
        </li>
        <li className="flex items-start gap-2.5 text-sm text-muted-foreground">
          <Check className="mt-0.5 size-4 shrink-0 text-foreground" />
          No credit card required
        </li>
      </ul>
    </div>
  );
}
