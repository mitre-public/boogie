package org.mitre.tdp.boogie.arinc.v18.field;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.SingleCharacterLookup;

/**
 * The "Level of Service Authorized" field indicates whether a level of service is authorized (A) or not authorized (N) for the
 * approach.
 */
public final class LevelOfServiceAuthorized implements FieldSpec<String> {

  private static final SingleCharacterLookup<String> VALUES = SingleCharacterLookup.of(Set.of("A", "N"), Function.identity());

  @Override
  public int fieldLength() {
    return 1;
  }

  @Override
  public String fieldCode() {
    return "5.276";
  }

  @Override
  public Optional<String> parse(String source, int startOffset, int endOffset) {
    return VALUES.parse(source, startOffset, endOffset);
  }
}
