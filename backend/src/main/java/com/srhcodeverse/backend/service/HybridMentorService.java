package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.GeminiMentorConfig;
import com.srhcodeverse.backend.dto.GeminiMentorRequest;
import com.srhcodeverse.backend.dto.MentorAnswer;
import com.srhcodeverse.backend.exception.GeminiMentorException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Unified mentor: live provider when configured and consented, otherwise a
 * curated built-in FAQ. Provider answers are never mixed with built-in text.
 */
@Service
public class HybridMentorService {

    private static final Pattern GREETING_PATTERN = Pattern.compile(
            "(hi|hii|hello|hey|hiya|yo|good morning|good afternoon|good evening|good night)( mentor| ai)?");
    private static final Pattern THANKS_PATTERN = Pattern.compile(
            "(thanks|thank you|thankyou|thank you so much|thanks a lot|appreciate it|appreciated|ty|thx)( mentor| ai| for your help)?");
    private static final Pattern IDENTITY_PATTERN = Pattern.compile(
            "(who are you|what are you|who am i talking to|what is your name|introduce yourself)");
    private static final Pattern CAPABILITIES_PATTERN = Pattern.compile(
            "(what can you (help me with|do|help)|what can you help me (learn|with)|how can you help( me)?|what can i ask( you)?|what do you do)");

    private final GeminiMentorConfig config;
    private final GroqApiClient groqClient;
    private final GeminiApiClient geminiClient;
    private final MentorFaqService faq;
    private final Map<String, Deque<Instant>> perUser = new ConcurrentHashMap<>();
    private final Deque<Instant> global = new ArrayDeque<>();

    public HybridMentorService(GeminiMentorConfig config, GroqApiClient groqClient,
                               GeminiApiClient geminiClient, MentorFaqService faq) {
        this.config = config;
        this.groqClient = groqClient;
        this.geminiClient = geminiClient;
        this.faq = faq;
    }

    public MentorAnswer ask(String username, GeminiMentorRequest request) {
        String message = request == null || request.getMessage() == null
                ? "" : request.getMessage().trim();
        if (message.isEmpty()) {
            throw new GeminiMentorException(GeminiMentorException.Kind.INVALID_REQUEST,
                    HttpStatus.BAD_REQUEST, "Message must not be blank.");
        }
        if (message.length() > config.maxMessageChars()) {
            throw new GeminiMentorException(GeminiMentorException.Kind.INVALID_REQUEST,
                    HttpStatus.BAD_REQUEST, "Message is too long.");
        }
        checkRateLimits(username == null ? "anonymous" : username);

        String action = mentorAction(request);
        boolean explicitAction = !"general".equals(action);
        // Explicit quick actions are checked before conversation intents; a
        // requested hint/debug/optimize/explain action can never become a greeting.
        if (!explicitAction) {
            // General conversation must never fall into an arbitrary FAQ match.
            String normalized = normalizeConversation(message);
            if (GREETING_PATTERN.matcher(normalized).matches()) {
                return conversationAnswer("Hello! I'm your SRH CodeVerse AI Mentor. I can help you understand programming concepts, debug code, optimize solutions and prepare for interviews. What would you like to learn today?");
            }
            if (THANKS_PATTERN.matcher(normalized).matches()) return conversationAnswer("You're welcome! What would you like to work on next?");
            if (IDENTITY_PATTERN.matcher(normalized).matches()) return conversationAnswer("I'm your SRH CodeVerse AI Mentor. I can explain concepts, give progressive hints, debug + optimize code, and help with interview + learning questions.");
            if (CAPABILITIES_PATTERN.matcher(normalized).matches()) return conversationAnswer("I can explain Java, DSA, SQL, Spring Boot, React + other concepts; give progressive hints from the selected problem; debug supplied code + errors; review complexity + performance; explain examples + requirements; and help with interview, career + placement preparation.");
        }

        String provider = config.aiProvider();
        boolean consentAccepted = request != null && request.isConsentAccepted();
        boolean liveAvailable = consentAccepted
                && ("groq".equals(provider) && config.isGroqEnabled() && config.hasGroqKey()
                    || "gemini".equals(provider) && config.isConfigured());

        if (liveAvailable) {
            try {
                String providerPrompt = buildProviderPrompt(message, request);
                List<GeminiMentorRequest.Turn> history = request == null ? List.of() : request.getHistory();
                if ("gemini".equals(provider)) {
                    GeminiApiClient.Result result = geminiClient.chat(providerPrompt, trimmedHistory(history));
                    return new MentorAnswer(result.text(), "gemini", "Gemini · live AI", "General",
                            config.model(), faq.suggestions(""), "");
                }
                GroqApiClient.Result result = groqClient.chat(providerPrompt, groqHistory(history));
                return new MentorAnswer(result.text(), "groq", "Groq · live AI", "General",
                        config.groqModel(), faq.suggestions(""), "");
            } catch (GeminiMentorException providerError) {
                if (!"faq".equals(config.aiFallbackMode())) throw providerError;
                MentorAnswer fallback = builtIn(message, request);
                return new MentorAnswer(fallback.getAnswer(), fallback.getSource(), fallback.getLabel(),
                        fallback.getCategory(), null, fallback.getSuggestions(),
                        "Live AI is unavailable: " + providerError.getPublicMessage()
                                + " Showing a built-in answer instead.");
            }
        }
        return builtIn(message, request);
    }

