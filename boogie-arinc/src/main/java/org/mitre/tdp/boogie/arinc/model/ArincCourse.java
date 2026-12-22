package org.mitre.tdp.boogie.arinc.model;

import static java.util.Objects.requireNonNull;

import java.io.Serializable;
import java.util.Optional;
import java.util.function.Supplier;

import org.mitre.caasd.commons.Course;
import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.util.TrueCourses;

/**
 * A course as published in an ARINC 424 record: the degrees and the north reference they are expressed in.
 *
 * <p>This is a source value. Assembly converts it to the true {@link Course} carried by the Boogie model with
 * {@link #toTrue(MagneticVariation)}.
 */
public record ArincCourse(double degrees, CourseReference reference) implements Serializable {

  public ArincCourse {
    requireNonNull(reference, "Course reference cannot be null.");
  }

  public static ArincCourse of(double degrees, CourseReference reference) {
    return new ArincCourse(degrees, reference);
  }

  public static ArincCourse magnetic(double degrees) {
    return new ArincCourse(degrees, CourseReference.MAGNETIC);
  }

  public static ArincCourse trueCourse(double degrees) {
    return new ArincCourse(degrees, CourseReference.TRUE);
  }

  /**
   * Reads a numeric course field, preserving an explicit {@code T} suffix. Unmarked courses initially use magnetic north.
   * Missing, blank, or invalid fields return an empty result, as in {@link ArincRecord#optionalField(String)}.
   */
  public static Optional<ArincCourse> parse(ArincRecord record, String fieldName) {
    return record.<Double>optionalField(fieldName)
        .map(degrees -> new ArincCourse(degrees, record.rawFieldEndsWith(fieldName, 'T') ? CourseReference.TRUE : CourseReference.MAGNETIC));
  }

  public boolean isTrue() {
    return reference == CourseReference.TRUE;
  }

  public boolean isMagnetic() {
    return reference == CourseReference.MAGNETIC;
  }

  /** The published degrees when this course is magnetic. */
  public Optional<Double> magneticDegrees() {
    return isMagnetic() ? Optional.of(degrees) : Optional.empty();
  }

  /** The published degrees when this course is true. */
  public Optional<Double> trueDegrees() {
    return isTrue() ? Optional.of(degrees) : Optional.empty();
  }

  /**
   * Applies a parent declaration to an unmarked ARINC course. An explicit true course always keeps its reference; a magnetic
   * course represents an unmarked field and inherits the supplied default. This ARINC rule changes the reference without
   * converting the published degrees. Returns this instance when its reference is unchanged.
   */
  public ArincCourse withDefaultReference(CourseReference defaultReference) {
    requireNonNull(defaultReference, "Default course reference cannot be null.");
    return isTrue() || reference == defaultReference ? this : new ArincCourse(degrees, defaultReference);
  }

  /**
   * Converts this course to a normalized true course; the variation applies only when this course is magnetic.
   */
  public Course toTrue(MagneticVariation variation) {
    return isTrue() ? TrueCourses.ofDegrees(degrees) : TrueCourses.fromMagnetic(degrees, variation);
  }

  /**
   * Converts this course to a normalized true course, resolving the variation only when this course is magnetic. Use this when
   * resolving the variation can fail, so a true course never depends on it.
   */
  public Course toTrue(Supplier<MagneticVariation> variation) {
    return isTrue() ? TrueCourses.ofDegrees(degrees) : TrueCourses.fromMagnetic(degrees, variation.get());
  }
}
