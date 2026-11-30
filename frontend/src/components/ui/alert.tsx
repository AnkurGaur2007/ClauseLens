import * as React from "react";
import { cva, type VariantProps } from "class-variance-authority";

import { cn } from "@/lib/utils";

const alertVariants = cva(
  "flex gap-3 rounded-[8px] border-2 border-l-[7px] p-4 text-sm leading-relaxed",
  {
    variants: {
      variant: {
        info: "border-accent/30 border-l-accent bg-accent-soft/60 text-foreground",
        success: "border-success/30 border-l-success bg-success-soft text-success",
        warning: "border-warning/30 border-l-warning bg-warning-soft text-warning",
        danger: "border-danger/30 border-l-danger bg-danger-soft text-danger",
      },
    },
    defaultVariants: {
      variant: "info",
    },
  },
);

export interface AlertProps extends React.ComponentProps<"div">, VariantProps<typeof alertVariants> {}

function Alert({ className, variant, ...props }: AlertProps) {
  return <div role="alert" className={cn(alertVariants({ variant }), className)} {...props} />;
}

export { Alert, alertVariants };
