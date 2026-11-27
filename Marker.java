/*
 * Marker: the automatic marker for "Assignment: Priority Queues" (ADS101).
 *
 * 40 test cases x 1 mark = 40 marks: parent, leftChild and rightChild 2 each,
 * insert 8, peek 4, poll 10, the PriorityQueue(int[]) constructor 6 and
 * heapSort 6. Only results are marked: there are no marks for style or
 * comments. The test cases are in the TEST CASES section below and match the
 * Marking table in the students' README.md.
 *
 * Needs a JDK (not just a JRE), version 11 or newer. Use the newest JDK you
 * have (17 or 21), so that a student who used newer Java syntax still compiles.
 *
 *     javac Marker.java
 *     java Marker student1-submission.zip     mark one submission and print its report
 *     java Marker submissions/                mark every .zip file in a folder
 *     java Marker a.zip b.zip c.zip           mark several submissions
 *
 * With more than one submission, the marker prints one line per submission and
 * writes marking-results/grades.csv plus one report per submission in
 * marking-results/reports/ (ready to send back to students).
 *
 * A submission can also be a .java file or an unzipped folder, which is handy
 * for checking the marker itself:   java Marker solution/PriorityQueue.java
 *
 * What the marker does on its own:
 *   - Finds PriorityQueue.java anywhere in the zip (a subfolder is fine, and
 *     the "__MACOSX" copies made by macOS are skipped). Only that file is
 *     compiled and marked.
 *   - A submission that does not compile scores 0; the report lists the errors.
 *   - It sets up every test queue itself, by writing the heap and size fields
 *     directly, so a bug in one method cannot spoil the tests of another
 *     method (heapSort is the exception: it is meant to use the others).
 *   - After insert, poll and the constructor, it reads heap and size and
 *     compares them with the heap its own reference code builds with the
 *     README's algorithms. When all the values are different, the heap must
 *     match exactly; when some values repeat, any valid heap that holds the
 *     right values is accepted.
 *   - A test case earns its mark only if every check in it is right. peek()
 *     and heapSort() are called twice in each check.
 *   - If a method throws an exception that the README does not allow (anything
 *     but IllegalStateException from peek() or poll() on an empty queue), or
 *     calls System.exit, in any of its test cases, it scores 0 for all of them.
 *   - A test case that runs for more than TIME_LIMIT_MS (5 seconds) scores 0.
 *   - The tests run in a separate JVM, so neither System.exit nor an infinite
 *     loop in a submission can stop the marker.
 *   - A package line is ignored, and anything the student's code prints is hidden.
 *   - Rule 4 forbids java.util.PriorityQueue, TreeSet, TreeMap and library
 *     sorting. The marker does not take marks off for them (it marks results
 *     only), but it notes any use in the report and in grades.csv, so that
 *     you can check by hand.
 */

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

public class Marker {

    // ======================================================================
    //  Settings
    // ======================================================================

    /** The class that students submit, and the file it must be in. */
    static final String CLASS_NAME = "PriorityQueue";
    static final String FILE_NAME = CLASS_NAME + ".java";

    /** Each test case must finish within this many milliseconds. */
    static final long TIME_LIMIT_MS = 5000;

    /** Where the results go when several submissions are marked at once. */
    static final Path RESULTS_DIR = Paths.get("marking-results");

    // ======================================================================
    //  The eight methods that students write (one of them a constructor)
    // ======================================================================

    enum Spec {
        PARENT("parent", "parent", "parent(int)", "public static int parent(int index)", true, int.class),
        LEFT_CHILD("leftChild", "leftChild", "leftChild(int)", "public static int leftChild(int index)", true, int.class),
        RIGHT_CHILD("rightChild", "rightChild", "rightChild(int)", "public static int rightChild(int index)", true, int.class),
        INSERT("insert", "insert", "insert(int)", "public void insert(int value)", false, int.class),
        PEEK("peek", "peek", "peek()", "public int peek()", false),
        POLL("poll", "poll", "poll()", "public int poll()", false),
        CONSTRUCTOR(CLASS_NAME, "constructor", "PriorityQueue(int[])", "public PriorityQueue(int[] values)", false, int[].class),
        HEAP_SORT("heapSort", "heapSort", "heapSort(int[])", "public static int[] heapSort(int[] values)", true, int[].class);

        final String javaName;     // the method's name in PriorityQueue.java
        final String column;       // its column in grades.csv
        final String title;        // the name used in the report
        final String header;       // the method header, as written in the README
        final boolean isStatic;
        final Class<?>[] params;

        Spec(String javaName, String column, String title, String header, boolean isStatic, Class<?>... params) {
            this.javaName = javaName;
            this.column = column;
            this.title = title;
            this.header = header;
            this.isStatic = isStatic;
            this.params = params;
        }
    }

    // ======================================================================
    //  TEST CASES: 40 of them, 1 mark each, in the order of the README's
    //  Marking table (if you change a description here, change it there too).
    //  A test case earns its mark only if EVERY check in it is right.
    //
    //  Heaps are written as arrays in level order, as in the README. The
    //  expected answers are not written here: the marker works them out with
    //  its own reference code (class Ref, near the end of this file), which
    //  follows the README's algorithms step by step. Random values use fixed
    //  seeds, so every student gets the same tests.
    // ======================================================================

    static final int[] EMPTY = {};

    static final List<TestCase> TESTS = buildTests();
    static final int TOTAL_MARKS = TESTS.size();

    static List<TestCase> buildTests() {
        List<TestCase> t = new ArrayList<>();

        add(t, Spec.PARENT, "small indices (1 to 4)", index(Spec.PARENT, 1, 2, 3, 4));
        add(t, Spec.PARENT, "larger indices", index(Spec.PARENT, 5, 6, 13, 100, 1001));
        add(t, Spec.LEFT_CHILD, "small indices (0 to 2)", index(Spec.LEFT_CHILD, 0, 1, 2));
        add(t, Spec.LEFT_CHILD, "larger indices", index(Spec.LEFT_CHILD, 6, 13, 49, 500));
        add(t, Spec.RIGHT_CHILD, "small indices (0 to 2)", index(Spec.RIGHT_CHILD, 0, 1, 2));
        add(t, Spec.RIGHT_CHILD, "larger indices", index(Spec.RIGHT_CHILD, 6, 13, 49, 500));

        int[] fifty = distinctValues(82, 50, -1000, 1000);
        add(t, Spec.INSERT, "into an empty queue",
                all(insert(EMPTY, 5), insert(EMPTY, -3)));
        add(t, Spec.INSERT, "the new value moves up one level",
                all(insert(EMPTY, 8, 3), insert(heap(2, 6), 1), insert(heap(1, 5, 2), 3)));
        add(t, Spec.INSERT, "the new value moves all the way up to the root",
                all(insert(EMPTY, 12, 18, 25, 3), insert(heap(1, 2, 3, 4, 5, 6, 7), 0)));
        add(t, Spec.INSERT, "the new value stops part of the way up",
                all(insert(heap(1, 10, 20, 30, 40), 5), insert(heap(10, 20, 30, 40, 50, 60, 70, 80), 15)));
        add(t, Spec.INSERT, "nothing moves: the new value is not smaller than its parent",
                all(insert(heap(1, 2, 3), 99), insert(heap(1, 5, 2), 6), insert(EMPTY, 1, 2, 3, 4, 5, 6, 7)));
        add(t, Spec.INSERT, "the array is full, so it must grow",
                all(insert(heap(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), 0), insert(EMPTY, range(25, 1)), insert(EMPTY, range(1, 30))));
        add(t, Spec.INSERT, "repeated values",
                all(insert(EMPTY, 4, 4, 2, 4, 2, 1, 1, 3), insert(heap(5, 5, 5), 5, 5, 4)));
        add(t, Spec.INSERT, "longer random sequences",
                all(insert(EMPTY, distinctValues(81, 60, -500, 500)),
                        insert(Ref.heapOf(Arrays.copyOfRange(fifty, 0, 20)), Arrays.copyOfRange(fifty, 20, 50))));

        add(t, Spec.PEEK, "a queue with one value",
                all(peek(heap(42)), peek(heap(-8))));
        add(t, Spec.PEEK, "several values (the queue must not change)",
                all(peek(heap(3, 5, 8, 9, 6)), peek(heap(10, 20, 15, 30, 40, 25)), peek(Ref.heapOf(distinctValues(84, 30, 1, 99)))));
        add(t, Spec.PEEK, "negative values and zero",
                all(peek(heap(-7, -2, 4, 0)), peek(heap(0, 0, 1)), peek(heap(-100, -50, -60))));
        add(t, Spec.PEEK, "an empty queue (must throw IllegalStateException)",
                all(onEmpty(Spec.PEEK), onEmpty(Spec.PEEK, 5, 3, 8)));

        add(t, Spec.POLL, "a queue with one value",
                all(poll(heap(7)), poll(heap(-4))));
        add(t, Spec.POLL, "two and three values",
                all(poll(heap(2, 9)), poll(heap(1, 4, 3)), poll(heap(1, 3, 4))));
        add(t, Spec.POLL, "swapping with the smaller child (the right one in one heap, the left one in another)",
                all(poll(heap(10, 30, 20, 70, 40)), poll(heap(1, 2, 9, 5, 3))));
        add(t, Spec.POLL, "the moved value sinks to the bottom",
                all(poll(heap(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)), poll(heap(1, 5, 2, 6, 7, 3, 4, 8, 9, 10, 11, 12, 13, 14, 20))));
        add(t, Spec.POLL, "the moved value stops part of the way down",
                all(poll(heap(1, 2, 6, 3, 4, 7, 8, 10, 11, 5)), poll(heap(1, 20, 2, 21, 22, 3, 4, 30, 31, 32, 33, 40, 41, 42, 43, 35))));
        add(t, Spec.POLL, "a node with only a left child",
                all(poll(heap(1, 2, 3, 4, 5)), poll(heap(1, 2, 10, 20, 3, 11, 12, 21, 22, 4, 30))));
        add(t, Spec.POLL, "an empty queue (must throw IllegalStateException)",
                all(onEmpty(Spec.POLL), onEmpty(Spec.POLL, 9, 4, 7)));
        add(t, Spec.POLL, "polling until the queue is empty, with repeated values",
                all(pollAll(Ref.heapOf(randomValues(91, 40, 0, 15))), pollAll(heap(3, 3, 3, 3)), pollAll(heap(1, 1, 2, 1, 1))));
        add(t, Spec.POLL, "polling until the queue is empty: the exact heap after every poll",
                all(pollAll(heap(1, 2, 3, 4, 5, 6, 7, 8)), pollAll(Ref.heapOf(distinctValues(92, 30, -100, 100)))));
        add(t, Spec.POLL, "larger random heaps",
                all(pollSome(Ref.heapOf(distinctValues(93, 100, -1000, 1000)), 50),
                        pollSome(Ref.heapify(distinctValues(94, 250, 0, 5000)), 125)));

        add(t, Spec.CONSTRUCTOR, "an empty array and a single value",
                all(build(EMPTY), build(5)));
        add(t, Spec.CONSTRUCTOR, "small arrays",
                all(build(3, 1, 2), build(10, 4, 7, 1), build(2, 1), build(1, 2, 3)));
        add(t, Spec.CONSTRUCTOR, "arrays in descending order (the last parent has only a left child)",
                all(build(range(9, 0)), build(range(23, 1, 2))));
        add(t, Spec.CONSTRUCTOR, "the queue keeps its own copy of the array",
                all(buildCopies(5, 2, 8, 1, 9, 3), buildCopies(4, 3, 2, 1)));
        add(t, Spec.CONSTRUCTOR, "repeated and negative values",
                all(build(5, 5, 3, 3, 1, 1), build(0, -1, 0, -1, 2, -3, 2), build(randomValues(101, 40, -5, 5))));
        add(t, Spec.CONSTRUCTOR, "larger random arrays",
                all(build(distinctValues(102, 50, -500, 500)), build(distinctValues(103, 101, 0, 1000))));

        add(t, Spec.HEAP_SORT, "an empty array and a single value",
                all(sort(EMPTY), sort(7)));
        add(t, Spec.HEAP_SORT, "small arrays",
                all(sort(8, 3, 6, 1, 9, 2), sort(2, 1), sort(5, 4, 3)));
        add(t, Spec.HEAP_SORT, "repeated and negative values",
                all(sort(3, -1, 3, 0, -1, 2), sort(0, 0, 0), sort(-5, -10, -1)));
        add(t, Spec.HEAP_SORT, "the argument is not changed, and a new array is returned",
                all(sortKeepsArgument(4, 1, 3, 2), sortKeepsArgument(1, 2, 3), sortKeepsArgument(randomValues(113, 20, -50, 50))));
        add(t, Spec.HEAP_SORT, "sorted and reverse-sorted arrays",
                all(sort(range(1, 50)), sort(range(50, 1))));
        add(t, Spec.HEAP_SORT, "large random arrays (up to 1000 values)",
                all(sort(randomValues(111, 1000, -1_000_000, 1_000_000)), sort(randomValues(112, 500, 0, 20))));

        return Collections.unmodifiableList(t);
    }

