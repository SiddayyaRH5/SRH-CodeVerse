package com.srhcodeverse.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Isolated Docker-only code execution sandbox.
 *
 * <p>Security invariant: untrusted user source code is NEVER executed directly
 * on the backend host. If Docker is unavailable, busy, fails to start, times
 * out, or hits resource limits, execution fails closed with a controlled error.
 */
@Service
public class DockerExecutionService {

    private static final Logger log = LoggerFactory.getLogger(DockerExecutionService.class);

    public static final String SANDBOX_UNAVAILABLE_MESSAGE =
            "Code execution sandbox is temporarily unavailable. Please try again later.";
    public static final String SANDBOX_BUSY_MESSAGE =
            "Code execution sandbox is currently busy. Please try again shortly.";
    public static final String OUTPUT_LIMIT_MESSAGE = "Output limit exceeded";
    public static final String TIME_LIMIT_MESSAGE = "Time Limit Exceeded";

    static final String JAVA_IMAGE = "eclipse-temurin:21-jdk";
    static final String PYTHON_IMAGE = "python:3.12-slim";
    static final String JAVASCRIPT_IMAGE = "node:22-slim";

    static final int MAX_OUTPUT_CHARS = 16_000;
    static final int MAX_BATCH_OUTPUT_CHARS = 128_000;
    static final int MAX_SOURCE_CODE_CHARS = 65_536;
    static final int MAX_TEST_CASES = 50;

    private final long timeoutSeconds;
    private final long memoryLimitMb;
    private final int cpuLimit;
    private final int pidsLimit;
    private final long acquireTimeoutMs;
    private final Semaphore concurrencyLimiter;
    private final DockerCommandRunner commandRunner;

    public record DockerResult(
            boolean success,
            String output,
            String error,
            long runtimeMs,
            boolean timedOut) {
    }

    public record BatchDockerResult(
            boolean compiled,
            String compileError,
            List<DockerResult> results,
            long runtimeMs) {
    }

    record CommandOutcome(
            boolean started,
            boolean timedOut,
            boolean outputTruncated,
            int exitCode,
            String output,
            String errorMessage) {
    }

    /** Seam for deterministic unit testing without invoking Docker or host compilers. */
    interface DockerCommandRunner {
        boolean isDockerAvailable();

        CommandOutcome run(
                List<String> command,
                String stdinData,
                long timeoutSeconds,
                int maxOutputChars,
                String containerName);

        void forceRemoveContainer(String containerName);
    }

    /** Default no-arg constructor preserved for standalone tests/callers. */
    public DockerExecutionService() {
        this(25, 128, 1, 64, 4, 5_000, new ProcessDockerCommandRunner());
    }

    @Autowired
    public DockerExecutionService(
            @Value("${codeverse.execution.timeout-seconds:25}") long timeoutSeconds,
            @Value("${codeverse.execution.memory-mb:128}") long memoryLimitMb,
            @Value("${codeverse.execution.cpus:1}") int cpuLimit,
            @Value("${codeverse.execution.pids-limit:64}") int pidsLimit,
            @Value("${codeverse.execution.max-concurrent:4}") int maxConcurrent,
            @Value("${codeverse.execution.acquire-timeout-ms:5000}") long acquireTimeoutMs) {
        this(
                Math.max(1, timeoutSeconds),
                Math.max(64, memoryLimitMb),
                Math.max(1, cpuLimit),
                Math.max(16, pidsLimit),
                Math.max(1, maxConcurrent),
                Math.max(100, acquireTimeoutMs),
                new ProcessDockerCommandRunner());
    }

    DockerExecutionService(
            long timeoutSeconds,
            long memoryLimitMb,
            int cpuLimit,
            int pidsLimit,
            int maxConcurrent,
            long acquireTimeoutMs,
            DockerCommandRunner commandRunner) {
        this.timeoutSeconds = timeoutSeconds;
        this.memoryLimitMb = memoryLimitMb;
        this.cpuLimit = cpuLimit;
        this.pidsLimit = pidsLimit;
        this.acquireTimeoutMs = acquireTimeoutMs;
        this.concurrencyLimiter = new Semaphore(Math.max(1, maxConcurrent), true);
        this.commandRunner = commandRunner;
    }

