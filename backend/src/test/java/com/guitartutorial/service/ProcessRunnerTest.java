package com.guitartutorial.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProcessRunnerTest {

    private final ProcessRunner runner = new ProcessRunner();

    @Test
    void returnsOutputOnSuccess() throws Exception {
        assertThat(runner.run(List.of("sh", "-c", "echo hello; echo world >&2"), Duration.ofSeconds(10), "t"))
                .isEqualTo("hello\nworld");
    }

    @Test
    void failsOnNonZeroExitWithOutputTail() {
        assertThatThrownBy(() -> runner.run(List.of("sh", "-c", "echo boom; exit 3"), Duration.ofSeconds(10), "t"))
                .isInstanceOf(ProcessRunner.ProcessFailedException.class)
                .hasMessageContaining("exited with code 3")
                .hasMessageContaining("boom");
    }

    @Test
    void killsProcessesThatExceedTheTimeout() {
        long start = System.nanoTime();
        assertThatThrownBy(() -> runner.run(List.of("sh", "-c", "sleep 30"), Duration.ofMillis(300), "t"))
                .isInstanceOf(ProcessRunner.ProcessFailedException.class)
                .hasMessageContaining("timed out");
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(10));
    }
}
