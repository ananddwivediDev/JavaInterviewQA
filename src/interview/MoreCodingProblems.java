package interview;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * Problems 23–50 of the coding round (1–22 are in CodingProblems.java), solved in Java 17.
 * Run: javac -d out src/interview/*.java && java -cp out interview.MoreCodingProblems
 */
public final class MoreCodingProblems {

    private MoreCodingProblems() {}

    // ---------- Arrays ----------

    /** 23. Rotate array right by k, in place (three reversals). */
    static void rotate(int[] a, int k) {
        k %= a.length;
        reverse(a, 0, a.length - 1); reverse(a, 0, k - 1); reverse(a, k, a.length - 1);
    }
    private static void reverse(int[] a, int i, int j) { while (i < j) { int t = a[i]; a[i++] = a[j]; a[j--] = t; } }

    /** 24. Container with most water (two pointers). */
    static int maxArea(int[] h) {
        int i = 0, j = h.length - 1, best = 0;
        while (i < j) {
            best = Math.max(best, Math.min(h[i], h[j]) * (j - i));
            if (h[i] < h[j]) i++; else j--;
        }
        return best;
    }

    /** 25. Three Sum: unique triplets summing to zero. */
    static List<List<Integer>> threeSum(int[] nums) {
        int[] a = nums.clone(); Arrays.sort(a);
        List<List<Integer>> res = new ArrayList<>();
        for (int i = 0; i < a.length - 2; i++) {
            if (i > 0 && a[i] == a[i - 1]) continue;
            int l = i + 1, r = a.length - 1;
            while (l < r) {
                int s = a[i] + a[l] + a[r];
                if (s == 0) {
                    res.add(List.of(a[i], a[l], a[r]));
                    while (l < r && a[l] == a[l + 1]) l++;
                    while (l < r && a[r] == a[r - 1]) r--;
                    l++; r--;
                } else if (s < 0) l++; else r--;
            }
        }
        return res;
    }

    /** 26. Product of array except self, no division. */
    static int[] productExceptSelf(int[] a) {
        int[] out = new int[a.length];
        out[0] = 1;
        for (int i = 1; i < a.length; i++) out[i] = out[i - 1] * a[i - 1];
        int right = 1;
        for (int i = a.length - 1; i >= 0; i--) { out[i] *= right; right *= a[i]; }
        return out;
    }

    /** 27. Best time to buy and sell stock once. */
    static int maxProfit(int[] prices) {
        int min = Integer.MAX_VALUE, best = 0;
        for (int p : prices) { min = Math.min(min, p); best = Math.max(best, p - min); }
        return best;
    }

    /** 28. Majority element (Boyer–Moore voting). */
    static int majority(int[] a) {
        int candidate = 0, count = 0;
        for (int x : a) { if (count == 0) candidate = x; count += (x == candidate) ? 1 : -1; }
        return candidate;
    }

    /** 29. Find the duplicate in 1..n (n+1 numbers) without modifying the array (Floyd). */
    static int findDuplicate(int[] a) {
        int slow = a[0], fast = a[0];
        do { slow = a[slow]; fast = a[a[fast]]; } while (slow != fast);
        slow = a[0];
        while (slow != fast) { slow = a[slow]; fast = a[fast]; }
        return slow;
    }

