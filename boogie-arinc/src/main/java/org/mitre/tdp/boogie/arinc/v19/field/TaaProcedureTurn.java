package org.mitre.tdp.boogie.arinc.v19.field;

import java.util.Optional;
import java.util.Set;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.SingleCharacterLookup;

/** Supplement 19 onward: each occupied sector explicitly indicates Y (turn) or N (no turn). */
public final class TaaProcedureTurn implements FieldSpec<Boolean> {

  private static final SingleCharacterLookup<Boolean> LOOKUP = SingleCharacterLookup.of(Set.of("Y", "N"), "Y"::equals);

  @Override
  public Optional<Boolean> parse(String source, int startOffset, int endOffset) {
    return LOOKUP.parse(source, startOffset, endOffset);
  }

  @Override
  public int fieldLength() {
    return 1;
  }

  @Override
  public String fieldCode() {
    return "5.271";
  }
}