    private static MentorAnswer conversationAnswer(String answer) {
        return new MentorAnswer(answer, "faq", "Built-in answer", "General", null, List.of(), "");
    }

    private static String normalizeConversation(String value) {
        if (value == null) return "";
        return value.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[!?.。！？]+$", "")
                .replaceAll("\\s+", " ").trim();
    }

    /** Build the actual provider request; context is included only with explicit consent + sharing. */
    private static String buildProviderPrompt(String message, GeminiMentorRequest request) {
        String action = mentorAction(request);
        String instruction;
        if (action.equals("hint") || action.equals("problem_hint")) {
            instruction = "Give progressive hints, not a full solution immediately. Use actual selected problem details + language + constraints when supplied.";
        } else if (action.equals("debug")) {
            instruction = "Analyze only supplied code + error/test evidence. Explain what is wrong, why, where + fix; don't invent errors or execution.";
        } else if (action.equals("optimize")) {
            instruction = "Analyze supplied code. Discuss time complexity, space complexity, bottlenecks + improvements; distinguish measured from estimated; don't claim execution.";
        } else if (action.equals("concept") || action.equals("explain")) {
            instruction = "Explain the actual requested concept/problem/code. Include a simple explanation + relevant example when useful + practical application; don't answer an unrelated FAQ.";
        } else {
            instruction = "Answer the user's actual question reliably. If not enough information, ask a relevant clarification. Never return arbitrary FAQ or stale problem content.";
        }

        StringBuilder prompt = new StringBuilder();
        prompt.append("[Mentor action]\n").append(action).append("\n\n");
        prompt.append("[Answer instruction]\n").append(instruction).append("\n\n");
        prompt.append("[Current user request]\n").append(message == null ? "" : message.trim());

        boolean shareContext = request != null && request.isConsentAccepted() && request.isShareContext();
        if (shareContext && request.getContext() != null) {
            GeminiMentorRequest.MentorContext context = request.getContext();
            appendContext(prompt, "Selected problem title", context.getProblemTitle());
            appendContext(prompt, "Selected problem description + examples + constraints", context.getProblemStatement());
            appendContext(prompt, "Selected problem additional context", context.getSelectedContext());
            appendContext(prompt, "Programming language", context.getProgrammingLanguage());
            appendContext(prompt, "Current source code", context.getSourceCode());
            appendContext(prompt, "Reported execution result", context.getExecutionResult());
            appendContext(prompt, "Reported compiler error", context.getCompilerError());
        }
        return prompt.toString();
    }

    private static void appendContext(StringBuilder prompt, String label, String value) {
        if (value == null || value.isBlank()) return;
        String trimmed = value.trim();
        int maxChars = 12000;
        if (trimmed.length() > maxChars) trimmed = trimmed.substring(0, maxChars) + "\n[truncated]";
        prompt.append("\n\n[").append(label).append("]\n").append(trimmed);
    }

    private MentorAnswer builtIn(String message, GeminiMentorRequest request) {
        String action = mentorAction(request);
        GeminiMentorRequest.MentorContext context = sharedContext(request);

        if ("hint".equals(action)) return builtInAnswer(builtInHint(context), faq.suggestions("DSA"));
        if ("debug".equals(action)) return builtInAnswer(builtInDebug(context), faq.suggestions("DSA"));
        if ("optimize".equals(action)) return builtInAnswer(builtInOptimize(context), faq.suggestions("DSA"));
        if ("concept".equals(action)) {
            boolean hasSelectedContext = context != null
                    && (nonBlank(context.getProblemTitle()) || nonBlank(context.getProblemStatement()) || nonBlank(context.getSourceCode()));
            if (hasSelectedContext) return builtInAnswer(builtInExplain(message, context), faq.suggestions("DSA"));
        }

        MentorFaqService.Match match = faq.find(message);
        if (match == null) {
            return new MentorAnswer(
                    "I don't have enough information to answer that reliably. Could you clarify which concept, problem requirement, code excerpt, or error you want help with?",
                    "faq", "Built-in answer", "General", null,
                    faq.suggestions(""), ""); // suggestions are optional; never substitute an arbitrary FAQ answer
        }
        return new MentorAnswer(match.answer(), "faq", "Built-in answer", match.category(),
                null, faq.suggestions(match.category()), "");
    }

