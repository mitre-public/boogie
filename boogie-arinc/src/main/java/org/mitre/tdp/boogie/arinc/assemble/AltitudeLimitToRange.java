package org.mitre.tdp.boogie.arinc.assemble;

import static java.util.Objects.isNull;
import static java.util.Objects.requireNonNull;

import javax.annotation.Nullable;

import org.mitre.tdp.boogie.arinc.v18.field.AltitudeDescription;
import org.mitre.tdp.boogie.fn.TriFunction;

import com.google.common.collect.Range;

/**
 * This conversion is lossy - generally speaking for modeling it is sufficient to cover the most common cases:
 * <br>
 * AT
 * AT_OR_ABOVE
 * AT_OR_BELOW
 * AT_OR_ABOVE_TO_AT_OR_BELOW
 * <p>
 * For the full set of possibilities and interpretations see {@link AltitudeDescription}.
 * <p>
 * For unsupported description codes, or when the altitude a code needs is missing, this class returns {@link Range#all()}.
 */
public final class AltitudeLimitToRange implements TriFunction<String, Double, Double, Range<Double>> {

  public static final AltitudeLimitToRange INSTANCE = new AltitudeLimitToRange();

  private AltitudeLimitToRange() {
  }

  @Override
  public Range<Double> apply(String altitudeDescription, @Nullable Double altitude1, @Nullable Double altitude2) {
    requireNonNull(altitudeDescription, "The description code must be provided to interpret the provided altitude values.");

    return switch (altitudeDescription) {
      case "+" -> isNull(altitude1) ? Range.all() : Range.atLeast(altitude1);
      case "-" -> isNull(altitude1) ? Range.all() : Range.atMost(altitude1);
      case "@", " ", "G" -> isNull(altitude1) ? Range.all() : Range.closed(altitude1, altitude1);
      // as per the spec the higher value appears FIRST and the lower SECOND
      case "B" -> isNull(altitude1) || isNull(altitude2) ? Range.all() : Range.closed(altitude2, altitude1);
      case "C", "O" -> isNull(altitude2) ? Range.all() : Range.atLeast(altitude2);
      case "D" -> isNull(altitude2) ? Range.all() : Range.atMost(altitude2);
      default -> Range.all();
    };
  }
}