    static void add(List<TestCase> tests, Spec spec, String description, List<Check> checks) {
        int number = 1;
        for (TestCase other : tests) {
            if (other.spec == spec) number++;
        }
        tests.add(new TestCase(tests.size(), spec, number, description, checks));
    }

    @SafeVarargs
    static List<Check> all(List<Check>... groups) {
        List<Check> checks = new ArrayList<>();
        for (List<Check> g : groups) checks.addAll(g);
        return checks;
    }

    static List<TestCase> testsOf(Spec spec) {
        List<TestCase> result = new ArrayList<>();
        for (TestCase t : TESTS) {
            if (t.spec == spec) result.add(t);
        }
        return result;
    }

    // ----------------------------------------------------------------------
    //  The kinds of check. Each returns null if it passes, or a description
    //  of what went wrong. An exception from the student's code arrives as a
    //  StudentException, and counts as unexpected unless a check catches it.
    // ----------------------------------------------------------------------

    /** parent(i), leftChild(i) or rightChild(i), one check per index. */
    static List<Check> index(Spec spec, int... indexes) {
        List<Check> checks = new ArrayList<>();
        for (int i : indexes) {
            int expected = spec == Spec.PARENT ? (i - 1) / 2 : spec == Spec.LEFT_CHILD ? 2 * i + 1 : 2 * i + 2;
            checks.add(new Check(spec.javaName + "(" + i + ")", false, false, s -> {
                Object answer = s.call(spec, null, i);
                return sameInt(expected, answer) ? null : "expected " + expected + ", got " + show(answer);
            }));
        }
        return checks;
    }

    /** Inserts the values one at a time into a queue whose heap starts as start; checks the heap after every insert. */
    static List<Check> insert(int[] start, int... values) {
        boolean exact = allDifferent(concat(start, values));
        boolean grows = start.length + values.length > 10;
        String what = values.length == 1 ? "insert(" + values[0] + ")" : "insert " + valuesText(values);
        return List.of(new Check(what + " into " + heapText(start), false, grows, s -> {
            Object queue = s.newQueue(start);
            int[] expected = start;
            for (int k = 0; k < values.length; k++) {
                int v = values[k];
                String which = "the " + ordinal(k + 1) + " value";
                expected = Ref.insert(expected, v);
                try {
                    s.call(Spec.INSERT, queue, v);
                } catch (StudentException e) {
                    throw values.length == 1 ? e : e.during("insert(" + v + "), " + which);
                }
                String problem = Ref.check(expected, s.read(queue), exact);
                if (problem != null) {
                    return "after insert(" + v + ")" + (values.length == 1 ? "" : " (" + which + ")") + ", " + problem;
                }
            }
            return null;
        }));
    }

    /** peek() twice on a queue with the given heap: both calls return the root, and the heap does not change. */
    static List<Check> peek(int[] heap) {
        return List.of(new Check("peek() on " + heapText(heap), false, false, s -> {
            Object queue = s.newQueue(heap);
            for (int k = 1; k <= 2; k++) {
                Object answer = s.call(Spec.PEEK, queue);
                if (!sameInt(heap[0], answer)) {
                    return k == 1 ? "expected " + heap[0] + ", got " + show(answer)
                            : "the first call returned " + heap[0] + " (right), but the second call returned " + show(answer);
                }
                int[] after = s.read(queue);
                if (!Arrays.equals(heap, after)) {
                    return "returned " + heap[0] + " (right), but changed the heap to " + heapText(after)
                            + " (peek() must not change the queue)";
                }
            }
            return null;
        }));
    }

    /**
     * peek() or poll(), twice, on an empty queue: each call must throw an IllegalStateException and leave
     * the queue empty. leftovers are old values left in the array's unused places (where size says the
     * queue is empty, whatever the array holds).
     */
    static List<Check> onEmpty(Spec spec, int... leftovers) {
        String call = spec.javaName + "() on []" + (leftovers.length == 0 ? ""
                : " (the array still holds the old values " + valuesText(leftovers) + " in its unused places)");
        return List.of(new Check(call, true, false, s -> {
            Object queue = s.newQueue(EMPTY, leftovers);
            for (int k = 1; k <= 2; k++) {
                Object answer;
                try {
                    answer = s.call(spec, queue);
                } catch (StudentException e) {
                    if (!(e.thrown instanceof IllegalStateException)) throw e;
                    int[] after = s.read(queue);
                    if (after.length > 0) {
                        return "threw an IllegalStateException (right), but the queue is no longer empty: " + heapText(after);
                    }
                    continue;
                }
                return "expected an IllegalStateException, but " + (k == 1 ? "it" : "the second call") + " returned " + show(answer);
            }
            return null;
        }));
    }

    /** One poll() on a queue with the given heap. */
    static List<Check> poll(int[] heap) {
        return List.of(pollCheck("poll() on " + heapText(heap), heap, 1));
    }

    /** poll() once for every value in the heap, until the queue is empty. */
    static List<Check> pollAll(int[] heap) {
        return List.of(pollCheck("poll() " + heap.length + " times on " + heapText(heap), heap, heap.length));
    }

    /** poll() the given number of times on a (large) heap. */
    static List<Check> pollSome(int[] heap, int times) {
        return List.of(pollCheck("poll() " + times + " times on a heap of " + heap.length + " values", heap, times));
    }

    /** Polls `times` times; every poll must return the smallest value and leave the right heap. */
    static Check pollCheck(String call, int[] heap, int times) {
        boolean exact = allDifferent(heap);
        return new Check(call, false, false, s -> {
            Object queue = s.newQueue(heap);
            int[] expected = heap;
            for (int k = 1; k <= times; k++) {
                int smallest = expected[0];
                expected = Ref.poll(expected);
                String which = times == 1 ? "" : "the " + ordinal(k) + " poll() ";
                Object answer;
                try {
                    answer = s.call(Spec.POLL, queue);
                } catch (StudentException e) {
                    throw times == 1 ? e : e.during("the " + ordinal(k) + " poll()");
                }
                if (!sameInt(smallest, answer)) {
                    return which + "returned " + show(answer) + ", expected " + smallest;
                }
                String problem = Ref.check(expected, s.read(queue), exact);
                if (problem != null) {
                    return times == 1 ? "returned " + smallest + " (right), but then " + problem
                            : "after the " + ordinal(k) + " poll(), " + problem;
                }
            }
            return null;
        });
    }

    /** new PriorityQueue(values): the heap must be the bottom-up one (or, with repeated values, any valid heap). */
    static List<Check> build(int... values) {
        boolean exact = allDifferent(values);
        int[] expected = Ref.heapify(values);
        return List.of(new Check("new PriorityQueue(" + arrayText(values) + ")", false, false, s -> {
            Object queue = s.construct(values.clone());
            return Ref.check(expected, s.read(queue), exact);
        }));
    }

