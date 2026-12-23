package org.mitre.tdp.boogie.arinc.v18.field;

import org.mitre.tdp.boogie.arinc.TrimmableString;

/**
 * The "Level of Service Name" field is the published name of an approach's level of service, e.g. LPV, LPV200, LP, LNAV/VNAV, LNAV.
 */
public final class LevelOfServiceName extends TrimmableString {

  @Override
  public int fieldLength() {
    return 10;
  }

  @Override
  public String fieldCode() {
    return "5.275";
  }
}
