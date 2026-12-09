package org.mitre.tdp.boogie.arinc.v20.field;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.SingleCharacterLookup;
import org.mitre.tdp.boogie.arinc.TrimmableField;

/**
 * The leg Inbound/Outbound Indicator is used to identify the Leg Length or Leg Time Field values
 * (6.64 or 5.65) as being applicable to either the inbound or the outbound leg of a holding pattern or
 * racetrack course reversal.
 * <p>
 * The field will contain I for inbound or O for outbound. On SID/STAR/APPROACH records the field is populated
 * when the Path and Terminator in the record is HA, HF, or HM only, otherwise it is left blank.
 */
public final class LegInboundOutboundIndicator extends TrimmableField<String> {

  private static final SingleCharacterLookup<String> VALUES = SingleCharacterLookup.of(Set.of("I", "O"), Function.identity());

  @Override
  public int fieldLength() {
    return 1;
  }

  @Override
  public String fieldCode() {
    return "5.298";
  }

  @Override
  protected Optional<String> parseTrimmed(String source, int startOffset, int endOffset) {
    return VALUES.parse(source, startOffset, endOffset);
  }
}
