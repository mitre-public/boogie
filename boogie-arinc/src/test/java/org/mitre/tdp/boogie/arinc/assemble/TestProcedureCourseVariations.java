package org.mitre.tdp.boogie.arinc.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.util.UnresolvedCourseException;

class TestProcedureCourseVariations {

  private static final MagneticVariation DESIGN = MagneticVariation.ofDegrees(-3.0);
  private static final MagneticVariation NAVAID = MagneticVariation.ofDegrees(7.0);
  private static final MagneticVariation AIRPORT = MagneticVariation.ofDegrees(11.0);

  private static final ArincProcedureLeg LEG = new ArincProcedureLeg.Builder()
      .fileRecordNumber(1).sequenceNumber(10).sidStarIdentifier("R04").airportIdentifier("KABC").airportIcaoRegion("K6")
      .build();

  @Test
  void pathPrefersDesignThenNavaidThenAirport() {
    assertAll(
        () -> assertEquals(DESIGN, ProcedureCourseVariations.path(LEG, DESIGN, NAVAID, AIRPORT)),
        () -> assertEquals(NAVAID, ProcedureCourseVariations.path(LEG, null, NAVAID, AIRPORT)),
        () -> assertEquals(AIRPORT, ProcedureCourseVariations.path(LEG, null, null, AIRPORT)),
        () -> assertThrows(UnresolvedCourseException.class, () -> ProcedureCourseVariations.path(LEG, null, null, null))
    );
  }

  @Test
  void thetaUsesOnlyTheNavaid() {
    assertAll(
        () -> assertEquals(NAVAID, ProcedureCourseVariations.theta(LEG, NAVAID)),
        () -> assertThrows(UnresolvedCourseException.class, () -> ProcedureCourseVariations.theta(LEG, null))
    );
  }

  @Test
  void altitudesPreferDesignThenAirport() {
    assertAll(
        () -> assertEquals(DESIGN, ProcedureCourseVariations.altitudes(LEG, DESIGN, AIRPORT)),
        () -> assertEquals(AIRPORT, ProcedureCourseVariations.altitudes(LEG, null, AIRPORT)),
        () -> assertThrows(UnresolvedCourseException.class, () -> ProcedureCourseVariations.altitudes(LEG, null, null))
    );
  }
}
