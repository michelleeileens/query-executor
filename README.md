# Database Query Executor

Implementation of core database query execution algorithms including join operators and external sorting, demonstrating how production databases process queries.

## Overview

This project implements the query execution layer of a database system, including four join algorithms and external merge sort. These are the same algorithms used in PostgreSQL, MySQL, and other production databases.

## Implemented Algorithms

### Join Algorithms

#### 1. Block Nested Loop Join (BNLJ)
- Page-at-a-time processing for memory efficiency
- Optimal for joins without indexes
- Minimizes disk I/O through block buffering

#### 2. Index Nested Loop Join (INLJ)
- Leverages B+ tree indexes for fast lookups
- O(n log m) complexity with index
- Ideal when inner relation is indexed

#### 3. Sort-Merge Join
- Sorts both relations, then merges
- Efficient for large datasets
- Produces sorted output

#### 4. Hash Join
- Builds hash table on smaller relation
- Probes with larger relation
- O(n + m) average case complexity

### External Merge Sort
- Handles data larger than available memory
- Multi-pass merge algorithm
- Run-based sorting with configurable buffer size

## Algorithm Comparison

| Algorithm | Best Use Case | I/O Cost | Memory |
|-----------|--------------|----------|--------|
| BNLJ | Small tables, no index | O(n*m/B) | B pages |
| INLJ | Indexed inner table | O(n log m) | Minimal |
| Sort-Merge | Large tables, sorted output needed | O(n log n + m log m) | B pages |
| Hash Join | Equality joins, one small table | O(n + m) | Hash table |

## Architecture

```
Query Plan
    │
    ▼
┌─────────────────┐
│  Join Operator  │ ◄── BNLJ, INLJ, Sort-Merge, or Hash
└────────┬────────┘
         │
    ┌────┴────┐
    ▼         ▼
┌───────┐ ┌───────┐
│ Scan  │ │ Scan  │
│ Left  │ │ Right │
└───────┘ └───────┘
```

## Technical Highlights

- **Backtracking Iterators:** Custom iterator interface with mark/reset
- **Buffer Management:** Page-aware processing for I/O efficiency
- **Streaming Execution:** Minimal memory footprint
- **Transaction Support:** ACID-compliant operations

## Tech Stack

- **Language:** Java 17
- **Build:** Maven
- **Testing:** JUnit with time-limited tests
- **Concepts:** Query optimization, I/O algorithms, Buffer management

## Project Structure

```
query-executor/
├── src/main/java/.../
│   ├── query/
│   │   ├── BNLJOperator.java       # Block nested loop join
│   │   ├── INLJOperator.java       # Index nested loop join
│   │   ├── SortMergeOperator.java  # Sort-merge join
│   │   ├── HashJoinOperator.java   # Hash join
│   │   └── SortOperator.java       # External merge sort
│   ├── table/                       # Table abstractions
│   └── index/                       # Index structures
└── src/test/java/                   # Comprehensive test suite
```

## Code Statistics

- ~10,000 lines of Java code
- 66 classes
- Multiple join algorithm implementations

## Usage

```bash
# Build
mvn compile

# Run all tests
mvn test

# Run specific test suite
mvn test -Dtest=TestJoinOperator
```

## Skills Demonstrated

- Query optimization algorithms
- Memory-constrained processing
- Iterator design patterns
- Database systems internals
- Algorithm complexity analysis
- I/O-efficient algorithm design
