/**
 * SRH CodeVerse Mentor intent + honest built-in responses.
 * No provider calls, fake execution, hidden context, or arbitrary FAQ fallback.
 */

export const MENTOR_MODES = [
  ["hint", "Get a hint"],
  ["debug", "Debug"],
  ["optimize", "Optimize"],
  ["concept", "Explain"],
]

/** Explicit quick-action contract shared by rendering + intent routing. */
export const MENTOR_QUICK_ACTIONS = [
  { actionType: "hint", mode: "hint", label: "Get a hint", question: "Get a hint" },
  { actionType: "debug", mode: "debug", label: "Debug", question: "Debug" },
  { actionType: "optimize", mode: "optimize", label: "Optimize", question: "Optimize" },
  { actionType: "concept", mode: "concept", label: "Explain", question: "Explain" },
]

export function normalizeQuestion(value) {
  return String(value ?? "")
    .toLowerCase()
    .replace(/[“”]/g, '"')
    .replace(/[‘’]/g, "'")
    .replace(/[!?.。！？]+$/g, "")
    .replace(/\s+/g, " ")
    .trim()
}

function includesAny(text, patterns) {
  return patterns.some((pattern) => pattern.test(text))
}

export function classifyMentorIntent(question, mode = "hint", context = {}, explicitAction = null) {
  const normalized = normalizeQuestion(question)
  if (!normalized) return "unknown"

  // Buttons provide an explicit action type. It is checked before conversation
  // intents so a quick action can never be misclassified as a greeting.
  const action = String(explicitAction ?? context.actionType ?? context.explicitAction ?? "").toLowerCase()
  if (action === "hint" || action === "problem_hint" || action === "get_a_hint") return "problem_hint"
  if (action === "debug") return "debug"
  if (action === "optimize") return "optimize"
  if (action === "concept" || action === "explain") return "explain"

  if (includesAny(normalized, [
    /^(hi|hello|hey|hiya|yo|hii|hi mentor|hello mentor)$/,
    /^(good\s+(morning|afternoon|evening|night))(?:\s+(mentor|everyone|team))?$/,
    /^(good morning|good afternoon|good evening)$/,
  ])) return "greeting"

  if (includesAny(normalized, [
    /^(thanks|thank you|thankyou|thank you so much|thanks a lot|appreciate it|appreciated)(?:\s+(mentor|ai|for your help))?$/,
    /^(ty|thx)$/,
  ])) return "thanks"

  if (includesAny(normalized, [
    /^who are you$/,
    /^what are you$/,
    /^who am i talking to$/,
    /^what is your name$/,
    /^introduce yourself$/,
  ])) return "identity"

  if (includesAny(normalized, [
    /^what can you (help me with|do|help)$/,
    /^what can you help me (learn|with)$/,
    /^how can you help( me)?$/,
    /^what can i ask( you)?$/,
    /^what do you do$/,
  ])) return "capabilities"

  // Explicit concept questions take priority over the selected mentor action.
  const concept = findConcept(normalized)
  if (concept) return "concept"

  if (/^get a hint$|^hint$|^give me a hint$|^help me start$|^i need a hint$/.test(normalized)) return "problem_hint"
  if (/^debug$|^debug my code$|^find the bug$/.test(normalized)) return "debug"
  if (/^optimize$|^optimize my code$|^improve efficiency$/.test(normalized)) return "optimize"
  if (/^explain$|^explain this$|^explain my code$|^explain this problem$/.test(normalized)) return "explain"

  // `mode` records the user's selected mentor action; it never overrides an
  // unrelated question. Quick-action buttons send explicit trigger phrases.
  if (mode === "debug" && /\b(debug|bug|error|failing|fix)\b/.test(normalized)) return "debug"
  if (mode === "optimize" && /\b(optimize|optimise|efficient|complexity|faster|memory|performance)\b/.test(normalized)) return "optimize"
  if (mode === "hint" && /\b(hint|stuck|approach|start|edge cases|edge case|test|testing)\b/.test(normalized)) return context.problem ? "problem_hint" : "unknown"
  if (mode === "concept" && normalized.length > 2) return "explain"
  return "unknown"
}

