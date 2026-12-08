import AsyncStorage from "@react-native-async-storage/async-storage";
import axios from "axios";
import { useCallback, useEffect, useMemo, useState } from "react";
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  RefreshControl,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  StatusBar,
  Text,
  TextInput,
  View
} from "react-native";

type Tab = "Overview" | "Approvals" | "Workflows" | "Agents" | "Settings";
type JsonRecord = Record<string, unknown>;

const TABS: Tab[] = ["Overview", "Approvals", "Workflows", "Agents", "Settings"];
const API_URL_KEY = "video-agent-api-url";
const DEFAULT_API_URL = Platform.OS === "android" ? "http://10.0.2.2:8080" : "http://localhost:8080";

function record(value: unknown): JsonRecord {
  return value !== null && typeof value === "object" && !Array.isArray(value)
    ? (value as JsonRecord)
    : {};
}

function valueText(value: unknown, fallback = ""): string {
  return typeof value === "string" || typeof value === "number" ? String(value) : fallback;
}

function numberValue(value: unknown): number | undefined {
  if (typeof value === "number" && Number.isFinite(value)) return value;
  if (typeof value === "string" && value.trim() !== "") {
    const parsed = Number(value);
    if (Number.isFinite(parsed)) return parsed;
  }
  return undefined;
}

function list(value: unknown, keys: string[] = []): JsonRecord[] {
  if (Array.isArray(value)) return value.map(record);
  const object = record(value);
  for (const key of keys) {
    if (Array.isArray(object[key])) return (object[key] as unknown[]).map(record);
  }
  for (const key of ["items", "data", "results", "jobs", "approvals", "agents", "videos"]) {
    if (Array.isArray(object[key])) return (object[key] as unknown[]).map(record);
  }
  return [];
}

function jobId(job: JsonRecord): string {
  return valueText(job.jobId ?? job.id);
}

function preview(value: string, limit = 900): string {
  return value.length <= limit ? value : `${value.slice(0, limit - 1)}…`;
}

function formatInr(value: unknown): string {
  const amount = numberValue(value);
  return amount === undefined
    ? "—"
    : new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR",
        maximumFractionDigits: amount % 1 === 0 ? 0 : 2
      }).format(amount);
}

function formatStatus(value: unknown): string {
  const status = valueText(value, "Unknown");
  return status
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}

function errorText(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const response = record(error.response?.data);
    return valueText(
      response.message ?? response.error,
      error.response
        ? `Request failed (${error.response.status}). Check the backend and API URL.`
        : "Could not reach the backend. Check the API URL in Settings."
    );
  }
  return error instanceof Error ? error.message : "Something went wrong.";
}

function endpoint(baseUrl: string, path: string): string {
  return `${baseUrl.trim().replace(/\/+$/, "")}${path}`;
}

function SectionTitle({ children }: { children: string }) {
  return <Text style={styles.sectionTitle}>{children}</Text>;
}

function Card({ children }: { children: React.ReactNode }) {
  return <View style={styles.card}>{children}</View>;
}

function ActionButton({
  label,
  onPress,
  disabled = false,
  secondary = false
}: {
  label: string;
  onPress: () => void;
  disabled?: boolean;
  secondary?: boolean;
}) {
  return (
    <Pressable
      accessibilityRole="button"
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        secondary && styles.secondaryButton,
        (disabled || pressed) && styles.buttonDisabled
      ]}
    >
      <Text style={[styles.buttonText, secondary && styles.secondaryButtonText]}>{label}</Text>
    </Pressable>
  );
}

function Field({
  label,
  value,
  onChangeText,
  placeholder,
  multiline = false,
  autoCapitalize = "sentences"
}: {
  label: string;
  value: string;
  onChangeText: (value: string) => void;
  placeholder: string;
  multiline?: boolean;
  autoCapitalize?: "none" | "sentences" | "words" | "characters";
}) {
  return (
    <View style={styles.field}>
      <Text style={styles.fieldLabel}>{label}</Text>
      <TextInput
        accessibilityLabel={label}
        autoCapitalize={autoCapitalize}
        multiline={multiline}
        onChangeText={onChangeText}
        placeholder={placeholder}
        placeholderTextColor={COLORS.muted}
        style={[styles.input, multiline && styles.multilineInput]}
        value={value}
      />
    </View>
  );
}

const COLORS = {
  background: "#f3f6fb",
  ink: "#142238",
  muted: "#68778d",
  blue: "#2457d6",
  border: "#e1e8f1",
  white: "#ffffff",
  green: "#147a55",
  red: "#ad3545"
};

