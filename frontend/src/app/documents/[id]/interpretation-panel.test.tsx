// @vitest-environment jsdom
import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { afterEach, describe, expect, it } from "vitest";
import "@testing-library/jest-dom/vitest";

import type { Explanation } from "@/lib/api/types";

import { InterpretationPanel } from "./page";

afterEach(cleanup);

const explanation: Explanation = {
  id: "explanation-1",
  whyHard: "The sentence stacks two conditions and uses a passive construction.",
  simplifiedText: "The tenant must pay the rent on the first day of each month.",
  keyTerms: [],
  preservationPassed: true,
  preservationReasons: [],
  generatedBy: "rule-based-v1",
  disclaimer: "Informational only; not legal advice.",
  createdAt: "2026-01-01T00:00:00Z",
};

function Harness({ value = explanation }: { value?: Explanation | null }) {
  const [mode, setMode] = useState<"original" | "interpretation" | "compare">("original");
  return <InterpretationPanel explanation={value} mode={mode} onMode={setMode} />;
}

describe("InterpretationPanel", () => {
  it("starts on the original, switches to the interpretation, then compares", async () => {
    const user = userEvent.setup();
    render(<Harness />);

    expect(screen.getByRole("button", { name: "Original" })).toHaveAttribute("aria-pressed", "true");
    expect(screen.queryByText(explanation.simplifiedText!)).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Interpretation" }));
    expect(screen.getByText(explanation.simplifiedText!)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Interpretation" })).toHaveAttribute("aria-pressed", "true");

    await user.click(screen.getByRole("button", { name: "Compare" }));
    expect(screen.getByText(explanation.simplifiedText!)).toBeInTheDocument();
    expect(screen.getByText(/Original wording is shown/)).toBeInTheDocument();
  });

  it("withholds a failed simplification and states why", async () => {
    const user = userEvent.setup();
    render(<Harness value={{ ...explanation, simplifiedText: null, preservationPassed: false, preservationReasons: ["A number was dropped."] }} />);

    await user.click(screen.getByRole("button", { name: "Interpretation" }));
    expect(screen.getByText(/No simplification was offered/)).toBeInTheDocument();
    expect(screen.getByText("A number was dropped.")).toBeInTheDocument();
  });
});
