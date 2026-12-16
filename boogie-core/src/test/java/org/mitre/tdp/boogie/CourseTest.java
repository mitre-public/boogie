package org.mitre.tdp.boogie;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CourseTest {

  @Test
  void resolvesTheSamePublishedDegreesUsingTheirReference() {
    Course magnetic = Course.of(125.0, CourseReference.MAGNETIC);
    Course truth = Course.of(125.0, CourseReference.TRUE);

    assertAll(
        () -> assertEquals(Course.magnetic(125.0), magnetic),
        () -> assertEquals(Course.trueCourse(125.0), truth),
        () -> assertEquals(125.0, magnetic.degrees()),
        () -> assertEquals(125.0, truth.degrees()),
        () -> assertEquals(137.0, magnetic.trueDegrees(() -> MagneticVariation.ofDegrees(12.0))),
        () -> assertEquals(125.0, truth.trueDegrees(() -> {
          throw new AssertionError("A true course must not request magnetic variation.");
        }))
    );
  }

  @Test
  void exposesBothReferencesUsingTheStoredVariation() {
    Course magnetic = Course.magnetic(355.0).withMagneticVariation(MagneticVariation.ofDegrees(12.0));
    Course truth = Course.trueCourse(5.0).withMagneticVariation(MagneticVariation.ofDegrees(12.0));

    assertAll(
        () -> assertEquals(355.0, magnetic.magneticDegrees().orElseThrow()),
        () -> assertEquals(7.0, magnetic.trueDegrees().orElseThrow()),
        () -> assertEquals(7.0, magnetic.trueDegrees(() -> {
          throw new AssertionError("The design variation takes precedence over the fallback.");
        })),
        () -> assertEquals(5.0, truth.trueDegrees().orElseThrow()),
        () -> assertEquals(353.0, truth.magneticDegrees().orElseThrow())
    );
  }

  @Test
  void preservesBothPublishedValuesWithOrWithoutVariation() {
    Course published = Course.ofTrueAndMagnetic(5.0, 360.0);
    Course withVariation = published.withMagneticVariation(MagneticVariation.ofDegrees(12.0));

    assertAll(
        () -> assertEquals(CourseReference.TRUE, published.reference()),
        () -> assertEquals(5.0, published.degrees()),
        () -> assertEquals(5.0, withVariation.trueDegrees().orElseThrow()),
        () -> assertEquals(360.0, published.magneticDegrees().orElseThrow()),
        () -> assertEquals(360.0, withVariation.magneticDegrees().orElseThrow())
    );
  }

  @Test
  void rejectsAnUnspecifiedReferenceOrMissingRequiredVariation() {
    assertAll(
        () -> assertThrows(NullPointerException.class, () -> Course.of(125.0, null)),
        () -> assertThrows(NullPointerException.class,
            () -> Course.of(125.0, CourseReference.MAGNETIC).trueDegrees(() -> null))
    );
  }
}
