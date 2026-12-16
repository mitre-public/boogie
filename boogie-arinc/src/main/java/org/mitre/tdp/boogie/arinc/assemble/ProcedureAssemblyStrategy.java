package org.mitre.tdp.boogie.arinc.assemble;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;

import org.mitre.tdp.boogie.CategoryOrType;
import org.mitre.tdp.boogie.Course;
import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.Leg;
import org.mitre.tdp.boogie.Msa;
import org.mitre.tdp.boogie.PathTerminator;
import org.mitre.tdp.boogie.Procedure;
import org.mitre.tdp.boogie.ProcedureType;
import org.mitre.tdp.boogie.RequiredNavigationEquipage;
import org.mitre.tdp.boogie.Taa;
import org.mitre.tdp.boogie.Transition;
import org.mitre.tdp.boogie.TransitionType;
import org.mitre.tdp.boogie.TurnDirection;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Range;
import org.mitre.tdp.boogie.util.StandardizedTransitionName;

/**
 * Strategy class for generating used-defined records from 424 procedure information. Used with {@link ProcedureAssembler}.
 */
public interface ProcedureAssemblyStrategy<P, T, L, F> {

  /**
   * Builds standard procedures, transitions, and legs from 424 records, including resolved MSA/TAA references.
   */
  static ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix> standard() {
    return new Standard();
  }

  /**
   * Converts the incoming 424 representative procedure leg and the sequence of converted transition (plus derived equipage) to
   * the user-defined type.
   *
   * <p>The 424 spec provides fine-grained equipage characteristics for each leg of a procedure. This function provides alongside
   * that information an up-leveled required equipage to the basic categories most clients expect. Deriving this from the
   * 424 specification for all the legs in a procedure is non-trivial and easy to get wrong.
   *
   * @param representative             the first leg of a common transition, otherwise a runway transition, otherwise any available
   *                                   transition, supplying the procedure's shared identifier, airport, and subsection metadata
   * @param requiredNavigationEquipage the inferred minimum required navigation equipage for the procedure, this is derived from
   *                                   the various fine-grained transition-level equipage codes provided in the 424
   * @param transitions                the sequence of converted transition that make up the procedure, converted with {@code .convertTransition(...)}
   */
  P convertProcedure(ArincProcedureLeg representative, RequiredNavigationEquipage requiredNavigationEquipage, List<T> transitions);

  /**
   * Converts the incoming 424 representative procedure leg and the sequence of converted legs (plus derived transition type) to
   * the user-defined type.
   *
   * @param representative a 424 procedure leg elected the "representative" of the transition, provided at the top-level to allow
   *                       client code easy access to procedure/transition metadata
   * @param transitionType the inferred transition type, the transition type is useful for sequencing likely transition transit
   *                       order (e.g. {@code RUNWAY->COMMON->ENROUTE} for a SID)
   * @param legs           the sequence of converted procedure legs that make up the transition, converted with {@code .convertLeg(...)}
   * @param msa            the MSA referenced by this transition, or null if absent or ambiguous
   * @param taa            the TAA referenced by this transition, or null if absent or ambiguous
   */
  T convertTransition(ArincProcedureLeg representative, TransitionType transitionType, List<L> legs, @Nullable ArincMsa msa, @Nullable ArincTaa taa);

  /**
   * Converts the provided procedure leg and its (optional) associated fix, (optional) recommended navaid, and (optional) center
   * fix to the new user-defined type.
   *
   * <p>The {@link ProcedureAssembler} takes a {@link FixAssemblyStrategy} with this to convert the associated fix, recommended
   * navaid, and center fixes of type {@code F}.
   *
   * <p>Each of the provided fix types may be null as procedures can use any of the {@link PathTerminator} types, many of which
   * don't terminate in fixes or require knowledge of a navaid to fly.
   *
   * @param leg               the 424 procedure leg to convert
   * @param associatedFix     the converted associated fix referenced by the leg (there may not be one)
   * @param recommendedNavaid the converted recommended navaid record referenced by the leg (there may not be one)
   * @param centerFix         the converted center fix record referenced by the leg (there may not be one)
   */
  L convertLeg(ArincProcedureLeg leg, @Nullable F associatedFix, @Nullable F recommendedNavaid, @Nullable F centerFix);

  final class Standard implements ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix> {

    private Standard() {
    }