    /** The constructor must not change its argument, and changing the argument afterwards must not change the queue. */
    static List<Check> buildCopies(int... values) {
        String call = "new PriorityQueue(a) with a = " + arrayText(values) + ", then a is changed";
        return List.of(new Check(call, false, false, s -> {
            int[] a = values.clone();
            Object queue = s.construct(a);
            if (!Arrays.equals(values, a)) {
                return "the constructor changed the array a to " + arrayText(a) + " (it must not change it)";
            }
            int[] before = s.read(queue);
            for (int i = 0; i < a.length; i++) a[i] = 1000 + i;   // the caller reuses its array
            int[] after = s.read(queue);
            if (!Arrays.equals(before, after)) {
                return "when a changed, the queue changed too, from " + heapText(before) + " to " + heapText(after)
                        + " (the queue must keep its own copy of the values)";
            }
            return null;
        }));
    }

    /** heapSort(values), twice: both calls must return the values in ascending order. */
    static List<Check> sort(int... values) {
        return List.of(sortCheck("heapSort(" + arrayText(values) + ")", values, false));
    }

    /** Like sort, but heapSort must also leave its argument unchanged and return a new array. */
    static List<Check> sortKeepsArgument(int... values) {
        return List.of(sortCheck("heapSort(a) with a = " + arrayText(values), values, true));
    }

    /**
     * Each call gets a fresh copy of the values, so that a heapSort that changes its argument loses only
     * the test case about that ("the argument is not changed"), not every test case.
     */
    static Check sortCheck(String call, int[] values, boolean keepsArgument) {
        int[] expected = Ref.sorted(values);
        return new Check(call, false, false, s -> {
            for (int k = 1; k <= 2; k++) {
                int[] a = values.clone();
                Object answer = s.call(Spec.HEAP_SORT, null, (Object) a);
                String which = k == 1 ? "it" : "the second call";
                int[] actual = asIntArray(answer);
                if (actual == null) return which + " returned " + show(answer) + " instead of an int[]";
                if (!Arrays.equals(expected, actual)) {
                    return k == 1 ? "expected " + arrayText(expected) + ", got " + arrayText(actual) + firstDifference(expected, actual)
                            : "the first call was right, but the second call returned " + arrayText(actual) + firstDifference(expected, actual);
                }
                if (keepsArgument && !Arrays.equals(values, a)) {
                    return "returned the right values, but changed its argument a to " + arrayText(a) + " (heapSort must not change it)";
                }
                if (keepsArgument && answer == a) {
                    return "returned the array a itself, but it must return a new array";
                }
            }
            return null;
        });
    }

    /** A heap written by hand in this file. Fails at once if it is not in heap order (a mistake in the tests). */
    static int[] heap(int... values) {
        String problem = Ref.orderProblem(values);
        if (problem != null) throw new IllegalArgumentException("not a heap: " + Arrays.toString(values) + ": " + problem);
        return values;
    }

    /** from, from+1, ..., to (or downwards, if to < from). */
    static int[] range(int from, int to) {
        return range(from, to, 1);
    }

    /** from, from+step, ..., up to to (or downwards, if to < from). */
    static int[] range(int from, int to, int step) {
        int n = Math.abs(to - from) / step + 1;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = from < to ? from + i * step : from - i * step;
        return a;
    }

    /** n different random values from lo to hi, in random order. The seed fixes them. */
    static int[] distinctValues(long seed, int n, int lo, int hi) {
        Random random = new Random(seed);
        int[] pool = range(lo, hi);
        for (int i = 0; i < n; i++) {   // pick one of the values not used yet
            int j = i + random.nextInt(pool.length - i);
            int v = pool[j];
            pool[j] = pool[i];
            pool[i] = v;
        }
        return Arrays.copyOf(pool, n);
    }

    /** n random values from lo to hi; values may repeat. The seed fixes them. */
    static int[] randomValues(long seed, int n, int lo, int hi) {
        Random random = new Random(seed);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = lo + random.nextInt(hi - lo + 1);
        return a;
    }