function findConcept(normalized) {
  const q = normalized.replace(/[?.!]$/g, "").trim()
  const concepts = [
    {
      id: "java",
      match: /^(what is java|explain java|java programming|what is java used for)$/,
      title: "What is Java?",
      body: `Java is a **statically typed, object-oriented programming language** that compiles Java source to bytecode and runs it on the **Java Virtual Machine (JVM)**. It supports classes, objects, inheritance, interfaces, packages, generics, exception handling and concurrency. Java is widely used for enterprise backends, Android, tools and large maintainable applications.

Simple example:

\`\`\`java
public class HelloMentor {
    public static void main(String[] args) {
        System.out.println("Hello, Java!");
    }
}
\`\`\`

**Practical application:** Java's type checking + mature ecosystem make it useful when a team needs maintainable backend services, libraries, or long-lived production systems.`,
    },
    {
      id: "oop",
      match: /^(explain oop|what is oop|object oriented programming|object-oriented programming|explain object oriented programming)$/,
      title: "Object-oriented programming",
      body: `**Object-oriented programming (OOP)** organizes code around objects that combine state + behavior. Core ideas are:

- **Encapsulation:** expose controlled methods, hide internal fields.
- **Abstraction:** expose essential behavior, hide implementation details.
- **Inheritance:** reuse shared behavior with an *is-a* relationship.
- **Polymorphism:** call shared behavior while concrete implementations differ.

\`\`\`java
interface Shape { double area(); }
class Circle implements Shape {
    private final double radius;
    Circle(double radius) { this.radius = radius; }
    public double area() { return Math.PI * radius * radius; }
}
\`\`\`

**Practical application:** OOP helps boundaries, reuse and testing when relationships are genuinely *is-a* or *has-a*; prefer composition when inheritance would couple unrelated classes.`,
    },
    {
      id: "inheritance",
      match: /^(what is inheritance|explain inheritance|inheritance in java|inheritance)$/,
      title: "Inheritance",
      body: `**Inheritance** lets a subclass reuse + refine behavior from a parent class. In Java use \`extends\`; classes implementing interfaces use \`implements\`. Use \`super(...)\` for a parent constructor and \`@Override\` to replace an inherited method.

\`\`\`java
class Animal { void speak() { System.out.println("..."); } }
class Dog extends Animal {
    @Override void speak() { System.out.println("Woof"); }
}
\`\`\`

**Practical application:** model genuine *is-a* relationships such as \`Dog extends Animal\`. Prefer composition when a class merely *has* another object; avoid deep inheritance hierarchies.`,
    },
    {
      id: "polymorphism",
      match: /^(what is polymorphism|explain polymorphism|polymorphism in java|polymorphism)$/,
      title: "Polymorphism",
      body: `**Polymorphism** means one contract can have many implementations. **Compile-time** polymorphism includes method overloading; **runtime** polymorphism uses method overriding + dynamic dispatch. A reference to a parent type or interface can call the concrete object's implementation.

\`\`\`java
Shape shape = new Circle(2.0);
double area = shape.area(); // Circle.area runs
\`\`\`

**Practical application:** write code against stable interfaces, inject different implementations, and test real variants; don't assume which concrete class a caller supplies.`,
    },
    {
      id: "recursion",
      match: /^(what is recursion|explain recursion|recursion)$/,
      title: "Recursion",
      body: `**Recursion** is a method/function calling itself on a smaller subproblem. Every recursive solution needs a **base case** that stops recursion + a **progress step** that moves toward it.

\`\`\`java
int factorial(int n) {
    if (n <= 1) return 1;      // base case
    return n * factorial(n - 1); // smaller subproblem
}
\`\`\`

**Practical application:** recursion is natural for trees, divide-and-conquer, backtracking + recursive data. For simple loops, iteration often uses less call-stack space; verify termination + depth.`,
    },
    {
      id: "hashmap",
      match: /^(what is a hashmap|what is hashmap|explain hashmap|hashmap in java|hashmap)$/,
      title: "HashMap",
      body: `**HashMap** stores key→value pairs using hashing + buckets. Average expected \`put\`, \`get\`, \`remove\`, and \`containsKey\` are \`O(1)\`, but worst-case costs can grow and **iteration order is not guaranteed**. Keys should remain stable while stored + obey correct \`hashCode()\` / \`equals()\` contracts. Null policies vary by map type.

\`\`\`java
Map<String, Integer> counts = new HashMap<>();
counts.put("java", 1);
counts.merge("java", 1, Integer::sum);
int javaCount = counts.getOrDefault("java", 0);
\`\`\`

**Practical application:** frequency counting, caches, lookups + grouping. Use \`LinkedHashMap\` for insertion order or \`TreeMap\` for sorted keys.`,
    },
  ]
  const found = concepts.find((concept) => concept.match.test(q))
  return found || null
}

