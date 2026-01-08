package edu.umd.cs424.database.query;

import edu.umd.cs424.database.Database;
import edu.umd.cs424.database.DatabaseException;
import edu.umd.cs424.database.table.Record;
import edu.umd.cs424.database.table.Schema;
import edu.umd.cs424.database.common.Pair;

import java.util.*;

public class SortOperator {
    private Database.Transaction transaction;
    private String tableName;
    private Comparator<Record> comparator;
    private Schema operatorSchema;
    private int numBuffers;
    private String sortedTableName = null;

    public SortOperator(Database.Transaction transaction, String tableName,
                        Comparator<Record> comparator) throws DatabaseException, QueryPlanException {
        this.transaction = transaction;
        this.tableName = tableName;
        this.comparator = comparator;
        this.operatorSchema = this.computeSchema();
        this.numBuffers = this.transaction.getNumMemoryPages();
    }

    public Schema computeSchema() throws QueryPlanException {
        try {
            return this.transaction.getFullyQualifiedSchema(this.tableName);
        } catch (DatabaseException de) {
            throw new QueryPlanException(de);
        }
    }

    /**
     * Returns a Run containing records from the input iterator in sorted order.
     * You're free to use an in memory sort over all the records using one of
     * Java's built-in sorting methods.
     *
     * Return a single sorted run containing all the records from the input
     * iterator
     */
    public Run sortRun(Run run) throws DatabaseException {
        // Read all records from the run into a list
        List<Record> records = new ArrayList<>();
        Iterator<Record> iter = run.iterator();
        while (iter.hasNext()) {
            records.add(iter.next());
        }

        // Sort the records using the comparator
        records.sort(this.comparator);

        // Create a new run and add the sorted records
        Run sortedRun = createRun();
        sortedRun.addRecords(records);

        return sortedRun;
    }

    /**
     * Given a list of sorted runs, returns a new run that is the result of
     * merging the input runs. You should use a Priority Queue (java.util.PriorityQueue)
     * to determine which record should be should be added to the output run
     * next.
     *
     * You are NOT allowed to have more than runs.size() records in your
     * priority queue at a given moment. It is recommended that your Priority
     * Queue hold Pair<Record, Integer> objects where a Pair (r, i) is the
     * Record r with the smallest value you are sorting on currently unmerged
     * from run i. `i` can be useful to locate which record to add to the queue
     * next after the smallest element is removed.
     *
     * Return a single sorted run obtained by merging the input runs
     */
    public Run mergeSortedRuns(List<Run> runs) throws DatabaseException {
        // Create a priority queue with the comparator for pairs
        PriorityQueue<Pair<Record, Integer>> pq = new PriorityQueue<>(new RecordPairComparator());

        // Create iterators for each run
        List<Iterator<Record>> iterators = new ArrayList<>();
        for (Run run : runs) {
            iterators.add(run.iterator());
        }

        // Initialize the priority queue with the first record from each run
        for (int i = 0; i < iterators.size(); i++) {
            Iterator<Record> iter = iterators.get(i);
            if (iter.hasNext()) {
                pq.add(new Pair<>(iter.next(), i));
            }
        }

        // Create the output run
        Run mergedRun = createRun();

        // Merge records by always taking the smallest from the priority queue
        while (!pq.isEmpty()) {
            Pair<Record, Integer> pair = pq.poll();
            Record record = pair.getFirst();
            int runIndex = pair.getSecond();

            // Add the record to the output run
            mergedRun.addRecord(record.getValues());

            // Add the next record from the same run to the priority queue
            Iterator<Record> iter = iterators.get(runIndex);
            if (iter.hasNext()) {
                pq.add(new Pair<>(iter.next(), runIndex));
            }
        }

        return mergedRun;
    }

    /**
     * Given a list of N sorted runs, returns a list of sorted runs that is the
     * result of merging (numBuffers - 1) of the input runs at a time. If N is
     * not a perfect multiple of (numBuffers - 1) the last sorted run should be
     * the result of merging less than (numBuffers - 1) runs.
     *
     * Return a list of sorted runs obtained by merging the input runs
     */
    public List<Run> mergePass(List<Run> runs) throws DatabaseException {
        List<Run> result = new ArrayList<>();
        int mergeWidth = numBuffers - 1;

        for (int i = 0; i < runs.size(); i += mergeWidth) {
            // Get the next mergeWidth runs (or fewer if we're at the end)
            int endIndex = Math.min(i + mergeWidth, runs.size());
            List<Run> runsToMerge = runs.subList(i, endIndex);

            // Merge these runs and add the result to the output
            Run mergedRun = mergeSortedRuns(runsToMerge);
            result.add(mergedRun);
        }

        return result;
    }

    /**
     * Does an external merge sort on the table with name tableName
     * using numBuffers.
     * Returns the name of the table that backs the final run.
     * Some key implementation details:
     * 1. If the table is empty, throw a DatabaseException.
     * 2. Use a block iterator to read numBuffers - 1 data pages and create a run.
     *    Remember to skip the header page when necessary.
     * 3. Sort each newly created run.
     * 4. Merge the sorted runs.
     */
    public String sort() throws DatabaseException {
        // Check if table is empty
        long numRecords = this.transaction.getNumRecords(this.tableName);
        if (numRecords == 0) {
            throw new DatabaseException("Table is empty");
        }

        // Phase 1: Create and sort initial runs
        List<Run> runs = new ArrayList<>();

        // Get a page iterator for the table
        var pageIterator = this.transaction.getPageIterator(this.tableName);
        pageIterator.next(); // Skip header page

        // Create runs using blocks of (numBuffers - 1) pages
        while (pageIterator.hasNext()) {
            Run run = this.createRun();

            // Get block iterator with maxPages = numBuffers - 1
            var blockIterator = this.transaction.getBlockIterator(this.tableName, pageIterator, numBuffers - 1);

            // Add records from the block to the run
            while (blockIterator.hasNext()) {
                run.addRecord(blockIterator.next().getValues());
            }

            // Sort the run
            Run sortedRun = this.sortRun(run);
            runs.add(sortedRun);
        }

        // Phase 2: Repeatedly merge runs until only one remains
        while (runs.size() > 1) {
            runs = this.mergePass(runs);
        }

        // Return the table name of the final sorted run
        return runs.get(0).tableName();
    }

    public Iterator<Record> iterator() throws DatabaseException {
        if (sortedTableName == null) {
            sortedTableName = sort();
        }
        return this.transaction.getRecordIterator(sortedTableName);
    }

    private class RecordPairComparator implements Comparator<Pair<Record, Integer>> {
        public int compare(Pair<Record, Integer> o1, Pair<Record, Integer> o2) {
            return SortOperator.this.comparator.compare(o1.getFirst(), o2.getFirst());

        }
    }

    public Run createRun() throws DatabaseException {
        return new Run(this.transaction, this.operatorSchema);
    }
}