    @Override
    public Leg convertLeg(ArincProcedureLeg leg, @Nullable Fix associatedFix, @Nullable Fix recommendedNavaid, @Nullable Fix centerFix) {

      Range<Double> speedConstraint = leg.speedLimitDescription()
          .map(s -> SpeedLimitToRange.INSTANCE.apply(s, leg.speedLimit().map(Integer::doubleValue).orElse(null))).orElse(Range.all());

      Range<Double> altitudeConstraint = leg.altitudeDescription()
          .map(s -> AltitudeLimitToRange.INSTANCE.apply(s, leg.minAltitude1().orElse(null), leg.minAltitude2().orElse(null))).orElse(Range.all());

      Course outboundCourse = leg.outboundCourse().orElse(null);
      // An AF boundary course is a radial of the recommended navaid.
      if (outboundCourse != null && leg.pathTerm() == PathTerminator.AF) {
        outboundCourse = outboundCourse.withMagneticVariationFrom(recommendedNavaid);
      }

      return Leg.builder(leg.pathTerm(), leg.sequenceNumber())
          .associatedFix(associatedFix)
          .recommendedNavaid(recommendedNavaid)
          .centerFix(centerFix)
          .speedConstraint(speedConstraint)
          .altitudeConstraint(altitudeConstraint)
          .outboundCourse(outboundCourse)
          .theta(leg.theta().map(Course::magnetic).orElse(null))
          .rho(leg.rho().orElse(null))
          .rnp(leg.rnp().orElse(null))
          .verticalAngle(leg.verticalAngle().orElse(null))
          .routeDistance(leg.routeDistance().orElse(null))
          .arcRadius(leg.arcRadius().orElse(null))
          .holdTime(leg.holdTime().orElse(null))
          .turnDirection(leg.turnDirection().map(this::toTurnDirection).orElseGet(TurnDirection::either))
          .isPublishedHoldingFix(IsPublishedHoldingFix.INSTANCE.test(leg))
          .isFlyOverFix(IsFlyOverFix.INSTANCE.test(leg))
          .isIntermediateOrInitialApproachFix(IsIntermediateOrInitialApproachFix.INSTANCE.test(leg))
          .build();
    }

    private static final Set<CategoryOrType> DEFAULT = ImmutableSet.of(CategoryOrType.NOT_SPECIFIED);

    @Override
    public Transition convertTransition(ArincProcedureLeg representative, TransitionType transitionType, List<Leg> legs, @Nullable ArincMsa msa, @Nullable ArincTaa taa) {

      String identifier = TransitionType.MISSED.equals(transitionType)
          ? "MISSED"
          : StandardizedTransitionName.INSTANCE.apply(representative.transitionIdentifier().orElse(null));

      Set<CategoryOrType> categoryOrType = representative.categoryOrType().map(CategoryOrTypeClassifier.INSTANCE).orElse(DEFAULT);

      return Transition.builder()
          .transitionIdentifier(identifier)
          .transitionType(transitionType)
          .legs(legs)
          .categoryOrTypes(categoryOrType)
          .msa(Optional.ofNullable(msa).map(this::convertMsa).orElse(null))
          .taa(Optional.ofNullable(taa).map(this::convertTaa).orElse(null))
          .build();
    }

    @Override
    public Procedure convertProcedure(ArincProcedureLeg representative, RequiredNavigationEquipage requiredNavigationEquipage, List<Transition> transitions) {
      return Procedure.builder()
          .procedureIdentifier(representative.sidStarIdentifier()) // or approach...
          .airportIdentifier(representative.airportIdentifier())
          .procedureType(toProcedureType(representative.subSectionCode().orElseThrow()))
          .requiredNavigationEquipage(requiredNavigationEquipage)
          .transitions(transitions)
          .build();
    }

    private Msa.Record<ArincMsa> convertMsa(ArincMsa msa) {
      boolean trueBearings = msa.magneticTrueIndicator() == MagneticTrueIndicator.T;
      CourseReference reference = trueBearings ? CourseReference.TRUE : CourseReference.MAGNETIC;
      return Msa.record(msa, Msa.builder()
          .centerFixIdentifier(msa.centerFixIdentifier())
          .trueBearings(trueBearings)
          .sectors(msa.sectors().stream().map(sector -> new Msa.StandardSector(
              Course.of(sector.sectorBearingBegin(), reference), Course.of(sector.sectorBearingEnd(), reference),
              sector.sectorAltitude(), sector.sectorRadius())).toList())
          .build());
    }

    private Taa.Record<ArincTaa> convertTaa(ArincTaa taa) {
      boolean trueBearings = taa.magneticTrueIndicator().filter(MagneticTrueIndicator.T::equals).isPresent();
      CourseReference reference = trueBearings ? CourseReference.TRUE : CourseReference.MAGNETIC;
      return Taa.record(taa, Taa.builder()
          .taaIafWaypointIdentifier(taa.taaIafWaypointIdentifier())
          .taaSectorIdentifier(taa.taaSectorIdentifier())
          .sectorBearingWaypointIdentifier(taa.sectorBearingWaypointIdentifier().orElse(null))
          .trueBearings(trueBearings)
          .sectors(taa.sectors().stream().map(sector -> new Taa.StandardSector(
              Course.of(sector.sectorBearingBegin(), reference), Course.of(sector.sectorBearingEnd(), reference),
              sector.sectorAltitude(), sector.sectorRadiusStart(), sector.sectorRadiusEnd(), sector.procedureTurn())).toList())
          .build());
    }

    private TurnDirection toTurnDirection(org.mitre.tdp.boogie.arinc.v18.field.TurnDirection turnDirection) {
      return switch (turnDirection) {
        case L -> TurnDirection.left();
        case R -> TurnDirection.right();
        default -> TurnDirection.either();
      };
    }

    private ProcedureType toProcedureType(String subSectionCode) {
      if ("F".equals(subSectionCode)) {
        return ProcedureType.APPROACH;
      } else if ("E".equals(subSectionCode)) {
        return ProcedureType.STAR;
      } else if ("D".equals(subSectionCode)) {
        return ProcedureType.SID;
      } else {
        throw new IllegalArgumentException("Unable to classify subSectionCode as a ProcedureType: ".concat(subSectionCode));
      }
    }
  }
}
