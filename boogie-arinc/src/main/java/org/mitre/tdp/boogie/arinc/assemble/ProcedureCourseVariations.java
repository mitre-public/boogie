package org.mitre.tdp.boogie.arinc.assemble;

import javax.annotation.Nullable;

import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.util.UnresolvedCourseException;

import static java.util.Objects.nonNull;

/**
 * The magnetic variation used to convert each kind of magnetic course on a procedure to true.
 */
final class ProcedureCourseVariations {

  private ProcedureCourseVariations() {
    throw new IllegalStateException("Unable to instantiate static utility class.");
  }

  /**
   * The variation for a leg's magnetic course: the procedure design variation when published (the course was coded with it), else
   * the recommended navaid's, else the airport's.
   */
  static MagneticVariation path(ArincProcedureLeg leg, @Nullable MagneticVariation procedureDesign, @Nullable MagneticVariation recommendedNavaid, @Nullable MagneticVariation airport) {
    if (nonNull(procedureDesign)) {
      return procedureDesign;
    }
    if (nonNull(recommendedNavaid)) {
      return recommendedNavaid;
    }
    if (nonNull(airport)) {
      return airport;
    }
    throw new UnresolvedCourseException(String.format(
        "No magnetic variation for the course of %s: no design variation, navaid, fix, or airport.", describe(leg)));
  }

  /**
   * The variation for a leg's theta, a radial from the recommended navaid: always the navaid's own.
   */
  static MagneticVariation theta(ArincProcedureLeg leg, @Nullable MagneticVariation recommendedNavaid) {
    if (nonNull(recommendedNavaid)) {
      return recommendedNavaid;
    }
    throw new UnresolvedCourseException(String.format(
        "No magnetic variation for the theta of %s: recommended navaid %s did not resolve.", describe(leg), describeNavaid(leg)));
  }

  /**
   * The variation for magnetic MSA/TAA bearings: the procedure design variation, else the airport's.
   */
  static MagneticVariation altitudes(ArincProcedureLeg representative, @Nullable MagneticVariation procedureDesign, @Nullable MagneticVariation airport) {
    if (nonNull(procedureDesign)) {
      return procedureDesign;
    }
    if (nonNull(airport)) {
      return airport;
    }
    throw new UnresolvedCourseException(String.format(
        "No magnetic variation for the MSA/TAA of %s at %s/%s: no design variation or airport.",
        representative.sidStarApproachIdentifier(), representative.airportHeliportIdentifier(), representative.airportIcaoRegion()));
  }

  /**
   * E.g. {@code "RNV22 KMHT leg 30 at KBOS/K6"}.
   */
  private static String describe(ArincProcedureLeg leg) {
    return String.format("%s %s leg %d at %s/%s",
        leg.sidStarApproachIdentifier(), leg.transitionIdentifier().orElse(""), leg.sequenceNumber(), leg.airportHeliportIdentifier(), leg.airportIcaoRegion());
  }

  /**
   * E.g. {@code "BOS (DB)"}: identifier, then section and subsection code.
   */
  private static String describeNavaid(ArincProcedureLeg leg) {
    return String.format("%s (%s%s)",
        leg.recommendedNavaidIdentifier().orElse(""),
        leg.recommendedNavaidSectionCode().map(Object::toString).orElse(""),
        leg.recommendedNavaidSubSectionCode().orElse(""));
  }
}
