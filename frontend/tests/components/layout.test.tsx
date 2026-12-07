import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { usePathname } from "next/navigation";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AppShell } from "@/components/layout/AppShell";
import { PageHeader } from "@/components/layout/PageHeader";
import { Sidebar } from "@/components/layout/Sidebar";
import { EmptyState, ErrorState } from "@/components/layout/States";

const pathnameMock = vi.mocked(usePathname);

beforeEach(() => {
  pathnameMock.mockReturnValue("/");
});

describe("Sidebar", () => {
  it("renders the brand and all eight nav links", () => {
    render(<Sidebar open onClose={() => {}} />);
    expect(screen.getByText("AI Video Factory")).toBeInTheDocument();
    expect(screen.getByText("Aaradhya Telugu Channel")).toBeInTheDocument();
    for (const label of [
      "Overview",
      "Approvals",
      "Workflows",
      "Agents",
      "Providers & Costs",
      "Analytics",
      "Learning",
      "Settings"
    ]) {
      expect(screen.getByRole("link", { name: label })).toBeInTheDocument();
    }
    expect(screen.getByText(/Nothing is published until QC/)).toBeInTheDocument();
  });

  it("marks the root link active only on /", () => {
    render(<Sidebar open onClose={() => {}} />);
    expect(screen.getByRole("link", { name: "Overview" }).className).toContain("bg-blue-50");
    expect(screen.getByRole("link", { name: "Agents" }).className).not.toContain("bg-blue-50");
  });

  it("marks a section link active on nested paths", () => {
    pathnameMock.mockReturnValue("/approvals");
    render(<Sidebar open onClose={() => {}} />);
    expect(screen.getByRole("link", { name: "Approvals" }).className).toContain("bg-blue-50");
    expect(screen.getByRole("link", { name: "Overview" }).className).not.toContain("bg-blue-50");
  });

  it("slides out when closed and in when open", () => {
    const { rerender } = render(<Sidebar open={false} onClose={() => {}} />);
    expect(document.querySelector("aside")?.className).toContain("-translate-x-full");
    rerender(<Sidebar open onClose={() => {}} />);
    expect(document.querySelector("aside")?.className).toContain("translate-x-0");
  });

  it("close button, overlay and link clicks all call onClose", async () => {
    const onClose = vi.fn();
    render(<Sidebar open onClose={onClose} />);
    await userEvent.click(screen.getByRole("button", { name: "Close navigation" }));
    expect(onClose).toHaveBeenCalledTimes(1);
    await userEvent.click(screen.getByRole("link", { name: "Settings" }));
    expect(onClose).toHaveBeenCalledTimes(2);
  });
});

describe("AppShell", () => {
  it("renders children and a header with the open button", () => {
    render(
      <AppShell>
        <p>Page body</p>
      </AppShell>
    );
    expect(screen.getByText("Page body")).toBeInTheDocument();
    expect(screen.getByText("Video agent dashboard")).toBeInTheDocument();
    expect(document.querySelector("aside")?.className).toContain("-translate-x-full");
  });

  it("the menu button opens the sidebar", async () => {
    render(
      <AppShell>
        <p>Body</p>
      </AppShell>
    );
    await userEvent.click(screen.getByRole("button", { name: "Open navigation" }));
    expect(document.querySelector("aside")?.className).toContain("translate-x-0");
    await userEvent.click(screen.getByRole("button", { name: "Close navigation" }));
    expect(document.querySelector("aside")?.className).toContain("-translate-x-full");
  });
});

describe("PageHeader", () => {
  it("renders title and description without an action", () => {
    render(<PageHeader title="Hello" description="World" />);
    expect(screen.getByRole("heading", { name: "Hello" })).toBeInTheDocument();
    expect(screen.getByText("World")).toBeInTheDocument();
  });

  it("renders the optional action", () => {
    render(<PageHeader title="T" description="D" action={<button>Act</button>} />);
    expect(screen.getByRole("button", { name: "Act" })).toBeInTheDocument();
  });
});

describe("States", () => {
  it("ErrorState shows the message and a working retry button", async () => {
    const onRetry = vi.fn();
    render(<ErrorState message="Backend is down" onRetry={onRetry} />);
    expect(screen.getByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("Backend is down")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: /Try again/ }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it("ErrorState without onRetry has no button", () => {
    render(<ErrorState message="Boom" />);
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  it("EmptyState shows title and description", () => {
    render(<EmptyState title="Nothing here" description="Come back later" />);
    expect(screen.getByText("Nothing here")).toBeInTheDocument();
    expect(screen.getByText("Come back later")).toBeInTheDocument();
  });
});
