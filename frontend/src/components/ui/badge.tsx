import * as React from "react";
import { cva, type VariantProps } from "class-variance-authority";

import { cn } from "@/lib/utils";

const badgeVariants = cva(
  "inline-flex items-center gap-1.5 rounded-[3px] border px-1.5 py-0.5 font-mono text-[10px] font-semibold uppercase leading-4 tracking-[0.1em]",
  {
    variants: {
      variant: {
        default: "border-foreground bg-acid-soft text-foreground",
        secondary: "border-foreground/25 bg-muted-background text-foreground/80",
        outline: "border-foreground/30 bg-transparent text-muted",
        success: "border-success/45 bg-success-soft text-success",
        warning: "border-warning/45 bg-warning-soft text-warning",
        danger: "border-danger/45 bg-danger-soft text-danger",
      },
    },
    defaultVariants: {
      variant: "default",
    },
  },
);

export interface BadgeProps extends React.ComponentProps<"span">, VariantProps<typeof badgeVariants> {}

function Badge({ className, variant, ...props }: BadgeProps) {
  return <span data-slot="badge" className={cn(badgeVariants({ variant }), className)} {...props} />;
}

export { Badge, badgeVariants };
