import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import type { ReactElement } from "react";

/** Renders a page/component with a fresh, no-retry TanStack Query client. */
export function renderWithQuery(ui: ReactElement) {
  const client = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: 0 }
    }
  });
  return render(<QueryClientProvider client={client}>{ui}</QueryClientProvider>);
}
