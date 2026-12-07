import { QueryClient, useQueryClient } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Providers } from "@/app/providers";

function Probe() {
  const client = useQueryClient();
  return <p>{client instanceof QueryClient ? "client ready" : "no client"}</p>;
}

describe("Providers (app/providers.tsx)", () => {
  it("supplies a QueryClient to children", () => {
    render(
      <Providers>
        <Probe />
      </Providers>
    );
    expect(screen.getByText("client ready")).toBeInTheDocument();
  });

  it("renders plain children", () => {
    render(
      <Providers>
        <p>hello dashboard</p>
      </Providers>
    );
    expect(screen.getByText("hello dashboard")).toBeInTheDocument();
  });
});
