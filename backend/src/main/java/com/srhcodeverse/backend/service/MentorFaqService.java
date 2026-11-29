package com.srhcodeverse.backend.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Curated, deterministic knowledge base. Works without any external API key.
 * Answers are labelled built-in and never presented as AI-generated.
 */
@Component
public class MentorFaqService {

    public record Entry(String category, String question, String keywords, String answer) {}

    private static final List<Entry> ENTRIES = List.of(
        entry("Java", "Explain Java OOP with examples.",
            "oop object oriented class object encapsulation inheritance polymorphism abstraction java",
            "Java OOP organizes code around objects. A class is a blueprint and an object is an instance. The four pillars are encapsulation (private fields with public methods), inheritance (extends), polymorphism (one interface, many implementations) and abstraction (interfaces and abstract classes). Example: interface Shape { double area(); } class Circle implements Shape { public double area() { return Math.PI * r * r; } }."),
        entry("Java", "What is inheritance in Java?",
            "inheritance extends superclass subclass java override",
            "Inheritance lets a subclass reuse fields and methods of a superclass using `extends`. Use `super()` to call the parent constructor and `@Override` to refine behaviour. Prefer composition when the relationship is not truly 'is-a'."),
        entry("Java", "What is polymorphism in Java?",
            "polymorphism overload override dynamic dispatch java",
            "Polymorphism means one name, many forms. Compile-time polymorphism is method overloading; runtime polymorphism is method overriding with dynamic dispatch. A `List<String> list = new ArrayList<>()` call resolves to ArrayList methods at runtime."),
        entry("Java", "What is encapsulation in Java?",
            "encapsulation private getter setter java",
            "Encapsulation hides internal state. Make fields `private`, expose controlled `getters/setters`, and validate inside those methods. This protects invariants and lets you change internals without breaking callers."),
        entry("Java", "What is abstraction in Java?",
            "abstraction interface abstract class java",
            "Abstraction exposes only essential behaviour. Use an interface for a capability contract (`Runnable`, `Comparable`) and an abstract class when subclasses share state and a common base implementation."),
        entry("Java", "Explain Java Collections framework.",
            "collections list set map arraylist hashmap java",
            "Collections provide reusable data structures. `List` keeps order and duplicates (ArrayList, LinkedList), `Set` enforces uniqueness (HashSet, TreeSet), and `Map` stores key-value pairs (HashMap, TreeMap). Choose by access pattern: ArrayList for indexed reads, HashSet for membership, HashMap for key lookup."),
        entry("Java", "Explain exception handling in Java.",
            "exception try catch finally throws checked unchecked java",
            "Use `try-catch-finally` or try-with-resources. Checked exceptions force handling; unchecked (RuntimeException) usually signal programming errors. Catch specific exceptions, add context, and never swallow errors silently. Example: `try (var in = Files.newInputStream(path)) { ... }`."),
        entry("Java", "Explain Java multithreading basics.",
            "multithreading thread executor concurrency java",
            "A thread is a unit of execution. Prefer `ExecutorService` over raw threads, use immutable data or synchronization for shared state, and prefer `ConcurrentHashMap` and atomic classes. Never call `wait()` without a lock and always use a loop around `wait()` for spurious wakeups."),
        entry("Java", "What are Java 8+ features?",
            "java 8 streams lambda functional interface optional records var",
            "Java 8 added lambdas, streams, functional interfaces, `Optional` and default methods. Later versions added records (Java 16), switch expressions (14), text blocks (15), `var` (10) and virtual threads (21). Streams express transformations declaratively: `list.stream().filter(...).map(...).toList()`."),

        entry("DSA", "Help me solve an array problem.",
            "array prefix sum two pointer sliding window dsa",
            "For array problems try, in order: brute force, prefix sums for range queries, two pointers for sorted or paired data, sliding window for contiguous subarrays, and a hash map for frequency counting. State the invariant before coding and test empty, single-element and duplicate cases."),
        entry("DSA", "Explain string algorithms.",
            "string anagram palindrome substring hashing dsa",
            "Common string patterns: frequency arrays for anagrams, two pointers for palindromes, sliding window for longest substring, and rolling hashes for equality checks. Many string problems reduce to array problems over characters."),
        entry("DSA", "Explain linked lists.",
            "linked list singly doubly fast slow pointer dsa",
            "Linked lists give O(1) insertion at a known node but O(n) random access. Use a dummy head to simplify edge cases and fast/slow pointers for cycle detection and middle-finding. Reverse iteratively with prev/current/next."),
        entry("DSA", "Explain stacks and queues.",
            "stack queue deque monotonic dsa",
            "Stacks are LIFO (undo, expression parsing); queues are FIFO (BFS, scheduling). A monotonic stack solves next-greater-element problems in O(n); a deque supports sliding-window maximum in O(n)."),
        entry("DSA", "Explain trees and traversal.",
            "tree binary bst dfs bfs traversal dsa",
            "Trees model hierarchy. Traverse with DFS (in/pre/post-order) or BFS (level order with a queue). A BST gives O(log n) search when balanced; use recursion with clear base cases and verify height balance."),
        entry("DSA", "Explain sorting and searching.",
            "sort binary search quicksort mergesort dsa",
            "Binary search needs sorted data and runs in O(log n). Quicksort is usually fastest in practice (O(n log n) average), mergesort is stable. Know the complexity of built-in sorts and prefer them unless a constraint demands custom logic."),
        entry("DSA", "Explain time and space complexity.",
            "complexity big o time space dsa",
            "Big-O describes growth, not exact runtime. Count nested loops (O(n²)), halving loops (O(log n)) and sorting (O(n log n)). Space includes recursion depth and any auxiliary structures. Always state both time and space for your solution."),

        entry("SQL", "Explain SQL joins.",
            "sql join inner left right full cross",
            "INNER JOIN keeps matching rows. LEFT JOIN keeps all left rows with NULLs for missing matches. RIGHT/FULL keep right or both sides. Use explicit ON conditions and remember that filtering in ON (join condition) differs from filtering in WHERE (after join)."),
        entry("SQL", "Explain SQL subqueries.",
            "sql subquery exists in correlated",
            "A subquery is a query nested inside another. Use `IN` for membership, `EXISTS` for correlated existence checks (often faster), and scalar subqueries for single values. Correlated subqueries run per outer row, so indexes matter."),
        entry("SQL", "Explain GROUP BY and HAVING.",
            "sql group by having aggregate count",
            "GROUP BY groups rows before aggregation (COUNT, SUM, AVG). WHERE filters before grouping; HAVING filters grouped results. Example: `SELECT dept, COUNT(*) FROM emp GROUP BY dept HAVING COUNT(*) > 5;`"),
        entry("SQL", "Explain database indexes.",
            "sql index btree composite covering",
            "Indexes speed reads with B-trees but slow writes and consume space. Create composite indexes matching your WHERE and ORDER BY column order (leftmost prefix rule). Avoid indexes on low-cardinality columns and check query plans before adding more."),
        entry("SQL", "Explain normalization.",
            "sql normalization 1nf 2nf 3nf denormalize",
            "Normalization removes redundancy: 1NF atomic values, 2NF no partial dependency on composite keys, 3NF no transitive dependency. Normalize for write integrity, then denormalize selectively for read performance with measured need."),
        entry("SQL", "Explain primary and foreign keys.",
            "sql primary key foreign key constraint",
            "A PRIMARY KEY uniquely identifies a row and is NOT NULL. A FOREIGN KEY enforces referential integrity to another table's key. Use ON DELETE/UPDATE rules deliberately and index foreign keys for join performance."),

        entry("Spring Boot", "Explain Spring Boot architecture.",
            "spring boot architecture layers controller service repository",
            "A typical Spring Boot app layers Controller (HTTP), Service (business rules), Repository (persistence) and Entity (model). Spring context wires dependencies via constructor injection. Auto-configuration and starters reduce boilerplate; profiles and properties externalize configuration."),
        entry("Spring Boot", "What is dependency injection?",
            "spring dependency injection ioc bean autowired",
            "Dependency injection means the framework supplies collaborators instead of a class creating them. Prefer constructor injection, declare interfaces for collaborators and let Spring manage bean lifecycle and scopes."),
        entry("Spring Boot", "Explain building REST APIs with Spring.",
            "spring rest api controller get post status dto",
            "Use `@RestController` with `@GetMapping`/`@PostMapping`, return DTOs rather than entities, and map domain errors to proper HTTP statuses with `@RestControllerAdvice`. Validate inputs and keep controllers thin."),
        entry("Spring Boot", "Explain Spring Data JPA and Hibernate.",
            "spring data jpa hibernate repository orm entity",
            "JPA maps objects to relational tables; Hibernate is the common provider. Spring Data repositories derive queries from method names or `@Query`. Watch the N+1 problem: use fetch joins or `@EntityGraph`, and keep transactions short."),
        entry("Spring Boot", "Explain Spring Security basics.",
            "spring security filter chain jwt authentication authorization role",
            "Spring Security uses a filter chain for authentication and authorization. Configure permitAll for public routes and authenticated for the rest, hash passwords with BCrypt, and validate JWTs in a filter. Never disable CSRF/CORS blindly in production."),
        entry("Spring Boot", "Explain microservices basics.",
            "spring microservices config discovery gateway resilience",
            "Microservices split a system into independently deployable services with their own data. Use centralized config, service discovery, an API gateway, timeouts, retries with backoff and circuit breakers. Prefer splitting by business capability, not by technical layer."),

        entry("React", "Explain React hooks.",
            "react hooks usestate useeffect usememo usecallback",
            "Hooks let function components use state and effects. `useState` stores local state, `useEffect` synchronizes with external systems, `useMemo`/`useCallback` memoize values and functions. Always call hooks at the top level in the same order."),
        entry("React", "Explain useEffect.",
            "react usecleanup effect dependency cleanup",
            "`useEffect` runs after render to sync with things outside React (timers, subscriptions, fetch). Return a cleanup function and list every value used inside in the dependency array. Avoid effects for derivable state."),
        entry("React", "Explain Context API.",
            "react context provider consumer props drilling",
            "Context shares values across a component tree without prop drilling. Create a context, wrap consumers with a Provider and read via `useContext`. Use it for truly global values like theme/auth; keep frequently changing data in local state or a store."),
        entry("React", "Explain routing in React.",
            "react router route link params navigate",
            "React Router maps URLs to components with `<Routes>` and `<Route>`, navigates with `<Link>` or `useNavigate()`, and reads URL params with `useParams()`. Protect private routes with a wrapper that checks authentication."),
        entry("React", "Explain components, props and state.",
            "react component props state render",
            "Components are reusable UI functions. Props are read-only inputs from a parent; state is local mutable data owned by the component. Keep components small, lift shared state to the nearest common parent, and derive values instead of duplicating them in state."),

        entry("Interview", "Give me 5 Java interview questions.",
            "java interview questions list five",
            "1) Difference between == and equals? 2) What makes a class immutable? 3) Explain HashMap internals and collisions. 4) What is the difference between abstract class and interface? 5) Why prefer composition over inheritance? Prepare each with a small code example and a trade-off."),
        entry("Interview", "Give me 5 SQL interview questions.",
            "sql interview questions list five joins index",
            "1) Inner vs LEFT JOIN? 2) What does an index do and when can it hurt? 3) WHERE vs HAVING? 4) How do you find duplicate rows? 5) Explain normalization with an example. Practise writing queries on paper before running them."),
        entry("Interview", "Give me 5 Spring Boot interview questions.",
            "spring boot interview questions list five",
            "1) How does auto-configuration work? 2) What is the difference between @Component and @Service? 3) How do you handle transactions? 4) What causes N+1 queries? 5) How do you secure an endpoint with JWT? Relate each answer to a project you built."),
        entry("Interview", "Give me 5 React interview questions.",
            "react interview questions list five hooks",
            "1) What is the virtual DOM? 2) When would you use useMemo? 3) Explain controlled vs uncontrolled inputs. 4) What is prop drilling and how do you avoid it? 5) How do you handle effects cleanup? Use a small app you built as evidence."),
        entry("Interview", "How do I answer HR interview questions?",
            "hr behavioral questions star tell me about yourself strengths weakness",
            "Use the STAR structure (Situation, Task, Action, Result). For 'tell me about yourself', give a 60-second arc: background, current focus, why this role. For weaknesses, show honest self-awareness plus the concrete improvement steps you took."),
        entry("Interview", "Suggest coding exercises.",
            "coding practice exercises interview prepare dsa",
            "Practise 2-3 problems daily: one easy warm-up, one medium core topic (arrays, strings, trees) and one timed mock. For each, state the approach before coding, write tests by hand, then review complexity. Rotate topics weekly and revisit mistakes."),

        entry("Career", "Help with resume guidance.",
            "resume cv bullet points projects placement",
            "Use 3-4 quantified bullets per project (what you built, tech, measurable impact). Keep one page early in your career, put skills near the top, and mirror keywords from the job description honestly. Link to a clean GitHub repo and a live demo."),
        entry("Career", "How do I explain my projects?",
            "project explanation interview describe architecture",
            "Explain problem, users, architecture, your specific contribution, hardest bug and what you would improve. Mention trade-offs (why this database, why this state approach) and show a demo. Tailor depth to the interviewer's role."),
        entry("Career", "Create a DSA learning roadmap.",
            "dsa roadmap learning plan weeks",
            "A 12-week path: weeks 1-2 complexity and arrays/strings, 3-4 hashing and two pointers, 5-6 stacks/queues and linked lists, 7-8 trees and recursion, 9-10 sorting/searching and greedy, 11 graphs, 12 dynamic programming plus timed revision. Solve 3 problems per weekday and one mock weekly."),
        entry("Career", "Create a Java learning roadmap.",
            "java roadmap learning plan",
            "Start with syntax and OOP, then collections and exceptions, then streams/generics, then JDBC and build tools. Add Spring Boot, REST, JPA and security, and finish with concurrency and performance. Build one small project per stage."),
        entry("Placement", "How do I prepare for placements?",
            "placement preparation schedule aptitude mock interviews",
            "Split daily time: 2 hours DSA, 1 hour core CS (OS, DBMS, networks), 1 hour project revision and 30 minutes aptitude. Give one timed mock interview weekly, track mistakes in a notebook, and revise weak topics every weekend.")
    );

