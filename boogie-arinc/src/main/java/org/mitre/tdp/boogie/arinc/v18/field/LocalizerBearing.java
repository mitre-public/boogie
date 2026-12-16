package org.mitre.tdp.boogie.arinc.v18.field;

import org.mitre.tdp.boogie.arinc.ArincDouble;

/**
 * The “Localizer Bearing” field defines the magnetic bearing of the localizer course of the ILS facility/GLS approach described
 * in the record.
 * <br>
 * Localizer courses, derived from official government sources, are entered into the field in degrees and tenths of a degree,
 * with the decimal point suppressed. For localizer courses charted with true courses, the last character of this field will
 * contain a “T” in place of tenths of a degree.
 */
public final class LocalizerBearing extends ArincDouble {

  @Override
  protected boolean supportsTrueCourse() {
    return true;
  }

  @Override
  public int fieldLength() {
    return 4;
  }

  @Override
  public String fieldCode() {
    return "5.47";
  }

  @Override
  protected int suppressedDecimalPlaces() {
    return 1;
  }
}
