"use client";

import {
  ArrowLeft,
  AudioLines,
  BatteryFull,
  Captions,
  EllipsisVertical,
  Flame,
  Languages,
  Menu,
  Mic,
  RotateCcw,
  Signal,
  VideoOff,
  Volume2,
  Wifi,
} from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { cn } from "@/lib/utils";

/* Native 402×874 app screens from the Figma "02 · Home" section, rendered inside <ScaledScreen>. */

type HorizonState = "idle" | "listening" | "thinking";

function StatusBar() {
  return (
    <div className="absolute inset-x-0 top-0 flex h-11 items-center justify-between px-6 pt-1">
      <span className="text-[15px] leading-5 font-semibold tracking-[-0.2px]">
        9:41
      </span>
      <span className="flex items-center gap-1.5 text-foreground">
        <Signal className="size-4" strokeWidth={2.5} />
        <Wifi className="size-4" strokeWidth={2.5} />
        <BatteryFull className="size-6" strokeWidth={1.75} />
      </span>
    </div>
  );
}

function HomeIndicator() {
  return (
    <div className="absolute inset-x-0 bottom-0 flex h-[34px] items-center justify-center">
      <div className="h-[5px] w-[134px] rounded-full bg-foreground" />
    </div>
  );
}

/** Bottom-rising radial Horizon glow shared by Home and Final CTA. */
export function HorizonGlow({
  active = false,
  className,
}: {
  active?: boolean;
  className?: string;
}) {
  return (
    <div
      aria-hidden="true"
      className={cn(
        "pointer-events-none overflow-hidden transition-all duration-500",
        className,
      )}
    >
      <div
        className={cn(
          "size-full transition-opacity duration-500",
          active ? "opacity-100" : "opacity-80",
        )}
        style={{
          background: active
            ? "radial-gradient(68% 60% at 50% 98%, rgb(255 255 255 / 0.65) 0%, rgb(176 176 184 / 0.34) 38%, rgb(72 72 80 / 0.12) 68%, transparent 100%)"
            : "radial-gradient(64% 58% at 50% 98%, rgb(235 235 240 / 0.50) 0%, rgb(150 150 160 / 0.26) 40%, rgb(64 64 72 / 0.10) 68%, transparent 100%)",
        }}
      />
    </div>
  );
}

const CAPTION: Record<HorizonState, string> = {
  idle: "Hold the glow to talk",
  listening: "Listening…",
  thinking: "Opening Free Talk…",
};

/** Home · 1 · Active — Continue with Zuno. Press and hold the Horizon glow to preview listening. */
export function HomeScreen() {
  const [state, setState] = useState<HorizonState>("idle");
  const timer = useRef<number | undefined>(undefined);
  const holding = useRef(false);

  useEffect(() => () => window.clearTimeout(timer.current), []);

  const start = () => {
    window.clearTimeout(timer.current);
    holding.current = true;
    setState("listening");
  };
  const end = () => {
    if (!holding.current) return;
    holding.current = false;
    setState("thinking");
    timer.current = window.setTimeout(() => setState("idle"), 1400);
  };

  return (
    <div className="relative size-full bg-background text-foreground select-none">
      <StatusBar />
      <div className="absolute inset-x-0 top-11 flex h-14 items-center justify-between pr-4 pl-2">
        <span className="flex size-11 items-center justify-center">
          <Menu className="size-6" strokeWidth={1.75} />
        </span>
        <div className="flex items-center gap-2">
          <span className="flex h-9 items-center gap-1.5 rounded-full border border-input bg-card px-3 text-[13px] leading-4 font-medium">
            <Flame className="size-3.5 text-muted-foreground" strokeWidth={2} />
            22
          </span>
          <span className="flex h-9 items-center rounded-full border border-input bg-card px-3.5 text-[13px] leading-4 font-medium">
            Spanish · B1
          </span>
        </div>
      </div>

      <HorizonGlow
        active={state !== "idle"}
        className="absolute inset-x-2 top-[170px] h-[600px] rounded-[28px]"
      />

      <button
        type="button"
        aria-label="Hold the glow to talk"
        className="absolute inset-x-2 top-[170px] h-[600px] cursor-pointer touch-none rounded-[28px] outline-none focus-visible:ring-2 focus-visible:ring-ring"
        onPointerDown={(e) => {
          e.currentTarget.setPointerCapture(e.pointerId);
          start();
        }}
        onPointerUp={end}
        onPointerCancel={end}
        onKeyDown={(e) => {
          if ((e.key === " " || e.key === "Enter") && !e.repeat) {
            e.preventDefault();
            start();
          }
        }}
        onKeyUp={(e) => {
          if (e.key === " " || e.key === "Enter") end();
        }}
      />

      <div className="pointer-events-none absolute top-[418px] left-[51px] flex w-[300px] flex-col items-center gap-2.5 text-center">
        <p aria-live="polite" className="text-[13px] leading-[18px] text-faint">
          {CAPTION[state]}
        </p>
        <p className="text-[28px] leading-[34px] font-semibold tracking-[-1px]">
          Hey Noah, ask or practice anything
        </p>
      </div>

      <div className="absolute top-[790px] left-1/2 flex h-9 -translate-x-1/2 items-center px-3 text-[13px] leading-4 font-medium text-muted-foreground">
        Type instead
      </div>
      <HomeIndicator />
    </div>
  );
}

