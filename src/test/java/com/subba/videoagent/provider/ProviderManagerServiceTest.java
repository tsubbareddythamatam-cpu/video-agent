package com.subba.videoagent.provider;

import com.subba.videoagent.agent.CostControlAgent;
import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.util.List;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProviderManagerServiceTest {

    private final CostControlAgent costControl = mock(CostControlAgent.class);

    @TempDir
    Path workDir;

    private static ProviderAdapter adapter(String name, boolean available, String reply) {
        ProviderAdapter a = mock(ProviderAdapter.class);
        when(a.name()).thenReturn(name);
        when(a.available()).thenReturn(available);
        if (reply != null) {
            when(a.chat(any(), anyString())).thenReturn(reply);
        }
        return a;
    }

    private static ProviderAdapter failing(String name) {
        ProviderAdapter a = mock(ProviderAdapter.class);
        when(a.name()).thenReturn(name);
        when(a.available()).thenReturn(true);
        when(a.chat(anyString(), anyString())).thenThrow(new RuntimeException(name + " is down"));
        return a;
    }

    private ProviderManagerService manager(List<ProviderAdapter> adapters, String order) {
        return new ProviderManagerService(adapters, costControl, order);
    }

    @Test
    void firstAvailableProviderServesAndIsRecorded() {
        ProviderAdapter gemini = adapter("gemini", true, "hello");
        ProviderManagerService m = manager(List.of(gemini), "gemini");

        assertThat(m.chat("sys", "user")).isEqualTo("hello");
        assertThat(m.lastProviderUsed()).isEqualTo("gemini");
        verify(costControl).noteProviderUse("gemini");
    }

    @Test
    void unavailableProvidersAreSkippedWithoutBeingCalled() {
        ProviderAdapter gemini = adapter("gemini", false, null);
        ProviderAdapter openai = adapter("openai", true, "from openai");
        ProviderManagerService m = manager(List.of(gemini, openai), "gemini,openai");

        assertThat(m.chat(null, "hi")).isEqualTo("from openai");
        verify(gemini, never()).chat(anyString(), anyString());
    }

    @Test
    void failureFailsOverToTheNextProvider() {
        ProviderAdapter gemini = failing("gemini");
        ProviderAdapter claude = adapter("claude", true, "from claude");
        ProviderManagerService m = manager(List.of(gemini, claude), "gemini,claude");

        assertThat(m.chat("s", "u")).isEqualTo("from claude");
        assertThat(m.lastProviderUsed()).isEqualTo("claude");
        verify(costControl).noteProviderUse("claude");
        verify(costControl, never()).noteProviderUse("gemini");
    }

    @Test
    void allProvidersDownThrowsWithFailureList() {
        ProviderManagerService m = manager(
                List.of(failing("gemini"), failing("openai")), "gemini,openai");

        assertThatThrownBy(() -> m.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No AI provider could serve this call")
                .hasMessageContaining("gemini: gemini is down")
                .hasMessageContaining("openai: openai is down");
    }

    @Test
    void noProviderConfiguredThrowsFast() {
        ProviderManagerService m = manager(
                List.of(adapter("gemini", false, null)), "gemini");

        assertThatThrownBy(() -> m.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GEMINI_FREE_API_KEY");
    }

    @Test
    void configuredOrderBeatsBeanOrder() {
        ProviderAdapter gemini = adapter("gemini", true, "g");
        ProviderAdapter ollama = adapter("ollama", true, "o");
        ProviderManagerService m = manager(List.of(gemini, ollama), "ollama,gemini");

        assertThat(m.activeProviders()).containsExactly("ollama", "gemini");
        assertThat(m.chat("s", "u")).isEqualTo("o");
    }

    @Test
    void adaptersMissingFromTheOrderAreAppendedLast() {
        ProviderAdapter gemini = adapter("gemini", true, "g");
        ProviderAdapter extra = adapter("extra", true, "e");
        ProviderManagerService m = manager(List.of(extra, gemini), "gemini");

        assertThat(m.providerAvailability().keySet())
                .containsExactly("gemini", "extra");
    }

    @Test
    void unknownNamesInTheOrderAreIgnored() {
        ProviderAdapter gemini = adapter("gemini", true, "g");
        ProviderManagerService m = manager(List.of(gemini), "nope, gemini ,");

        assertThat(m.activeProviders()).containsExactly("gemini");
    }

    @Test
    void availabilityMapReflectsConfiguration() {
        ProviderManagerService m = manager(List.of(
                adapter("gemini", true, "g"),
                adapter("openai", false, null)), "gemini,openai");

        assertThat(m.providerAvailability())
                .containsEntry("gemini", true)
                .containsEntry("openai", false);
        assertThat(m.activeProviders()).containsExactly("gemini");
    }

    @Test
    void jobOverloadDelegatesToTheSameChain() {
        ProviderAdapter gemini = adapter("gemini", true, "hi");
        ProviderManagerService m = manager(List.of(gemini), "gemini");

        assertThat(m.chat(new VideoJob("t"), "s", "u")).isEqualTo("hi");
    }

    @Test
    void exhaustedConfiguredFreeQuotaThrowsPauseSignal() {
        ProviderAdapter gemini = adapter("gemini", true, "ok");
        FreeQuotaService quota = new FreeQuotaService(
                2, 1, 2, 2, 2, 2, 100, -1, workDir.toString());
        ProviderManagerService manager = new ProviderManagerService(
                List.of(gemini), costControl, "gemini", quota);

        assertThat(manager.chat(null, "prompt")).isEqualTo("ok");
        assertThatThrownBy(() -> manager.chat(null, "prompt"))
                .isInstanceOf(FreeQuotaExhaustedException.class)
                .hasMessageContaining("All configured free AI providers are exhausted");
        verify(gemini, times(1)).chat(any(), anyString());
    }
}