    private static MentorAnswer builtInAnswer(String answer, List<String> suggestions) {
        return new MentorAnswer(answer, "faq", "Built-in answer", "General", null, suggestions, "");
    }

    /** Normalize explicit UI aliases without changing the public request contract. */
    private static String mentorAction(GeminiMentorRequest request) {
        if (request == null || request.getMentorAction() == null || request.getMentorAction().isBlank()) return "general";
        String raw = request.getMentorAction().trim().toLowerCase(Locale.ROOT);
        if (raw.equals("problem_hint") || raw.equals("get a hint") || raw.equals("get_a_hint")) return "hint";
        if (raw.equals("explain")) return "concept";
        if (raw.equals("hint") || raw.equals("debug") || raw.equals("optimize") || raw.equals("concept") || raw.equals("general")) return raw;
        return "general";
    }

    private static GeminiMentorRequest.MentorContext sharedContext(GeminiMentorRequest request) {
        if (request == null || !request.isConsentAccepted() || !request.isShareContext() || request.getContext() == null) return null;
        return request.getContext();
    }

    private static boolean nonBlank(String value) { return value != null && !value.isBlank(); }
    private static String value(String value) { return value == null ? "" : value.trim(); }

    private static String codeFence(String language, String source) {
        String safeLanguage = value(language).replaceAll("[^A-Za-z0-9_+-]", "");
        if (safeLanguage.isBlank()) safeLanguage = "text";
        return "```" + safeLanguage + "\n" + value(source) + "\n```";
    }

    private static String builtInHint(GeminiMentorRequest.MentorContext context) {
        if (context == null) {
            return "Which problem are you working on? Share its title, description, examples + constraints + selected language, or say which part you are stuck on; I can then give a progressive, problem-specific hint without inventing details.";
        }
        String title = value(context.getProblemTitle());
        String problemStatement = value(context.getProblemStatement());
        String language = nonBlank(context.getProgrammingLanguage()) ? value(context.getProgrammingLanguage()) : "selected language";
        if (!nonBlank(title) && !nonBlank(problemStatement)) {
            return "Which problem are you working on? Provide its title, description, examples + constraints + selected language, or name the part you are stuck on.";
        }

        String haystack = (title + "\n" + problemStatement).toLowerCase(Locale.ROOT);
        boolean twoSum = haystack.contains("two sum");
        List<String> hints = new ArrayList<>();
        hints.add("Restate inputs, outputs + edge cases in your own words; match them against the actual examples + constraints.");
        if (twoSum) {
            hints.add("For each array element, ask **what other value would complete `target`.** Can you check whether that complement appeared earlier + which earlier index it used, without reusing the same element?");
            hints.add("Walk one supplied example by hand. Check duplicates, negative values + two equal elements; test no-match only when the problem permits it.");
        }
        hints.add("Choose the simplest correct approach first, write an invariant, then improve it only after checking correctness + required complexity.");

        StringBuilder output = new StringBuilder();
        output.append("### Hints for ").append(title.isBlank() ? "the selected problem" : title).append("\n\n");
        output.append("You're working in **").append(language).append("**. This is progressive guidance, not a full solution.\n\n");
        if (nonBlank(problemStatement)) output.append("**Selected problem, examples + constraints supplied:**\n").append(problemStatement).append("\n\n");
        output.append("**Next steps:**\n");
        for (int i = 0; i < hints.size(); i++) output.append(i + 1).append(". ").append(hints.get(i)).append("\n");
        return output.toString().trim();
    }

