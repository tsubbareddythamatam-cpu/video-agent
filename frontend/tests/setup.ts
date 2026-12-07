import { cleanup } from "@testing-library/react";
import "@testing-library/jest-dom/vitest";
import { afterEach, vi } from "vitest";

afterEach(() => {
  cleanup();
});

// Node 26 exposes its own experimental localStorage global. Use jsdom's
// storage instead so browser tests and Zustand persistence share one store.
Object.defineProperty(globalThis, "localStorage", {
  configurable: true,
  value: window.localStorage
});

// next/navigation is mocked globally: Sidebar needs usePathname and the
// Workflows page needs useSearchParams. Both are vi.fn()s so individual
// tests can override the return value with vi.mocked(...).mockReturnValue.
vi.mock("next/navigation", () => ({
  usePathname: vi.fn(() => "/"),
  useSearchParams: vi.fn(() => new URLSearchParams()),
  useRouter: vi.fn(() => ({ push: vi.fn(), replace: vi.fn(), refresh: vi.fn() })),
  redirect: vi.fn()
}));
