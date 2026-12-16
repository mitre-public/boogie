package org.mitre.tdp.boogie;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.mitre.caasd.commons.LatLong;

import com.google.common.collect.Range;
import nl.jqno.equalsverifier.EqualsVerifier;

class LegTest {

  @Test
  void testEqualsAndHashCode_Standard() {
    EqualsVerifier.forClass(Leg.Standard.class)
        .withCachedHashCode("hashCode", "computeHashCode", testLeg())
        .verify();
  }

  @Test
  void testEqualsAndHashCode_Record() {
    EqualsVerifier.forClass(Leg.Record.class)
        .withCachedHashCode("hashCode", "computeHashCode", Leg.record("WHATEVER", testLeg()))
        .verify();
  }

  @Test
  void test_Builder() {

    Fix fix = Fix.builder()
        .fixIdentifier("F")
        .latLong(LatLong.of(0., 0.))
        .magneticVariation(MagneticVariation.ZERO)
        .build();

    Leg leg = Leg.builder(PathTerminator.TF, 10)
        .associatedFix(fix)
        .arcRadius(29.)
        .build();

    assertAll(
        () -> assertEquals(Range.all(), leg.altitudeConstraint(), "Should be all by default."),
        () -> assertEquals(Range.all(), leg.speedConstraint(), "Should be all by default."),
        () -> assertEquals(29., leg.arcRadius().orElse(0.))
    );
  }

  @Test
  void testOutboundCourseReferenceAndToBuilder() {
    Leg.Standard magnetic = Leg.builder(PathTerminator.CA, 1)
        .outboundCourse(Course.magnetic(94.0))
        .build();
    Leg.Standard truth = Leg.builder(PathTerminator.CA, 1)
        .outboundCourse(Course.trueCourse(94.0))
        .build();

    assertAll(
        () -> assertEquals(94.0, magnetic.outboundCourse().flatMap(Course::magneticDegrees).orElseThrow()),
        () -> assertFalse(magnetic.outboundCourse().flatMap(Course::trueDegrees).isPresent()),
        () -> assertEquals(Course.magnetic(94.0), magnetic.outboundCourse().orElseThrow()),
        () -> assertFalse(truth.outboundCourse().flatMap(Course::magneticDegrees).isPresent()),
        () -> assertEquals(94.0, truth.outboundCourse().flatMap(Course::trueDegrees).orElseThrow()),
        () -> assertEquals(Course.trueCourse(94.0), truth.outboundCourse().orElseThrow()),
        () -> assertEquals(truth, truth.toBuilder().build()),
        () -> assertNotEquals(magnetic, truth)
    );
  }

  @Test
  void testOutboundCourseBuilderSettersReplaceThePreviousReference() {
    Leg leg = Leg.builder(PathTerminator.CA, 1)
        .outboundCourse(Course.trueCourse(94.0))
        .outboundCourse(Course.magnetic(95.0))
        .build();

    assertAll(
        () -> assertEquals(Course.magnetic(95.0), leg.outboundCourse().orElseThrow()),
        () -> assertEquals(95.0, leg.outboundCourse().flatMap(Course::magneticDegrees).orElseThrow()),
        () -> assertTrue(leg.outboundCourse().flatMap(Course::trueDegrees).isEmpty())
    );
  }

  @Test
  void testRecordDelegatesTrueOutboundCourse() {
    Leg.Standard delegate = Leg.builder(PathTerminator.CA, 1)
        .outboundCourse(Course.trueCourse(94.0))
        .build();
    Leg.Record<String> record = Leg.record("source", delegate);

    assertAll(
        () -> assertEquals(delegate.outboundCourse(), record.outboundCourse()),
        () -> assertEquals(delegate.outboundCourse().flatMap(Course::trueDegrees), record.outboundCourse().flatMap(Course::trueDegrees)),
        () -> assertTrue(record.outboundCourse().flatMap(Course::magneticDegrees).isEmpty())
    );
  }

  private Leg.Standard testLeg() {
    return Leg.builder(PathTerminator.AF, 10)
        .associatedFix(Fix.builder()
            .fixIdentifier("FIX")
            .latLong(LatLong.of(0., 0.))
            .magneticVariation(MagneticVariation.ZERO)
            .build())
        .recommendedNavaid(Fix.builder()
            .fixIdentifier("NAVAID")
            .latLong(LatLong.of(0., 0.))
            .magneticVariation(MagneticVariation.ZERO)
            .build())
        .centerFix(Fix.builder()
            .fixIdentifier("CENTER")
            .latLong(LatLong.of(0., 0.))
            .magneticVariation(MagneticVariation.ZERO)
            .build())
        .rho(10.)
        .rnp(10.)
        .holdTime(Duration.ofSeconds(10))
        .isFlyOverFix(true)
        .isPublishedHoldingFix(true)
        .outboundCourse(Course.magnetic(10.))
        .routeDistance(10.)
        .theta(Course.magnetic(10.))
        .routeDistance(10.)
        .arcRadius(15.)
        .build();
  }
}
