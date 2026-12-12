package interview;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.stream.*;

/**
 * Common Java interview coding problems, solved in Java 17.
 * Problems 1–22 (23–50 are in MoreCodingProblems.java).
 * Run: javac -d out src/interview/*.java && java -cp out interview.CodingProblems
 */
public final class CodingProblems {

    private CodingProblems() {}

    // ---------- Strings ----------

    /** Reverse a string without StringBuilder.reverse(). */
    static String reverse(String s) {
        char[] c = s.toCharArray();
        for (int i = 0, j = c.length - 1; i < j; i++, j--) { char t = c[i]; c[i] = c[j]; c[j] = t; }
        return new String(c);
    }

    /** Palindrome ignoring case and non-alphanumerics. */
    static boolean isPalindrome(String s) {
        int i = 0, j = s.length() - 1;
        while (i < j) {
            if (!Character.isLetterOrDigit(s.charAt(i))) { i++; continue; }
            if (!Character.isLetterOrDigit(s.charAt(j))) { j--; continue; }
            if (Character.toLowerCase(s.charAt(i++)) != Character.toLowerCase(s.charAt(j--))) return false;
        }
        return true;
    }

    /** Anagram check: O(n) with a counting array. */
    static boolean isAnagram(String a, String b) {
        if (a.length() != b.length()) return false;
        int[] count = new int[26];
        for (int i = 0; i < a.length(); i++) { count[a.charAt(i) - 'a']++; count[b.charAt(i) - 'a']--; }
        for (int n : count) if (n != 0) return false;
        return true;
    }