export function findConceptAnswer(question) {
  return findConcept(normalizeQuestion(question))?.body || null
}

function problemSummary(problem) {
  const title = String(problem?.title || "").trim()
  const description = String(problem?.description || "").trim()
  const constraints = String(problem?.constraints || "").trim()
  const rawExamples = Array.isArray(problem?.visibleTestCases)
    ? problem.visibleTestCases
    : Array.isArray(problem?.examples)
      ? problem.examples
      : Array.isArray(problem?.testCases)
        ? problem.testCases
        : Array.isArray(problem?.sampleTests) ? problem.sampleTests : []
  const examples = rawExamples.slice(0, 3)
  return { title, description, constraints, examples }
}

function formatExamples(examples) {
  if (!examples.length) return "No visible examples were supplied."
  return examples.map((test, index) => {
    if (typeof test === "string") return `**Example ${index + 1}**\n\n\`\`\`text\n${test.trim()}\n\`\`\``
    const input = test?.input ?? test?.inputData ?? test?.sampleInput ?? test?.stdin ?? ""
    const output = test?.expectedOutput ?? test?.output ?? test?.expected ?? test?.sampleOutput ?? test?.stdout ?? ""
    return `**Example ${index + 1}**\n\nInput:\n\`\`\`text\n${String(input).trim()}\n\`\`\`\nOutput:\n\`\`\`text\n${String(output).trim()}\n\`\`\``
  }).join("\n\n")
}

function problemHint(problem, language) {
  if (!problem?.title && !problem?.description) {
    return "I don't have enough information to give a problem-specific hint. Select a problem or paste its title, description, examples + constraints, and say which part you are stuck on."
  }
  const { title, description, constraints, examples } = problemSummary(problem)
  const haystack = `${title}\n${description}`.toLowerCase()
  const relevant = []
  const isTwoSum =
    /\btwo\s*sum\b/.test(haystack) ||
    (/\barray\b/.test(haystack) && /\btarget\b/.test(haystack) && /\b(sum|add up)\b/.test(haystack))
  if (isTwoSum) {
    relevant.push(
      "For each array element, ask **what other value would complete `target`.** Can you check whether that complement appeared earlier + which earlier index it used, without reusing the same element?",
      "Walk one supplied example by hand. Check duplicates, negative values + two equal elements; keep separate test cases for no match only when the problem permits one."
    )
  }
  if (/linked\s*list/.test(haystack)) relevant.push("Track only pointers you can actually reach, draw a small 3-node case, and check which `next` references change; test empty, one-node and two-node inputs.")
  if (/\barray|arrays|subarray\b/.test(haystack)) relevant.push("Test empty + single-element arrays, duplicates, already sorted data, and both ends; write what invariant your scan or window maintains.")
  if (/\bstring|strings|substring\b/.test(haystack)) relevant.push("Check empty strings, repeated characters + Unicode boundaries; write what invariant your scan maintains.")
  if (/\btree|binary tree|bst\b/.test(haystack)) relevant.push("Draw a tiny tree; decide what each recursive call returns + what happens for an empty/null child before coding.")
  if (/\bgraph\b/.test(haystack)) relevant.push("Name vertices + edges, choose DFS/BFS, and mark visited before expanding neighbors; test disconnected + cyclic graphs.")
  if (/\bsort|sorting\b/.test(haystack)) relevant.push("Separate correctness from ordering + stability requirements; check empty, duplicate + already-sorted inputs.")
  if (/\bdp|dynamic programming\b/.test(haystack)) relevant.push("Define the state + recurrence in words, find a base case + required evaluation order, then test a tiny exhaustive case.")

  return [
    `### Hints for ${title || "the selected problem"}`,
    `You're working in **${language || "the selected language"}**. This is progressive guidance, not a full solution.`,
    description ? `**What the problem asks:**\n${description}` : null,
    examples.length ? `**Actual supplied examples:**\n\n${formatExamples(examples)}` : null,
    constraints ? `**Constraints to honor:**\n${constraints}` : null,
    `**Next steps:**\n1. Restate inputs, outputs + edge cases in your own words.\n2. Match those requirements against the actual examples${examples.length ? "" : " once supplied"}.\n3. Choose the simplest approach first, write an invariant, then check required complexity from constraints.`,
    relevant.length ? `**Relevant checks from this problem's wording:**\n${relevant.map((hint) => `- ${hint}`).join("\n")}` : null,
  ].filter(Boolean).join("\n\n")
}