/** Home · 7 · Speaking — Captions: live audio-only Free Talk call with captions. */
export function SpeakingScreen() {
  return (
    <div className="relative flex size-full flex-col bg-background text-foreground select-none">
      <StatusBar />
      <div className="mt-11 flex h-14 shrink-0 items-center justify-between px-3">
        <span className="flex size-11 items-center justify-center">
          <ArrowLeft className="size-6" strokeWidth={1.75} />
        </span>
        <span className="text-[15px] leading-5 tracking-[-0.2px]">
          <span className="font-semibold text-foreground">Free talk</span>{" "}
          <span className="font-normal text-muted-foreground">· 00:42</span>
        </span>
        <span className="flex size-11 items-center justify-center">
          <EllipsisVertical className="size-6" strokeWidth={1.75} />
        </span>
      </div>

      <div className="flex flex-1 flex-col gap-3 px-4 pt-3">
        <div className="flex flex-col items-end gap-1">
          <span className="text-[11px] leading-[14px] text-faint">You</span>
          <div className="max-w-[82%] rounded-[18px] rounded-tr-[4px] bg-muted px-4 py-3 text-[14px] leading-5">
            How do I ask for the check politely in Madrid?
          </div>
        </div>

        <div className="flex flex-col items-start gap-2">
          <span className="text-[11px] leading-[14px] text-faint">
            Zuno · Free talk
          </span>
          <div className="max-w-[92%] rounded-[18px] rounded-tl-[4px] border border-border bg-card px-4 py-3 text-[14px] leading-5">
            Say “¿Me trae la cuenta, por favor?” — natural and polite anywhere
            in Spain.
          </div>
          <div className="flex items-center gap-2">
            <span className="flex h-8 items-center gap-1.5 rounded-full border border-input bg-card px-3 text-[12px] font-medium">
              <Languages className="size-3.5" strokeWidth={1.75} />
              Translate
            </span>
            <span className="flex h-8 items-center gap-1.5 rounded-full border border-input bg-card px-3 text-[12px] font-medium">
              <RotateCcw className="size-3.5" strokeWidth={1.75} />
              0.75×
            </span>
          </div>
        </div>
      </div>

      <div className="flex flex-col items-center gap-3 px-5 pb-[44px]">
        <div className="flex h-8 items-center gap-2 rounded-full border border-border bg-card px-3.5 text-[12px]">
          <AudioLines className="size-3.5 text-[#5CE194]" strokeWidth={2} />
          <span className="font-medium text-foreground">Zuno speaking</span>
          <span className="text-faint">· Speak to interrupt</span>
        </div>

        <div className="flex w-full items-center justify-between pt-1">
          <span className="flex size-11 items-center justify-center rounded-full bg-muted">
            <Mic className="size-5" strokeWidth={1.75} />
          </span>
          <span className="flex size-11 items-center justify-center rounded-full bg-muted opacity-25">
            <VideoOff className="size-5" strokeWidth={1.75} />
          </span>
          <span className="flex h-11 items-center rounded-full border border-input bg-card px-5 text-[15px] leading-5 font-semibold tracking-[-0.2px]">
            End
          </span>
          <span className="flex size-11 items-center justify-center rounded-full bg-muted">
            <Volume2 className="size-5" strokeWidth={1.75} />
          </span>
          <span className="flex size-11 items-center justify-center rounded-full bg-primary text-primary-foreground">
            <Captions className="size-5" strokeWidth={1.75} />
          </span>
        </div>
      </div>

      <HomeIndicator />
    </div>
  );
}
