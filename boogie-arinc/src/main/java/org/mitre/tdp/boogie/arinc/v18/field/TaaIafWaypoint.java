package org.mitre.tdp.boogie.arinc.v18.field;

import org.mitre.tdp.boogie.arinc.TrimmableString;

/**
 * Initial approach/intermediate fix from which the TAA radius distances are measured.
 */
public final class TaaIafWaypoint extends TrimmableString {
  @Override
  public int fieldLength() {
    return 5;
  }

  @Override
  public String fieldCode() {
    return "5.273";
  }
}
