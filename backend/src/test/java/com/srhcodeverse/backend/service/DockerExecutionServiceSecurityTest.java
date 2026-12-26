package com.srhcodeverse.backend.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockerExecutionServiceSecurityTest {

    @Test
    void singleExecutionFailsClosedWhenDockerIsUnavailable() {
        AtomicInteger runCalls = new AtomicInteger();
        DockerExecutionService.DockerCommandRunner unavailable = new DockerExecutionService.DockerCommandRunner() {
            @Override
            public boolean isDockerAvailable() {
                return false;
            }

            @Override
            public DockerExecutionService.CommandOutcome run(
                    List<String> command,
                    String stdinData,
                    long timeoutSeconds,
                    int maxOutputChars,
                    String containerName) {
                runCalls.incrementAndGet();
                throw new AssertionError("Must never execute when Docker is unavailable");
            }

            @Override
            public void forceRemoveContainer(String containerName) {
                throw new AssertionError("Must never remove container when none started");
            }
        };

        DockerExecutionService service = new DockerExecutionService(10, 128, 1, 64, 2, 1000, unavailable);
        DockerExecutionService.DockerResult result = service.execute("public class Main {}", "");

        assertFalse(result.success());
        assertEquals(DockerExecutionService.SANDBOX_UNAVAILABLE_MESSAGE, result.error());
        assertEquals(0, runCalls.get());
    }

    @Test
    void batchExecutionFailsClosedAcrossAllLanguagesWhenDockerIsUnavailable() {
        DockerExecutionService.DockerCommandRunner unavailable = new DockerExecutionService.DockerCommandRunner() {
            @Override
            public boolean isDockerAvailable() {
                return false;
            }

            @Override
            public DockerExecutionService.CommandOutcome run(
                    List<String> command,
                    String stdinData,
                    long timeoutSeconds,
                    int maxOutputChars,
                    String containerName) {
                throw new AssertionError("Must never execute untrusted code on the host");
            }

            @Override
            public void forceRemoveContainer(String containerName) {
            }
        };

        DockerExecutionService service = new DockerExecutionService(10, 128, 1, 64, 2, 1000, unavailable);

        for (String language : List.of("java", "python", "javascript")) {
            DockerExecutionService.BatchDockerResult result =
                    service.executeBatch("print('hi')", List.of("input"), language);
            assertFalse(result.compiled(), "Expected fail-closed for language: " + language);
            assertEquals(DockerExecutionService.SANDBOX_UNAVAILABLE_MESSAGE, result.compileError());
            assertTrue(result.results().isEmpty());
        }
    }

    @Test
    void containerStartupFailureFailsClosedWithControlledMessage() {
        DockerExecutionService.DockerCommandRunner failingStart = new DockerExecutionService.DockerCommandRunner() {
            @Override
            public boolean isDockerAvailable() {
                return true;
            }

            @Override
            public DockerExecutionService.CommandOutcome run(
                    List<String> command,
                    String stdinData,
                    long timeoutSeconds,
                    int maxOutputChars,
                    String containerName) {
                return new DockerExecutionService.CommandOutcome(false, false, false, -1, "", "socket denied");
            }

            @Override
            public void forceRemoveContainer(String containerName) {
            }
        };

        DockerExecutionService service = new DockerExecutionService(10, 128, 1, 64, 2, 1000, failingStart);
        DockerExecutionService.BatchDockerResult result =
                service.executeBatch("print('x')", List.of("1"), "python");

        assertFalse(result.compiled());
        assertEquals(DockerExecutionService.SANDBOX_UNAVAILABLE_MESSAGE, result.compileError());
    }

    @Test
    void dockerRunCommandEnforcesAllSandboxHardeningFlags() {
        AtomicReference<List<String>> capturedCommand = new AtomicReference<>();
        DockerExecutionService.DockerCommandRunner capturingRunner = new DockerExecutionService.DockerCommandRunner() {
            @Override
            public boolean isDockerAvailable() {
                return true;
            }

            @Override
            public DockerExecutionService.CommandOutcome run(
                    List<String> command,
                    String stdinData,
                    long timeoutSeconds,
                    int maxOutputChars,
                    String containerName) {
                capturedCommand.set(command);
                return new DockerExecutionService.CommandOutcome(true, false, false, 0, "ok", null);
            }

            @Override
            public void forceRemoveContainer(String containerName) {
            }
        };

        DockerExecutionService service = new DockerExecutionService(10, 128, 1, 64, 2, 1000, capturingRunner);
        DockerExecutionService.DockerResult result = service.execute("public class Main {}", "");

        assertTrue(result.success());
        List<String> cmd = capturedCommand.get();
        assertTrue(cmd.contains("--network") && cmd.contains("none"));
        assertTrue(cmd.contains("--read-only"));
        assertTrue(cmd.contains("--cap-drop") && cmd.contains("ALL"));
        assertTrue(cmd.contains("no-new-privileges"));
        assertTrue(cmd.contains("10001:10001"));
        assertTrue(cmd.contains("--memory") && cmd.contains("128m"));
        assertTrue(cmd.contains("--memory-swap") && cmd.contains("128m"));
        assertTrue(cmd.contains("--pids-limit"));
        assertTrue(cmd.contains("--name"));
        assertTrue(cmd.stream().anyMatch(arg -> arg.endsWith("target=/input,readonly")));
        assertTrue(cmd.stream().anyMatch(arg -> arg.startsWith("/workspace:rw,noexec,nosuid,")));
    }

    @Test
    void compileErrorReturnsCompileErrorWithoutFallback() {
        DockerExecutionService.DockerCommandRunner compileFailureRunner =
                new DockerExecutionService.DockerCommandRunner() {
                    @Override
                    public boolean isDockerAvailable() {
                        return true;
                    }

                    @Override
                    public DockerExecutionService.CommandOutcome run(
                            List<String> command,
                            String stdinData,
                            long timeoutSeconds,
                            int maxOutputChars,
                            String containerName) {
                        String script = command.getLast();
                        int idx = script.indexOf("__SRH_COMPILE_ERR_");
                        String marker = script.substring(idx, script.indexOf("\\n", idx));
                        return new DockerExecutionService.CommandOutcome(
                                true,
                                false,
                                false,
                                0,
                                "Main.java:1: error: ';' expected\n" + marker + "\n",
                                null);
                    }

                    @Override
                    public void forceRemoveContainer(String containerName) {
                    }
                };

        DockerExecutionService service = new DockerExecutionService(10, 128, 1, 64, 2, 1000, compileFailureRunner);
        DockerExecutionService.BatchDockerResult result =
                service.executeBatch("class Main { int x }", List.of("1"), "java");

        assertFalse(result.compiled());
        assertTrue(result.compileError().contains("error: ';' expected"));
    }

    @Test
    void timeoutProducesTimedOutResultsForEveryTestCase() {
        DockerExecutionService.DockerCommandRunner timeoutRunner = new DockerExecutionService.DockerCommandRunner() {
            @Override
            public boolean isDockerAvailable() {
                return true;
            }

            @Override
            public DockerExecutionService.CommandOutcome run(
                    List<String> command,
                    String stdinData,
                    long timeoutSeconds,
                    int maxOutputChars,
                    String containerName) {
                return new DockerExecutionService.CommandOutcome(
                        true, true, false, -1, "", DockerExecutionService.TIME_LIMIT_MESSAGE);
            }

            @Override
            public void forceRemoveContainer(String containerName) {
            }
        };

        DockerExecutionService service = new DockerExecutionService(5, 128, 1, 64, 2, 1000, timeoutRunner);
        DockerExecutionService.BatchDockerResult result =
                service.executeBatch("while True: pass", List.of("1", "2"), "python");

        assertTrue(result.compiled());
        assertEquals(2, result.results().size());
        assertTrue(result.results().stream().allMatch(DockerExecutionService.DockerResult::timedOut));
        assertTrue(result.results().stream().noneMatch(DockerExecutionService.DockerResult::success));
    }

    @Test
    void truncatedBatchOutputFailsWithOutputLimitExceeded() {
        DockerExecutionService.DockerCommandRunner noisyRunner = new DockerExecutionService.DockerCommandRunner() {
            @Override
            public boolean isDockerAvailable() {
                return true;
            }

            @Override
            public DockerExecutionService.CommandOutcome run(
                    List<String> command,
                    String stdinData,
                    long timeoutSeconds,
                    int maxOutputChars,
                    String containerName) {
                return new DockerExecutionService.CommandOutcome(
                        true, false, true, 0, "x".repeat(100), null);
            }

            @Override
            public void forceRemoveContainer(String containerName) {
            }
        };

        DockerExecutionService service = new DockerExecutionService(5, 128, 1, 64, 2, 1000, noisyRunner);
        DockerExecutionService.BatchDockerResult result =
                service.executeBatch("print('x' * 9999999)", List.of("1"), "python");

        assertTrue(result.compiled());
        assertEquals(1, result.results().size());
        assertFalse(result.results().getFirst().success());
        assertEquals(DockerExecutionService.OUTPUT_LIMIT_MESSAGE, result.results().getFirst().error());
    }

    @Test
    void oversizedSourceCodeAndTooManyTestCasesAreRejectedBeforeDockerRun() {
        DockerExecutionService.DockerCommandRunner neverCall = new DockerExecutionService.DockerCommandRunner() {
            @Override
            public boolean isDockerAvailable() {
                throw new AssertionError("Should reject before checking/running Docker");
            }

            @Override
            public DockerExecutionService.CommandOutcome run(
                    List<String> command,
                    String stdinData,
                    long timeoutSeconds,
                    int maxOutputChars,
                    String containerName) {
                throw new AssertionError("Should reject before running Docker");
            }

            @Override
            public void forceRemoveContainer(String containerName) {
            }
        };

        DockerExecutionService service = new DockerExecutionService(5, 128, 1, 64, 2, 1000, neverCall);
        String hugeCode = "a".repeat(DockerExecutionService.MAX_SOURCE_CODE_CHARS + 1);
        assertFalse(service.execute(hugeCode, "").success());
        assertFalse(service.executeBatch(hugeCode, List.of("1"), "python").compiled());

        List<String> tooMany = java.util.Collections.nCopies(DockerExecutionService.MAX_TEST_CASES + 1, "1");
        assertFalse(service.executeBatch("print(1)", tooMany, "python").compiled());
    }

    @Test
    void parseBatchResultsUsesRealExitCodesInsteadOfKeywordMatching() {
        String token = "abc123";
        String stdout = """
                __SRH_CASE_START_abc123_0__
                Handled Exception cleanly
                __SRH_EXIT_abc123_0__=0
                __SRH_CASE_END_abc123_0__
                __SRH_CASE_START_abc123_1__
                Traceback (most recent call last):
                ZeroDivisionError
                __SRH_EXIT_abc123_1__=1
                __SRH_CASE_END_abc123_1__
                """;

        List<DockerExecutionService.DockerResult> parsed =
                DockerExecutionService.parseBatchResults(stdout, token, 2, 42);

        assertEquals(2, parsed.size());
        assertTrue(parsed.get(0).success());
        assertEquals("Handled Exception cleanly", parsed.get(0).output());
        assertFalse(parsed.get(1).success());
        assertTrue(parsed.get(1).error().startsWith("Runtime Error"));
    }
}
