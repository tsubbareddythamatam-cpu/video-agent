import { describe, expect, it } from "vitest";
import {
  asArray,
  displayStatus,
  firstNumber,
  formatInr,
  formatNumber,
  getJobId,
  getJobTags,
  statusTone
} from "@/lib/data";
import type { VideoJob } from "@/lib/types";

describe("asArray", () => {
  it("passes arrays through", () => {
    expect(asArray([1, 2, 3])).toEqual([1, 2, 3]);
  });

  it("returns [] for null, undefined and non-objects", () => {
    expect(asArray(null)).toEqual([]);
    expect(asArray(undefined)).toEqual([]);
    expect(asArray("nope")).toEqual([]);
    expect(asArray(42)).toEqual([]);
  });

  it("unwraps known list keys", () => {
    expect(asArray({ items: ["a"] })).toEqual(["a"]);
    expect(asArray({ jobs: [1] })).toEqual([1]);
    expect(asArray({ videos: [2] })).toEqual([2]);
    expect(asArray({ agents: [3] })).toEqual([3]);
  });

  it("prefers the caller's keys over the defaults", () => {
    expect(asArray({ mine: [9], items: [1] }, ["mine"])).toEqual([9]);
  });

  it("returns [] when no key holds an array", () => {
    expect(asArray({ items: "not-an-array", other: 1 })).toEqual([]);
  });
});

describe("getJobId", () => {
  it("prefers jobId, falls back to id, then empty", () => {
    expect(getJobId({ jobId: "j1", id: "j2" })).toBe("j1");
    expect(getJobId({ id: "j2" })).toBe("j2");
    expect(getJobId({})).toBe("");
    expect(getJobId({ jobId: 7 as unknown as string })).toBe("7");
  });
});

describe("getJobTags", () => {
  it("maps array tags to strings", () => {
    expect(getJobTags({ tags: ["a", "b"] })).toEqual(["a", "b"]);
    expect(getJobTags({ tags: [1, 2] as unknown as string[] })).toEqual(["1", "2"]);
  });

  it("splits comma strings, trimming and dropping empties", () => {
    expect(getJobTags({ tags: " shiva , mahadev ,, om " })).toEqual([
      "shiva",
      "mahadev",
      "om"
    ]);
  });

  it("returns [] for anything else", () => {
    expect(getJobTags({})).toEqual([]);
    expect(getJobTags({ tags: 5 as unknown as string })).toEqual([]);
  });
});

describe("firstNumber", () => {
  it("returns undefined without a source", () => {
    expect(firstNumber(undefined, ["a"])).toBeUndefined();
  });

  it("finds finite numbers", () => {
    expect(firstNumber({ a: 5 }, ["a"])).toBe(5);
    expect(firstNumber({ a: 0 }, ["a"])).toBe(0);
  });

  it("parses numeric strings and skips junk", () => {
    expect(firstNumber({ a: " 12.5 " }, ["a"])).toBe(12.5);
    expect(firstNumber({ a: "abc", b: 3 }, ["a", "b"])).toBe(3);
    expect(firstNumber({ a: "", b: 4 }, ["a", "b"])).toBe(4);
    expect(firstNumber({ a: Number.NaN, b: 6 }, ["a", "b"])).toBe(6);
    expect(firstNumber({ a: true, b: 7 }, ["a", "b"])).toBe(7);
  });

  it("returns undefined when nothing matches", () => {
    expect(firstNumber({ a: "x" }, ["a", "missing"])).toBeUndefined();
  });
});

describe("formatInr", () => {
  it("renders the em dash for missing values", () => {
    expect(formatInr(undefined)).toBe("—");
    expect(formatInr(null as unknown as number)).toBe("—");
    expect(formatInr(Number.NaN)).toBe("—");
  });

  it("formats whole rupees without decimals and paise with two", () => {
    expect(formatInr(0)).toBe("₹0");
    expect(formatInr(1500)).toBe("₹1,500");
    expect(formatInr(12.5)).toBe("₹12.50");
  });
});

describe("formatNumber", () => {
  it("renders the em dash for missing values", () => {
    expect(formatNumber(undefined)).toBe("—");
    expect(formatNumber(null as unknown as number)).toBe("—");
    expect(formatNumber(Number.NaN)).toBe("—");
  });

  it("uses Indian digit grouping", () => {
    expect(formatNumber(100)).toBe("100");
    expect(formatNumber(100000)).toBe("1,00,000");
  });
});

describe("statusTone", () => {
  it("is green for success states", () => {
    for (const s of ["POSTED", "APPROVED", "PASS", "PASSED", "HEALTHY", "UP", "LOW", "posted"]) {
      expect(statusTone(s)).toBe("green");
    }
  });

  it("is amber for waiting/pending/medium", () => {
    expect(statusTone("WAITING_APPROVAL")).toBe("amber");
    expect(statusTone("PENDING_REVIEW")).toBe("amber");
    expect(statusTone("MEDIUM")).toBe("amber");
  });

  it("is red for failures, blocks, errors, high risk and rejections", () => {
    expect(statusTone("QC_FAILED")).toBe("red");
    expect(statusTone("COPYRIGHT_BLOCKED")).toBe("red");
    expect(statusTone("ERROR")).toBe("red");
    expect(statusTone("HIGH")).toBe("red");
    expect(statusTone("REJECTED")).toBe("red");
  });

  it("is blue for ready/running/passed-suffix states", () => {
    expect(statusTone("VIDEO_READY")).toBe("blue");
    expect(statusTone("RUNNING")).toBe("blue");
    expect(statusTone("QC_PASSED")).toBe("blue");
  });

  it("is slate for anything else", () => {
    expect(statusTone("NEW")).toBe("slate");
    expect(statusTone(undefined)).toBe("slate");
    expect(statusTone("")).toBe("slate");
  });
});

describe("displayStatus", () => {
  it("title-cases underscore statuses", () => {
    expect(displayStatus("WAITING_APPROVAL")).toBe("Waiting Approval");
    expect(displayStatus("POSTED")).toBe("Posted");
    expect(displayStatus("qc_passed")).toBe("Qc Passed");
  });

  it("says Unknown when missing", () => {
    expect(displayStatus(undefined)).toBe("Unknown");
    expect(displayStatus("")).toBe("Unknown");
  });
});

// keep the VideoJob type import honest
const sample: VideoJob = { topic: "x" };
void sample;