    /** 30. Search in a rotated sorted array. */
    static int searchRotated(int[] a, int target) {
        int lo = 0, hi = a.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] == target) return mid;
            if (a[lo] <= a[mid]) {
                if (target >= a[lo] && target < a[mid]) hi = mid - 1; else lo = mid + 1;
            } else {
                if (target > a[mid] && target <= a[hi]) lo = mid + 1; else hi = mid - 1;
            }
        }
        return -1;
    }

    /** 31. K-th largest element using a min-heap of size k. */
    static int kthLargest(int[] a, int k) {
        PriorityQueue<Integer> heap = new PriorityQueue<>();
        for (int x : a) { heap.offer(x); if (heap.size() > k) heap.poll(); }
        return heap.peek();
    }

    // ---------- Strings ----------

    /** 32. Group anagrams. */
    static Collection<List<String>> groupAnagrams(List<String> words) {
        return words.stream().collect(Collectors.groupingBy(w -> {
            char[] c = w.toCharArray(); Arrays.sort(c); return new String(c);
        }, LinkedHashMap::new, Collectors.toList())).values();
    }

    /** 33. String compression: "aabcccccaaa" -> "a2b1c5a3" (return original if not shorter). */
    static String compress(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); ) {
            int j = i;
            while (j < s.length() && s.charAt(j) == s.charAt(i)) j++;
            sb.append(s.charAt(i)).append(j - i);
            i = j;
        }
        return sb.length() < s.length() ? sb.toString() : s;
    }

    /** 34. Longest common prefix. */
    static String longestCommonPrefix(String... words) {
        if (words.length == 0) return "";
        String prefix = words[0];
        for (String w : words) while (!w.startsWith(prefix)) prefix = prefix.substring(0, prefix.length() - 1);
        return prefix;
    }

    /** 35. Reverse the words in a sentence. */
    static String reverseWords(String s) {
        List<String> words = Arrays.asList(s.strip().split("\\s+"));
        Collections.reverse(words);
        return String.join(" ", words);
    }

    /** 36. Roman numeral to integer. */
    static int romanToInt(String s) {
        Map<Character, Integer> v = Map.of('I', 1, 'V', 5, 'X', 10, 'L', 50, 'C', 100, 'D', 500, 'M', 1000);
        int total = 0;
        for (int i = 0; i < s.length(); i++) {
            int cur = v.get(s.charAt(i));
            int next = i + 1 < s.length() ? v.get(s.charAt(i + 1)) : 0;
            total += cur < next ? -cur : cur;
        }
        return total;
    }

    // ---------- Linked lists ----------

    static final class Node {
        int val; Node next;
        Node(int val, Node next) { this.val = val; this.next = next; }
        static Node of(int... vals) { Node head = null; for (int i = vals.length - 1; i >= 0; i--) head = new Node(vals[i], head); return head; }
        List<Integer> toList() { List<Integer> l = new ArrayList<>(); for (Node n = this; n != null; n = n.next) l.add(n.val); return l; }
    }

    /** 37. Merge two sorted lists. */
    static Node mergeSorted(Node a, Node b) {
        Node dummy = new Node(0, null), tail = dummy;
        while (a != null && b != null) {
            if (a.val <= b.val) { tail.next = a; a = a.next; } else { tail.next = b; b = b.next; }
            tail = tail.next;
        }
        tail.next = (a != null) ? a : b;
        return dummy.next;
    }

    /** 38. Middle of a linked list (second middle for even length). */
    static Node middle(Node head) {
        Node slow = head, fast = head;
        while (fast != null && fast.next != null) { slow = slow.next; fast = fast.next.next; }
        return slow;
    }

    /** 39. Remove the n-th node from the end in one pass. */
    static Node removeNthFromEnd(Node head, int n) {
        Node dummy = new Node(0, head), fast = dummy, slow = dummy;
        for (int i = 0; i <= n; i++) fast = fast.next;
        while (fast != null) { fast = fast.next; slow = slow.next; }
        slow.next = slow.next.next;
        return dummy.next;
    }

    // ---------- Trees ----------

    record Tree(int val, Tree left, Tree right) {
        static Tree leaf(int v) { return new Tree(v, null, null); }
    }

    /** 40. Level-order traversal (BFS). */
    static List<List<Integer>> levelOrder(Tree root) {
        List<List<Integer>> res = new ArrayList<>();
        if (root == null) return res;
        Deque<Tree> q = new ArrayDeque<>(List.of(root));
        while (!q.isEmpty()) {
            List<Integer> level = new ArrayList<>();
            for (int i = q.size(); i > 0; i--) {
                Tree t = q.poll();
                level.add(t.val());
                if (t.left() != null) q.add(t.left());
                if (t.right() != null) q.add(t.right());
            }
            res.add(level);
        }
        return res;
    }

    /** 41. Maximum depth of a binary tree. */
    static int maxDepth(Tree t) { return t == null ? 0 : 1 + Math.max(maxDepth(t.left()), maxDepth(t.right())); }

    /** 42. Validate a binary search tree. */
    static boolean isValidBst(Tree t) { return isValidBst(t, Long.MIN_VALUE, Long.MAX_VALUE); }
    private static boolean isValidBst(Tree t, long lo, long hi) {
        if (t == null) return true;
        if (t.val() <= lo || t.val() >= hi) return false;
        return isValidBst(t.left(), lo, t.val()) && isValidBst(t.right(), t.val(), hi);
    }

    /** 43. Lowest common ancestor in a BST. */
    static int lcaBst(Tree root, int p, int q) {
        Tree t = root;
        while (true) {
            if (p < t.val() && q < t.val()) t = t.left();
            else if (p > t.val() && q > t.val()) t = t.right();
            else return t.val();
        }
    }

    // ---------- Graphs / DP ----------

    /** 44. Number of islands (DFS flood fill). */
    static int numIslands(char[][] grid) {
        int count = 0;
        for (int r = 0; r < grid.length; r++)
            for (int c = 0; c < grid[0].length; c++)
                if (grid[r][c] == '1') { count++; sink(grid, r, c); }
        return count;
    }
    private static void sink(char[][] g, int r, int c) {
        if (r < 0 || c < 0 || r >= g.length || c >= g[0].length || g[r][c] != '1') return;
        g[r][c] = '0';
        sink(g, r + 1, c); sink(g, r - 1, c); sink(g, r, c + 1); sink(g, r, c - 1);
    }

    /** 45. Coin change: fewest coins to make the amount (-1 if impossible). */
    static int coinChange(int[] coins, int amount) {
        int[] dp = new int[amount + 1];
        Arrays.fill(dp, amount + 1);
        dp[0] = 0;
        for (int a = 1; a <= amount; a++)
            for (int c : coins) if (c <= a) dp[a] = Math.min(dp[a], dp[a - c] + 1);
        return dp[amount] > amount ? -1 : dp[amount];
    }

    /** 46. Longest increasing subsequence length, O(n log n). */
    static int lengthOfLis(int[] a) {
        int[] tails = new int[a.length];
        int size = 0;
        for (int x : a) {
            int i = Arrays.binarySearch(tails, 0, size, x);
            if (i < 0) i = -(i + 1);
            tails[i] = x;
            if (i == size) size++;
        }
        return size;
    }

    /** 47. Primes up to n (Sieve of Eratosthenes). */
    static List<Integer> primesUpTo(int n) {
        boolean[] composite = new boolean[n + 1];
        for (int i = 2; (long) i * i <= n; i++)
            if (!composite[i]) for (int j = i * i; j <= n; j += i) composite[j] = true;
        return IntStream.rangeClosed(2, n).filter(i -> !composite[i]).boxed().toList();
    }

    /** 48. Spiral order of a matrix. */
    static List<Integer> spiral(int[][] m) {
        List<Integer> out = new ArrayList<>();
        int top = 0, bottom = m.length - 1, left = 0, right = m[0].length - 1;
        while (top <= bottom && left <= right) {
            for (int c = left; c <= right; c++) out.add(m[top][c]);
            top++;
            for (int r = top; r <= bottom; r++) out.add(m[r][right]);
            right--;
            if (top <= bottom) { for (int c = right; c >= left; c--) out.add(m[bottom][c]); bottom--; }
            if (left <= right) { for (int r = bottom; r >= top; r--) out.add(m[r][left]); left++; }
        }
        return out;
    }

    // ---------- Concurrency ----------

    /** 49. Producer–consumer with a BlockingQueue and a poison pill. */
    static int producerConsumer(int items) throws InterruptedException {
        BlockingQueue<Integer> q = new ArrayBlockingQueue<>(10);
        final int poison = -1;
        int[] sum = {0};
        Thread producer = new Thread(() -> {
            try { for (int i = 1; i <= items; i++) q.put(i); q.put(poison); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        Thread consumer = new Thread(() -> {
            try { for (int v; (v = q.take()) != poison; ) sum[0] += v; }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        producer.start(); consumer.start(); producer.join(); consumer.join();
        return sum[0];
    }

    /** 50. Thread-safe counter hammered by many tasks (AtomicLong vs plain long). */
    static long concurrentCount(int tasks, int perTask) throws InterruptedException {
        var counter = new java.util.concurrent.atomic.AtomicLong();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            CountDownLatch done = new CountDownLatch(tasks);
            for (int t = 0; t < tasks; t++) pool.execute(() -> {
                for (int i = 0; i < perTask; i++) counter.incrementAndGet();
                done.countDown();
            });
            done.await();
        } finally {
            pool.shutdown();
        }
        return counter.get();
    }

    // ---------- self-check ----------

    private static int passed = 0;
    private static void check(String name, Object actual, Object expected) {
        if (!Objects.deepEquals(actual, expected))
            throw new AssertionError(name + ": expected " + expected + " but got " + actual);
        passed++;
        System.out.printf("OK  %-26s %s%n", name, actual instanceof int[] arr ? Arrays.toString(arr) : actual);
    }

    public static void main(String[] args) throws Exception {
        int[] r = {1, 2, 3, 4, 5, 6, 7}; rotate(r, 3);
        check("23 rotate", r, new int[]{5, 6, 7, 1, 2, 3, 4});
        check("24 maxArea", maxArea(new int[]{1, 8, 6, 2, 5, 4, 8, 3, 7}), 49);
        check("25 threeSum", threeSum(new int[]{-1, 0, 1, 2, -1, -4}), List.of(List.of(-1, -1, 2), List.of(-1, 0, 1)));
        check("26 productExceptSelf", productExceptSelf(new int[]{1, 2, 3, 4}), new int[]{24, 12, 8, 6});
        check("27 maxProfit", maxProfit(new int[]{7, 1, 5, 3, 6, 4}), 5);
        check("28 majority", majority(new int[]{2, 2, 1, 1, 1, 2, 2}), 2);
        check("29 findDuplicate", findDuplicate(new int[]{1, 3, 4, 2, 2}), 2);
        check("30 searchRotated", searchRotated(new int[]{4, 5, 6, 7, 0, 1, 2}, 0), 4);
        check("31 kthLargest", kthLargest(new int[]{3, 2, 1, 5, 6, 4}, 2), 5);
        check("32 groupAnagrams", List.copyOf(groupAnagrams(List.of("eat", "tea", "tan", "ate", "nat", "bat"))),
              List.of(List.of("eat", "tea", "ate"), List.of("tan", "nat"), List.of("bat")));
        check("33 compress", compress("aabcccccaaa"), "a2b1c5a3");
        check("34 longestCommonPrefix", longestCommonPrefix("flower", "flow", "flight"), "fl");
        check("35 reverseWords", reverseWords("  Java 17 is   great "), "great is 17 Java");
        check("36 romanToInt", romanToInt("MCMXCIV"), 1994);
        check("37 mergeSorted", mergeSorted(Node.of(1, 2, 4), Node.of(1, 3, 4)).toList(), List.of(1, 1, 2, 3, 4, 4));
        check("38 middle", middle(Node.of(1, 2, 3, 4, 5)).val, 3);
        check("39 removeNthFromEnd", removeNthFromEnd(Node.of(1, 2, 3, 4, 5), 2).toList(), List.of(1, 2, 3, 5));
        Tree bst = new Tree(6, new Tree(2, Tree.leaf(0), new Tree(4, Tree.leaf(3), Tree.leaf(5))),
                               new Tree(8, Tree.leaf(7), Tree.leaf(9)));
        check("40 levelOrder", levelOrder(bst), List.of(List.of(6), List.of(2, 8), List.of(0, 4, 7, 9), List.of(3, 5)));
        check("41 maxDepth", maxDepth(bst), 4);
        check("42 isValidBst", isValidBst(bst) && !isValidBst(new Tree(5, Tree.leaf(1), new Tree(4, Tree.leaf(3), Tree.leaf(6)))), true);
        check("43 lcaBst", lcaBst(bst, 3, 5), 4);
        char[][] grid = {"11000".toCharArray(), "11000".toCharArray(), "00100".toCharArray(), "00011".toCharArray()};
        check("44 numIslands", numIslands(grid), 3);
        check("45 coinChange", coinChange(new int[]{1, 2, 5}, 11), 3);
        check("46 lengthOfLis", lengthOfLis(new int[]{10, 9, 2, 5, 3, 7, 101, 18}), 4);
        check("47 primesUpTo", primesUpTo(30), List.of(2, 3, 5, 7, 11, 13, 17, 19, 23, 29));
        check("48 spiral", spiral(new int[][]{{1, 2, 3}, {4, 5, 6}, {7, 8, 9}}), List.of(1, 2, 3, 6, 9, 8, 7, 4, 5));
        check("49 producerConsumer", producerConsumer(100), 5050);
        check("50 concurrentCount", concurrentCount(50, 10_000), 500_000L);
        System.out.println("\nAll " + passed + " checks passed.");
    }
}
