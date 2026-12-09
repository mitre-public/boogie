package org.mitre.tdp.boogie.arinc.v18.field;

import static java.util.Objects.checkFromToIndex;

import java.util.Optional;

import org.mitre.tdp.boogie.arinc.FieldSpec;

/**
 * Supplement 18: NOPT means no reversal; a blank field requires a procedure turn.
 */
public final class TaaProcedureTurn implements FieldSpec<Boolean> {

  private static final Optional<Boolean> TURN_REQUIRED = Optional.of(true);
  private static final Optional<Boolean> NO_TURN = Optional.of(false);

  @Override
  public Optional<Boolean> parse(String source, int startOffset, int endOffset) {
    checkFromToIndex(startOffset, endOffset, source.length());
    if (endOffset - startOffset != fieldLength()) {
      return Optional.empty();
    }
    if (source.startsWith("NOPT", startOffset)) {
      return NO_TURN;
    }
    return source.startsWith("    ", startOffset) ? TURN_REQUIRED : Optional.empty();
  }

  @Override
  public int fieldLength() {
    return 4;
  }

  @Override
  public String fieldCode() {
    return "5.271";
  }
}
