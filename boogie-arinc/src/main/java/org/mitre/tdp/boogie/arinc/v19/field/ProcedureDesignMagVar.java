package org.mitre.tdp.boogie.arinc.v19.field;

import org.mitre.tdp.boogie.arinc.EastWestVariation;

/**
 * The "Procedure Design Mag Var" field is the magnetic variation used to design the procedure or leg.
 */
public final class ProcedureDesignMagVar extends EastWestVariation {

  @Override
  public int fieldLength() {
    return 5;
  }

  @Override
  public String fieldCode() {
    return "5.290";
  }
}