    /** First non-repeated character, using streams. */
    static Optional<Character> firstNonRepeated(String s) {
        return s.chars().mapToObj(c -> (char) c)
            .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()))
            .entrySet().stream().filter(e -> e.getValue() == 1).map(Map.Entry::getKey).findFirst();
    }

    /** Longest substring without repeating characters (sliding window). */
    static int longestUniqueSubstring(String s) {
        Map<Character, Integer> last = new HashMap<>();
        int best = 0;
        for (int left = 0, right = 0; right < s.length(); right++) {
            char c = s.charAt(right);
            if (last.containsKey(c) && last.get(c) >= left) left = last.get(c) + 1;
            last.put(c, right);
            best = Math.max(best, right - left + 1);
        }
        return best;
    }

    /** Valid parentheses using a Deque as a stack. */
    static boolean validBrackets(String s) {
        Deque<Character> stack = new ArrayDeque<>();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '(', '[', '{' -> stack.push(c);
                case ')' -> { if (stack.isEmpty() || stack.pop() != '(') return false; }
                case ']' -> { if (stack.isEmpty() || stack.pop() != '[') return false; }
                case '}' -> { if (stack.isEmpty() || stack.pop() != '{') return false; }
                default -> { }
            }
        }
        return stack.isEmpty();
    }

    // ---------- Arrays ----------

    /** Two Sum: indices of two numbers adding to target, O(n). */
    static int[] twoSum(int[] nums, int target) {
        Map<Integer, Integer> seen = new HashMap<>();
        for (int i = 0; i < nums.length; i++) {
            Integer j = seen.get(target - nums[i]);
            if (j != null) return new int[]{j, i};
            seen.put(nums[i], i);
        }
        return new int[0];
    }

    /** Maximum subarray sum (Kadane). */
    static int maxSubArray(int[] a) {
        int best = a[0], cur = a[0];
        for (int i = 1; i < a.length; i++) { cur = Math.max(a[i], cur + a[i]); best = Math.max(best, cur); }
        return best;
    }

    /** Missing number in 0..n. */
    static int missingNumber(int[] a) {
        int n = a.length, xor = n;
        for (int i = 0; i < n; i++) xor ^= i ^ a[i];
        return xor;
    }

    /** Move zeros to the end keeping order, in place. */
    static void moveZeros(int[] a) {
        int w = 0;
        for (int x : a) if (x != 0) a[w++] = x;
        while (w < a.length) a[w++] = 0;
    }

    /** Binary search, returns index or -1. */
    static int binarySearch(int[] sorted, int key) {
        int lo = 0, hi = sorted.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;                    // avoids int overflow
            if (sorted[mid] == key) return mid;
            if (sorted[mid] < key) lo = mid + 1; else hi = mid - 1;
        }
        return -1;
    }

    /** Merge overlapping intervals. */
    static List<int[]> mergeIntervals(int[][] intervals) {
        Arrays.sort(intervals, Comparator.comparingInt(x -> x[0]));
        List<int[]> out = new ArrayList<>();
        for (int[] cur : intervals) {
            if (out.isEmpty() || out.get(out.size() - 1)[1] < cur[0]) out.add(cur.clone());
            else out.get(out.size() - 1)[1] = Math.max(out.get(out.size() - 1)[1], cur[1]);
        }
        return out;
    }

    /** Top K frequent elements with a min-heap, O(n log k). */
    static List<Integer> topKFrequent(int[] nums, int k) {
        Map<Integer, Long> freq = Arrays.stream(nums).boxed()
            .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        PriorityQueue<Map.Entry<Integer, Long>> heap = new PriorityQueue<>(Map.Entry.comparingByValue());
        for (var e : freq.entrySet()) { heap.offer(e); if (heap.size() > k) heap.poll(); }
        List<Integer> res = new ArrayList<>();
        while (!heap.isEmpty()) res.add(heap.poll().getKey());
        Collections.reverse(res);
        return res;
    }

    // ---------- Linked list ----------

    static final class Node {
        int val; Node next;
        Node(int val, Node next) { this.val = val; this.next = next; }
    }

    static Node reverseList(Node head) {
        Node prev = null;
        while (head != null) { Node next = head.next; head.next = prev; prev = head; head = next; }
        return prev;
    }

    /** Floyd's cycle detection. */
    static boolean hasCycle(Node head) {
        Node slow = head, fast = head;
        while (fast != null && fast.next != null) {
            slow = slow.next; fast = fast.next.next;
            if (slow == fast) return true;
        }
        return false;
    }

    // ---------- Recursion / DP ----------

    /** Fibonacci with memoisation. */
    static long fib(int n, Map<Integer, Long> memo) {
        if (n < 2) return n;
        Long cached = memo.get(n);
        if (cached != null) return cached;
        long v = fib(n - 1, memo) + fib(n - 2, memo);
        memo.put(n, v);
        return v;
    }

    /** Climbing stairs (1 or 2 steps), O(1) space. */
    static int climbStairs(int n) {
        int a = 1, b = 1;
        for (int i = 2; i <= n; i++) { int c = a + b; a = b; b = c; }
        return b;
    }

    // ---------- Streams on records ----------

    record Employee(String name, String dept, double salary, int age) {}

    static Map<String, Optional<Employee>> topEarnerPerDept(List<Employee> emps) {
        return emps.stream().collect(Collectors.groupingBy(Employee::dept,
            TreeMap::new, Collectors.maxBy(Comparator.comparingDouble(Employee::salary))));
    }

    static Optional<Double> secondHighestSalary(List<Employee> emps) {
        return emps.stream().map(Employee::salary).distinct()
            .sorted(Comparator.reverseOrder()).skip(1).findFirst();
    }

    // ---------- Concurrency ----------

    /** Print odd and even numbers alternately with two threads. */
    static List<String> oddEvenPrinter(int max) throws InterruptedException {
        List<String> out = Collections.synchronizedList(new ArrayList<>());
        Object lock = new Object();
        int[] counter = {1};
        Runnable task = () -> {
            boolean odd = Thread.currentThread().getName().equals("odd");
            synchronized (lock) {
                while (counter[0] <= max) {
                    if ((counter[0] % 2 == 1) == odd) {
                        out.add(Thread.currentThread().getName() + ":" + counter[0]++);
                        lock.notifyAll();
                    } else {
                        try { lock.wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
                    }
                }
                lock.notifyAll();
            }
        };
        Thread t1 = new Thread(task, "odd"), t2 = new Thread(task, "even");
        t1.start(); t2.start(); t1.join(); t2.join();
        return out;
    }

    /** Fetch in parallel and combine with CompletableFuture. */
    static String parallelFetch() {
        ExecutorService io = Executors.newFixedThreadPool(2);
        try {
            CompletableFuture<String> user = CompletableFuture.supplyAsync(() -> "user-42", io);
            CompletableFuture<Integer> orders = CompletableFuture.supplyAsync(() -> 3, io);
            return user.thenCombine(orders, (u, o) -> u + " has " + o + " orders")
                .orTimeout(2, TimeUnit.SECONDS).join();
        } finally {
            io.shutdown();
        }
    }

    // ---------- LRU cache ----------

    static final class LruCache<K, V> extends LinkedHashMap<K, V> {
        private static final long serialVersionUID = 1L;
        private final int capacity;
        LruCache(int capacity) { super(16, 0.75f, true); this.capacity = capacity; }
        @Override protected boolean removeEldestEntry(Map.Entry<K, V> eldest) { return size() > capacity; }
    }

    // ---------- self-check ----------

    private static int passed = 0;
    private static void check(String name, Object actual, Object expected) {
        boolean ok = Objects.deepEquals(actual, expected);
        if (!ok) throw new AssertionError(name + ": expected " + expected + " but got " + actual);
        passed++;
        System.out.printf("OK  %-28s %s%n", name, actual instanceof int[] arr ? Arrays.toString(arr) : actual);
    }

    public static void main(String[] args) throws Exception {
        check("reverse", reverse("java17"), "71avaj");
        check("isPalindrome", isPalindrome("A man, a plan, a canal: Panama"), true);
        check("isAnagram", isAnagram("listen", "silent"), true);
        check("firstNonRepeated", firstNonRepeated("swiss"), Optional.of('w'));
        check("longestUniqueSubstring", longestUniqueSubstring("abcabcbb"), 3);
        check("validBrackets", validBrackets("{[()()]}") && !validBrackets("(]"), true);
        check("twoSum", twoSum(new int[]{2, 7, 11, 15}, 9), new int[]{0, 1});
        check("maxSubArray", maxSubArray(new int[]{-2, 1, -3, 4, -1, 2, 1, -5, 4}), 6);
        check("missingNumber", missingNumber(new int[]{3, 0, 1}), 2);
        int[] z = {0, 1, 0, 3, 12}; moveZeros(z);
        check("moveZeros", z, new int[]{1, 3, 12, 0, 0});
        check("binarySearch", binarySearch(new int[]{1, 3, 5, 7, 9, 11}, 7), 3);
        check("mergeIntervals", mergeIntervals(new int[][]{{1, 3}, {2, 6}, {8, 10}, {15, 18}}).stream()
            .map(Arrays::toString).toList(), List.of("[1, 6]", "[8, 10]", "[15, 18]"));
        check("topKFrequent", topKFrequent(new int[]{1, 1, 1, 2, 2, 3}, 2), List.of(1, 2));
        Node list = new Node(1, new Node(2, new Node(3, null)));
        Node rev = reverseList(list);
        check("reverseList", List.of(rev.val, rev.next.val, rev.next.next.val), List.of(3, 2, 1));
        Node cyc = new Node(1, null); cyc.next = new Node(2, cyc);
        check("hasCycle", hasCycle(cyc), true);
        check("fib(50)", fib(50, new HashMap<>()), 12586269025L);
        check("climbStairs(5)", climbStairs(5), 8);
        var emps = List.of(new Employee("Ana", "IT", 120_000, 30), new Employee("Raj", "IT", 150_000, 40),
                           new Employee("Li", "HR", 90_000, 35), new Employee("Sam", "HR", 95_000, 28));
        check("topEarnerPerDept", topEarnerPerDept(emps).values().stream().map(o -> o.orElseThrow().name()).toList(),
              List.of("Sam", "Raj"));
        check("secondHighestSalary", secondHighestSalary(emps), Optional.of(120_000.0));
        check("oddEvenPrinter", oddEvenPrinter(6),
              List.of("odd:1", "even:2", "odd:3", "even:4", "odd:5", "even:6"));
        check("parallelFetch", parallelFetch(), "user-42 has 3 orders");
        var lru = new LruCache<String, Integer>(2); lru.put("a", 1); lru.put("b", 2); lru.get("a"); lru.put("c", 3);
        check("LruCache", lru.keySet(), Set.of("a", "c"));
        System.out.println("\nAll " + passed + " checks passed.");
    }
}
