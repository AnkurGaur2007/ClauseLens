import * as React from "react";

import { cn } from "@/lib/utils";

function Label({ className, ...props }: React.ComponentProps<"label">) {
  return (
    <label
      data-slot="label"
      className={cn("font-mono text-[11px] font-semibold uppercase leading-none tracking-[0.1em] text-foreground/80", className)}
      {...props}
    />
  );
}

export { Label };
