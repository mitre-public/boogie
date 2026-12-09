package org.mitre.tdp.boogie.arinc.v18.field;

import java.util.Optional;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.utils.AsciiDigits;

/**
 * One of the two two-digit radii in field 5.274, in whole nautical miles.
 */
public final class TaaSectorRadius implements FieldSpec<Integer> {
  @Override
  public Optional<Integer> parse(String source, int startOffset, int endOffset) {
    return Optional.of(endOffset - startOffset)
        .filter(length -> length == fieldLength())
        .map(ignored -> AsciiDigits.parseDoubleOrNaN(source, startOffset, endOffset))
        .filter(value -> value >= 0 && value <= 99)
        .map(Double::intValue);
  }

  @Override
  public int fieldLength() {
    return 2;
  }

  @Override
  public String fieldCode() {
    return "5.274";
  }
}
