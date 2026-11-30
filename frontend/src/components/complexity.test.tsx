// @vitest-environment jsdom
import { cleanup, render, screen } from "@testing-library/react";
import "@testing-library/jest-dom/vitest";

afterEach(cleanup);
import { afterEach, describe, expect, it } from "vitest";

import { ComplexityChip, ComplexityGauge, categoryMeta } from "./complexity";

describe("complexity mapping", () => {
  it("maps every category to a label and icon", () => {
    expect(categoryMeta("LOW")?.label).toBe("Low complexity");
    expect(categoryMeta("MODERATE")?.label).toBe("Moderate complexity");
    expect(categoryMeta("HIGH")?.label).toBe("High complexity");
    expect(categoryMeta(null)).toBeNull();
  });

  it("renders the category as text, not colour alone", () => {
    render(<ComplexityChip category="HIGH" />);
    expect(screen.getByText("High complexity")).toBeInTheDocument();
  });

  it("renders an unscored clause without inventing a score", () => {
    render(<ComplexityGauge score={null} category={null} />);
    expect(screen.getByText("Not scored")).toBeInTheDocument();
    expect(screen.getByText("—")).toBeInTheDocument();
  });
});