function debugAnswer({ code, result, problem, language }) {
  const suppliedCode = String(code ?? "").trim()
  if (!suppliedCode) return "I can't inspect an error because no source code was supplied. Paste the code + paste any compiler error or failing test output; I won't invent a bug."
  const lines = [
    `### Debug review for ${problem?.title || "your code"}`,
    `I can inspect the **supplied ${language || "programming language"} source + reported results**; I have **not executed** it for this answer. Errors + results shown below must come from the supplied report.`,
    `**Supplied source:**\n\n\`\`\`${language || "text"}\n${suppliedCode}\n\`\`\``,
  ]
  const reportedError = result?.compileError || result?.error
  if (result?.compileError) {
    lines.push(`**Reported compiler error:**\n\`\`\`text\n${String(result.compileError).trim()}\n\`\`\``)
  } else if (result?.error) {
    lines.push(`**Reported execution error:**\n\`\`\`text\n${String(result.error).trim()}\n\`\`\``)
  }
  const suppliedTests = Array.isArray(result?.testResults) ? result.testResults : Array.isArray(result?.results) ? result.results : []
  const failures = suppliedTests
    .filter((test) => test && test.passed === false && !test.hidden)
    .slice(0, 3)
  if (failures.length) {
    lines.push(`**Reported failing tests:**\n${failures.map((test, index) => {
      const number = test.testNumber ?? test.testCaseNumber ?? index + 1
      const expected = test.expectedOutput ?? "(not supplied)"
      const actual = test.actualOutput || "(no output)"
      const testError = test.errorMessage || test.error ? `\nError: ${test.errorMessage || test.error}` : ""
      return `- Test ${number}: expected \`${expected}\`; actual \`${actual}\`.${testError}`
    }).join("\n")}`)
  }
  if (result?.compileError) {
    lines.push("**What is wrong / why / where / fix:** read the reported compiler location + message, check that identifier, type, constructor, import + declaration, reduce to a minimal reproducer, then correct only that reported issue. Re-run compilation + tests to verify; no concrete source-level defect can be proven beyond the reported error from chat alone.")
  } else if (reportedError) {
    lines.push("**What is wrong / why / where / fix:** read the reported runtime error + location, inspect the corresponding inputs + state changes + return path, reduce to a minimal reproducer, + make a focused correction. Re-run a known reproducer + tests; don't invent a cause not supported by the supplied error.")
  } else if (failures.length) {
    lines.push("**What is wrong / why / where / fix:** compare each shown expected + actual output against the code path producing it; check boundary cases + which statement returns/mutates incorrectly. Re-run that failing test after a focused change. No unrelated error is assumed.")
  } else {
    lines.push("**What is wrong:** not provable from source alone without an error or failing test. **Why:** no concrete failure evidence was supplied. **Where:** start at inputs + outputs, return statements + branches + state changes. **Fix:** provide compiler output or a failing test + expected vs actual; then inspect the exact failing path rather than guessing.")
  }
  lines.push(`**Also check:** ${problem?.constraints || "all stated constraints + visible examples"}.`)
  return lines.join("\n\n")
}

function optimizeAnswer({ code, problem, result, language }) {
  const suppliedCode = String(code ?? "").trim()
  if (!suppliedCode) return "I can't analyze performance because no source code was supplied. Paste code + actual constraints + profile/test output; complexity and bottlenecks can't be inferred responsibly."
  const observations = []
  if (/\bfor\s*\([\s\S]{0,250}\bfor\s*\(/.test(suppliedCode) || /\bfor[\s\S]{0,250}\bfor\b/.test(suppliedCode)) observations.push("Nested loops need closer inspection; verify whether inner work can be reduced or a set/map/precomputation removes repeated scans.")
  if (/\bwhile\s*\([\s\S]{0,250}\bfor\b|\bfor\s*\([\s\S]{0,250}\bwhile\b/.test(suppliedCode)) observations.push("Loop nesting around another loop requires tracing iteration counts.")
  if (/\.(contains|indexOf|lastIndexOf|find)\s*\(/.test(suppliedCode)) observations.push("A membership/search call inside other work may hide `O(n)` work; verify its receiver size + calling context.")
  if (/\.(sort)\s*\(|\bsorted\s*\(/.test(suppliedCode)) observations.push("Sorting has `O(n log n)` cost in typical implementations; check whether ordering is actually required.")
  if (/new\s+(ArrayList|HashMap|HashSet|List|Map|Set)\b/.test(suppliedCode)) observations.push("Auxiliary collections may trade space for time; verify which memory savings or lookup gains matter.")

  const isTwoSum = /\btwo\s*sum\b/i.test(String(problem?.title || "")) ||
    (/\barray\b/i.test(String(problem?.description || "")) && /\btarget\b/i.test(String(problem?.description || "")))
  const suggestedImprovements = [
    "first establish correctness + benchmark baseline at realistic input; then reduce repeated scans/work, use suitable hashing/sorting + preserve required complexity; re-run tests + measure time/space after one change.",
  ]
  if (isTwoSum) suggestedImprovements.push("For Two Sum, inspect whether an inner search for a complement can be replaced by remembering earlier values + their indices + looking up `target - current`, preserving which indices may be reused + which matching is required.")

  return [
    `### Optimization review for ${problem?.title || "supplied code"}`,
    `Source inspected in **${language || "the selected language"}**; **not executed or profiled**.`,
    `**Supplied source inspected:**\n\n\`\`\`${language || "text"}\n${suppliedCode}\n\`\`\``,
    `**Time complexity:** exact complexity can't be proven for arbitrary source without tracing iteration counts + called APIs; currently ${result?.runtimeMs != null ? `a reported runtime of ${result.runtimeMs}ms isn't complexity evidence` : "no reliable complexity measurement was supplied"}.`,
    `**Space complexity:** inspect auxiliary storage + recursion depth; exact peak space can't be claimed without profiling or full algorithm context.`,
    `**Performance bottlenecks:** ${observations.length ? observations.map((x) => `\n- ${x}`).join("") : "no definite bottleneck is proven; profile hot paths + test at required constraint sizes."}`,
    `**Suggested improvements:**\n${suggestedImprovements.map((improvement) => `- ${improvement}`).join("\n")}`,
    problem?.constraints ? `**Required constraints:** ${problem.constraints}` : null,
  ].filter(Boolean).join("\n\n")
}