    private static String builtInDebug(GeminiMentorRequest.MentorContext context) {
        if (context == null) return "No source code or execution error was shared. Provide the relevant code + compiler output or failing test + expected vs actual output; I won't invent a bug.";
        String title = value(context.getProblemTitle());
        String language = nonBlank(context.getProgrammingLanguage()) ? value(context.getProgrammingLanguage()) : "text";
        String source = value(context.getSourceCode());
        String compilerError = value(context.getCompilerError());
        String executionResult = value(context.getExecutionResult());

        StringBuilder output = new StringBuilder();
        output.append("### Debug review for ").append(title.isBlank() ? "your code" : title).append("\n\n");
        output.append("Review the **supplied source + reported results**; nothing has been run for this answer. Errors + results below are only what was provided.\n\n");
        if (source.isBlank()) output.append("**Source:** no source code was supplied.\n\n");
        else output.append("**Supplied source:**\n\n").append(codeFence(language, source)).append("\n\n");
        if (!compilerError.isBlank()) output.append("**Reported compiler error:**\n```text\n").append(compilerError).append("\n```\n\n");
        if (!executionResult.isBlank()) output.append("**Reported execution result:**\n```text\n").append(executionResult).append("\n```\n\n");

        if (!compilerError.isBlank()) {
            output.append("**What is wrong / why / where / fix:** read the reported location + message, check the identifier, type, constructor, import + declaration, reduce to a minimal reproducer, + correct only the reported issue. Re-run compilation + tests; no further source-level cause can be proven from chat alone.\n\n");
        } else if (!executionResult.isBlank() && !executionResult.equals("{}")) {
            output.append("**What is wrong / why / where / fix:** inspect the reported expected + actual output + error, find which source path returns/mutates incorrectly, check boundary cases + state changes, + make a focused change. Re-run the known reproducer + tests; don't invent a cause not supported by the supplied result.\n\n");
        } else if (source.isBlank()) {
            output.append("**Fix:** share the relevant source + actual compiler output or failing test + expected vs actual output.\n\n");
        } else {
            output.append("**What is wrong:** not provable from source alone without an error or failing test. **Why:** no concrete failure evidence was supplied. **Where:** inspect inputs + outputs, return statements + branches + state changes. **Fix:** provide compiler output or a failing test + expected vs actual; don't guess.\n\n");
        }
        output.append("**Also check:** all stated constraints + visible examples + actual failing inputs.");
        return output.toString();
    }

    private static String builtInOptimize(GeminiMentorRequest.MentorContext context) {
        if (context == null) return "No source code was shared. Provide the code + actual constraints + optional profile/test output; complexity + bottlenecks can't be inferred responsibly.";
        String title = value(context.getProblemTitle());
        String language = nonBlank(context.getProgrammingLanguage()) ? value(context.getProgrammingLanguage()) : "text";
        String source = value(context.getSourceCode());
        if (source.isBlank()) return "### Optimization review\n\nNo source code was supplied. Share the relevant code + constraints + optional measurements; no bottleneck or complexity can be claimed from an empty source.";

        List<String> observations = new ArrayList<>();
        boolean nestedLoops = Pattern.compile("\\bfor[\\s\\S]{0,250}\\bfor\\b").matcher(source).find();
        if (nestedLoops) observations.add("A second scan inside an outer scan is present or suggested; inspect iteration counts + overlap before concluding that work is repeated.");
        if (source.contains(".contains(") || source.contains(".indexOf(") || source.contains(".find(")) observations.add("A membership/search call requires checking receiver size + whether it repeats scans.");
        if (source.contains(".sort(") || source.contains("sorted(")) observations.add("Sorting adds ordering cost; check whether required output order permits it + what complexity is expected.");
        if (source.contains("new HashMap") || source.contains("new HashSet") || source.contains("new ArrayList")) observations.add("Auxiliary collections may trade space for time; verify actual memory + lookup gains.");
        if (observations.isEmpty()) observations.add("No definite bottleneck is proven from source alone; benchmark hot paths + test required input sizes.");

        String problemStatement = value(context.getProblemStatement());
        boolean twoSum = (title + "\n" + problemStatement).toLowerCase(Locale.ROOT).contains("two sum");
        List<String> improvements = new ArrayList<>();
        improvements.add("First establish correctness + benchmark baseline at realistic input; change one hot path at a time + re-run tests + measure time/space.");
        if (twoSum) improvements.add("For Two Sum, inspect whether an inner complement search can be replaced by remembering earlier values + indices + looking up `target - current`, preserving duplicate + reuse rules.");

        StringBuilder output = new StringBuilder();
        output.append("### Optimization review for ").append(title.isBlank() ? "supplied code" : title).append("\n\n");
        output.append("Source inspected in **").append(language).append("**; **not executed or profiled**.\n\n");
        output.append("**Supplied source inspected:**\n\n").append(codeFence(language, source)).append("\n\n");
        output.append("**Time complexity:** exact complexity can't be proven for arbitrary source without tracing iteration counts + called APIs; any reported runtime isn't complexity evidence.\n\n");
        output.append("**Space complexity:** inspect auxiliary storage + recursion depth; exact peak space can't be claimed without profiling or full algorithm context.\n\n");
        output.append("**Performance bottlenecks:**\n");
        for (String observation : observations) output.append("- ").append(observation).append("\n");
        output.append("\n**Suggested improvements:**\n");
        for (String improvement : improvements) output.append("- ").append(improvement).append("\n");
        if (nonBlank(problemStatement)) output.append("\n**Required constraints + context:** ").append(problemStatement);
        return output.toString();
    }

