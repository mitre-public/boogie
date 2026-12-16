package org.mitre.tdp.boogie.dafif.utils;

import java.util.Optional;
import javax.annotation.Nullable;

import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.ReferencedCourse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Parses the published reference of a DAFIF course. */
public final class DafifCourses {

  private static final Logger LOG = LoggerFactory.getLogger(DafifCourses.class);

  private DafifCourses() {}

  public static Optional<ReferencedCourse> parse(String course) {
    if (course.endsWith("G")) {
      LOG.warn("Cannot represent DAFIF grid course '{}' without a grid reference", course);
      return Optional.empty();
    }

    boolean trueCourse = course.endsWith("T");
    String degrees = trueCourse ? course.substring(0, course.length() - 1) : course;
    try {
      return Optional.of(ReferencedCourse.of(Double.parseDouble(degrees),
          trueCourse ? CourseReference.TRUE : CourseReference.MAGNETIC));
    } catch (NumberFormatException e) {
      LOG.warn("Unable to parse DAFIF course value: '{}'", course);
      return Optional.empty();
    }
  }

  /** Converts a published true course when a variation is available. */
  public static Optional<Double> magnetic(String course, @Nullable MagneticVariation variation) {
    return parse(course).flatMap(parsed -> {
      if (parsed.reference() == CourseReference.MAGNETIC) {
        return Optional.of(parsed.degrees());
      }
      if (variation == null) {
        LOG.warn("Cannot convert DAFIF true course '{}' without magnetic variation", course);
      }
      return Optional.ofNullable(variation).map(value -> ((value.trueToMagnetic(parsed.degrees()) % 360.0) + 360.0) % 360.0);
    });
  }
}