function explainAnswer({ question, code, problem, result, language }) {
  const concept = findConceptAnswer(question)
  if (concept) return concept
  const suppliedCode = String(code ?? "").trim()
  const sourceBlock = suppliedCode
    ? `**Supplied ${language || "programming language"} source (not executed):**\n\n\`\`\`${language || "text"}\n${suppliedCode}\n\`\`\``
    : null

  if (problem?.title || problem?.description) {
    const { title, description, constraints, examples } = problemSummary(problem)
    return [
      `### ${title || "Selected problem"}`,
      `You're asking about **${question.trim()}**. Here is what can be established from the selected problem; no code was executed.`,
      description || "No description was supplied.",
      examples.length ? `**Examples:**\n\n${formatExamples(examples)}` : null,
      constraints ? `**Constraints:**\n${constraints}` : null,
      sourceBlock,
      `**How to check the approach:** match each requirement + constraint to a code path, verify which values are read + returned, then test the supplied examples + boundary cases. ${result?.compileError ? `Reported compiler error: ${result.compileError}` : "No concrete correctness or runtime result can be inferred from source alone."}`,
    ].filter(Boolean).join("\n\n")
  }
  if (suppliedCode) {
    const observations = []
    if (/\bclass\s+\w+/.test(suppliedCode)) observations.push("A class/object structure is declared.")
    if (/\bfor\b|\bwhile\b/.test(suppliedCode)) observations.push("Looping controls which work repeats; inspect iteration bounds + what changes each iteration.")
    if (/\bif\b/.test(suppliedCode)) observations.push("Conditional branches choose which work runs; inspect both true + false paths.")
    if (/\breturn\b/.test(suppliedCode)) observations.push("Return statements determine which value leaves the function + which paths exit early.")
    if (/\bthrow\b/.test(suppliedCode)) observations.push("Thrown errors define explicit failure paths.")
    if (/\btry\b/.test(suppliedCode)) observations.push("Try/catch or try/finally regions require checking which exceptions + cleanup paths are handled.")
    return [
      `### Explanation for supplied ${language || "programming language"} code`,
      `The source was inspected **without executing it**. The sections below describe source structure, not proven runtime output.`,
      `**What can be established:**\n${(observations.length ? observations : ["The supplied source is shown; no narrower concept or line was selected."]).map((item) => `- ${item}`).join("\n")}`,
      sourceBlock,
      `**To verify what it does at runtime:** inspect inputs, outputs + state changes, run a small known example, + compare actual + expected output. Point to a line/function if you want control flow, data flow, a bug, or complexity explained in more detail.`,
    ].filter(Boolean).join("\n\n")
  }
  return `I don't have enough information to explain **${question.trim()}** reliably. Provide the code/problem or name the specific concept + what you already understand.`
}

