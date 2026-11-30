import * as React from "react";

import { cn } from "@/lib/utils";

const field =
  "flex w-full rounded-[8px] border-2 border-foreground/70 bg-card px-3 py-2 text-sm text-foreground transition-[border-color,box-shadow] placeholder:text-muted/60 hover:border-foreground focus-visible:border-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/25 disabled:cursor-not-allowed disabled:opacity-60 aria-invalid:border-danger aria-invalid:ring-danger/20";

function Input({ className, type, ...props }: React.ComponentProps<"input">) {
  return (
    <input
      type={type}
      data-slot="input"
      className={cn(field, "h-11", className)}
      {...props}
    />
  );
}

function Textarea({ className, ...props }: React.ComponentProps<"textarea">) {
  return (
    <textarea
      data-slot="textarea"
      className={cn(field, "min-h-32 leading-relaxed", className)}
      {...props}
    />
  );
}

export { Input, Textarea };