    // ======================================================================
    //  Main
    // ======================================================================

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals(WORKER_FLAG)) {
            workerMain(args);           // internal: this is the separate JVM that runs the tests
            return;
        }
        if (args.length == 0 || args[0].startsWith("-")) {
            printUsage();
            System.exit(args.length == 0 ? 1 : 0);
        }
        List<Path> submissions = new ArrayList<>();
        for (String arg : args) {
            Path p = Paths.get(arg);
            if (!Files.exists(p)) {
                System.err.println("Not found: " + arg);
                System.exit(1);
            }
            List<Path> zips = Files.isDirectory(p) ? zipsIn(p) : Collections.<Path>emptyList();
            if (zips.isEmpty()) {
                submissions.add(p);     // a zip, a .java file, or an unzipped submission folder
            } else {
                submissions.addAll(zips);
            }
        }
        if (ToolProvider.getSystemJavaCompiler() == null) {
            System.err.println("No Java compiler found. Run the marker with a JDK (version 11 or newer), not a JRE.");
            System.exit(1);
        }
        checkWorkerJvm();
        if (submissions.size() == 1) {
            for (String line : mark(submissions.get(0)).report) System.out.println(line);
        } else {
            markMany(submissions);
        }
    }

    static void printUsage() {
        System.out.println("Usage:");
        System.out.println("  java Marker student1-submission.zip   mark one submission and print its report");
        System.out.println("  java Marker submissions/              mark every .zip file in a folder");
        System.out.println("  java Marker a.zip b.zip ...           mark several submissions");
        System.out.println();
        System.out.println("A submission can also be a " + FILE_NAME + " file or an unzipped folder.");
        System.out.println("With several submissions, the results go to " + RESULTS_DIR + File.separator
                + " (grades.csv, and one report per submission).");
    }

    /** The .zip files directly inside a folder, in alphabetical order. */
    static List<Path> zipsIn(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(f -> Files.isRegularFile(f) && f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))
                    .sorted(Comparator.comparing(Path::toString))
                    .collect(Collectors.toList());
        }
    }

    /** Marks several submissions: one line each on the screen, plus grades.csv and a report per submission. */
    static void markMany(List<Path> submissions) throws IOException {
        Path reportDir = RESULTS_DIR.resolve("reports");
        Files.createDirectories(reportDir);
        Path csvFile = RESULTS_DIR.resolve("grades.csv");
        System.out.println("Marking " + submissions.size() + " submissions ...");
        int sum = 0;
        Set<String> usedIds = new HashSet<>();
        try (BufferedWriter csv = Files.newBufferedWriter(csvFile, StandardCharsets.UTF_8)) {
            List<String> header = new ArrayList<>(List.of("submission"));
            for (Spec spec : Spec.values()) header.add(spec.column);
            header.addAll(List.of("total", "out_of", "percent", "notes"));
            csv.write(String.join(",", header));
            csv.newLine();

            for (Path submission : submissions) {
                Result r = mark(submission);
                String id = r.id;
                for (int n = 2; !usedIds.add(id); n++) id = r.id + "-" + n;   // two submissions with the same name
                Files.write(reportDir.resolve(safeFileName(id) + ".txt"), r.report, StandardCharsets.UTF_8);
                sum += r.total();

                List<String> row = new ArrayList<>(List.of(id));
                for (Spec spec : Spec.values()) row.add(String.valueOf(r.marks.getOrDefault(spec, 0)));
                row.add(String.valueOf(r.total()));
                row.add(String.valueOf(TOTAL_MARKS));
                row.add(String.format(Locale.ROOT, "%.1f", 100.0 * r.total() / TOTAL_MARKS));
                row.add(String.join("; ", r.notes));
                csv.write(row.stream().map(Marker::csvField).collect(Collectors.joining(",")));
                csv.newLine();
                csv.flush();

                System.out.println(String.format("  %-40s %2d / %d%s", id, r.total(), TOTAL_MARKS,
                        r.notes.isEmpty() ? "" : "   " + String.join("; ", r.notes)));
            }
        }
        System.out.println();
        System.out.println(String.format(Locale.ROOT, "Done. Average: %.1f / %d", (double) sum / submissions.size(), TOTAL_MARKS));
        System.out.println("Grades:  " + csvFile);
        System.out.println("Reports: " + reportDir + File.separator);
    }

    // ======================================================================
    //  Marking one submission
    // ======================================================================

    /** Marks one submission. Never throws: every problem ends up in the report. */
    static Result mark(Path submission) {
        Result r = new Result(submissionId(submission));
        r.report.add("Assignment: Priority Queues - marking report");
        r.report.add("Submission:  " + submission);
        Path workDir = null;
        try {
            Found found = findSource(submission);
            r.report.add("Marked file: " + found.where);
            for (String note : found.notes) {
                r.report.add("Note:        " + note);
                r.notes.add(note);
            }

            workDir = Files.createTempDirectory("marker-");
            Path classDir = Files.createDirectory(workDir.resolve("classes"));
            String source = decode(found.bytes);
            Compiled compiled = compile(source, classDir);
            if (!compiled.errors.isEmpty()) {
                r.report.add("Compiles:    NO, so the submission scores 0.");
                r.report.add("");
                r.report.add("Compiler errors:");
                for (String error : compiled.errors) r.report.add("    " + error);
                if (!compiled.classNames.isEmpty() && !compiled.classNames.contains(CLASS_NAME)) {
                    r.report.add("    (The class must be named " + CLASS_NAME + "; this file declares "
                            + String.join(", ", compiled.classNames) + ".)");
                }
                r.notes.add("does not compile");
                return finish(r);
            }
            if (!compiled.packageName.isEmpty()) {
                r.report.add("Note:        the line \"package " + compiled.packageName + ";\" was ignored");
                r.notes.add("package line ignored");
            }
            Path classFile = classDir.resolve(compiled.className.replace('.', File.separatorChar) + ".class");
            if (!Files.isRegularFile(classFile)) {
                r.report.add("Compiles:    yes, but there is no class named " + CLASS_NAME
                        + (compiled.classNames.isEmpty() ? "" : " (found: " + String.join(", ", compiled.classNames) + ")")
                        + ", so the submission scores 0.");
                r.notes.add("no class named " + CLASS_NAME);
                return finish(r);
            }
            r.report.add("Compiles:    yes");
            for (String use : libraryUses(source)) {
                r.report.add("Note:        it uses " + use + ", which rule 4 of the README does not allow.");
                r.report.add("             No marks were taken off for this (only results are marked): check by hand.");
                r.notes.add("uses " + use + " (rule 4: check by hand)");
            }
            r.report.add("");

            RunResult run = runTests(workDir, classDir, compiled.className);
            if (run.setupProblem != null) {
                r.report.add("The marker could not test this submission: " + run.setupProblem);
                r.report.add("Every test case scores 0.");
                r.report.add("");
                r.notes.add("could not be tested: " + run.setupProblem);
                for (Spec spec : Spec.values()) r.marks.put(spec, 0);
                addSummary(r, Collections.<Spec, String>emptyMap());
            } else {
                addResults(r, run.outcomes);
            }
        } catch (Problem p) {
            r.report.add(p.getMessage());
            r.notes.add(p.note);
        } catch (Throwable e) {
            r.report.add("");
            r.report.add("MARKER ERROR: the marker could not finish this submission (" + e + ").");
            r.report.add("This is not the student's fault: mark this submission by hand.");
            r.notes.add("MARKER ERROR, mark by hand: " + oneLine(e.toString()));
        } finally {
            deleteQuietly(workDir);
        }
        return finish(r);
    }

    /** The report shows at most this many problems per test case. */
    static final int MAX_DETAILS = 3;

    /** The per-method part of the report: every test case, what went wrong, and the marks. */
    static void addResults(Result r, Map<Integer, TestOutcome> outcomes) {
        Map<Spec, String> crashes = new EnumMap<>(Spec.class);
        List<String> exited = new ArrayList<>();
        Map<String, List<String>> threw = new LinkedHashMap<>();   // exception -> the methods that threw it
        Set<String> untestable = new LinkedHashSet<>();
        for (Spec spec : Spec.values()) {
            List<TestCase> tests = testsOf(spec);
            int passed = 0;
            String crash = null;
            Set<String> timedOut = new LinkedHashSet<>();
            boolean missing = false;
            boolean markerError = false;
            for (TestCase t : tests) {
                TestOutcome o = outcomes.get(t.index);
                if (o.passed()) passed++;
                if (crash == null) crash = o.crashName;
                if (o.timedOut) timedOut.add(String.valueOf(t.number));
                missing |= o.missing;
                markerError |= o.markerError;
                untestable.addAll(o.untestable);
            }
            int marks = crash == null ? passed : 0;
            r.marks.put(spec, marks);

            r.report.add(padRight(spec.title, 60) + marks + " / " + tests.size());
            Set<String> said = new HashSet<>();   // a "cannot be tested" problem once is enough
            for (TestCase t : tests) {
                TestOutcome o = outcomes.get(t.index);
                r.report.add(String.format("  %2d  %-7s  %s", t.number, o.status(), t.description));
                List<String> details = new ArrayList<>();
                for (String d : o.details()) {
                    if (!(o.missing || !o.untestable.isEmpty()) || said.add(d)) details.add(d);
                }
                for (int i = 0; i < details.size() && i < MAX_DETAILS; i++) {
                    r.report.add("               " + shorten(details.get(i), 500));
                }
                if (details.size() > MAX_DETAILS) {
                    int more = details.size() - MAX_DETAILS;
                    r.report.add("               ... and " + more + " more " + (more == 1 ? "problem" : "problems") + " in this test case");
                }
            }
            if (crash != null) {
                r.report.add("      => " + spec.title + (crash.equals(EXIT) ? " stopped the test JVM (System.exit?)"
                        : " threw an unexpected exception (" + crash + ")")
                        + ", so it scores 0 for all " + tests.size() + " of its test cases.");
                crashes.put(spec, crash);
                if (crash.equals(EXIT)) exited.add(spec.column);
                else threw.computeIfAbsent(crash, k -> new ArrayList<>()).add(spec.column);
            }
            if (missing) r.notes.add(spec.column + " not found");
            if (!timedOut.isEmpty()) r.notes.add(spec.column + " ran out of time (test " + String.join(", ", timedOut) + ")");
            if (markerError) r.notes.add("MARKER ERROR in " + spec.column + ", check by hand");
            r.report.add("");
        }
        for (Map.Entry<String, List<String>> e : threw.entrySet()) {
            r.notes.add("unexpected " + e.getKey() + " in " + String.join(", ", e.getValue()));
        }
        if (!exited.isEmpty()) r.notes.add("System.exit in " + String.join(", ", exited));
        for (String u : untestable) r.notes.add("could not set up test queues: " + u);
        addSummary(r, crashes);
    }

    static void addSummary(Result r, Map<Spec, String> crashes) {
        r.report.add("Summary");
        for (Spec spec : Spec.values()) {
            int tests = testsOf(spec).size();
            String crash = crashes.get(spec);
            String why = crash == null ? "" : crash.equals(EXIT) ? "   stopped the test JVM (System.exit?)"
                    : "   unexpected exception (" + crash + ")";
            r.report.add(String.format("  %-22s %2d / %d%s", spec.title, r.marks.getOrDefault(spec, 0), tests, why));
        }
    }

    static Result finish(Result r) {
        r.report.add("");
        r.report.add(String.format(Locale.ROOT, "FINAL GRADE: %d / %d (%.1f%%)",
                r.total(), TOTAL_MARKS, 100.0 * r.total() / TOTAL_MARKS));
        return r;
    }

    /** "student1-submission" for student1-submission.zip; the file or folder name otherwise. */
    static String submissionId(Path submission) {
        Path name = submission.toAbsolutePath().normalize().getFileName();
        String s = name == null ? submission.toString() : name.toString();
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".zip")) return s.substring(0, s.length() - 4);
        return s;
    }

    // ======================================================================
    //  Rule 4: library code that does the work for the student
    // ======================================================================

    static final String[][] FORBIDDEN = {
            {"\\bjava\\s*\\.\\s*util\\s*\\.\\s*(concurrent\\s*\\.\\s*)?PriorityQueue\\b", "java.util.PriorityQueue"},
            {"\\bPriorityBlockingQueue\\b", "PriorityBlockingQueue"},
            {"\\bTreeSet\\b", "TreeSet"},
            {"\\bTreeMap\\b", "TreeMap"},
            {"\\bArrays\\s*\\.\\s*(sort|parallelSort)\\b", "Arrays.sort"},
            {"\\bCollections\\s*\\.\\s*sort\\b", "Collections.sort"},
            {"\\.\\s*sort\\s*\\(", "a library sort() method"},
            {"\\.\\s*sorted\\s*\\(", "a stream's sorted()"},
    };

    /** What the source uses that rule 4 forbids, e.g. "Arrays.sort (line 140)". Comments and strings do not count. */
    static List<String> libraryUses(String source) {
        String code = codeOnly(source);
        List<String> uses = new ArrayList<>();
        for (String[] f : FORBIDDEN) {
            Matcher m = Pattern.compile(f[0]).matcher(code);
            while (m.find()) {
                String before = code.substring(Math.max(0, m.start() - 20), m.start());
                if (f[1].startsWith("a library sort") && before.matches("(?s).*\\b(Arrays|Collections)\\s*")) continue;   // reported already
                int line = 1;
                for (int i = 0; i < m.start(); i++) if (code.charAt(i) == '\n') line++;
                uses.add(f[1] + " (line " + line + ")");
                break;   // the first use of each kind is enough
            }
        }
        return uses;
    }

    /** The source with comments, strings and char literals blanked out (line breaks are kept). */
    static String codeOnly(String src) {
        StringBuilder b = new StringBuilder(src.length());
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
                while (i < n && src.charAt(i) != '\n') {
                    b.append(' ');
                    i++;
                }
            } else if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
                b.append("  ");
                i += 2;
                while (i < n && !(src.charAt(i) == '*' && i + 1 < n && src.charAt(i + 1) == '/')) {
                    b.append(src.charAt(i) == '\n' ? '\n' : ' ');
                    i++;
                }
                if (i < n) {
                    b.append("  ");
                    i += 2;
                }
            } else if (c == '"' || c == '\'') {
                b.append(' ');
                i++;
                while (i < n && src.charAt(i) != c && src.charAt(i) != '\n') {
                    if (src.charAt(i) == '\\' && i + 1 < n) {
                        b.append(' ');
                        i++;
                    }
                    b.append(' ');
                    i++;
                }
                if (i < n && src.charAt(i) == c) {
                    b.append(' ');
                    i++;
                }
            } else {
                b.append(c);
                i++;
            }
        }
        return b.toString();
    }

    // ======================================================================
    //  Finding PriorityQueue.java in a submission
    // ======================================================================

    static final Pattern DECLARES_CLASS = Pattern.compile("\\bclass\\s+" + CLASS_NAME + "\\b");
    static final int MAX_SOURCE_BYTES = 2_000_000;

    static Found findSource(Path submission) throws IOException, Problem {
        if (Files.isDirectory(submission)) return findInFolder(submission);
        String name = submission.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(".java")) {
            Found f = new Found(slashes(submission), Files.readAllBytes(submission));
            if (!name.equals(FILE_NAME)) f.notes.add("the file is named " + name + "; it was marked as " + FILE_NAME);
            return f;
        }
        return findInZip(submission);   // anything else should be a zip file
    }

    static Found findInZip(Path zip) throws IOException, Problem {
        IOException firstError = null;
        for (Charset names : List.of(StandardCharsets.UTF_8, StandardCharsets.ISO_8859_1)) {   // file names in a zip: UTF-8, or an older encoding
            Map<String, byte[]> javaFiles = new TreeMap<>();
            List<String> allFiles = new ArrayList<>();
            try (ZipFile zf = new ZipFile(zip.toFile(), names)) {
                Enumeration<? extends ZipEntry> entries = zf.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry e = entries.nextElement();
                    if (e.isDirectory() || isJunk(e.getName())) continue;
                    allFiles.add(e.getName());
                    if (e.getName().toLowerCase(Locale.ROOT).endsWith(".java")) {
                        try (InputStream in = zf.getInputStream(e)) {
                            javaFiles.put(e.getName(), readAtMost(in, MAX_SOURCE_BYTES));
                        }
                    }
                }
            } catch (ZipException | IllegalArgumentException e) {
                if (firstError == null) firstError = e instanceof IOException ? (IOException) e : new IOException(e.getMessage(), e);
                continue;
            }
            return choose(javaFiles, allFiles, " (in the zip)");
        }
        String why = firstError.getMessage() != null ? firstError.getMessage() : firstError.toString();
        throw new Problem("The submission could not be opened as a zip file (" + why + "), so it scores 0.",
                "not a readable zip file");
    }

    static Found findInFolder(Path folder) throws IOException, Problem {
        Map<String, byte[]> javaFiles = new TreeMap<>();
        List<String> allFiles = new ArrayList<>();
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(folder)) {
            paths = walk.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
        }
        for (Path p : paths) {
            String relative = slashes(folder.relativize(p));
            if (isJunk(relative)) continue;
            allFiles.add(relative);
            if (relative.toLowerCase(Locale.ROOT).endsWith(".java")) {
                try (InputStream in = Files.newInputStream(p)) {
                    javaFiles.put(relative, readAtMost(in, MAX_SOURCE_BYTES));
                }
            }
        }
        return choose(javaFiles, allFiles, " (in " + slashes(folder) + ")");
    }

    /**
     * Picks the file to mark: one named PriorityQueue.java; failing that, one named like it in another case;
     * failing that, a .java file that declares class PriorityQueue. The least deeply nested one wins.
     */
    static Found choose(Map<String, byte[]> javaFiles, List<String> allFiles, String where) throws Problem {
        List<String> group = new ArrayList<>();
        String reason = null;
        for (String path : javaFiles.keySet()) {
            if (baseName(path).equals(FILE_NAME)) group.add(path);
        }
        if (group.isEmpty()) {
            for (String path : javaFiles.keySet()) {
                if (baseName(path).equalsIgnoreCase(FILE_NAME)) group.add(path);
            }
            reason = "its name is " + FILE_NAME + " in a different case";
        }
        if (group.isEmpty()) {
            for (Map.Entry<String, byte[]> e : javaFiles.entrySet()) {
                if (DECLARES_CLASS.matcher(decode(e.getValue())).find()) group.add(e.getKey());
            }
            reason = "it declares class " + CLASS_NAME;
        }
        if (group.isEmpty()) {
            String contents = allFiles.isEmpty() ? "nothing" : String.join(", ", allFiles.subList(0, Math.min(15, allFiles.size())))
                    + (allFiles.size() > 15 ? ", ... (" + allFiles.size() + " files)" : "");
            throw new Problem("No " + FILE_NAME + " was found in the submission, so it scores 0.\n"
                    + "The submission contains: " + contents, "no " + FILE_NAME + " found");
        }
        group.sort(Comparator.comparingInt((String p) -> p.split("/").length).thenComparing(Comparator.<String>naturalOrder()));
        String chosen = group.get(0);
        Found f = new Found(chosen + where, javaFiles.get(chosen));
        if (!baseName(chosen).equals(FILE_NAME)) {
            f.notes.add("there is no file named " + FILE_NAME + "; marked " + chosen + " because " + reason);
        }
        if (group.size() > 1) {
            f.notes.add(group.size() + " candidate files (" + String.join(", ", group) + "); marked " + chosen);
        }
        return f;
    }

    /** Files that are not part of the submission: macOS zip leftovers. */
    static boolean isJunk(String path) {
        for (String part : path.split("/")) {
            if (part.equals("__MACOSX") || part.startsWith("._") || part.equals(".DS_Store")) return true;
        }
        return false;
    }

    static String baseName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    static byte[] readAtMost(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0 && out.size() < max) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    /** The source text. Drops the byte-order mark that some Windows editors add, and reads UTF-16 files too. */
    static String decode(byte[] bytes) {
        if (bytes.length >= 2 && ((bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE) || (bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF))) {
            return new String(bytes, StandardCharsets.UTF_16);
        }
        String s = new String(bytes, StandardCharsets.UTF_8);
        return s.startsWith("\uFEFF") ? s.substring(1) : s;
    }

    // ======================================================================
    //  Compiling (in memory, whatever the file was called)
    // ======================================================================

    static Compiled compile(String source, Path classDir) throws IOException {
        Compiled result = new Compiled();
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaFileObject unit = new SimpleJavaFileObject(URI.create("string:///" + FILE_NAME), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        try (StandardJavaFileManager files = javac.getStandardFileManager(diagnostics, Locale.ENGLISH, StandardCharsets.UTF_8)) {
            files.setLocation(StandardLocation.CLASS_OUTPUT, List.of(classDir.toFile()));
            files.setLocation(StandardLocation.CLASS_PATH, List.of(classDir.toFile()));   // see nothing else on the disk
            JavacTask task = (JavacTask) javac.getTask(null, files, diagnostics,
                    List.of("-g", "-proc:none", "-nowarn", "-Xlint:none"), null, List.of(unit));
            try {
                for (CompilationUnitTree u : task.parse()) {
                    if (u.getPackageName() != null) result.packageName = u.getPackageName().toString();
                    for (Tree type : u.getTypeDecls()) {
                        if (type instanceof ClassTree) result.classNames.add(((ClassTree) type).getSimpleName().toString());
                    }
                }
                result.className = result.packageName.isEmpty() ? CLASS_NAME : result.packageName + "." + CLASS_NAME;
                task.generate();
            } catch (RuntimeException | Error e) {
                result.errors.add("the compiler failed: " + oneLine(e.toString()));
            }
        }
        int errorCount = 0;
        for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
            if (d.getKind() != Diagnostic.Kind.ERROR) continue;
            errorCount++;
            if (errorCount <= 10) {
                String where = d.getLineNumber() > 0 ? "line " + d.getLineNumber() + ": " : "";
                result.errors.add(where + oneLine(d.getMessage(Locale.ENGLISH)).replaceAll(" {2,}", " "));
            }
        }
        if (errorCount > 10) result.errors.add("... and " + (errorCount - 10) + " more errors");
        return result;
    }

    // ======================================================================
    //  Running the tests in a separate JVM (the marker's side)
    // ======================================================================

    static final String WORKER_FLAG = "--run-tests";   // internal: starts a test JVM
    static final String TAG = "@@marker@@ ";           // marks the test JVM's messages to the marker
    static final String EXIT = "System.exit";          // the "exception" recorded when the test JVM stops

    /** Makes sure that a test JVM can start, so that a set-up problem shows up once, not once per student. */
    static void checkWorkerJvm() {
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("marker-");
            JvmRun run = startWorker(workDir, List.of("--ping"), 60_000);
            if (run.lines.contains("READY")) return;
            System.err.println("Could not start a separate JVM to run the tests." + (run.errors.isEmpty() ? "" : " It said: " + run.errors));
        } catch (Exception e) {
            System.err.println("Could not start a separate JVM to run the tests: " + (e.getMessage() != null ? e.getMessage() : e));
        } finally {
            deleteQuietly(workDir);
        }
        System.err.println("Compile the marker with  javac Marker.java  and run it with  java Marker ...");
        System.exit(1);
    }

    /**
     * Runs every test case in a test JVM. If the test JVM stops part-way (System.exit) or a test case
     * runs out of time (an infinite loop), a new test JVM carries on with the test cases that are left.
     */
    static RunResult runTests(Path workDir, Path classDir, String className) throws Exception {
        RunResult result = new RunResult();
        List<Integer> todo = new ArrayList<>();
        for (TestCase t : TESTS) {
            result.outcomes.put(t.index, new TestOutcome());
            todo.add(t.index);
        }
        while (!todo.isEmpty()) {
            String testList = todo.stream().map(String::valueOf).collect(Collectors.joining(","));
            long timeLimit = 30_000 + todo.size() * (TIME_LIMIT_MS + 1_000);
            JvmRun run = startWorker(workDir, List.of(classDir.toString(), className, testList), timeLimit);

            boolean ready = false;
            Set<Integer> started = new HashSet<>();
            Map<Integer, String> lastCall = new HashMap<>();   // test case -> the call it was running most recently
            for (String line : run.lines) {
                String kind = firstWord(line);
                String rest = afterFirstWord(line);
                try {
                    if (kind.equals("READY")) {
                        ready = true;
                    } else if (kind.equals("SETUP")) {
                        result.setupProblem = rest;
                    } else if (kind.equals("START")) {
                        started.add(Integer.parseInt(rest));
                    } else if (kind.equals("RUNNING")) {
                        lastCall.put(Integer.parseInt(firstWord(rest)), afterFirstWord(rest));
                    } else if (kind.equals("DETAIL")) {
                        result.outcomes.get(Integer.parseInt(firstWord(rest))).add(afterFirstWord(rest));
                    } else if (kind.equals("END")) {
                        result.outcomes.get(Integer.parseInt(rest)).ended = true;
                    }
                } catch (RuntimeException e) {
                    // not one of our lines; ignore it
                }
            }
            if (result.setupProblem != null) return result;
            if (!ready) {
                throw new IllegalStateException("the test JVM did not start"
                        + (run.errors.isEmpty() ? "" : ": " + shorten(run.errors, 300)));
            }
            List<Integer> left = new ArrayList<>();
            Integer stopped = null;   // the test case that was running when the test JVM stopped
            for (int i : todo) {
                if (result.outcomes.get(i).ended) continue;
                if (stopped == null && started.contains(i)) {
                    stopped = i;
                } else {
                    left.add(i);
                }
            }
            if (stopped != null) {
                TestOutcome o = result.outcomes.get(stopped);
                String call = lastCall.containsKey(stopped) ? lastCall.get(stopped) + ": " : "";
                if (run.finished) {
                    o.crash(EXIT, call + "the test JVM stopped during this call (does the code call System.exit?)");
                } else {
                    o.timeOut(call + "did not finish within the time limit (an infinite loop?)");
                }
                o.ended = true;
            } else if (left.size() == todo.size()) {   // no progress at all: give up rather than loop forever
                throw new IllegalStateException("the test JVM stopped without finishing a test case"
                        + (run.errors.isEmpty() ? "" : ": " + shorten(run.errors, 300)));
            }
            todo = left;
        }
        return result;
    }

    /** Starts a test JVM with the given arguments and waits (at most timeLimitMs) for it to finish. */
    static JvmRun startWorker(Path workDir, List<String> args, long timeLimitMs) throws Exception {
        List<String> command = workerCommand();
        command.addAll(args);
        Path out = workDir.resolve("test-jvm-output.txt");
        Path err = workDir.resolve("test-jvm-errors.txt");
        Process process = new ProcessBuilder(command)
                .directory(workDir.toFile())       // files that the student's code writes land in the temporary folder
                .redirectOutput(out.toFile())
                .redirectError(err.toFile())
                .start();
        JvmRun run = new JvmRun();
        run.finished = process.waitFor(timeLimitMs, TimeUnit.MILLISECONDS);
        if (!run.finished) {
            process.destroyForcibly();
            process.waitFor();
        }
        for (String line : readLines(out)) {
            if (line.startsWith(TAG)) run.lines.add(line.substring(TAG.length()));
        }
        run.errors = readLines(err).stream()
                .filter(line -> !line.startsWith("Picked up "))   // JAVA_TOOL_OPTIONS notices
                .collect(Collectors.joining(" ")).trim();
        return run;
    }

    /** The command that starts a new JVM running this marker in test mode. */
    static List<String> workerCommand() throws Exception {
        String java = Paths.get(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java").toString();
        List<String> command = new ArrayList<>(List.of(java, "-Xmx256m"));
        CodeSource code = Marker.class.getProtectionDomain().getCodeSource();
        if (code == null || code.getLocation() == null) {   // e.g. "java Marker.java" on JDK 11
            throw new IllegalStateException("cannot tell where the marker's class files are");
        }
        Path self = Paths.get(code.getLocation().toURI());
        if (self.toString().endsWith(".java")) {
            command.add(self.toString());                // the marker was started as: java Marker.java
        } else {
            command.add("-cp");
            command.add(self.toString());                // the folder (or jar) that holds Marker.class
            command.add(Marker.class.getName());
        }
        command.add(WORKER_FLAG);
        return command;
    }

    // ======================================================================
    //  The test JVM
    // ======================================================================

    /** Each test case runs in its own thread with a large stack, so deep (but finite) recursion is fine. */
    static final long TEST_STACK_BYTES = 64L * 1024 * 1024;

    /** The test JVM: loads the student's class, runs the test cases and reports every result to the marker. */
    static void workerMain(String[] args) throws Exception {
        PrintStream toMarker = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
        if (args.length == 2 && args[1].equals("--ping")) {
            toMarker.println(TAG + "READY");
            Runtime.getRuntime().halt(0);
        }
        Path classDir = Paths.get(args[1]);
        String className = args[2];
        List<Integer> tests = new ArrayList<>();
        for (String s : args[3].split(",")) tests.add(Integer.parseInt(s));

        // Hide anything the student's code prints, and give it an empty System.in.
        PrintStream nowhere = new PrintStream(OutputStream.nullOutputStream());
        System.setOut(nowhere);
        System.setErr(nowhere);
        System.setIn(new ByteArrayInputStream(new byte[0]));

        Emitter out = new Emitter(toMarker);
        Student loaded;
        try {
            loaded = new Student(classDir, className);
        } catch (Throwable e) {
            out.line("SETUP could not load the class " + className + " (" + e + ")");
            Runtime.getRuntime().halt(0);
            return;
        }
        Student student = loaded;
        out.line("READY");

        for (int i : tests) {
            TestCase t = TESTS.get(i);
            out.line("START " + i);
            Thread thread = new Thread(null, () -> runTestCase(student, t, out), "test-" + i, TEST_STACK_BYTES);
            thread.setDaemon(true);
            thread.start();
            thread.join(TIME_LIMIT_MS);
            if (thread.isAlive()) {
                String call = out.lastCall(i);
                out.detail(i, "TIMEOUT", (call == null ? "" : call + ": ") + "did not finish within "
                        + seconds(TIME_LIMIT_MS) + " (an infinite loop?)");
                out.line("END " + i);
                Runtime.getRuntime().halt(0);   // the marker starts a new test JVM for the test cases that are left
            }
            out.line("END " + i);
        }
        out.line("DONE");
        Runtime.getRuntime().halt(0);   // stop now, even if the student's code started threads of its own
    }

    /** Runs every check of one test case, reporting each one that goes wrong. */
    static void runTestCase(Student s, TestCase t, Emitter out) {
        String missing = s.missing.get(t.spec);
        if (missing != null) {
            out.detail(t.index, "MISSING", missing);
            return;
        }
        for (Check c : t.checks) {
            out.running(t.index, c.call);
            try {
                String problem = c.body.run(s);
                if (problem != null) out.detail(t.index, "FAIL", c.call + ": " + problem);
            } catch (StudentException e) {
                Throwable thrown = e.thrown instanceof ExceptionInInitializerError && e.thrown.getCause() != null
                        ? e.thrown.getCause() : e.thrown;
                out.detail(t.index, "CRASH", simpleName(thrown) + " " + c.call + ": "
                        + describe(thrown, s.classNames) + e.context + hint(t.spec, c, thrown));
            } catch (CannotTest e) {
                out.detail(t.index, "UNTESTABLE", e.getMessage());
                return;   // the other checks cannot be set up either
            } catch (BrokenQueue e) {
                out.detail(t.index, "FAIL", c.call + ": afterwards the queue is broken: " + e.getMessage());
            } catch (VirtualMachineError e) {   // e.g. OutOfMemoryError just after the student's code ran
                out.detail(t.index, "CRASH", simpleName(e) + " " + c.call + ": threw " + simpleName(e));
            } catch (Throwable e) {
                out.detail(t.index, "ERROR", c.call + ": the marker could not run this check (" + e + ")");
            }
        }
    }

    /** A hint added to the report when the student's code throws, for the most common causes. */
    static String hint(Spec spec, Check c, Throwable thrown) {
        if (c.emptyQueue) {
            return " (on an empty queue, " + spec.javaName + "() must throw an IllegalStateException)";
        }
        if ((spec == Spec.PEEK || spec == Spec.POLL) && thrown instanceof IllegalStateException) {
            return " (an IllegalStateException is allowed only when the queue is empty)";
        }
        if (thrown instanceof ArrayIndexOutOfBoundsException) {
            if (spec == Spec.INSERT && c.grows) return " (when the array is full, insert() must call grow() first)";
            if (spec == Spec.POLL || spec == Spec.CONSTRUCTOR) return " (a child exists only if its index is less than size)";
        }
        return "";
    }

    /** One line about an exception from the student's code: its type, the line it came from, and its message. */
    static String describe(Throwable e, Set<String> studentClasses) {
        if (e instanceof ExceptionInInitializerError && e.getCause() != null) e = e.getCause();
        StringBuilder s = new StringBuilder("threw ").append(simpleName(e));
        for (StackTraceElement frame : e.getStackTrace()) {
            if (studentClasses.contains(frame.getClassName()) && frame.getLineNumber() > 0) {
                s.append(" at line ").append(frame.getLineNumber()).append(" (in ").append(frame.getMethodName()).append(")");
                break;
            }
        }
        if (e instanceof StackOverflowError) {
            s.append(": infinite recursion? Check that every call gets closer to a base case");
        } else {
            String message;
            try {
                message = e.getMessage();
            } catch (Throwable ignored) {
                message = null;
            }
            if (message != null) s.append(": ").append(shorten(oneLine(message), 200));
        }
        return s.toString();
    }

    static String simpleName(Throwable e) {
        String name = e.getClass().getSimpleName();
        return name.isEmpty() ? e.getClass().getName() : name;
    }

    // ======================================================================
    //  The student's class, seen through reflection
    // ======================================================================

    static final String RULE_1 = "(Rule 1 in the README: the provided code must not be changed.)";

    static final class Student {
        final Class<?> queueClass;
        final Set<String> classNames;                                  // the student's classes (for stack traces)
        final Field heap;                                              // null if it cannot be used
        final Field size;                                              // null if it cannot be used
        final String fieldProblem;                                     // why heap and size cannot be used, or null
        final Constructor<?> emptyConstructor;                         // PriorityQueue(), or null
        final Map<Spec, Executable> members = new EnumMap<>(Spec.class);
        final Map<Spec, String> missing = new EnumMap<>(Spec.class);   // why a method cannot be called

        Student(Path classDir, String className) throws Exception {
            classNames = classNamesIn(classDir);
            // The parent is the platform class loader, so no other PriorityQueue.class on the disk can get in the way.
            URLClassLoader loader = new URLClassLoader(new URL[]{classDir.toUri().toURL()}, ClassLoader.getPlatformClassLoader());
            queueClass = Class.forName(className, false, loader);

            List<String> problems = new ArrayList<>();
            heap = field("heap", int[].class, problems);
            size = field("size", int.class, problems);
            fieldProblem = problems.isEmpty() ? null : String.join("; ", problems) + ". " + RULE_1;
            Constructor<?> empty = null;
            try {
                empty = queueClass.getDeclaredConstructor();
                empty.setAccessible(true);
            } catch (NoSuchMethodException | LinkageError e) {
                // newQueue() reports it
            }
            emptyConstructor = empty;

            for (Spec spec : Spec.values()) {
                try {
                    Executable m = spec == Spec.CONSTRUCTOR ? queueClass.getDeclaredConstructor(spec.params)
                            : queueClass.getDeclaredMethod(spec.javaName, spec.params);
                    m.setAccessible(true);
                    if (spec.isStatic && !Modifier.isStatic(m.getModifiers()) && emptyConstructor == null) {
                        missing.put(spec, spec.title + " should be static; it should be: " + spec.header);
                        continue;
                    }
                    members.put(spec, m);
                } catch (NoSuchMethodException | LinkageError e) {
                    missing.put(spec, (spec == Spec.CONSTRUCTOR ? "constructor" : "method") + " not found; it should be: "
                            + spec.header + similarMethods(queueClass, spec));
                }
            }
        }

        Field field(String name, Class<?> type, List<String> problems) {
            try {
                Field f = queueClass.getDeclaredField(name);
                if (f.getType() != type) {
                    problems.add("the field " + name + " should have the type " + type.getSimpleName() + ", but it has the type "
                            + f.getType().getSimpleName());
                    return null;
                }
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException | LinkageError e) {
                problems.add("there is no field named " + name);
                return null;
            }
        }

        /**
         * A new queue whose heap is exactly the given values (and whose size is their number), made with the
         * provided PriorityQueue() constructor. leftovers go into the array's unused places after them.
         * The student's own array is reused when it is long enough; otherwise the array is just long enough.
         */
        Object newQueue(int[] values, int... leftovers) throws StudentException, CannotTest {
            if (fieldProblem != null) throw new CannotTest(fieldProblem);
            if (emptyConstructor == null) {
                throw new CannotTest(CLASS_NAME + " has no constructor without parameters. " + RULE_1);
            }
            Object queue = create(emptyConstructor, " (in the provided PriorityQueue(), while the marker was creating a test queue)");
            int needed = values.length + leftovers.length;
            int[] array = (int[]) get(heap, queue);
            if (array == null || array.length < needed) {
                array = new int[needed];
            } else {
                Arrays.fill(array, 0);
            }
            System.arraycopy(values, 0, array, 0, values.length);
            System.arraycopy(leftovers, 0, array, values.length, leftovers.length);
            set(heap, queue, array);
            set(size, queue, values.length);
            return queue;
        }

        /** The queue's heap: heap[0] to heap[size - 1]. */
        int[] read(Object queue) throws CannotTest, BrokenQueue {
            if (fieldProblem != null) throw new CannotTest(fieldProblem);
            int[] array = (int[]) get(heap, queue);
            int n = (Integer) get(size, queue);
            if (array == null) throw new BrokenQueue("its heap field is null");
            if (n < 0) throw new BrokenQueue("its size field is " + n);
            if (n > array.length) {
                throw new BrokenQueue("its size field is " + n + ", but its heap array has only " + array.length + " places");
            }
            return Arrays.copyOf(array, n);
        }

        /** Calls one of the student's methods (not the constructor). A static method ignores the queue. */
        Object call(Spec spec, Object queue, Object... args) throws StudentException, CannotTest {
            Method m = (Method) members.get(spec);
            Object target = null;
            if (!Modifier.isStatic(m.getModifiers())) {
                target = queue != null ? queue : create(emptyConstructor, "");   // a static method made non-static
            }
            try {
                return m.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw new StudentException(e.getCause() != null ? e.getCause() : e, "");
            } catch (LinkageError e) {          // e.g. the class's static initializer failed
                throw new StudentException(e, "");
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /** Calls the student's PriorityQueue(int[]) constructor. */
        Object construct(int[] values) throws StudentException {
            return create((Constructor<?>) members.get(Spec.CONSTRUCTOR), "", (Object) values);
        }

        static Object create(Constructor<?> c, String context, Object... args) throws StudentException {
            try {
                return c.newInstance(args);
            } catch (InvocationTargetException e) {
                throw new StudentException(e.getCause() != null ? e.getCause() : e, context);
            } catch (LinkageError e) {
                throw new StudentException(e, context);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static void set(Field f, Object target, Object v) {
            try {
                f.set(target, v);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        static Object get(Field f, Object target) {
            try {
                return f.get(target);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        /** The names of the classes in classDir, e.g. PriorityQueue. */
        static Set<String> classNamesIn(Path classDir) throws IOException {
            try (Stream<Path> walk = Files.walk(classDir)) {
                return walk.filter(p -> p.toString().endsWith(".class"))
                        .map(p -> slashes(classDir.relativize(p)).replace('/', '.').replaceAll("\\.class$", ""))
                        .collect(Collectors.toSet());
            }
        }

        /** " (found: int Poll())" if the class has methods (or constructors) with a similar name. */
        static String similarMethods(Class<?> cls, Spec spec) {
            List<String> similar = new ArrayList<>();
            try {
                List<Executable> all = new ArrayList<>(Arrays.asList(cls.getDeclaredMethods()));
                all.addAll(Arrays.asList(cls.getDeclaredConstructors()));
                for (Executable m : all) {
                    String name = m instanceof Constructor ? CLASS_NAME : m.getName();
                    if (name.equalsIgnoreCase(spec.javaName)) {
                        String returns = m instanceof Method ? ((Method) m).getReturnType().getSimpleName() + " " : "";
                        similar.add((Modifier.isStatic(m.getModifiers()) ? "static " : "") + returns + name + "("
                                + Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName).collect(Collectors.joining(", ")) + ")");
                    }
                }
            } catch (LinkageError e) {
                // cannot list the methods; say nothing more
            }
            return similar.isEmpty() ? "" : " (found: " + String.join(", ", similar) + ")";
        }
    }

    /** What the test JVM tells the marker. Every message is one line that starts with TAG. */
    static final class Emitter {
        final PrintStream out;
        final Map<Integer, String> calls = new ConcurrentHashMap<>();

        Emitter(PrintStream out) {
            this.out = out;
        }

        void line(String text) {
            out.println(TAG + oneLine(text));
        }

        void running(int test, String call) {
            calls.put(test, call);
            line("RUNNING " + test + " " + call);
        }

        void detail(int test, String kind, String text) {
            line("DETAIL " + test + " " + kind + " " + text);
        }

        String lastCall(int test) {
            return calls.get(test);
        }
    }

    // ======================================================================
    //  The reference heap: the README's algorithms, on plain arrays
    // ======================================================================

    static final class Ref {

        /** The heap after insert(value): put it at the end, then sift up while it is smaller than its parent. */
        static int[] insert(int[] heap, int value) {
            int[] a = Arrays.copyOf(heap, heap.length + 1);
            int i = heap.length;
            a[i] = value;
            while (i > 0 && a[i] < a[(i - 1) / 2]) {
                swap(a, i, (i - 1) / 2);
                i = (i - 1) / 2;
            }
            return a;
        }

        /** The heap after poll(): the last value moves to the root, then sifts down. */
        static int[] poll(int[] heap) {
            int[] a = Arrays.copyOf(heap, heap.length - 1);
            if (a.length > 0) {
                a[0] = heap[heap.length - 1];
                siftDown(a, 0);
            }
            return a;
        }

        /** The heap that PriorityQueue(values) builds: siftDown from index n/2 - 1 down to 0. */
        static int[] heapify(int[] values) {
            int[] a = values.clone();
            for (int i = a.length / 2 - 1; i >= 0; i--) siftDown(a, i);
            return a;
        }

        /** The heap made by inserting the values one at a time. */
        static int[] heapOf(int[] values) {
            int[] a = EMPTY;
            for (int v : values) a = insert(a, v);
            return a;
        }

        /** Swaps with the smaller child (the left one on a tie) while that child is smaller. */
        static void siftDown(int[] a, int i) {
            while (2 * i + 1 < a.length) {
                int c = 2 * i + 1;
                if (c + 1 < a.length && a[c + 1] < a[c]) c++;
                if (a[c] >= a[i]) return;
                swap(a, i, c);
                i = c;
            }
        }

        static void swap(int[] a, int i, int j) {
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }

        static int[] sorted(int[] a) {
            int[] s = a.clone();
            Arrays.sort(s);
            return s;
        }

        /** null if every value is at least as large as its parent; otherwise the first place where it is not. */
        static String orderProblem(int[] a) {
            for (int i = 1; i < a.length; i++) {
                int p = (i - 1) / 2;
                if (a[i] < a[p]) return "heap[" + i + "] = " + a[i] + " is smaller than its parent heap[" + p + "] = " + a[p];
            }
            return null;
        }

        /**
         * null if actual is right. With exact, it must equal expected. Otherwise (repeated values) it must
         * be in heap order and hold the same values as expected, in any arrangement.
         */
        static String check(int[] expected, int[] actual, boolean exact) {
            if (exact) {
                if (Arrays.equals(expected, actual)) return null;
                return "the heap should be " + heapText(expected) + ", not " + heapText(actual) + firstDifference(expected, actual);
            }
            int[] want = sorted(expected);
            int[] have = sorted(actual);
            if (want.length != have.length) {
                return "the heap should hold " + want.length + " values, not " + have.length + ": it is " + heapText(actual);
            }
            if (!Arrays.equals(want, have)) {
                return "the heap should hold the values " + listText(want, "", "") + " (in any heap order), but it holds "
                        + listText(have, "", "") + ": it is " + heapText(actual);
            }
            String order = orderProblem(actual);
            return order == null ? null : "the heap " + heapText(actual) + " is not in heap order: " + order;
        }
    }

    // ======================================================================
    //  Small helpers
    // ======================================================================

    /** Arrays up to this length are shown in full; longer ones are shortened. */
    static final int SHOW_ALL = 16;
    static final int SHOW_START = 10;

    /** A heap as the report shows it: "[1, 3, 2]", or "[1, 3, 2, ...] (60 values)". */
    static String heapText(int[] a) {
        return listText(a, "[", "]");
    }

    /** An array argument as the report shows it: "{3, 1, 2}", or "{3, 1, 2, ...} (60 values)". */
    static String arrayText(int[] a) {
        return listText(a, "{", "}");
    }

    static String listText(int[] a, String open, String close) {
        if (a.length <= SHOW_ALL) return open + join(a, a.length) + close;
        return open + join(a, SHOW_START) + ", ..." + close + " (" + a.length + " values)";
    }

    /** Values to insert: "8, 3", or "25 values (25, 24, 23, 22, 21, ..., 1)". */
    static String valuesText(int[] a) {
        if (a.length <= 10) return join(a, a.length);
        return a.length + " values (" + join(a, 5) + ", ..., " + a[a.length - 1] + ")";
    }

    static String join(int[] a, int count) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) b.append(", ");
            b.append(a[i]);
        }
        return b.toString();
    }

    /** For long arrays: where two arrays first differ (short arrays are shown in full anyway). */
    static String firstDifference(int[] expected, int[] actual) {
        if (expected.length <= SHOW_ALL && actual.length <= SHOW_ALL) return "";
        if (expected.length != actual.length) return " (" + actual.length + " values instead of " + expected.length + ")";
        for (int i = 0; i < expected.length; i++) {
            if (expected[i] != actual[i]) {
                return " (the first difference is at index " + i + ": " + expected[i] + " expected, " + actual[i] + " found)";
            }
        }
        return "";
    }

    static int[] concat(int[] a, int[] b) {
        int[] c = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, c, a.length, b.length);
        return c;
    }

    static boolean allDifferent(int[] a) {
        int[] s = Ref.sorted(a);
        for (int i = 1; i < s.length; i++) {
            if (s[i] == s[i - 1]) return false;
        }
        return true;
    }

    /** "1st", "2nd", "3rd", "4th", ..., "11th", "12th", "13th", "21st", ... */
    static String ordinal(int n) {
        int lastTwo = n % 100;
        int last = n % 10;
        String suffix = lastTwo >= 11 && lastTwo <= 13 ? "th" : last == 1 ? "st" : last == 2 ? "nd" : last == 3 ? "rd" : "th";
        return n + suffix;
    }

    /** Numbers are compared by value, so a long or short result is fine too. */
    static boolean sameInt(int expected, Object actual) {
        return (actual instanceof Integer || actual instanceof Long || actual instanceof Short || actual instanceof Byte)
                && ((Number) actual).longValue() == expected;
    }

    /** heapSort's answer as an int[] (a copy, taken at once), or null if it is not an int[] or Integer[]. */
    static int[] asIntArray(Object answer) {
        if (answer instanceof int[]) return ((int[]) answer).clone();
        if (answer instanceof Integer[]) {
            Integer[] boxed = (Integer[]) answer;
            int[] a = new int[boxed.length];
            for (int i = 0; i < a.length; i++) {
                if (boxed[i] == null) return null;
                a[i] = boxed[i];
            }
            return a;
        }
        return null;
    }

    /** A value as the report shows it. */
    static String show(Object value) {
        if (value == null) return "null";
        if (value instanceof int[]) return arrayText((int[]) value);
        String s;
        try {
            s = String.valueOf(value);
        } catch (Throwable e) {
            s = "a " + value.getClass().getSimpleName();
        }
        return shorten(oneLine(s), 300);
    }

    static List<String> readLines(Path file) {
        try {
            return Arrays.asList(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\\R"));
        } catch (IOException e) {
            return List.of();
        }
    }

    static void deleteQuietly(Path dir) {
        if (dir == null) return;
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path p : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                Files.deleteIfExists(p);
            }
        } catch (IOException | RuntimeException e) {
            // a leftover temporary folder does no harm
        }
    }

    static String oneLine(String s) {
        return s.replaceAll("\\s*\\R\\s*", "; ").trim();
    }

    static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "... (" + s.length() + " characters)";
    }

    static String padRight(String s, int width) {
        StringBuilder b = new StringBuilder(s);
        while (b.length() < width) b.append(' ');
        return b.toString();
    }

    static String seconds(long ms) {
        return (ms % 1000 == 0 ? String.valueOf(ms / 1000) : String.valueOf(ms / 1000.0)) + " seconds";
    }

    static String slashes(Path p) {
        return p.toString().replace('\\', '/');
    }

    static String firstWord(String s) {
        int space = s.indexOf(' ');
        return space < 0 ? s : s.substring(0, space);
    }

    static String afterFirstWord(String s) {
        int space = s.indexOf(' ');
        return space < 0 ? "" : s.substring(space + 1);
    }

    static String safeFileName(String id) {
        return id.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    static String csvField(String s) {
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    // ======================================================================
    //  Building blocks
    // ======================================================================

    /** The body of a check: null if it passes, or what went wrong. */
    interface Body {
        String run(Student s) throws StudentException, CannotTest, BrokenQueue;
    }

    /** One check: a short description of the call (for the report) and the code that runs it. */
    static final class Check {
        final String call;           // e.g. "poll() on [1, 3, 2, 7, 4]"
        final boolean emptyQueue;    // the check runs peek() or poll() on an empty queue
        final boolean grows;         // insert() must grow the array during the check
        final Body body;

        Check(String call, boolean emptyQueue, boolean grows, Body body) {
            this.call = call;
            this.emptyQueue = emptyQueue;
            this.grows = grows;
            this.body = body;
        }
    }

    /** One test case: 1 mark, earned only if every check in it is right. */
    static final class TestCase {
        final int index;            // position in TESTS
        final Spec spec;
        final int number;           // 1, 2, ... within its method
        final String description;
        final List<Check> checks;

        TestCase(int index, Spec spec, int number, String description, List<Check> checks) {
            this.index = index;
            this.spec = spec;
            this.number = number;
            this.description = description;
            this.checks = checks;
        }
    }

    /** What happened in one test case, as the marker heard it from the test JVM. */
    static final class TestOutcome {
        final List<String> problems = new ArrayList<>();   // wrong answers, time-outs, a missing method
        final List<String> crashes = new ArrayList<>();    // unexpected exceptions
        final List<String> untestable = new ArrayList<>(); // why the test queues could not be set up
        String crashName;                                  // the first unexpected exception, e.g. "NullPointerException"
        boolean ended;
        boolean timedOut;
        boolean missing;
        boolean markerError;

        /** kindAndText is "FAIL text", "CRASH ExceptionName text", "TIMEOUT text", "MISSING text", "UNTESTABLE text" or "ERROR text". */
        void add(String kindAndText) {
            String kind = firstWord(kindAndText);
            String text = afterFirstWord(kindAndText);
            switch (kind) {
                case "CRASH":
                    crash(firstWord(text), afterFirstWord(text));
                    break;
                case "TIMEOUT":
                    timeOut(text);
                    break;
                case "MISSING":
                    missing = true;
                    problems.add(text);
                    break;
                case "UNTESTABLE":
                    untestable.add(text);
                    problems.add("cannot be tested: " + text);
                    break;
                case "ERROR":
                    markerError = true;
                    problems.add("MARKER ERROR: " + text);
                    break;
                default:
                    problems.add(text);
            }
        }

        void crash(String exceptionName, String text) {
            if (crashName == null) crashName = exceptionName;
            crashes.add(text);
        }

        void timeOut(String text) {
            timedOut = true;
            problems.add(text);
        }

        boolean passed() {
            return ended && problems.isEmpty() && crashes.isEmpty();
        }

        String status() {
            if (!crashes.isEmpty()) return "CRASH";
            if (markerError) return "ERROR";
            if (timedOut) return "TIMEOUT";
            if (missing || !untestable.isEmpty()) return "MISSING";
            return passed() ? "PASS" : "FAIL";
        }

        List<String> details() {
            List<String> all = new ArrayList<>(crashes);
            all.addAll(problems);
            return all;
        }
    }

    static final class RunResult {
        final Map<Integer, TestOutcome> outcomes = new HashMap<>();
        String setupProblem;   // set if the student's class cannot be tested at all
    }

    /** What a test JVM printed for the marker. */
    static final class JvmRun {
        final List<String> lines = new ArrayList<>();
        boolean finished;      // false if it was stopped for taking too long
        String errors = "";    // what it printed on stderr
    }

    /** The file chosen for marking. */
    static final class Found {
        final String where;    // how the report names it
        final byte[] bytes;
        final List<String> notes = new ArrayList<>();

        Found(String where, byte[] bytes) {
            this.where = where;
            this.bytes = bytes;
        }
    }

    static final class Compiled {
        final List<String> errors = new ArrayList<>();
        final List<String> classNames = new ArrayList<>();   // the top-level classes in the file
        String packageName = "";
        String className = CLASS_NAME;                       // with the package, if there is one
    }

    /** The marks and the report for one submission. */
    static final class Result {
        final String id;
        final List<String> report = new ArrayList<>();
        final Map<Spec, Integer> marks = new EnumMap<>(Spec.class);
        final Set<String> notes = new LinkedHashSet<>();     // short notes for grades.csv

        Result(String id) {
            this.id = id;
        }

        int total() {
            int sum = 0;
            for (int m : marks.values()) sum += m;
            return sum;
        }
    }

    /** A problem with the submission that makes it score 0 (no PriorityQueue.java, not a zip, ...). */
    static final class Problem extends Exception {
        final String note;

        Problem(String message, String note) {
            super(message);
            this.note = note;
        }
    }

    /** The student's code threw something: always an unexpected exception, unless the check says otherwise. */
    static final class StudentException extends Exception {
        final Throwable thrown;
        final String context;

        StudentException(Throwable thrown, String context) {
            super(thrown);
            this.thrown = thrown;
            this.context = context;
        }

        /** The same exception, noting which step of a longer check threw it. */
        StudentException during(String step) {
            return new StudentException(thrown, context + ", during " + step);
        }
    }

    /** The marker cannot set up or read a test queue: the heap or size field, or PriorityQueue(), was changed. */
    static final class CannotTest extends Exception {
        CannotTest(String message) {
            super(message);
        }
    }

    /** The student's queue is in an impossible state afterwards (size < 0, heap == null, ...). */
    static final class BrokenQueue extends Exception {
        BrokenQueue(String message) {
            super(message);
        }
    }
}