    public DockerResult execute(String sourceCode, String input) {
        if (sourceCode == null || sourceCode.isBlank()) {
            return failure("Java source code cannot be empty.");
        }
        if (sourceCode.length() > MAX_SOURCE_CODE_CHARS) {
            return failure("Source code exceeds the maximum allowed size.");
        }
        if (!commandRunner.isDockerAvailable()) {
            log.warn("Docker sandbox unavailable; rejecting single execution request (fail-closed).");
            return failure(SANDBOX_UNAVAILABLE_MESSAGE);
        }

        boolean acquired = false;
        Path hostSourceDir = null;
        String containerName = newContainerName();
        long start = System.nanoTime();

        try {
            acquired = concurrencyLimiter.tryAcquire(acquireTimeoutMs, TimeUnit.MILLISECONDS);
            if (!acquired) {
                return failure(SANDBOX_BUSY_MESSAGE);
            }

            hostSourceDir = Files.createTempDirectory("srh-codeverse-");
            Files.writeString(hostSourceDir.resolve("Main.java"), sourceCode, StandardCharsets.UTF_8);

            List<String> command = buildDockerRunCommand(
                    containerName,
                    hostSourceDir,
                    Math.min(pidsLimit, 32),
                    32,
                    JAVA_IMAGE,
                    "cp /input/Main.java /workspace/Main.java && javac -proc:none Main.java && java -Xms16m -Xmx64m Main");

            CommandOutcome outcome = commandRunner.run(
                    command,
                    input == null ? "" : input,
                    timeoutSeconds,
                    MAX_OUTPUT_CHARS,
                    containerName);

            if (!outcome.started()) {
                log.warn("Failed to start Docker container for execution: {}", outcome.errorMessage());
                return new DockerResult(false, "", SANDBOX_UNAVAILABLE_MESSAGE, elapsedMs(start), false);
            }

            if (outcome.timedOut()) {
                return new DockerResult(false, outcome.output(), TIME_LIMIT_MESSAGE, elapsedMs(start), true);
            }

            String output = outcome.output() == null ? "" : outcome.output().trim();
            if (outcome.outputTruncated() || output.length() >= MAX_OUTPUT_CHARS) {
                return new DockerResult(false, output, OUTPUT_LIMIT_MESSAGE, elapsedMs(start), false);
            }

            if (outcome.exitCode() != 0) {
                String error = output.isBlank() ? "Compilation or execution failed." : output;
                return new DockerResult(false, output, error, elapsedMs(start), false);
            }

            return new DockerResult(true, output, null, elapsedMs(start), false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failure("Execution was interrupted.");
        } catch (IOException e) {
            log.warn("Sandbox workspace error during single execution: {}", e.getMessage());
            return failure(SANDBOX_UNAVAILABLE_MESSAGE);
        } finally {
            if (acquired) {
                concurrencyLimiter.release();
            }
            if (hostSourceDir != null) {
                deleteDirectory(hostSourceDir);
            }
        }
    }

    public BatchDockerResult executeBatch(String sourceCode, List<String> inputs) {
        return executeBatch(sourceCode, inputs, "java");
    }

    public BatchDockerResult executeBatchJavaInternal(String sourceCode, List<String> inputs) {
        long start = System.nanoTime();
        if (!commandRunner.isDockerAvailable()) {
            log.warn("Docker sandbox unavailable; rejecting Java batch execution (fail-closed).");
            return new BatchDockerResult(false, SANDBOX_UNAVAILABLE_MESSAGE, List.of(), elapsedMs(start));
        }
        return executeJavaBatchChecked(sourceCode, inputs, start);
    }

    public BatchDockerResult executeBatch(String sourceCode, List<String> inputs, String language) {
        long start = System.nanoTime();
        String selected = language == null ? "java" : language.trim().toLowerCase(Locale.ROOT);

        if (!"java".equals(selected) && !"python".equals(selected) && !"javascript".equals(selected)) {
            return new BatchDockerResult(false, "Unsupported language: " + selected, List.of(), 0);
        }
        if (sourceCode == null || sourceCode.isBlank()) {
            return new BatchDockerResult(false, "Source code cannot be empty.", List.of(), 0);
        }
        if (sourceCode.length() > MAX_SOURCE_CODE_CHARS) {
            return new BatchDockerResult(false, "Source code exceeds the maximum allowed size.", List.of(), 0);
        }
        if (inputs == null || inputs.isEmpty()) {
            return new BatchDockerResult(false, "No test cases provided.", List.of(), 0);
        }
        if (inputs.size() > MAX_TEST_CASES) {
            return new BatchDockerResult(false, "Too many test cases provided.", List.of(), 0);
        }

        if (!commandRunner.isDockerAvailable()) {
            log.warn("Docker sandbox unavailable; rejecting {} batch execution (fail-closed).", selected);
            return new BatchDockerResult(false, SANDBOX_UNAVAILABLE_MESSAGE, List.of(), elapsedMs(start));
        }

        if ("java".equals(selected)) {
            return executeJavaBatchChecked(sourceCode, inputs, start);
        }

        return executeInterpretedBatchChecked(sourceCode, inputs, selected, start);
    }

    private BatchDockerResult executeJavaBatchChecked(String sourceCode, List<String> inputs, long start) {
        if (sourceCode == null || sourceCode.isBlank()) {
            return new BatchDockerResult(false, "Java source code cannot be empty.", List.of(), 0);
        }
        if (sourceCode.length() > MAX_SOURCE_CODE_CHARS) {
            return new BatchDockerResult(false, "Source code exceeds the maximum allowed size.", List.of(), 0);
        }
        if (inputs == null || inputs.isEmpty()) {
            return new BatchDockerResult(false, "No test cases provided.", List.of(), 0);
        }
        if (inputs.size() > MAX_TEST_CASES) {
            return new BatchDockerResult(false, "Too many test cases provided.", List.of(), 0);
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        String compileOkMarker = "__SRH_COMPILE_OK_" + token + "__";
        String compileErrMarker = "__SRH_COMPILE_ERR_" + token + "__";

        StringBuilder script = new StringBuilder();
        script.append("cp /input/Main.java /workspace/Main.java && ");
        script.append("if ! javac -proc:none Main.java 2>&1; then ");
        script.append("printf '\\n").append(compileErrMarker).append("\\n'; exit 0; fi; ");
        script.append("printf '\\n").append(compileOkMarker).append("\\n'; ");

        appendBatchCaseCommands(script, token, inputs.size(), "java -Xms16m -Xmx64m Main");

        return runBatchContainer(
                JAVA_IMAGE,
                "Main.java",
                sourceCode,
                inputs,
                token,
                compileOkMarker,
                compileErrMarker,
                true,
                script.toString(),
                start);
    }

    private BatchDockerResult executeInterpretedBatchChecked(
            String sourceCode,
            List<String> inputs,
            String language,
            long start) {
        String image = "python".equals(language) ? PYTHON_IMAGE : JAVASCRIPT_IMAGE;
        String sourceFile = "python".equals(language) ? "Main.py" : "Main.js";
        String interpreterCmd = "python".equals(language)
                ? "python3 -u /input/Main.py"
                : "node /input/Main.js";
        String token = UUID.randomUUID().toString().replace("-", "");

        StringBuilder script = new StringBuilder();
        appendBatchCaseCommands(script, token, inputs.size(), interpreterCmd);

        return runBatchContainer(
                image,
                sourceFile,
                sourceCode,
                inputs,
                token,
                null,
                null,
                false,
                script.toString(),
                start);
    }

    private void appendBatchCaseCommands(StringBuilder script, String token, int count, String runCommand) {
        for (int i = 0; i < count; i++) {
            script.append("printf '\\n__SRH_CASE_START_").append(token).append("_").append(i).append("__\\n'; ");
            script.append(runCommand).append(" < /input/input-").append(i).append(".txt 2>&1; ");
            script.append("__srh_rc=$?; ");
            script.append("printf '\\n__SRH_EXIT_").append(token).append("_").append(i).append("__=%d\\n' \"$__srh_rc\"; ");
            script.append("printf '__SRH_CASE_END_").append(token).append("_").append(i).append("__\\n'; ");
        }
    }

    private BatchDockerResult runBatchContainer(
            String image,
            String sourceFile,
            String sourceCode,
            List<String> inputs,
            String token,
            String compileOkMarker,
            String compileErrMarker,
            boolean checkCompile,
            String shellScript,
            long start) {
        boolean acquired = false;
        Path hostDir = null;
        String containerName = newContainerName();
        int outputLimit = (int) Math.min(MAX_BATCH_OUTPUT_CHARS, (long) MAX_OUTPUT_CHARS * inputs.size() + 8192L);

        try {
            acquired = concurrencyLimiter.tryAcquire(acquireTimeoutMs, TimeUnit.MILLISECONDS);
            if (!acquired) {
                return new BatchDockerResult(false, SANDBOX_BUSY_MESSAGE, List.of(), elapsedMs(start));
            }

            hostDir = Files.createTempDirectory("srh-codeverse-batch-");
            Files.writeString(hostDir.resolve(sourceFile), sourceCode, StandardCharsets.UTF_8);

            for (int i = 0; i < inputs.size(); i++) {
                Files.writeString(
                        hostDir.resolve("input-" + i + ".txt"),
                        inputs.get(i) == null ? "" : inputs.get(i),
                        StandardCharsets.UTF_8);
            }

            List<String> command = buildDockerRunCommand(
                    containerName,
                    hostDir,
                    pidsLimit,
                    64,
                    image,
                    shellScript);

            CommandOutcome outcome = commandRunner.run(
                    command,
                    "",
                    timeoutSeconds * 2,
                    outputLimit,
                    containerName);

            if (!outcome.started()) {
                log.warn("Failed to start Docker batch container: {}", outcome.errorMessage());
                return new BatchDockerResult(false, SANDBOX_UNAVAILABLE_MESSAGE, List.of(), elapsedMs(start));
            }

            if (outcome.timedOut()) {
                List<DockerResult> timeoutResults = new ArrayList<>();
                for (int i = 0; i < inputs.size(); i++) {
                    timeoutResults.add(new DockerResult(false, "", TIME_LIMIT_MESSAGE, timeoutSeconds * 1000, true));
                }
                return new BatchDockerResult(true, null, timeoutResults, elapsedMs(start));
            }

            String combined = outcome.output() == null ? "" : outcome.output();

            if (outcome.outputTruncated()) {
                List<DockerResult> cappedResults = new ArrayList<>();
                for (int i = 0; i < inputs.size(); i++) {
                    cappedResults.add(new DockerResult(false, "", OUTPUT_LIMIT_MESSAGE, elapsedMs(start), false));
                }
                return new BatchDockerResult(true, null, cappedResults, elapsedMs(start));
            }

            if (checkCompile) {
                int errPos = combined.indexOf(compileErrMarker);
                if (errPos >= 0) {
                    String compileOutput = combined.substring(0, errPos).trim();
                    return new BatchDockerResult(
                            false,
                            compileOutput.isBlank() ? "Compilation failed." : compileOutput,
                            List.of(),
                            elapsedMs(start));
                }
                int okPos = combined.indexOf(compileOkMarker);
                if (okPos < 0) {
                    if (outcome.exitCode() != 0) {
                        String error = combined.isBlank() ? "Compilation or execution failed." : combined.trim();
                        return new BatchDockerResult(false, error, List.of(), elapsedMs(start));
                    }
                    return new BatchDockerResult(false, SANDBOX_UNAVAILABLE_MESSAGE, List.of(), elapsedMs(start));
                }
            }

            long runtime = elapsedMs(start);
            List<DockerResult> results = parseBatchResults(combined, token, inputs.size(), runtime);
            return new BatchDockerResult(true, null, results, runtime);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new BatchDockerResult(false, "Execution was interrupted.", List.of(), elapsedMs(start));
        } catch (Exception e) {
            log.warn("Docker batch execution failed: {}", e.getMessage());
            return new BatchDockerResult(false, SANDBOX_UNAVAILABLE_MESSAGE, List.of(), elapsedMs(start));
        } finally {
            if (acquired) {
                concurrencyLimiter.release();
            }
            if (hostDir != null) {
                deleteDirectory(hostDir);
            }
        }
    }

    static List<DockerResult> parseBatchResults(String combined, String token, int count, long runtimeMs) {
        List<DockerResult> results = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String startMarker = "__SRH_CASE_START_" + token + "_" + i + "__";
            String exitMarker = "__SRH_EXIT_" + token + "_" + i + "__=";
            String endMarker = "__SRH_CASE_END_" + token + "_" + i + "__";

            int startIdx = combined.indexOf(startMarker);
            int endIdx = startIdx < 0 ? -1 : combined.indexOf(endMarker, startIdx + startMarker.length());
            if (startIdx < 0 || endIdx < 0) {
                results.add(new DockerResult(false, "", "Execution result missing.", runtimeMs, false));
                continue;
            }

            String section = combined.substring(startIdx + startMarker.length(), endIdx);
            int exitIdx = section.lastIndexOf(exitMarker);
            if (exitIdx < 0) {
                results.add(new DockerResult(false, section.trim(), "Execution result missing.", runtimeMs, false));
                continue;
            }

            String stdout = section.substring(0, exitIdx).trim();
            if (stdout.length() >= MAX_OUTPUT_CHARS) {
                results.add(new DockerResult(
                        false,
                        stdout.substring(0, MAX_OUTPUT_CHARS),
                        OUTPUT_LIMIT_MESSAGE,
                        runtimeMs,
                        false));
                continue;
            }

            String rcStr = section.substring(exitIdx + exitMarker.length()).trim();
            int exitCode = parseExitCode(rcStr);
            if (exitCode != 0) {
                String err = stdout.isBlank() ? "Runtime Error" : "Runtime Error: " + stdout;
                results.add(new DockerResult(false, stdout, err, runtimeMs, false));
            } else {
                results.add(new DockerResult(true, stdout, null, runtimeMs, false));
            }
        }
        return results;
    }

    private static int parseExitCode(String value) {
        try {
            return Integer.parseInt(value.lines().findFirst().orElse("").trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    List<String> buildDockerRunCommand(
            String containerName,
            Path hostDir,
            int containerPidsLimit,
            int workspaceSizeMb,
            String image,
            String shellScript) {
        return List.of(
                "docker", "run", "--rm", "-i",
                "--name", containerName,
                "--network", "none",
                "--memory", memoryLimitMb + "m",
                "--memory-swap", memoryLimitMb + "m",
                "--cpus", String.valueOf(cpuLimit),
                "--pids-limit", String.valueOf(containerPidsLimit),
                "--read-only",
                "--tmpfs", "/tmp:rw,noexec,nosuid,size=16m",
                "--tmpfs", "/workspace:rw,noexec,nosuid,size=" + workspaceSizeMb + "m,uid=10001,gid=10001,mode=700",
                "--cap-drop", "ALL",
                "--security-opt", "no-new-privileges",
                "--user", "10001:10001",
                "--mount", "type=bind,source=" + hostDir.toAbsolutePath() + ",target=/input,readonly",
                "--workdir", "/workspace",
                image,
                "sh", "-c", shellScript);
    }

    public boolean isDockerAvailable() {
        return commandRunner.isDockerAvailable();
    }

    private String newContainerName() {
        return "srh-exec-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private DockerResult failure(String message) {
        return new DockerResult(false, "", message, 0, false);
    }

    private long elapsedMs(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }

    private void deleteDirectory(Path directory) {
        try (var paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static final class ProcessDockerCommandRunner implements DockerCommandRunner {

        @Override
        public boolean isDockerAvailable() {
            try {
                Process process = new ProcessBuilder("docker", "version", "--format", "{{.Server.Version}}")
                        .redirectErrorStream(true)
                        .start();
                boolean finished = process.waitFor(2, TimeUnit.SECONDS);
                if (!finished) {
                    process.destroyForcibly();
                    return false;
                }
                return process.exitValue() == 0;
            } catch (Exception e) {
                return false;
            }
        }

        @Override
        public CommandOutcome run(
                List<String> command,
                String stdinData,
                long timeoutSeconds,
                int maxOutputChars,
                String containerName) {
            Process dockerProcess = null;
            boolean timedOut = false;
            boolean completedCleanly = false;
            try {
                ProcessBuilder builder = new ProcessBuilder(command);
                builder.redirectErrorStream(true);
                dockerProcess = builder.start();

                try (var stdin = dockerProcess.getOutputStream()) {
                    if (stdinData != null && !stdinData.isEmpty()) {
                        stdin.write(stdinData.getBytes(StandardCharsets.UTF_8));
                        stdin.flush();
                    }
                }

                Process process = dockerProcess;
                StringBuilder captured = new StringBuilder();
                boolean[] truncated = { false };

                Thread reader = new Thread(() -> {
                    try (InputStream stream = process.getInputStream()) {
                        byte[] buffer = new byte[2048];
                        int count;
                        while ((count = stream.read(buffer)) != -1) {
                            synchronized (captured) {
                                int remaining = maxOutputChars - captured.length();
                                if (remaining > 0) {
                                    String chunk = new String(buffer, 0, count, StandardCharsets.UTF_8);
                                    if (chunk.length() > remaining) {
                                        captured.append(chunk, 0, remaining);
                                        truncated[0] = true;
                                    } else {
                                        captured.append(chunk);
                                    }
                                } else {
                                    truncated[0] = true;
                                }
                            }
                        }
                    } catch (IOException ignored) {
                    }
                }, "docker-output-reader");
                reader.setDaemon(true);
                reader.start();

                boolean finished = dockerProcess.waitFor(timeoutSeconds, TimeUnit.SECONDS);
                if (!finished) {
                    timedOut = true;
                    dockerProcess.destroyForcibly();
                    dockerProcess.waitFor(1, TimeUnit.SECONDS);
                    reader.join(500);
                    return new CommandOutcome(true, true, truncated[0], -1, snapshot(captured), TIME_LIMIT_MESSAGE);
                }

                reader.join(1000);
                completedCleanly = true;
                return new CommandOutcome(
                        true,
                        false,
                        truncated[0],
                        dockerProcess.exitValue(),
                        snapshot(captured),
                        null);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                if (dockerProcess != null) {
                    dockerProcess.destroyForcibly();
                }
                return new CommandOutcome(false, false, false, -1, "", "Execution interrupted");
            } catch (IOException e) {
                return new CommandOutcome(false, false, false, -1, "", e.getMessage());
            } finally {
                if (dockerProcess != null && dockerProcess.isAlive()) {
                    dockerProcess.destroyForcibly();
                }
                if (timedOut || !completedCleanly) {
                    forceRemoveContainer(containerName);
                }
            }
        }

        @Override
        public void forceRemoveContainer(String containerName) {
            if (containerName == null || !containerName.startsWith("srh-exec-")) {
                return;
            }
            try {
                Process cleanup = new ProcessBuilder("docker", "rm", "-f", containerName)
                        .redirectErrorStream(true)
                        .start();
                if (!cleanup.waitFor(3, TimeUnit.SECONDS)) {
                    cleanup.destroyForcibly();
                }
            } catch (Exception ignored) {
            }
        }

        private static String snapshot(StringBuilder builder) {
            synchronized (builder) {
                return builder.toString();
            }
        }
    }
}