    private static Entry entry(String category, String question, String keywords, String answer) {
        return new Entry(category, question, keywords, answer);
    }

    public List<String> categories() {
        return List.of("Java", "DSA", "SQL", "Spring Boot", "React", "Interview", "Career", "Placement");
    }

    public List<String> suggestions(String category) {
        String normalized = normalize(category);
        return ENTRIES.stream()
                .filter(e -> normalized.isEmpty() || normalize(e.category()).contains(normalized))
                .map(Entry::question)
                .limit(7)
                .toList();
    }

    /** Best-effort keyword match. Returns null when confidence is too low. */
    public Match find(String question) {
        if (question == null || question.isBlank()) return null;
        String normalized = normalize(question);
        String[] tokens = normalized.split("\\s+");
        Entry best = null;
        int bestScore = 0;
        for (Entry candidate : ENTRIES) {
            int score = 0;
            for (String token : tokens) {
                if (token.length() < 3) continue;
                if (normalize(candidate.keywords()).contains(token)) score += 2;
                if (normalize(candidate.question()).contains(token)) score += 3;
            }
            if (score > bestScore) { bestScore = score; best = candidate; }
        }
        if (best == null || bestScore < 4) return null;
        return new Match(best.category(), best.question(), best.answer());
    }

    public record Match(String category, String question, String answer) {}

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9+# ]", " ").replaceAll("\\s+", " ").trim();
    }
}
