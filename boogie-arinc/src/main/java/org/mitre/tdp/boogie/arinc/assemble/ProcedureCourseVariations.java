package org.mitre.tdp.boogie.arinc.assemble;

import java.util.Optional;
import javax.annotation.Nullable;

import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.util.UnresolvedCourseException;

/**
 * The magnetic variation used to convert each kind of magnetic course on a procedure to true.
 */
final class ProcedureCourseVariations {

  private ProcedureCourseVariations() {
    throw new IllegalStateException("Unable to instantiate static utility class.");
  }

  /**
   * The variation for a leg's magnetic course: the procedure design variation when published (the course was coded with it), else
   * the recommended navaid's, else the airport's. A resolved recommended navaid must carry its own variation: one without is bad
   * data, so this throws rather than falling back to the airport's. Callers pass the associated fix's variation as the airport's
   * when the airport record is missing.
   */
  static MagneticVariation path(ArincProcedureLeg leg, @Nullable MagneticVariation procedureDesign, @Nullable Fix recommendedNavaid, @Nullable MagneticVariation airport) {
    if (procedureDesign != null) {
      return procedureDesign;
    }
    if (recommendedNavaid != null) {
      return recommendedNavaid.magneticVariation().orElseThrow(() -> new IllegalStateException("Unable to resolve magnetic variation for recommended navaid"));
    }
    if (airport != null) {
      return airport;
    }
    throw new UnresolvedCourseException(String.format(
        "No magnetic variation for the course of %s %s leg %d at %s/%s: no design variation, navaid, fix, or airport.",
        leg.sidStarApproachIdentifier(), leg.transitionIdentifier().orElse(""), leg.sequenceNumber(), leg.airportHeliportIdentifier(), leg.airportIcaoRegion()));
  }

  /**
   * The variation for a leg's theta, a radial from the recommended navaid: always the navaid's own.
   */
  static MagneticVariation theta(ArincProcedureLeg leg, @Nullable Fix recommendedNavaid) {
    Optional<MagneticVariation> navaid = recommendedNavaid == null ? Optional.empty() : recommendedNavaid.magneticVariation();
    if (navaid.isPresent()) {
      return navaid.get();
    }
    throw new UnresolvedCourseException(String.format(
        "No magnetic variation for the theta of %s %s leg %d at %s/%s: recommended navaid %s (%s%s) did not resolve.",
        leg.sidStarApproachIdentifier(), leg.transitionIdentifier().orElse(""), leg.sequenceNumber(), leg.airportHeliportIdentifier(), leg.airportIcaoRegion(),
        leg.recommendedNavaidIdentifier().orElse(""), leg.recommendedNavaidSectionCode().map(Object::toString).orElse(""),
        leg.recommendedNavaidSubSectionCode().orElse("")));
  }

  /**
   * The variation for magnetic MSA/TAA bearings: the procedure design variation, else the airport's.
   */
  static MagneticVariation altitudes(ArincProcedureLeg representative, @Nullable MagneticVariation procedureDesign, @Nullable MagneticVariation airport) {
    if (procedureDesign != null) {
      return procedureDesign;
    }
    if (airport != null) {
      return airport;
    }
    throw new UnresolvedCourseException(String.format(
        "No magnetic variation for the MSA/TAA of %s at %s/%s: no design variation or airport.",
        representative.sidStarApproachIdentifier(), representative.airportHeliportIdentifier(), representative.airportIcaoRegion()));
  }
}
