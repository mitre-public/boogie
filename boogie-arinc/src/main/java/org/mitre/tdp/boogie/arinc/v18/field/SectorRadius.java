package org.mitre.tdp.boogie.arinc.v18.field;

import java.util.Optional;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.utils.AsciiDigits;

/**
 * MSA sector radius in whole nautical miles.
 */
public final class SectorRadius implements FieldSpec<Integer> {

  @Override
  public int fieldLength() {
    return 2;
  }

  @Override
  public String fieldCode() {
    return "5.145";
  }

  @Override
  public Optional<Integer> parse(String source, int startOffset, int endOffset) {
    return Optional.of(endOffset - startOffset)
        .filter(length -> length == fieldLength())
        .map(ignored -> AsciiDigits.parseDoubleOrNaN(source, startOffset, endOffset))
        .filter(value -> value > 0 && value <= 99)
        .map(Double::intValue);
  }
}
