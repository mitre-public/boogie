package org.mitre.tdp.boogie.dafif.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mitre.caasd.commons.LatLong;
import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Course;
import org.mitre.tdp.boogie.dafif.model.DafifAirTrafficSegment;

class AirwayAssemblyStrategyTest {

  @ParameterizedTest
  @CsvSource({"100,10", "050,5", "040,4", "020,2", "010,1", "031,0.3", "152,0.15"})
  void decodesSourceRnpToNauticalMiles(String encoded, double nauticalMiles) {
    var segment = segment().requiredNavPerformance(Integer.parseInt(encoded)).build();
    var leg = AirwayAssemblyStrategy.standard().convertLeg(segment, null);
    assertEquals(nauticalMiles, leg.rnp().orElseThrow(), 1e-12);
  }

  @ParameterizedTest
  @CsvSource({"329.T,329,TRUE", "5.T,5,TRUE", "350.T,350,TRUE", "329.0,329,MAGNETIC"})
  void preservesPublishedCourseReferences(String course, double expected, CourseReference reference) {
    var fix = Fix.builder().fixIdentifier("START").latLong(LatLong.of(40.0, -70.0))
        .magneticVariation(MagneticVariation.ofDegrees(15.0)).build();
    var destination = Fix.builder().fixIdentifier("END").latLong(LatLong.of(41.0, -71.0))
        .magneticVariation(MagneticVariation.ofDegrees(25.0)).build();
    var leg = AirwayAssemblyStrategy.standard().convertLeg(segment().atsRouteOutboundMagneticCourse(course).atsRouteInboundMagneticCourse("90.0").build(), fix, destination);
    assertAll(
        () -> assertEquals(Course.of(expected, reference).withMagneticVariation(MagneticVariation.ofDegrees(15.0)), leg.outboundCourse().orElseThrow()),
        () -> assertEquals(115.0, leg.inboundCourse().flatMap(Course::trueDegrees).orElseThrow()),
        () -> assertEquals(destination, leg.associatedFix().orElseThrow())
    );
  }

  @Test
  void preservesTrueCoursesWithoutFixesAndLeavesGridCoursesInTheSource() {
    var trueSegment = segment().atsRouteOutboundMagneticCourse("329.T").build();
    var gridSegment = segment().atsRouteOutboundMagneticCourse("329.G").build();
    var strategy = AirwayAssemblyStrategy.standard();
    assertAll(
        () -> assertEquals(329.0, strategy.convertLeg(trueSegment, null).outboundCourse().flatMap(Course::trueDegrees).orElseThrow()),
        () -> assertTrue(strategy.convertLeg(gridSegment, null).outboundCourse().isEmpty()),
        () -> assertEquals("329.T", trueSegment.atsRouteOutboundMagneticCourse().orElseThrow()),
        () -> assertEquals("329.G", gridSegment.atsRouteOutboundMagneticCourse().orElseThrow()),
        () -> assertTrue(strategy.convertLeg(segment().build(), null).rnp().isEmpty())
    );
  }

  private static DafifAirTrafficSegment.Builder segment() {
    return new DafifAirTrafficSegment.Builder().atsRouteSequenceNumber(10);
  }
}
