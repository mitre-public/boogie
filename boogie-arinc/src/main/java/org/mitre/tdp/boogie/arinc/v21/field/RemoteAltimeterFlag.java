package org.mitre.tdp.boogie.arinc.v21.field;

import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.FieldSpec;
import org.mitre.tdp.boogie.arinc.SingleCharacterLookup;

/**
 * The "Remote Altimeter Flag" (R) indicates the LNAV/VNAV level of service isn't authorized when a remote altimeter setting is in use.
 */
public final class RemoteAltimeterFlag implements FieldSpec<String> {

  private static final SingleCharacterLookup<String> VALUES = SingleCharacterLookup.of(Set.of("R"), Function.identity());

  @Override
  public int fieldLength() {
    return 1;
  }

  @Override
  public String fieldCode() {
    return "5.308";
  }

  @Override
  public Optional<String> parse(String source, int startOffset, int endOffset) {
    return VALUES.parse(source, startOffset, endOffset);
  }
}
