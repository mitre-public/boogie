package org.mitre.tdp.boogie.arinc.v19.field;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.SingleCharacterLookup;

/**
 * The "Procedure Design Mag Var Indicator" field says whether the procedure design mag var applies to the whole procedure (P) or
 * only its leg (L).
 */
public final class ProcedureDesignMagVarIndicator implements FieldSpec<String> {

  private static final SingleCharacterLookup<String> VALUES = SingleCharacterLookup.of(Set.of("P", "L"), Function.identity());

  @Override
  public int fieldLength() {
    return 1;
  }

  @Override
  public String fieldCode() {
    return "5.291";
  }

  @Override
  public Optional<String> parse(String source, int startOffset, int endOffset) {
    return VALUES.parse(source, startOffset, endOffset);
  }
}
