package com.guitartutorial.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Runs an external command (the Python helper scripts) with a hard timeout. */
@Component
public class ProcessRunner {

    private static final Logger log = LoggerFactory.getLogger(ProcessRunner.class);
    private static final int TAIL_LINES = 20;

    public static class ProcessFailedException extends Exception {
        public ProcessFailedException(String message) {
            super(message);
        }
    }

    /**
     * Runs the command, draining its output on a separate thread so a chatty or hung
     * process can never block us past the timeout.
     *
     * @return the last lines of combined stdout/stderr
     * @throws ProcessFailedException on non-zero exit or timeout (with the output tail)
     */
    public String run(List<String> command, Duration timeout, String logPrefix)
            throws IOException, InterruptedException, ProcessFailedException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        Deque<String> tail = new ArrayDeque<>();

        Thread drainer = Thread.ofVirtual().start(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("[{}] {}", logPrefix, line);
                    synchronized (tail) {
                        tail.addLast(line);
                        if (tail.size() > TAIL_LINES) {
                            tail.removeFirst();
                        }
                    }
                }
            } catch (IOException ignored) {
                // stream closed when the process is killed
            }
        });

        boolean finished;
        try {
            finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            process.destroyForcibly();
            throw e;
        }
        if (!finished) {
            process.destroyForcibly();
            drainer.join(2000);
            throw new ProcessFailedException(logPrefix + " timed out after " + timeout.toMinutes() + " min");
        }
        drainer.join(2000);
        String output;
        synchronized (tail) {
            output = String.join("\n", tail);
        }
        if (process.exitValue() != 0) {
            throw new ProcessFailedException(logPrefix + " exited with code " + process.exitValue()
                    + (output.isBlank() ? "" : ":\n" + output));
        }
        return output;
    }
}
