import * as React from "react";
import { cva, type VariantProps } from "class-variance-authority";

import { cn } from "@/lib/utils";

const buttonVariants = cva(
  "inline-flex items-center justify-center gap-2 rounded-[8px] border-2 font-mono text-xs font-semibold uppercase tracking-[0.1em] transition-[transform,box-shadow,background-color,color] duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-background disabled:pointer-events-none disabled:opacity-40",
  {
    variants: {
      variant: {
        default:
          "border-foreground bg-foreground text-acid shadow-[3px_3px_0_0_var(--accent)] hover:-translate-x-0.5 hover:-translate-y-0.5 hover:shadow-[5px_5px_0_0_var(--accent)] active:translate-x-0.5 active:translate-y-0.5 active:shadow-none",
        secondary:
          "border-foreground bg-acid text-foreground shadow-[3px_3px_0_0_var(--shadow)] hover:-translate-x-0.5 hover:-translate-y-0.5 hover:shadow-[5px_5px_0_0_var(--shadow)] active:translate-x-0.5 active:translate-y-0.5 active:shadow-none",
        outline:
          "border-foreground/85 bg-card text-foreground hover:bg-acid hover:text-foreground active:translate-y-0.5",
        ghost:
          "border-transparent bg-transparent text-foreground hover:border-foreground/25 hover:bg-muted-background",
        destructive:
          "border-foreground bg-danger text-white shadow-[3px_3px_0_0_var(--foreground)] hover:-translate-y-0.5 active:translate-y-0.5 active:shadow-none",
      },
      size: {
        default: "h-10 px-4",
        sm: "h-9 px-3 text-[11px]",
        lg: "h-12 px-6 text-[13px]",
        icon: "size-10 p-0",
      },
    },
    defaultVariants: {
      variant: "default",
      size: "default",
    },
  },
);

export interface ButtonProps
  extends React.ComponentProps<"button">,
    VariantProps<typeof buttonVariants> {}

function Button({ className, variant, size, type = "button", ...props }: ButtonProps) {
  return (
    <button
      type={type}
      data-slot="button"
      className={cn(buttonVariants({ variant, size }), className)}
      {...props}
    />
  );
}

export { Button, buttonVariants };
