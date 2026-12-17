package org.mitre.tdp.boogie.dafif.utils;

import java.util.Optional;
import javax.annotation.Nullable;

import org.mitre.caasd.commons.Course;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.util.TrueCourses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Parses DAFIF course fields and converts them to the true courses carried by the Boogie model. */
public final class DafifCourses {

  private static final Logger LOG = LoggerFactory.getLogger(DafifCourses.class);

  private DafifCourses() {}

  /**
   * A DAFIF course as published: the degrees and whether they carry a {@code T} (true) suffix. Unmarked courses are magnetic.
   */
  public record Published(double degrees, boolean isTrue) {

    /**
     * Converts to a normalized true course; the variation applies only when the course is magnetic.
     */
    public Course toTrue(MagneticVariation variation) {
      return isTrue ? TrueCourses.ofDegrees(degrees) : TrueCourses.fromMagnetic(degrees, variation);
    }
  }

  public static Optional<Published> parse(String course) {
    if (course.endsWith("G")) {
      LOG.warn("Cannot represent DAFIF grid course '{}' without a grid reference", course);
      return Optional.empty();
    }

    boolean trueCourse = course.endsWith("T");
    String degrees = trueCourse ? course.substring(0, course.length() - 1) : course;
    try {
      return Optional.of(new Published(Double.parseDouble(degrees), trueCourse));
    } catch (NumberFormatException e) {
      LOG.warn("Unable to parse DAFIF course value: '{}'", course);
      return Optional.empty();
    }
  }

  /** Converts a published true course when a variation is available. */
  public static Optional<Double> magnetic(String course, @Nullable MagneticVariation variation) {
    return parse(course).flatMap(parsed -> {
      if (!parsed.isTrue()) {
        return Optional.of(parsed.degrees());
      }
      if (variation == null) {
        LOG.warn("Cannot convert DAFIF true course '{}' without magnetic variation", course);
      }
      return Optional.ofNullable(variation).map(value -> ((value.trueToMagnetic(parsed.degrees()) % 360.0) + 360.0) % 360.0);
    });
  }

}
