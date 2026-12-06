import { Menu } from "lucide-react";
import { Button, buttonVariants } from "@/components/ui/button";
import { Separator } from "@/components/ui/separator";
import {
  Sheet,
  SheetClose,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from "@/components/ui/sheet";
import { ROUTES } from "@/lib/site";
import { cn } from "@/lib/utils";
import { Logo } from "./brand";
import { EarlyAccessModal } from "./early-access-modal";

export const NAV_LINKS = [
  { label: "Features", href: "/#features" },
  { label: "How it works", href: "/#how-it-works" },
  { label: "Languages", href: "/#highlights" },
  { label: "Pricing", href: ROUTES.pricing },
];

export function SiteHeader() {
  return (
    <header className="mx-auto flex w-full max-w-[1440px] items-center justify-between px-4 py-2.5 md:px-10 md:py-6 lg:px-[120px]">
      <a href="/" aria-label="Zuno home">
        <Logo responsive />
      </a>
      <nav className="hidden items-center gap-10 lg:flex">
        {NAV_LINKS.map((link) => (
          <a
            key={link.href}
            href={link.href}
            className="text-sm leading-[18px] font-medium text-muted-foreground transition-colors hover:text-foreground"
          >
            {link.label}
          </a>
        ))}
      </nav>
      <div className="hidden items-center gap-2 lg:flex">
        <EarlyAccessModal>
          <button
            type="button"
            className={cn(buttonVariants({ size: "pill" }), "cursor-pointer")}
          >
            Join beta
          </button>
        </EarlyAccessModal>
      </div>
      <Sheet>
        <div className="flex items-center gap-1 lg:hidden">
          <EarlyAccessModal>
            <button
              type="button"
              className={cn(buttonVariants({ size: "pill" }), "cursor-pointer")}
            >
              Join beta
            </button>
          </EarlyAccessModal>
          <SheetTrigger
            render={
              <Button variant="ghost" size="icon" className="rounded-full" />
            }
          >
            <Menu />
            <span className="sr-only">Open menu</span>
          </SheetTrigger>
        </div>
        <SheetContent side="right">
          <SheetHeader>
            <SheetTitle>
              <Logo />
            </SheetTitle>
          </SheetHeader>
          <nav className="flex flex-col gap-1 px-4">
            {NAV_LINKS.map((link) => (
              <SheetClose
                key={link.href}
                nativeButton={false}
                render={
                  // biome-ignore lint/a11y/useAnchorContent: SheetClose renders its children into the link.
                  <a
                    href={link.href}
                    className="rounded-lg px-2 py-3 text-body-lg text-muted-foreground hover:text-foreground"
                  />
                }
              >
                {link.label}
              </SheetClose>
            ))}
          </nav>
          <Separator />
          <div className="flex flex-col gap-2 px-4">
            <SheetClose
              nativeButton={false}
              render={
                // biome-ignore lint/a11y/useAnchorContent: SheetClose renders its children into the link.
                <a
                  href={ROUTES.beta}
                  className={cn(
                    buttonVariants({ size: "pill-lg" }),
                    "w-full cursor-pointer",
                  )}
                />
              }
            >
              Join beta
            </SheetClose>
          </div>
        </SheetContent>
      </Sheet>
    </header>
  );
}
