package org.mitre.tdp.boogie.arinc.v18.field;

import java.util.Optional;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.utils.AsciiDigits;

/**
 * One three-character start or end component of a sector bearing, in whole degrees to the center fix.
 */
public final class SectorBearing implements FieldSpec<Integer> {

  @Override
  public int fieldLength() {
    return 3;
  }

  @Override
  public String fieldCode() {
    return "5.146";
  }

  @Override
  public Optional<Integer> parse(String source, int startOffset, int endOffset) {
    return Optional.of(endOffset - startOffset)
        .filter(length -> length == fieldLength())
        .map(ignored -> AsciiDigits.parseDoubleOrNaN(source, startOffset, endOffset))
        .filter(value -> value >= 0 && value <= 360)
        .map(Double::intValue);
  }
}
