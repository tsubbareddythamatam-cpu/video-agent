import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle
} from "@/components/ui/card";
import { Input, Textarea } from "@/components/ui/input";
import { CardSkeleton, PageSkeleton, Skeleton } from "@/components/ui/skeleton";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from "@/components/ui/table";

describe("Button", () => {
  it("renders children and defaults to type=button, primary/md", () => {
    render(<Button>Save</Button>);
    const button = screen.getByRole("button", { name: "Save" });
    expect(button).toHaveAttribute("type", "button");
    expect(button.className).toContain("bg-blue-600");
    expect(button.className).toContain("h-10");
  });

  it("applies every variant", () => {
    const { rerender } = render(<Button variant="secondary">A</Button>);
    expect(screen.getByRole("button").className).toContain("bg-white");
    rerender(<Button variant="success">A</Button>);
    expect(screen.getByRole("button").className).toContain("bg-emerald-600");
    rerender(<Button variant="danger">A</Button>);
    expect(screen.getByRole("button").className).toContain("bg-rose-50");
    rerender(<Button variant="ghost">A</Button>);
    expect(screen.getByRole("button").className).toContain("hover:bg-slate-100");
  });

  it("applies sizes and forwards click + disabled + submit type", async () => {
    const onClick = vi.fn();
    render(
      <Button size="sm" type="submit" onClick={onClick}>
        Go
      </Button>
    );
    const button = screen.getByRole("button", { name: "Go" });
    expect(button.className).toContain("h-9");
    expect(button).toHaveAttribute("type", "submit");
    await userEvent.click(button);
    expect(onClick).toHaveBeenCalledTimes(1);

    render(<Button size="icon" disabled>X</Button>);
    expect(screen.getByRole("button", { name: "X" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "X" }).className).toContain("w-10");
  });
});

describe("Badge", () => {
  it("defaults to the slate tone", () => {
    render(<Badge>Plain</Badge>);
    expect(screen.getByText("Plain").className).toContain("bg-slate-50");
  });

  it("applies every tone", () => {
    const tones = {
      green: "bg-emerald-50",
      amber: "bg-amber-50",
      red: "bg-rose-50",
      blue: "bg-blue-50",
      violet: "bg-violet-50"
    } as const;
    for (const [tone, klass] of Object.entries(tones)) {
      const { unmount } = render(<Badge tone={tone as keyof typeof tones}>{tone}</Badge>);
      expect(screen.getByText(tone).className).toContain(klass);
      unmount();
    }
  });
});

describe("Card family", () => {
  it("composes header, title, description, content and footer", () => {
    render(
      <Card>
        <CardHeader>
          <CardTitle>My title</CardTitle>
          <CardDescription>My description</CardDescription>
        </CardHeader>
        <CardContent>Body text</CardContent>
        <CardFooter>Footer text</CardFooter>
      </Card>
    );
    expect(screen.getByRole("heading", { name: "My title" })).toBeInTheDocument();
    expect(screen.getByText("My description")).toBeInTheDocument();
    expect(screen.getByText("Body text")).toBeInTheDocument();
    expect(screen.getByText("Footer text")).toBeInTheDocument();
  });
});

describe("Input and Textarea", () => {
  it("renders an input with the default text type and forwards changes", async () => {
    const onChange = vi.fn();
    render(<Input placeholder="Topic" onChange={onChange} />);
    const input = screen.getByPlaceholderText("Topic");
    expect(input).toHaveAttribute("type", "text");
    await userEvent.type(input, "abc");
    expect(onChange).toHaveBeenCalled();
  });

  it("respects an explicit type and disabled state", () => {
    render(<Input type="number" disabled aria-label="n" />);
    const input = screen.getByLabelText("n");
    expect(input).toHaveAttribute("type", "number");
    expect(input).toBeDisabled();
  });

  it("renders a textarea and forwards changes", async () => {
    const onChange = vi.fn();
    render(<Textarea placeholder="Reason" onChange={onChange} />);
    const area = screen.getByPlaceholderText("Reason");
    expect(area.tagName).toBe("TEXTAREA");
    await userEvent.type(area, "why");
    expect(onChange).toHaveBeenCalled();
  });
});

describe("Table family", () => {
  it("renders a full table", () => {
    render(
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Name</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          <TableRow>
            <TableCell>Shiva</TableCell>
          </TableRow>
        </TableBody>
      </Table>
    );
    expect(screen.getByRole("table")).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Name" })).toBeInTheDocument();
    expect(screen.getByRole("cell", { name: "Shiva" })).toBeInTheDocument();
  });
});

describe("Skeletons", () => {
  it("Skeleton pulses and accepts extra classes", () => {
    const { container } = render(<Skeleton className="h-4 w-10" />);
    const el = container.firstElementChild;
    expect(el?.className).toContain("animate-pulse");
    expect(el?.className).toContain("h-4");
  });

  it("CardSkeleton renders placeholder bars", () => {
    const { container } = render(<CardSkeleton />);
    expect(container.querySelectorAll(".animate-pulse").length).toBe(4);
  });

  it("PageSkeleton shows the loading region with the requested card count", () => {
    const { container } = render(<PageSkeleton cards={2} />);
    expect(screen.getByLabelText("Loading")).toBeInTheDocument();
    // 2 card skeletons + the wide bottom panel
    expect(container.querySelectorAll(".shadow-card").length).toBe(3);
  });

  it("PageSkeleton defaults to four cards", () => {
    const { container } = render(<PageSkeleton />);
    expect(container.querySelectorAll(".shadow-card").length).toBe(5);
  });
});
