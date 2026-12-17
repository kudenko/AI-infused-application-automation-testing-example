package com.demo.e2e.v2.performance;

import com.demo.e2e.client.LlmAgentApiClient;
import com.demo.e2e.v2.support.E2eV2TestBase;
import io.qameta.allure.Allure;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Response-latency thresholds for /api/v1/chat, measured separately for plain-chat
 * and tool-calling (weather lookup) requests - p50/p95 over repeated calls.
 * Thresholds come from application.yml (llm-agent.performance.*), overridable via
 * PLAIN_CHAT_P95_MS / TOOL_CALL_P95_MS env vars.
 */
class ChatLatencyPerformanceTest extends E2eV2TestBase {

    private static final int SAMPLE_SIZE = 10;

    @Autowired
    private LlmAgentApiClient apiClient;

    @Value("${llm-agent.performance.plain-chat-p95-ms:4000}")
    private long plainChatP95ThresholdMs;

    @Value("${llm-agent.performance.tool-call-p95-ms:10000}")
    private long toolCallP95ThresholdMs;

    @Test
    void plainChatLatencyStaysUnderP95Threshold() {
        List<Long> samples = measureLatencies("v2-perf-plain", "What is 7 plus 5?", SAMPLE_SIZE);
        assertLatencyWithinThreshold("plain chat", samples, plainChatP95ThresholdMs);
    }

    @Test
    void toolCallingChatLatencyStaysUnderP95Threshold() {
        List<Long> samples = measureLatencies("v2-perf-tool", "What should I wear in Kyiv today?", SAMPLE_SIZE);
        assertLatencyWithinThreshold("tool-calling chat", samples, toolCallP95ThresholdMs);
    }

    private List<Long> measureLatencies(String chatIdPrefix, String message, int sampleSize) {
        List<Long> durationsMs = new ArrayList<>();
        for (int i = 0; i < sampleSize; i++) {
            String chatId = chatIdPrefix + "-" + i;
            apiClient.clear(chatId);

            long start = System.nanoTime();
            apiClient.chat(chatId, message);
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            durationsMs.add(elapsedMs);
        }
        return durationsMs;
    }

    private void assertLatencyWithinThreshold(String label, List<Long> samples, long p95ThresholdMs) {
        List<Long> sorted = new ArrayList<>(samples);
        Collections.sort(sorted);

        long p50 = percentile(sorted, 50);
        long p95 = percentile(sorted, 95);

        Allure.addAttachment(label + " latency samples (ms)", sorted.toString());
        Allure.addAttachment(label + " p50/p95 (ms)", "p50=" + p50 + " p95=" + p95 + " threshold=" + p95ThresholdMs);

        assertThat(p95)
                .as("%s p95 latency (ms) - samples: %s", label, sorted)
                .isLessThanOrEqualTo(p95ThresholdMs);
    }

    private long percentile(List<Long> sortedSamples, int percentile) {
        int index = (int) Math.ceil(percentile / 100.0 * sortedSamples.size()) - 1;
        index = Math.max(0, Math.min(index, sortedSamples.size() - 1));
        return sortedSamples.get(index);
    }
}
