package org.mitre.tdp.boogie.util;

import static java.util.Objects.requireNonNull;

import java.util.function.Function;
import java.util.stream.Stream;

import org.slf4j.Logger;

/**
 * Lets an assembler skip one record that fails to assemble instead of failing the whole file: the failure is logged with a
 * description of the record and its stack trace, and the record contributes nothing to the output.
 *
 * <p>A failure here means a problem in the source data (or a gap in Boogie's handling of it), so it is logged at warn.
 *
 * <pre>{@code
 * groups.stream().flatMap(SkipOnFailure.of(LOG, "airway", legs -> legs.get(0).routeIdentifier(), this::toAirway))
 * }</pre>
 */
public final class SkipOnFailure {

  private SkipOnFailure() {
    throw new IllegalStateException("Unable to instantiate static utility class.");
  }

  /**
   * Wraps {@code assemble} so a {@link RuntimeException} from it is logged and the input skipped.
   *
   * @param log      the assembler's logger
   * @param kind     what is being assembled, for the log message (e.g. "procedure")
   * @param describe identifies the input in the log message
   * @param assemble assembles one input
   */
  public static <T, R> Function<T, Stream<R>> of(Logger log, String kind, Function<? super T, ?> describe, Function<? super T, ? extends R> assemble) {
    requireNonNull(log);
    requireNonNull(kind);
    requireNonNull(describe);
    requireNonNull(assemble);
    return input -> {
      try {
        return Stream.of(assemble.apply(input));
      } catch (RuntimeException e) {
        log.warn("Skipping {} {}: {}", kind, describe.apply(input), e.getMessage(), e);
        return Stream.empty();
      }
    };
  }
}
