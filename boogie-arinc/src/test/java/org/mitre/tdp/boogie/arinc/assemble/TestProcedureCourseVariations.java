package org.mitre.tdp.boogie.arinc.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.mitre.caasd.commons.LatLong;
import org.mitre.tdp.boogie.Fix;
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

  private static Fix navaid(MagneticVariation variation) {
    return Fix.builder().fixIdentifier("ABC").latLong(LatLong.of(40., -75.)).magneticVariation(variation).build();
  }

  private static final Fix NAVAID_FIX = navaid(NAVAID);
  private static final Fix NAVAID_WITHOUT_VARIATION = navaid(null);

  @Test
  void pathPrefersDesignThenNavaidThenAirport() {
    assertAll(
        () -> assertEquals(DESIGN, ProcedureCourseVariations.path(LEG, DESIGN, NAVAID_FIX, AIRPORT)),
        () -> assertEquals(NAVAID, ProcedureCourseVariations.path(LEG, null, NAVAID_FIX, AIRPORT)),
        () -> assertThrows(IllegalStateException.class, () -> ProcedureCourseVariations.path(LEG, null, NAVAID_WITHOUT_VARIATION, AIRPORT),
            "a resolved navaid without variation is bad data, not a reason to fall back"),
        () -> assertEquals(AIRPORT, ProcedureCourseVariations.path(LEG, null, null, AIRPORT)),
        () -> assertThrows(UnresolvedCourseException.class, () -> ProcedureCourseVariations.path(LEG, null, null, null))
    );
  }

  @Test
  void thetaUsesOnlyTheNavaid() {
    assertAll(
        () -> assertEquals(NAVAID, ProcedureCourseVariations.theta(LEG, NAVAID_FIX)),
        () -> assertThrows(UnresolvedCourseException.class, () -> ProcedureCourseVariations.theta(LEG, NAVAID_WITHOUT_VARIATION)),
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
