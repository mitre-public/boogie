package org.mitre.tdp.boogie.arinc.v21.field;

import org.mitre.tdp.boogie.arinc.TrimmableString;

/** Waypoint to which the TAA sector bearings refer; distinct from the radius reference waypoint. */
public final class SectorBearingWaypoint extends TrimmableString {
  @Override
  public int fieldLength() {
    return 5;
  }

  @Override
  public String fieldCode() {
    return "5.304";
  }
}
