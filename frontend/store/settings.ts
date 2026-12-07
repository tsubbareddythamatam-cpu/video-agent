import { create } from "zustand";
import { persist } from "zustand/middleware";

export const DEFAULT_API_URL =
  process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

interface SettingsState {
  apiBaseUrl: string;
  dailyBudgetInr: number;
  setApiBaseUrl: (value: string) => void;
  setDailyBudgetInr: (value: number) => void;
  resetSettings: () => void;
}

export const useSettingsStore = create<SettingsState>()(
  persist(
    (set) => ({
      apiBaseUrl: DEFAULT_API_URL,
      dailyBudgetInr: 0,
      setApiBaseUrl: (apiBaseUrl) => set({ apiBaseUrl }),
      setDailyBudgetInr: (dailyBudgetInr) => set({ dailyBudgetInr }),
      resetSettings: () =>
        set({ apiBaseUrl: DEFAULT_API_URL, dailyBudgetInr: 0 })
    }),
    {
      name: "video-factory-settings",
      partialize: (state) => ({
        apiBaseUrl: state.apiBaseUrl,
        dailyBudgetInr: state.dailyBudgetInr
      })
    }
  )
);
