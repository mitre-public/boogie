package org.mitre.tdp.boogie.util;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.mitre.caasd.commons.Course;
import org.mitre.tdp.boogie.MagneticVariation;

class TrueCoursesTest {

  @Test
  void testOfDegreesNormalizes() {
    assertAll(
        () -> assertEquals(Course.ofDegrees(10.), TrueCourses.ofDegrees(370.)),
        () -> assertEquals(Course.ofDegrees(350.), TrueCourses.ofDegrees(-10.)),
        () -> assertEquals(Course.ofDegrees(0.), TrueCourses.ofDegrees(360.))
    );
  }

  @Test
  void testFromMagneticAppliesVariationAndNormalizes() {
    assertAll(
        () -> assertEquals(80., TrueCourses.fromMagnetic(90., MagneticVariation.ofDegrees(-10.)).inDegrees(), 1e-9),
        () -> assertEquals(5., TrueCourses.fromMagnetic(355., MagneticVariation.ofDegrees(10.)).inDegrees(), 1e-9)
    );
  }
}
