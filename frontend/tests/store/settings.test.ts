import { beforeEach, describe, expect, it } from "vitest";
import { DEFAULT_API_URL, useSettingsStore } from "@/store/settings";

describe("settings store", () => {
  beforeEach(() => {
    localStorage.clear();
    useSettingsStore.setState({ apiBaseUrl: DEFAULT_API_URL, dailyBudgetInr: 0 });
  });

  it("defaults to the local backend and a zero budget", () => {
    expect(DEFAULT_API_URL).toBe("http://localhost:8080");
    expect(useSettingsStore.getState().apiBaseUrl).toBe(DEFAULT_API_URL);
    expect(useSettingsStore.getState().dailyBudgetInr).toBe(0);
  });

  it("updates the API URL", () => {
    useSettingsStore.getState().setApiBaseUrl("http://192.168.1.5:8080");
    expect(useSettingsStore.getState().apiBaseUrl).toBe("http://192.168.1.5:8080");
  });

  it("updates the daily budget", () => {
    useSettingsStore.getState().setDailyBudgetInr(250);
    expect(useSettingsStore.getState().dailyBudgetInr).toBe(250);
  });

  it("reset restores both defaults", () => {
    useSettingsStore.getState().setApiBaseUrl("http://example.com");
    useSettingsStore.getState().setDailyBudgetInr(999);
    useSettingsStore.getState().resetSettings();
    expect(useSettingsStore.getState().apiBaseUrl).toBe(DEFAULT_API_URL);
    expect(useSettingsStore.getState().dailyBudgetInr).toBe(0);
  });

  it("persists under the video-factory-settings key", () => {
    useSettingsStore.getState().setApiBaseUrl("http://persisted:9000");
    const raw = localStorage.getItem("video-factory-settings");
    expect(raw).toContain("http://persisted:9000");
  });
});
