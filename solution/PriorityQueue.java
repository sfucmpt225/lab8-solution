/*
 * Assignment: Priority Queues (ADS101)
 *
 * SOLUTION (for markers only; do not hand out).
 *
 * The provided code is identical to the starter file. insert() and poll()
 * use the two helpers suggested in the starter, siftUp and siftDown, and the
 * PriorityQueue(int[]) constructor reuses siftDown.
 */
public class PriorityQueue {

    // =========================================================================
    //  PROVIDED CODE: do not change anything in this section.
    //  The marker sets up its test queues by writing the heap and size fields
    //  directly, and reads them to check your results. If you rename or change
    //  these fields, your methods cannot be tested.
    // =========================================================================

    /** The length of the heap array in a new, empty queue. */
    private static final int DEFAULT_CAPACITY = 10;

    /**
     * The heap. The queue's values are in heap[0] to heap[size - 1], stored
     * level by level: heap[0] is the root, and the children of heap[i] are
     * heap[2*i + 1] and heap[2*i + 2]. The places from heap[size] on are not
     * part of the queue, whatever they hold.
     */
    private int[] heap;

    /** The number of values in the queue. */
    private int size;

    /** Creates an empty queue. */
    public PriorityQueue() {
        heap = new int[DEFAULT_CAPACITY];
        size = 0;
    }

    /** Returns the number of values in the queue. */
    public int size() {
        return size;
    }

    /** Returns true if the queue holds no values. */
    public boolean isEmpty() {
        return size == 0;
    }

    /** Returns a copy of heap[0] to heap[size - 1], in array order. */
    public int[] toArray() {
        int[] copy = new int[size];
        for (int i = 0; i < size; i++) {
            copy[i] = heap[i];
        }
        return copy;
    }

    /**
     * Returns the heap in array order, e.g. "[1, 3, 2, 7, 4]". The empty queue
     * is "[]". README.md, Main.java and the marker's report all write heaps
     * this way.
     */
    @Override
    public String toString() {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < size; i++) {
            if (i > 0) {
                s.append(", ");
            }
            s.append(heap[i]);
        }
        return s.append("]").toString();
    }

    /** Swaps heap[i] and heap[j]. */
    private void swap(int i, int j) {
        int temp = heap[i];
        heap[i] = heap[j];
        heap[j] = temp;
    }

    /** Replaces the heap array with one twice as long that holds the same values. */
    private void grow() {
        int[] bigger = new int[Math.max(DEFAULT_CAPACITY, 2 * heap.length)];
        for (int i = 0; i < size; i++) {
            bigger[i] = heap[i];
        }
        heap = bigger;
    }

    // =========================================================================
    //  SOLUTION
    // =========================================================================

    public static int parent(int index) {
        return (index - 1) / 2;
    }

    public static int leftChild(int index) {
        return 2 * index + 1;
    }

    public static int rightChild(int index) {
        return 2 * index + 2;
    }

    public void insert(int value) {
        if (size == heap.length) {
            grow();
        }
        heap[size] = value;
        size++;
        siftUp(size - 1);
    }

    public int peek() {
        if (size == 0) {
            throw new IllegalStateException("peek() on an empty queue");
        }
        return heap[0];
    }

    public int poll() {
        if (size == 0) {
            throw new IllegalStateException("poll() on an empty queue");
        }
        int smallest = heap[0];
        heap[0] = heap[size - 1];
        size--;
        siftDown(0);
        return smallest;
    }

    public PriorityQueue(int[] values) {
        heap = new int[Math.max(DEFAULT_CAPACITY, values.length)];
        for (int i = 0; i < values.length; i++) {
            heap[i] = values[i];
        }
        size = values.length;
        // The last node that has a child is parent(size - 1) = size / 2 - 1.
        // Every node after it is a leaf, and a leaf is already a heap.
        for (int i = size / 2 - 1; i >= 0; i--) {
            siftDown(i);
        }
    }

    public static int[] heapSort(int[] values) {
        PriorityQueue queue = new PriorityQueue(values);
        int[] sorted = new int[values.length];
        for (int i = 0; i < sorted.length; i++) {
            sorted[i] = queue.poll();
        }
        return sorted;
    }

    /** Moves the value at index up while it is smaller than its parent. */
    private void siftUp(int index) {
        while (index > 0 && heap[index] < heap[parent(index)]) {
            swap(index, parent(index));
            index = parent(index);
        }
    }

    /** Moves the value at index down while its smaller child is smaller than it. */
    private void siftDown(int index) {
        while (leftChild(index) < size) {              // a node with no left child has no children
            int child = leftChild(index);
            int right = rightChild(index);
            if (right < size && heap[right] < heap[child]) {
                child = right;                         // the smaller child; the left one on a tie
            }
            if (heap[child] >= heap[index]) {
                return;                                // neither child is smaller: done
            }
            swap(index, child);
            index = child;
        }
    }
}