export default function App() {
  const [tab, setTab] = useState<Tab>("Overview");
  const [apiBaseUrl, setApiBaseUrl] = useState(DEFAULT_API_URL);
  const [settingsDraft, setSettingsDraft] = useState(DEFAULT_API_URL);
  const [ready, setReady] = useState(false);
  const [overview, setOverview] = useState<JsonRecord | null>(null);
  const [approvals, setApprovals] = useState<JsonRecord[]>([]);
  const [agents, setAgents] = useState<JsonRecord[]>([]);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [topic, setTopic] = useState("");
  const [durationSeconds, setDurationSeconds] = useState("10");
  const [jobIdDraft, setJobIdDraft] = useState("");
  const [job, setJob] = useState<JsonRecord | null>(null);
  const [rejectReasons, setRejectReasons] = useState<Record<string, string>>({});

  useEffect(() => {
    let active = true;
    AsyncStorage.getItem(API_URL_KEY)
      .then((savedUrl) => {
        if (active && savedUrl) {
          setApiBaseUrl(savedUrl);
          setSettingsDraft(savedUrl);
        }
      })
      .catch((storageError: unknown) => {
        if (active) setError(`Could not load saved settings: ${errorText(storageError)}`);
      })
      .finally(() => {
        if (active) setReady(true);
      });
    return () => {
      active = false;
    };
  }, []);

  const normalizedUrl = useMemo(() => apiBaseUrl.trim().replace(/\/+$/, ""), [apiBaseUrl]);

  const refresh = useCallback(async () => {
    if (!ready || tab === "Settings") return;
    setLoading(true);
    setError("");
    try {
      if (tab === "Overview") {
        const response = await axios.get(endpoint(normalizedUrl, "/api/dashboard/overview"), {
          timeout: 120_000
        });
        setOverview(record(response.data));
      } else if (tab === "Approvals") {
        const response = await axios.get(endpoint(normalizedUrl, "/api/dashboard/approvals"), {
          timeout: 120_000
        });
        setApprovals(list(response.data, ["approvals", "pendingJobs"]));
      } else if (tab === "Agents") {
        const response = await axios.get(endpoint(normalizedUrl, "/api/dashboard/agents"), {
          timeout: 120_000
        });
        setAgents(list(response.data, ["agents"]));
      }
    } catch (requestError) {
      setError(errorText(requestError));
    } finally {
      setLoading(false);
    }
  }, [normalizedUrl, ready, tab]);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const loadJob = useCallback(
    async (id: string) => {
      const cleanId = id.trim();
      if (!cleanId) {
        setError("Enter a job ID first.");
        return;
      }
      setBusy("job");
      setError("");
      setNotice("");
      try {
        const response = await axios.get(
          endpoint(normalizedUrl, `/api/pipeline/${encodeURIComponent(cleanId)}`),
          { timeout: 120_000 }
        );
        setJob(record(response.data));
        setJobIdDraft(cleanId);
      } catch (requestError) {
        setError(errorText(requestError));
      } finally {
        setBusy("");
      }
    },
    [normalizedUrl]
  );

  const createJob = useCallback(async () => {
    if (!topic.trim()) {
      setError("Enter a topic to start a video workflow.");
      return;
    }
    setBusy("create");
    setError("");
    setNotice("");
    setJob(null);
    try {
      const response = await axios.post(
        endpoint(normalizedUrl, "/api/pipeline/run"),
        { topic: topic.trim(), durationSeconds: Number(durationSeconds) },
        { timeout: 120_000 }
      );
      const createdId = valueText(record(response.data).jobId);
      if (!createdId) throw new Error("The backend did not return a job ID.");
      setJobIdDraft(createdId);
      setNotice(`Workflow started: ${createdId}`);
      await loadJob(createdId);
    } catch (requestError) {
      setError(errorText(requestError));
    } finally {
      setBusy("");
    }
  }, [loadJob, normalizedUrl, topic]);

  const runJobAction = useCallback(
    async (action: "approve" | "resume" | "post" | "reject", id: string, reason?: string) => {
      setBusy(`${action}-${id}`);
      setError("");
      setNotice("");
      try {
        const path = `/api/pipeline/${encodeURIComponent(id)}/${action}`;
        const response = await axios.post(
          endpoint(normalizedUrl, path),
          action === "reject" ? { reason: reason?.trim(), stage: "SCRIPT" } : undefined,
          { timeout: 120_000 }
        );
        if (tab === "Approvals") {
          setApprovals((current) => current.filter((approval) => jobId(approval) !== id));
        }
        if (jobId(job ?? {}) === id) setJob(record(response.data));
        const actionLabel = {
          approve: "approved",
          reject: "sent back to the script stage",
          resume: "resumed",
          post: "posted"
        }[action];
        setNotice(`Job ${actionLabel}.`);
        if (action === "approve" || action === "reject") {
          const approvalResponse = await axios.get(
            endpoint(normalizedUrl, "/api/dashboard/approvals"),
            { timeout: 120_000 }
          );
          setApprovals(list(approvalResponse.data, ["approvals", "pendingJobs"]));
        }
      } catch (requestError) {
        setError(errorText(requestError));
      } finally {
        setBusy("");
      }
    },
    [job, normalizedUrl, tab]
  );

  const saveSettings = useCallback(async () => {
    const value = settingsDraft.trim().replace(/\/+$/, "");
    if (!/^https?:\/\/\S+$/i.test(value)) {
      setError("Enter a full backend address, including http:// or https://.");
      return;
    }
    setBusy("settings");
    setError("");
    setNotice("");
    try {
      await AsyncStorage.setItem(API_URL_KEY, value);
      setApiBaseUrl(value);
      setNotice("Backend address saved.");
    } catch (storageError) {
      setError(`Could not save settings: ${errorText(storageError)}`);
    } finally {
      setBusy("");
    }
  }, [settingsDraft]);

  const testConnection = useCallback(async () => {
    const value = settingsDraft.trim().replace(/\/+$/, "");
    if (!/^https?:\/\/\S+$/i.test(value)) {
      setError("Enter a full backend address, including http:// or https://.");
      return;
    }
    setBusy("connection");
    setError("");
    setNotice("");
    try {
      await axios.get(endpoint(value, "/api/dashboard/overview"), { timeout: 15_000 });
      setNotice("Connection successful. The backend is reachable.");
    } catch (requestError) {
      setError(errorText(requestError));
    } finally {
      setBusy("");
    }
  }, [settingsDraft]);

  const metric = (label: string, value: string) => (
    <View key={label} style={styles.metric}>
      <Text style={styles.metricLabel}>{label}</Text>
      <Text style={styles.metricValue}>{value}</Text>
    </View>
  );

  const renderJob = (item: JsonRecord, approval = false) => {
    const id = jobId(item);
    const title = valueText(item.title ?? item.topic, "Untitled video");
    const prompt = valueText(item.videoPrompt ?? item.prompt);
    const isBusy = busy.endsWith(`-${id}`);
    const reason = rejectReasons[id] ?? "";
    return (
      <Card key={id || title}>
        <Text style={styles.cardTitle}>{title}</Text>
        {item.title && item.topic ? <Text style={styles.bodyText}>Topic: {valueText(item.topic)}</Text> : null}
        <Text style={styles.status}>{formatStatus(item.status ?? (approval ? "WAITING_APPROVAL" : ""))}</Text>
        <Text style={styles.bodyText}>Job ID: {id || "Not available"}</Text>
        {item.qcVerdict || item.qcReport ? (
          <Text style={styles.bodyText}>QC: {valueText(item.qcVerdict ?? item.qcReport)}</Text>
        ) : null}
        {item.copyrightRisk ? (
          <Text style={styles.bodyText}>Copyright risk: {valueText(item.copyrightRisk)}</Text>
        ) : null}
        {numberValue(item.estimatedCostInr) !== undefined ? (
          <Text style={styles.bodyText}>Estimated cost: {formatInr(item.estimatedCostInr)}</Text>
        ) : null}
        {prompt ? (
          <View style={styles.previewBox}>
            <Text style={styles.fieldLabel}>Video prompt preview (up to 900 characters)</Text>
            <Text style={styles.previewText}>{preview(prompt)}</Text>
          </View>
        ) : null}
        {id ? (
          <View style={styles.buttonRow}>
            <ActionButton label="Open workflow" onPress={() => {
              setTab("Workflows");
              setJobIdDraft(id);
              void loadJob(id);
            }} secondary />
            {approval ? (
              <>
                <ActionButton
                  label={isBusy ? "Working…" : "Approve"}
                  onPress={() => void runJobAction("approve", id)}
                  disabled={Boolean(busy)}
                />
              </>
            ) : null}
          </View>
        ) : null}
        {approval && id ? (
          <View style={styles.rejectBox}>
            <Field
              label="Rejection reason"
              onChangeText={(text) => setRejectReasons((current) => ({ ...current, [id]: text }))}
              placeholder="Explain what should be improved"
              value={reason}
            />
            <ActionButton
              label={isBusy ? "Working…" : "Reject to script"}
              onPress={() => {
                if (!reason.trim()) {
                  setError("Enter a reason before rejecting a job.");
                  return;
                }
                void runJobAction("reject", id, reason);
              }}
              disabled={Boolean(busy)}
              secondary
            />
          </View>
        ) : null}
      </Card>
    );
  };

  const renderWorkflow = () => {
    if (!job) return null;
    const id = jobId(job) || jobIdDraft;
    const status = valueText(job.status).toUpperCase();
    const prompt = valueText(job.videoPrompt ?? job.prompt);
    return (
      <Card>
        <Text style={styles.cardTitle}>{valueText(job.title ?? job.topic, "Video workflow")}</Text>
        <Text style={styles.status}>{formatStatus(status)}</Text>
        <Text style={styles.bodyText}>Job ID: {id}</Text>
        {job.script ? (
          <View style={styles.previewBox}>
            <Text style={styles.fieldLabel}>Script preview</Text>
            <Text style={styles.previewText}>{preview(valueText(job.script))}</Text>
          </View>
        ) : null}
        {prompt ? (
          <View style={styles.previewBox}>
            <Text style={styles.fieldLabel}>Video prompt preview (up to 900 characters)</Text>
            <Text style={styles.previewText}>{preview(prompt)}</Text>
          </View>
        ) : null}
        {job.description ? (
          <View style={styles.previewBox}>
            <Text style={styles.fieldLabel}>Description</Text>
            <Text style={styles.previewText}>{preview(valueText(job.description))}</Text>
          </View>
        ) : null}
        {job.error ? <Text style={styles.errorText}>{valueText(job.error)}</Text> : null}
        <View style={styles.buttonRow}>
          <ActionButton
            label="Refresh job"
            onPress={() => void loadJob(id)}
            disabled={Boolean(busy)}
            secondary
          />
          {status.includes("WAITING_APPROVAL") ? (
            <ActionButton
              label="Approve"
              onPress={() => void runJobAction("approve", id)}
              disabled={Boolean(busy)}
            />
          ) : null}
          {status === "APPROVED" ? (
            <ActionButton
              label="Post video"
              onPress={() => void runJobAction("post", id)}
              disabled={Boolean(busy)}
            />
          ) : null}
          {status.includes("VIDEO_READY") || status.includes("BLOCK") ? (
            <ActionButton
              label="Resume"
              onPress={() => void runJobAction("resume", id)}
              disabled={Boolean(busy)}
              secondary
            />
          ) : null}
        </View>
      </Card>
    );
  };

  const renderContent = () => {
    if (tab === "Overview") {
      const statusCounts = record(overview?.jobsByStatus);
      const total = numberValue(overview?.totalJobs) ?? 0;
      const countStatuses = Object.entries(statusCounts);
      return (
        <>
          <SectionTitle>Today at a glance</SectionTitle>
          <View style={styles.metrics}>
            {metric("Total jobs", String(total))}
            {metric("Today's cost", formatInr(overview?.todayCostInr))}
            {metric("Flow credits", valueText(overview?.todayFlowCredits, "0"))}
            {metric("Registered agents", valueText(overview?.registeredAgents, "—"))}
          </View>
          <SectionTitle>Jobs by status</SectionTitle>
          {countStatuses.length ? (
            countStatuses.map(([name, count]) => (
              <Card key={name}>
                <View style={styles.rowBetween}>
                  <Text style={styles.bodyText}>{formatStatus(name)}</Text>
                  <Text style={styles.cardTitle}>{valueText(count)}</Text>
                </View>
              </Card>
            ))
          ) : (
            <Card><Text style={styles.bodyText}>No workflow data available yet.</Text></Card>
          )}
          {numberValue(overview?.dailyBudgetInr) !== undefined ? (
            <Card><Text style={styles.bodyText}>Daily budget: {formatInr(overview?.dailyBudgetInr)}</Text></Card>
          ) : null}
        </>
      );
    }

    if (tab === "Approvals") {
      return (
        <>
          <SectionTitle>Waiting for your review</SectionTitle>
          {approvals.length ? approvals.map((item) => renderJob(item, true)) : (
            <Card><Text style={styles.bodyText}>No videos are waiting for approval.</Text></Card>
          )}
        </>
      );
    }

    if (tab === "Workflows") {
      return (
        <>
          <SectionTitle>Start a video workflow</SectionTitle>
          <Card>
            <Field
              label="Video topic"
              onChangeText={setTopic}
              placeholder="What should this video be about?"
              value={topic}
              multiline
            />
            <Field
              label="Duration (seconds, 10–7200)"
              onChangeText={setDurationSeconds}
              placeholder="10"
              value={durationSeconds}
            />
            <ActionButton
              label={busy === "create" ? "Starting…" : "Create workflow"}
              onPress={() => void createJob()}
              disabled={Boolean(busy)}
            />
          </Card>
          <SectionTitle>Open an existing workflow</SectionTitle>
          <Card>
            <Field
              autoCapitalize="none"
              label="Job ID"
              onChangeText={setJobIdDraft}
              placeholder="Paste a job ID"
              value={jobIdDraft}
            />
            <ActionButton
              label={busy === "job" ? "Loading…" : "Load workflow"}
              onPress={() => void loadJob(jobIdDraft)}
              disabled={Boolean(busy)}
              secondary
            />
          </Card>
          {renderWorkflow()}
        </>
      );
    }

    if (tab === "Agents") {
      return (
        <>
          <SectionTitle>Registered agents</SectionTitle>
          {agents.length ? agents.map((agent, index) => (
            <Card key={valueText(agent.name ?? agent.agentName, String(index))}>
              <Text style={styles.cardTitle}>{valueText(agent.name ?? agent.agentName ?? agent.className, "Agent")}</Text>
              <Text style={styles.bodyText}>{valueText(agent.description ?? agent.role, "No description")}</Text>
              <Text style={styles.status}>
                {valueText(agent.health ?? agent.status, agent.healthy === false ? "Unhealthy" : "Registered")}
              </Text>
            </Card>
          )) : (
            <Card><Text style={styles.bodyText}>No agent information is available.</Text></Card>
          )}
        </>
      );
    }

    return (
      <>
        <SectionTitle>Backend connection</SectionTitle>
        <Card>
          <Text style={styles.bodyText}>
            Enter the backend address this device can reach. Android emulators use 10.0.2.2 for your computer; a physical phone needs your computer’s LAN IP address.
          </Text>
          <Field
            autoCapitalize="none"
            label="API base URL"
            onChangeText={setSettingsDraft}
            placeholder="http://192.168.1.10:8080"
            value={settingsDraft}
          />
          <View style={styles.buttonRow}>
            <ActionButton
              label={busy === "settings" ? "Saving…" : "Save address"}
              onPress={() => void saveSettings()}
              disabled={Boolean(busy)}
            />
            <ActionButton
              label={busy === "connection" ? "Testing…" : "Test connection"}
              onPress={() => void testConnection()}
              disabled={Boolean(busy)}
              secondary
            />
          </View>
          <Text style={styles.hint}>
            Keep the backend running and allow connections from your local network. Do not use localhost on a physical phone.
          </Text>
        </Card>
      </>
    );
  };

  return (
    <SafeAreaView style={styles.safeArea}>
      <StatusBar barStyle="dark-content" />
      <KeyboardAvoidingView
        behavior={Platform.OS === "ios" ? "padding" : undefined}
        style={styles.container}
      >
        <View style={styles.header}>
          <Text style={styles.brand}>VIDEO AGENT</Text>
          <Text style={styles.heading}>{tab}</Text>
        </View>
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.tabBar}
        >
          {TABS.map((item) => (
            <Pressable
              accessibilityRole="tab"
              accessibilityState={{ selected: tab === item }}
              key={item}
              onPress={() => {
                setError("");
                setNotice("");
                setTab(item);
              }}
              style={[styles.tab, tab === item && styles.selectedTab]}
            >
              <Text style={[styles.tabText, tab === item && styles.selectedTabText]}>{item}</Text>
            </Pressable>
          ))}
        </ScrollView>
        <ScrollView
          contentContainerStyle={styles.content}
          keyboardShouldPersistTaps="handled"
          refreshControl={
            tab === "Settings" ? undefined : (
              <RefreshControl refreshing={loading} onRefresh={() => void refresh()} tintColor={COLORS.blue} />
            )
          }
        >
          {error ? (
            <View style={styles.errorBox}>
              <Text style={styles.errorText}>{error}</Text>
              <ActionButton label="Open settings" onPress={() => setTab("Settings")} secondary />
            </View>
          ) : null}
          {notice ? <Text style={styles.noticeText}>{notice}</Text> : null}
          {loading && tab !== "Settings" && !overview && tab === "Overview" ? (
            <ActivityIndicator color={COLORS.blue} size="large" />
          ) : null}
          {ready ? renderContent() : <ActivityIndicator color={COLORS.blue} size="large" />}
          <Text style={styles.footer}>Connected to {normalizedUrl}</Text>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { backgroundColor: COLORS.background, flex: 1 },
  container: { flex: 1 },
  header: { paddingHorizontal: 20, paddingTop: 12, paddingBottom: 8 },
  brand: { color: COLORS.blue, fontSize: 11, fontWeight: "800", letterSpacing: 1.6 },
  heading: { color: COLORS.ink, fontSize: 28, fontWeight: "800", marginTop: 3 },
  tabBar: { gap: 8, paddingHorizontal: 16, paddingVertical: 10 },
  tab: { backgroundColor: COLORS.white, borderColor: COLORS.border, borderRadius: 18, borderWidth: 1, paddingHorizontal: 15, paddingVertical: 9 },
  selectedTab: { backgroundColor: COLORS.blue, borderColor: COLORS.blue },
  tabText: { color: COLORS.muted, fontSize: 13, fontWeight: "700" },
  selectedTabText: { color: COLORS.white },
  content: { gap: 12, padding: 16, paddingBottom: 36 },
  sectionTitle: { color: COLORS.ink, fontSize: 17, fontWeight: "800", marginTop: 8 },
  card: { backgroundColor: COLORS.white, borderColor: COLORS.border, borderRadius: 18, borderWidth: 1, gap: 10, padding: 16 },
  metrics: { flexDirection: "row", flexWrap: "wrap", gap: 10 },
  metric: { backgroundColor: COLORS.white, borderColor: COLORS.border, borderRadius: 16, borderWidth: 1, flexGrow: 1, minWidth: "46%", padding: 14 },
  metricLabel: { color: COLORS.muted, fontSize: 12, fontWeight: "600" },
  metricValue: { color: COLORS.ink, fontSize: 20, fontWeight: "800", marginTop: 6 },
  cardTitle: { color: COLORS.ink, fontSize: 16, fontWeight: "800" },
  bodyText: { color: COLORS.muted, fontSize: 14, lineHeight: 21 },
  status: { color: COLORS.blue, fontSize: 12, fontWeight: "800", textTransform: "uppercase" },
  rowBetween: { alignItems: "center", flexDirection: "row", justifyContent: "space-between" },
  field: { gap: 7 },
  fieldLabel: { color: COLORS.ink, fontSize: 13, fontWeight: "700" },
  input: { backgroundColor: COLORS.white, borderColor: COLORS.border, borderRadius: 12, borderWidth: 1, color: COLORS.ink, fontSize: 15, minHeight: 48, paddingHorizontal: 12, paddingVertical: 11 },
  multilineInput: { minHeight: 100, textAlignVertical: "top" },
  button: { alignItems: "center", alignSelf: "flex-start", backgroundColor: COLORS.blue, borderRadius: 12, justifyContent: "center", minHeight: 42, paddingHorizontal: 15, paddingVertical: 10 },
  secondaryButton: { backgroundColor: "#edf2ff", borderColor: "#d8e2ff", borderWidth: 1 },
  buttonDisabled: { opacity: 0.55 },
  buttonText: { color: COLORS.white, fontSize: 13, fontWeight: "800" },
  secondaryButtonText: { color: COLORS.blue },
  buttonRow: { flexDirection: "row", flexWrap: "wrap", gap: 9 },
  previewBox: { backgroundColor: "#f7f9fc", borderRadius: 12, gap: 7, padding: 12 },
  previewText: { color: COLORS.ink, fontSize: 13, lineHeight: 20 },
  rejectBox: { borderTopColor: COLORS.border, borderTopWidth: 1, gap: 10, paddingTop: 12 },
  errorBox: { backgroundColor: "#fff0f1", borderRadius: 14, gap: 10, padding: 13 },
  errorText: { color: COLORS.red, fontSize: 14, lineHeight: 20 },
  noticeText: { backgroundColor: "#e9f7f0", borderRadius: 12, color: COLORS.green, fontSize: 14, padding: 12 },
  hint: { color: COLORS.muted, fontSize: 12, lineHeight: 18 },
  footer: { color: COLORS.muted, fontSize: 11, marginTop: 8, textAlign: "center" }
});
