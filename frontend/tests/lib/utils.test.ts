import { describe, expect, it } from "vitest";
import { cn } from "@/lib/utils";

describe("cn", () => {
  it("joins class names", () => {
    expect(cn("a", "b")).toBe("a b");
  });

  it("ignores falsy values", () => {
    expect(cn("a", false, undefined, null, "")).toBe("a");
  });

  it("resolves tailwind conflicts in favour of the later class", () => {
    expect(cn("px-2", "px-4")).toBe("px-4");
    expect(cn("text-slate-500", "text-blue-600")).toBe("text-blue-600");
  });

  it("returns an empty string for no input", () => {
    expect(cn()).toBe("");
  });
});
