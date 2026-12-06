"use client";

import { Dialog } from "@base-ui/react/dialog";
import { XIcon } from "lucide-react";
import { isValidElement, type ReactElement, type ReactNode, useState } from "react";
import { EarlyAccessForm } from "./early-access-form";

export function EarlyAccessModal({
  children,
  defaultOpen = false,
}: {
  children?: ReactNode;
  defaultOpen?: boolean;
}) {
  const [open, setOpen] = useState(defaultOpen);

  return (
    <Dialog.Root open={open} onOpenChange={setOpen}>
      {children &&
        (isValidElement(children) ? (
          <Dialog.Trigger render={children as ReactElement} />
        ) : (
          <Dialog.Trigger>{children}</Dialog.Trigger>
        ))}
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-[100] bg-black/40 transition-opacity duration-200 data-ending-style:opacity-0 data-starting-style:opacity-0 supports-backdrop-filter:backdrop-blur-sm" />
        <Dialog.Popup className="fixed inset-0 z-[100] flex items-center justify-center p-4 sm:p-6 transition-all duration-200 data-ending-style:opacity-0 data-ending-style:scale-95 data-starting-style:opacity-0 data-starting-style:scale-95">
          <div className="relative w-full max-w-[480px] overflow-hidden rounded-[32px] border border-input bg-elevated shadow-2xl">
            <Dialog.Close className="absolute right-5 top-5 z-10 flex size-8 items-center justify-center rounded-full bg-background/50 text-muted-foreground transition-colors hover:bg-muted hover:text-foreground">
              <XIcon className="size-4" />
              <span className="sr-only">Close</span>
            </Dialog.Close>
            <div className="p-6 md:p-8">
              <EarlyAccessForm />
            </div>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
