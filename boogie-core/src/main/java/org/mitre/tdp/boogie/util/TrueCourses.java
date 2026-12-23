package org.mitre.tdp.boogie.util;

import static java.util.Objects.requireNonNull;

import org.mitre.caasd.commons.Course;
import org.mitre.tdp.boogie.MagneticVariation;

/**
 * Builds the true-north {@link Course} values carried by the Boogie model.
 *
 * <p>Sources publish courses referenced to either magnetic or true north; Boogie converts them once, at assembly, and the core
 * model only carries true courses normalized to {@code [0, 360)}.
 *
 * <p>Assemblers pass the variation the coding was built against. A procedure leg's course uses the procedure design
 * variation, else the recommended navaid's, else the airport's, else the leg's fix's; theta uses the recommended navaid's;
 * MSA and TAA bearings use the design variation, else the airport's; an airway leg uses its fix's. Where a variation is modeled rather than published, it is
 * modeled at the cycle date, not the time an aircraft flew: avionics convert coded magnetic courses with the navigation
 * database's variation, so the cycle is the closer reference.
 */
public final class TrueCourses {

  private TrueCourses() {
    throw new IllegalStateException("Cannot instantiate static utility class.");
  }

  /**
   * A true course normalized to {@code [0, 360)} degrees.
   */
  public static Course ofDegrees(double trueDegrees) {
    double wrapped = trueDegrees % 360.0;
    return Course.ofDegrees(wrapped < 0 ? wrapped + 360.0 : wrapped);
  }

  /**
   * Converts a magnetic course to a normalized true course using the provided variation.
   */
  public static Course fromMagnetic(double magneticDegrees, MagneticVariation variation) {
    requireNonNull(variation, "Magnetic variation cannot be null.");
    return ofDegrees(variation.magneticToTrue(magneticDegrees));
  }
}