    private static String builtInExplain(String message, GeminiMentorRequest.MentorContext context) {
        String title = value(context.getProblemTitle());
        String problemStatement = value(context.getProblemStatement());
        String language = nonBlank(context.getProgrammingLanguage()) ? value(context.getProgrammingLanguage()) : "programming language";
        String source = value(context.getSourceCode());
        String executionResult = value(context.getExecutionResult());
        String compilerError = value(context.getCompilerError());

        StringBuilder output = new StringBuilder();
        output.append("### ").append(title.isBlank() ? "Explanation for supplied context" : title).append("\n\n");
        output.append("You're asking about **").append(message == null ? "" : message.trim()).append("**. Source/problem details are shown below; no code was executed for this answer.\n\n");
        if (nonBlank(problemStatement)) output.append(problemStatement).append("\n\n");
        if (nonBlank(source)) output.append("**Supplied ").append(language).append(" source (not executed):**\n\n").append(codeFence(language, source)).append("\n\n");
        if (!compilerError.isBlank()) output.append("**Reported compiler error:** ").append(compilerError).append("\n\n");
        if (!executionResult.isBlank()) output.append("**Reported execution result:** ").append(executionResult).append("\n\n");
        output.append("**How to check the approach:** match each requirement + constraint to a code path, verify inputs + outputs + state changes, test supplied examples + boundary cases, + inspect which source lines implement each rule. Ask for a narrower line, function, example or requirement if needed.");
        return output.toString();
    }

    private List<GeminiMentorRequest.Turn> trimmedHistory(List<GeminiMentorRequest.Turn> history) {
        List<GeminiMentorRequest.Turn> result = new ArrayList<>();
        if (history == null) return result;
        int from = Math.max(0, history.size() - config.maxHistoryTurns());
        int chars = 0;
        for (int i = from; i < history.size(); i++) {
            GeminiMentorRequest.Turn turn = history.get(i);
            if (turn == null || turn.getContent() == null) continue;
            if (chars + turn.getContent().length() > config.maxHistoryChars()) break;
            chars += turn.getContent().length();
            result.add(turn);
        }
        return result;
    }

    private List<Map<String, String>> groqHistory(List<GeminiMentorRequest.Turn> history) {
        List<Map<String, String>> result = new ArrayList<>();
        for (GeminiMentorRequest.Turn turn : trimmedHistory(history)) {
            String role = turn.getRole() == null ? "" : turn.getRole().toLowerCase(Locale.ROOT);
            if (!"user".equals(role) && !"mentor".equals(role) && !"assistant".equals(role)) continue;
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("role", "user".equals(role) ? "user" : "assistant");
            entry.put("content", turn.getContent());
            result.add(entry);
        }
        return result;
    }

    private void checkRateLimits(String username) {
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(60);
        synchronized (global) {
            prune(global, cutoff);
            if (global.size() >= config.globalPerMinute()) throw rateLimited();
            global.add(now);
        }
        if (perUser.size() > 1_000) {
            perUser.entrySet().removeIf(entry -> {
                Deque<Instant> candidate = entry.getValue();
                synchronized (candidate) {
                    prune(candidate, cutoff);
                    return candidate.isEmpty();
                }
            });
        }
        Deque<Instant> window = perUser.computeIfAbsent(username, key -> new ArrayDeque<>());
        synchronized (window) {
            prune(window, cutoff);
            if (window.size() >= config.perUserPerMinute()) throw rateLimited();
            window.add(now);
        }
    }

    private void prune(Deque<Instant> window, Instant cutoff) {
        while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) window.pollFirst();
    }

    private GeminiMentorException rateLimited() {
        return new GeminiMentorException(GeminiMentorException.Kind.QUOTA,
                HttpStatus.TOO_MANY_REQUESTS, "Too many mentor requests. Local guidance is still available.");
    }
}
