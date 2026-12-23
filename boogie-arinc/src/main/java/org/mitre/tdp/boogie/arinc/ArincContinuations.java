package org.mitre.tdp.boogie.arinc;

import static java.util.Objects.requireNonNull;

import java.util.Optional;

/**
 * Groups ARINC 424 continuation records with their primary record using only the raw text.
 *
 * <p>A continuation record repeats its primary record's columns up to the continuation record number, character for character,
 * so that prefix is a join key that needs no parsing. Within a group the continuation record number orders the records: {@code 0}
 * or {@code 1} marks the primary, then {@code 2}-{@code 9} and {@code A}-{@code Z} the continuations.
 *
 * <p>Files list each continuation directly after its primary, so a sequential reader can group adjacent records with
 * {@link #continues(String, String)}. Callers that hold records out of file order can group them by {@link #groupKey(String)} and
 * sort each group by {@link #continuationNumber(String)}.
 *
 * <p>Only record types whose continuation column is listed here are grouped: airport, heliport and terminal records (procedures in
 * column 39; airports, terminal waypoints, runways, localizers and terminal NDBs in column 22), VHF and NDB navaids, and enroute
 * waypoints (column 22).
 */
public final class ArincContinuations {

  private static final int SECTION_INDEX = 4;
  private static final int ENROUTE_SUBSECTION_INDEX = 5;
  private static final int TERMINAL_SUBSECTION_INDEX = 12;
  private static final int PROCEDURE_CONTINUATION_INDEX = 38;
  private static final int POINT_CONTINUATION_INDEX = 21;

  private ArincContinuations() {
    throw new IllegalStateException("Cannot instantiate static utility class.");
  }

  /**
   * The zero-based index of the record's continuation record number, or {@code -1} if this class doesn't group its record type.
   */
  public static int continuationIndex(String rawRecord) {
    requireNonNull(rawRecord);
    if (rawRecord.length() <= PROCEDURE_CONTINUATION_INDEX || rawRecord.charAt(0) != 'S') {
      return -1;
    }
    char section = rawRecord.charAt(SECTION_INDEX);
    return switch (section) {
      case 'P', 'H' -> terminalIndex(rawRecord.charAt(TERMINAL_SUBSECTION_INDEX));
      case 'D' -> switch (rawRecord.charAt(ENROUTE_SUBSECTION_INDEX)) {
        case ' ', 'B' -> POINT_CONTINUATION_INDEX;
        default -> -1;
      };
      case 'E' -> rawRecord.charAt(ENROUTE_SUBSECTION_INDEX) == 'A' ? POINT_CONTINUATION_INDEX : -1;
      default -> -1;
    };
  }

  private static int terminalIndex(char subsection) {
    return switch (subsection) {
      case 'D', 'E', 'F' -> PROCEDURE_CONTINUATION_INDEX;
      case 'A', 'C', 'G', 'I', 'N' -> POINT_CONTINUATION_INDEX;
      default -> -1;
    };
  }

  /**
   * The record's continuation record number, if this class groups its record type.
   */
  public static Optional<Character> continuationNumber(String rawRecord) {
    int index = continuationIndex(rawRecord);
    return index < 0 ? Optional.empty() : Optional.of(rawRecord.charAt(index));
  }

  /**
   * Whether this is a continuation record (number {@code 2}-{@code 9} or {@code A}-{@code Z}) of a record type this class groups.
   */
  public static boolean isContinuation(String rawRecord) {
    int index = continuationIndex(rawRecord);
    return index >= 0 && isContinuationNumber(rawRecord.charAt(index));
  }

  /**
   * The text shared by a primary record and its continuations, if this class groups the record's type.
   */
  public static Optional<String> groupKey(String rawRecord) {
    int index = continuationIndex(rawRecord);
    return index < 0 ? Optional.empty() : Optional.of(rawRecord.substring(0, index));
  }

  /**
   * Whether {@code candidate} is a continuation of the group that {@code groupRecord} belongs to. Compares the shared prefix in place,
   * without allocating.
   */
  public static boolean continues(String groupRecord, String candidate) {
    int index = continuationIndex(candidate);
    return index >= 0
        && isContinuationNumber(candidate.charAt(index))
        && groupRecord.length() > index
        && groupRecord.regionMatches(0, candidate, 0, index);
  }

  private static boolean isContinuationNumber(char number) {
    return (number >= '2' && number <= '9') || (number >= 'A' && number <= 'Z');
  }
}
