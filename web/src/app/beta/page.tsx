import type { Metadata } from "next";
import Link from "next/link";
import { HorizonGlow, SpeakingScreen } from "@/components/landing/app-screens";
import { Logo } from "@/components/landing/brand";
import { EarlyAccessForm } from "@/components/landing/early-access-form";
import { Phone, ScaledScreen, ScreenImage } from "@/components/landing/phone";
import { Container } from "@/components/site/site-page";

export const metadata: Metadata = {
  title: "Join the Zuno Beta",
  description:
    "Test Zuno early and get 1 year of Pro free. Your quiet space to master any language.",
};

export default function BetaPage() {
  return (
    <div className="flex min-h-screen flex-col">
      <header className="absolute inset-x-0 top-0 z-10 flex h-20 items-center px-4 md:px-10 lg:px-[120px]">
        <Link href="/" aria-label="Zuno home">
          <Logo responsive />
        </Link>
      </header>

      <main className="flex-1 pt-24 pb-14 md:pt-32">
        <Container className="grid gap-12 lg:grid-cols-2 lg:gap-24 lg:items-center">
          <div className="flex flex-col gap-8 lg:order-last">
            <div className="relative overflow-hidden rounded-[32px] border border-input bg-card p-6 shadow-2xl md:p-10">
              <HorizonGlow className="absolute inset-x-0 bottom-0 h-[240px] opacity-40" />
              <div className="relative">
                <EarlyAccessForm />
              </div>
            </div>
          </div>

          <div className="flex flex-col gap-10">
            <div className="flex flex-col gap-6">
              <h1 className="text-[40px]/[46px] font-semibold tracking-[-1.2px] text-foreground md:text-[56px]/[62px] md:tracking-[-1.5px]">
                Speak freely. <br />
                Get 1 year of <br className="hidden md:block" />
                Zuno Pro on us.
              </h1>
              <p className="text-body-lg text-muted-foreground max-w-[480px]">
                Zuno is a calm AI language partner. Talk out loud or type, get
                gentle corrections in the moment, and build real confidence.
              </p>
            </div>

            <div className="flex h-[360px] items-start justify-center overflow-hidden rounded-3xl border border-input bg-card pt-8 md:h-[480px] md:pt-12">
              <Phone className="[--s:0.6] md:[--s:0.75]">
                <ScaledScreen>
                  <SpeakingScreen />
                </ScaledScreen>
              </Phone>
            </div>
          </div>
        </Container>
      </main>
    </div>
  );
}
