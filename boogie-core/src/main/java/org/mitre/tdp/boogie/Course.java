package org.mitre.tdp.boogie;

import static java.util.Objects.requireNonNull;

import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;

/**
 * A course in degrees together with the north reference used to express it.
 *
 * <p>Published values are preserved. A magnetic variation, when available, resolves an unpublished reference.
 */
public final class Course implements Serializable {

  private final double degrees;

  private final CourseReference reference;
  private final MagneticVariation magneticVariation;
  private final Double publishedMagneticDegrees;

  private Course(double degrees, CourseReference reference, @Nullable MagneticVariation magneticVariation,
      @Nullable Double publishedMagneticDegrees) {
    this.degrees = degrees;
    this.reference = requireNonNull(reference, "Course reference cannot be null.");
    this.magneticVariation = magneticVariation;
    this.publishedMagneticDegrees = publishedMagneticDegrees;
  }

  /**
   * Attaches a known north reference to published degrees without converting the value.
   */
  public static Course of(double degrees, CourseReference reference) {
    return new Course(degrees, reference, null, null);
  }

  /** Preserves both published values, using true north as the primary reference. */
  public static Course ofTrueAndMagnetic(double trueDegrees, double magneticDegrees) {
    return new Course(trueDegrees, CourseReference.TRUE, null, magneticDegrees);
  }

  public static Course magnetic(double degrees) {
    return of(degrees, CourseReference.MAGNETIC);
  }

  public static Course trueCourse(double degrees) {
    return of(degrees, CourseReference.TRUE);
  }

  /** Returns the published degrees in {@link #reference()}. */
  public double degrees() {
    return degrees;
  }

  public CourseReference reference() {
    return reference;
  }

  public Course withMagneticVariation(MagneticVariation variation) {
    requireNonNull(variation);
    return variation.equals(magneticVariation) ? this : new Course(degrees, reference, variation, publishedMagneticDegrees);
  }

  /** Uses the variation of the fix that defines the course's north reference, when available. */
  public Course withMagneticVariationFrom(@Nullable Fix referenceFix) {
    return Optional.ofNullable(referenceFix).flatMap(Fix::magneticVariation)
        .map(this::withMagneticVariation).orElse(this);
  }

  public Optional<MagneticVariation> magneticVariation() {
    return Optional.ofNullable(magneticVariation);
  }

  public Optional<Double> trueDegrees() {
    return reference == CourseReference.TRUE
        ? Optional.of(degrees)
        : magneticVariation().map(variation -> normalize(variation.magneticToTrue(degrees)));
  }

  public Optional<Double> magneticDegrees() {
    return reference == CourseReference.MAGNETIC
        ? Optional.of(degrees)
        : Optional.ofNullable(publishedMagneticDegrees)
            .or(() -> magneticVariation().map(variation -> normalize(variation.trueToMagnetic(degrees))));
  }

  /**
   * Resolves this course to true degrees.
   * <p>
   * The fallback supplier is evaluated only when the true course cannot be resolved from the stored data.
   */
  public double trueDegrees(Supplier<MagneticVariation> magneticVariationSupplier) {
    requireNonNull(magneticVariationSupplier, "Magnetic variation supplier cannot be null.");

    return trueDegrees().orElseGet(() -> normalize(requireNonNull(magneticVariationSupplier.get(),
        "Magnetic variation supplier cannot return null.").magneticToTrue(degrees)));
  }

  private static double normalize(double degrees) {
    double wrapped = degrees % 360.0;
    return wrapped < 0 ? wrapped + 360.0 : wrapped;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    Course that = (Course) o;
    return Double.compare(degrees, that.degrees) == 0 && reference == that.reference
        && Objects.equals(magneticVariation, that.magneticVariation)
        && Objects.equals(publishedMagneticDegrees, that.publishedMagneticDegrees);
  }

  @Override
  public int hashCode() {
    return Objects.hash(degrees, reference, magneticVariation, publishedMagneticDegrees);
  }

  @Override
  public String toString() {
    return "Course{" +
        "degrees=" + degrees +
        ", reference=" + reference +
        ", magneticVariation=" + magneticVariation +
        ", publishedMagneticDegrees=" + publishedMagneticDegrees +
        '}';
  }
}
