import { fireEvent, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it } from "vitest";
import SettingsPage from "@/app/settings/page";
import { DEFAULT_API_URL, useSettingsStore } from "@/store/settings";
import { renderWithQuery } from "../helpers";

beforeEach(() => {
  localStorage.clear();
  useSettingsStore.setState({ apiBaseUrl: DEFAULT_API_URL, dailyBudgetInr: 0 });
});

function urlInput() {
  return screen.getByPlaceholderText("http://localhost:8080");
}
function budgetInput() {
  return screen.getByPlaceholderText("0");
}

describe("Settings page", () => {
  it("renders the current values from the store", () => {
    renderWithQuery(<SettingsPage />);
    expect(screen.getByText("Settings")).toBeInTheDocument();
    expect(urlInput()).toHaveValue(DEFAULT_API_URL);
    expect(budgetInput()).toHaveValue(0);
    expect(screen.getByText("₹0 — free-only display")).toBeInTheDocument();
  });

  it("saving a valid URL and budget updates the store and confirms", async () => {
    renderWithQuery(<SettingsPage />);
    await userEvent.clear(urlInput());
    await userEvent.type(urlInput(), "http://192.168.1.9:8080/");
    await userEvent.clear(budgetInput());
    await userEvent.type(budgetInput(), "250");
    await userEvent.click(screen.getByRole("button", { name: /Save settings/ }));

    expect(useSettingsStore.getState().apiBaseUrl).toBe("http://192.168.1.9:8080");
    expect(useSettingsStore.getState().dailyBudgetInr).toBe(250);
    expect(screen.getByText("Settings saved in this browser.")).toBeInTheDocument();
    expect(screen.getByText("₹250")).toBeInTheDocument();
  });

  it("rejects a URL without a protocol", async () => {
    renderWithQuery(<SettingsPage />);
    await userEvent.clear(urlInput());
    await userEvent.type(urlInput(), "localhost:8080");
    await userEvent.click(screen.getByRole("button", { name: /Save settings/ }));
    expect(
      screen.getByText("Please enter a valid API URL, including http:// or https://.")
    ).toBeInTheDocument();
    expect(useSettingsStore.getState().apiBaseUrl).toBe(DEFAULT_API_URL);
  });

  it("rejects a non-http protocol", async () => {
    renderWithQuery(<SettingsPage />);
    await userEvent.clear(urlInput());
    await userEvent.type(urlInput(), "ftp://example.com");
    await userEvent.click(screen.getByRole("button", { name: /Save settings/ }));
    expect(
      screen.getByText("Please enter a valid API URL, including http:// or https://.")
    ).toBeInTheDocument();
  });

  it("rejects a negative budget", async () => {
    renderWithQuery(<SettingsPage />);
    fireEvent.change(budgetInput(), { target: { value: "-10" } });
    await userEvent.click(screen.getByRole("button", { name: /Save settings/ }));
    expect(screen.getByText("Budget must be zero or a positive number.")).toBeInTheDocument();
    expect(useSettingsStore.getState().dailyBudgetInr).toBe(0);
  });

  it("reset restores the defaults in the store and the form", async () => {
    useSettingsStore.setState({ apiBaseUrl: "http://changed:1", dailyBudgetInr: 750 });
    renderWithQuery(<SettingsPage />);
    expect(urlInput()).toHaveValue("http://changed:1");
    await userEvent.click(screen.getByRole("button", { name: /Reset defaults/ }));
    expect(useSettingsStore.getState().apiBaseUrl).toBe(DEFAULT_API_URL);
    expect(useSettingsStore.getState().dailyBudgetInr).toBe(0);
    expect(urlInput()).toHaveValue(DEFAULT_API_URL);
    expect(budgetInput()).toHaveValue(0);
  });
});
