package org.mitre.tdp.boogie.arinc.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.mitre.caasd.commons.LatLong;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.Leg;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.PathTerminator;
import org.mitre.tdp.boogie.arinc.model.ArincCourse;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

/**
 * The path variation is resolved only for legs with a magnetic course to convert, so a navaid without a variation fails only the
 * legs that need it.
 */
class TestProcedureLegCourseConversion {

  private static final MagneticVariation AIRPORT = MagneticVariation.ofDegrees(10.0);
  private static final Fix NAVAID_WITHOUT_VARIATION = Fix.builder().fixIdentifier("AB").latLong(LatLong.of(40., -75.)).build();

  private static ArincProcedureLeg.Builder leg(PathTerminator pathTerminator) {
    return new ArincProcedureLeg.Builder().fileRecordNumber(1).sequenceNumber(10).sectionCode(SectionCode.P).subSectionCode("F")
        .airportIdentifier("KABC").airportIcaoRegion("K6").sidStarIdentifier("R04").pathTerm(pathTerminator);
  }

  private static Leg convert(ArincProcedureLeg leg) {
    return ProcedureAssemblyStrategy.standard().convertLeg(leg, null, NAVAID_WITHOUT_VARIATION, null, null, AIRPORT);
  }

  @Test
  void aLegWithoutAMagneticCourseDoesNotNeedTheNavaidVariation() {
    Leg noCourse = convert(leg(PathTerminator.IF).build());
    Leg trueCourse = convert(leg(PathTerminator.TF).outboundCourse(ArincCourse.trueCourse(90.0)).build());
    assertAll(
        () -> assertTrue(noCourse.outboundCourse().isEmpty()),
        () -> assertEquals(90.0, trueCourse.outboundCourse().orElseThrow().inDegrees(), 1e-9)
    );
  }

  @Test
  void aMagneticCourseNeedsTheNavaidVariation() {
    ArincProcedureLeg magnetic = leg(PathTerminator.CF).outboundCourse(ArincCourse.magnetic(90.0)).build();
    assertThrows(IllegalStateException.class, () -> convert(magnetic));
  }
}
