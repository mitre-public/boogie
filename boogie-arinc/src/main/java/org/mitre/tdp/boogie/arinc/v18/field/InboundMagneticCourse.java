package org.mitre.tdp.boogie.arinc.v18.field;

import org.mitre.tdp.boogie.arinc.ArincDouble;

/**
 * “Inbound Magnetic Course” is the published inbound magnetic course to the waypoint in the “Fix Ident” field of the records in
 * which it is employed.
 * <br>
 * Values from official government sources will be used when available. The field contains magnetic bearing in degrees and tenths
 * of a degree, with the decimal point suppressed. For routes charted with true courses, the last character of this field will
 * contain a “T” in place of tenths of a degree.
 */
public final class InboundMagneticCourse extends ArincDouble {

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
    return "5.28";
  }

  @Override
  protected int suppressedDecimalPlaces() {
    return 1;
  }
}
