package org.mitre.tdp.boogie.arinc.v18.field;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.SingleCharacterLookup;

/**
 * TAA fix position: C (center), L (left base), or T (right base), relative to final approach.
 */
public final class TaaSectorIdentifier implements FieldSpec<String> {
  private static final SingleCharacterLookup<String> LOOKUP = SingleCharacterLookup.of(Set.of("C", "L", "T"), Function.identity());

  @Override
  public Optional<String> parse(String source, int startOffset, int endOffset) {
    return LOOKUP.parse(source, startOffset, endOffset);
  }

  @Override
  public int fieldLength() {
    return 1;
  }

  @Override
  public String fieldCode() {
    return "5.272";
  }
}
