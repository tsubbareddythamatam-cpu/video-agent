import "@testing-library/jest-dom/vitest";
import { vi } from "vitest";

// next/navigation is mocked globally: Sidebar needs usePathname and the
// Workflows page needs useSearchParams. Both are vi.fn()s so individual
// tests can override the return value with vi.mocked(...).mockReturnValue.
vi.mock("next/navigation", () => ({
  usePathname: vi.fn(() => "/"),
  useSearchParams: vi.fn(() => new URLSearchParams()),
  useRouter: vi.fn(() => ({ push: vi.fn(), replace: vi.fn(), refresh: vi.fn() })),
  redirect: vi.fn()
}));