export function buildMentorReply({
  question,
  mode = "hint",
  code = "",
  problem = null,
  result = null,
  language = "java",
  action = null,
  actionType = null,
  explicitAction = null,
}) {
  const text = String(question ?? "").trim()
  const selectedAction = action ?? actionType ?? explicitAction
  const intent = classifyMentorIntent(text, mode, { problem, code, actionType: selectedAction }, selectedAction)
  const context = { question: text, code, problem, result, language }

  if (intent === "greeting") return `Hello! I'm your **SRH CodeVerse AI Mentor**. I can help you understand programming concepts, debug code, optimize solutions and prepare for interviews. What would you like to learn today?`
  if (intent === "thanks") return `You're welcome! What would you like to work on next?`
  if (intent === "identity") return `I'm your **SRH CodeVerse AI Mentor**, an in-app coding assistant for explanations, problem-specific hints, debugging, optimization, interview preparation + learning. I don't invent code execution results.`
  if (intent === "capabilities") return `I can help you:

- Explain **Java, DSA, SQL, Spring Boot, React + other programming concepts**.
- Give **progressive hints** from the selected problem's actual title, description, examples, constraints + language.
- **Debug** code + reported compiler/test errors.
- Review **time + space complexity + performance**.
- **Explain** problems, examples, requirements + code.
- Prepare for **interviews, career + placement** questions.

Select **Get a hint**, **Debug**, **Optimize**, **Explain**, or ask a specific question.`
  if (intent === "concept") return findConceptAnswer(text) || explainAnswer(context)
  if (intent === "problem_hint") return problemHint(problem, language)
  if (intent === "debug") return debugAnswer(context)
  if (intent === "optimize") return optimizeAnswer(context)
  if (intent === "explain") return explainAnswer(context)
  return `I don't have enough information to answer that reliably. Could you clarify which concept, problem requirement, code excerpt, or error you want help with?${problem?.title ? ` Your selected problem is **${problem.title}**; name the part you need.` : ""}`
}
