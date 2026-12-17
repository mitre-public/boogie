package org.mitre.tdp.boogie.arinc.assemble;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.Objects;
import java.util.stream.Stream;
import javax.annotation.Nullable;

import org.mitre.caasd.commons.Course;
import org.mitre.tdp.boogie.CategoryOrType;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.MagneticVariation;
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
import org.mitre.tdp.boogie.arinc.model.ArincCourse;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Range;
import org.mitre.tdp.boogie.util.StandardizedTransitionName;
import org.mitre.tdp.boogie.util.TrueCourses;
import org.mitre.tdp.boogie.util.UnresolvedCourseException;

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
   * @param procedureDesignMagneticVariation the magnetic variation used to design the procedure, when known
   * @param airportMagneticVariation         the owning airport's or heliport's magnetic variation, when its record is present
   */
  T convertTransition(ArincProcedureLeg representative, TransitionType transitionType, List<L> legs, @Nullable ArincMsa msa, @Nullable ArincTaa taa,
      @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation);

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
   * @param procedureDesignMagneticVariation        the magnetic variation used to design the procedure, when known.
   * @param airportMagneticVariation                the owning airport's or heliport's magnetic variation, when its record is present
   */
  L convertLeg(ArincProcedureLeg leg, @Nullable F associatedFix, @Nullable F recommendedNavaid, @Nullable F centerFix,
      @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation);

  final class Standard implements ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix> {

    private Standard() {
    }

    @Override
    public Leg convertLeg(ArincProcedureLeg leg, @Nullable Fix associatedFix, @Nullable Fix recommendedNavaid, @Nullable Fix centerFix, @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation) {

      Range<Double> speedConstraint = leg.speedLimitDescription()
          .map(s -> SpeedLimitToRange.INSTANCE.apply(s, leg.speedLimit().map(Integer::doubleValue).orElse(null)))
          .orElse(Range.all());

      Range<Double> altitudeConstraint = leg.altitudeDescription()
          .map(s -> AltitudeLimitToRange.INSTANCE.apply(s, leg.minAltitude1().orElse(null), leg.minAltitude2().orElse(null)))
          .orElse(Range.all());

      Course outboundCourse = leg.outboundCourse()
          .filter(ArincCourse::isMagnetic)
          .map(course -> course.toTrue(courseVariation(leg, procedureDesignMagneticVariation, recommendedNavaid, associatedFix, airportMagneticVariation)))
          .or(() -> leg.outboundCourse()
              .filter(ArincCourse::isTrue)
              .map(course -> course.toTrue(courseVariation(leg, procedureDesignMagneticVariation, recommendedNavaid, associatedFix, airportMagneticVariation))))
          .orElse(null);

      // On RF legs the theta columns carry the inbound tangential track, a magnetic course rather than a navaid radial.
      boolean radiusToFix = PathTerminator.RF.equals(leg.pathTerm());
      Course inboundCourse = leg.theta()
          .filter(value -> radiusToFix)
          .map(track -> TrueCourses.fromMagnetic(track, courseVariation(leg, procedureDesignMagneticVariation, recommendedNavaid, associatedFix, airportMagneticVariation)))
          .orElse(null);
      // Theta is a radial of the recommended navaid, so it uses the navaid's variation.
      Course theta = leg.theta().filter(value -> !radiusToFix)
          .map(radial -> TrueCourses.fromMagnetic(radial, navaidVariation(leg, recommendedNavaid)))
          .orElse(null);

      return Leg.builder(leg.pathTerm(), leg.sequenceNumber())
          .associatedFix(associatedFix)
          .recommendedNavaid(recommendedNavaid)
          .centerFix(centerFix)
          .speedConstraint(speedConstraint)
          .altitudeConstraint(altitudeConstraint)
          .inboundCourse(inboundCourse)
          .outboundCourse(outboundCourse)
          .theta(theta)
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
    public Transition convertTransition(ArincProcedureLeg representative, TransitionType transitionType, List<Leg> legs, @Nullable ArincMsa msa, @Nullable ArincTaa taa,
        @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation) {

      String identifier = TransitionType.MISSED.equals(transitionType)
          ? "MISSED"
          : StandardizedTransitionName.INSTANCE.apply(representative.transitionIdentifier().orElse(null));

      Set<CategoryOrType> categoryOrType = representative.categoryOrType().map(CategoryOrTypeClassifier.INSTANCE).orElse(DEFAULT);

      return Transition.builder()
          .transitionIdentifier(identifier)
          .transitionType(transitionType)
          .legs(legs)
          .categoryOrTypes(categoryOrType)
          .msa(Optional.ofNullable(msa).map(m -> convertMsa(m, representative, procedureDesignMagneticVariation, airportMagneticVariation)).orElse(null))
          .taa(Optional.ofNullable(taa).map(t -> convertTaa(t, representative, procedureDesignMagneticVariation, airportMagneticVariation)).orElse(null))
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

    /** 
     * Converts MSA bearings to true with the procedure's variation. 
     */
    private Msa.Record<ArincMsa> convertMsa(ArincMsa msa, ArincProcedureLeg representative,
        @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation) {
      boolean trueBearings = msa.magneticTrueIndicator() == MagneticTrueIndicator.T;
      MagneticVariation v = trueBearings ? MagneticVariation.ZERO
          : altitudeVariation(representative, procedureDesignMagneticVariation, airportMagneticVariation);
      return Msa.record(msa, Msa.builder()
          .centerFixIdentifier(msa.centerFixIdentifier())
          .trueBearings(trueBearings)
          .sectors(msa.sectors().stream().map(sector -> new Msa.StandardSector(
              TrueCourses.fromMagnetic(sector.sectorBearingBegin(), v), TrueCourses.fromMagnetic(sector.sectorBearingEnd(), v),
              sector.sectorAltitude(), sector.sectorRadius())).toList())
          .build());
    }

    /** 
     * Converts TAA bearings to true with the procedure's variation. 
     */
    private Taa.Record<ArincTaa> convertTaa(ArincTaa taa, ArincProcedureLeg representative,
        @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation) {
      boolean trueBearings = taa.magneticTrueIndicator().filter(MagneticTrueIndicator.T::equals).isPresent();
      MagneticVariation v = trueBearings ? MagneticVariation.ZERO
          : altitudeVariation(representative, procedureDesignMagneticVariation, airportMagneticVariation);
      return Taa.record(taa, Taa.builder()
          .taaIafWaypointIdentifier(taa.taaIafWaypointIdentifier())
          .taaSectorIdentifier(taa.taaSectorIdentifier())
          .sectorBearingWaypointIdentifier(taa.sectorBearingWaypointIdentifier().orElse(null))
          .trueBearings(trueBearings)
          .sectors(taa.sectors().stream().map(sector -> new Taa.StandardSector(
              TrueCourses.fromMagnetic(sector.sectorBearingBegin(), v), TrueCourses.fromMagnetic(sector.sectorBearingEnd(), v),
              sector.sectorAltitude(), sector.sectorRadiusStart(), sector.sectorRadiusEnd(), sector.procedureTurn())).toList())
          .build());
    }

    /**
     * The variation for a magnetic course: the procedure design variation when published (the course was coded with it), else
     * the recommended navaid's, else the airport's (procedures are coded with the airport's variation of record), else the
     * associated fix's when the airport record is missing.
     */
    private static MagneticVariation courseVariation(ArincProcedureLeg leg, @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable Fix recommendedNavaid, @Nullable Fix associatedFix, @Nullable MagneticVariation airportMagneticVariation) {
      return Stream.of(
              Optional.ofNullable(procedureDesignMagneticVariation),
              Optional.ofNullable(recommendedNavaid).flatMap(Fix::magneticVariation),
              Optional.ofNullable(airportMagneticVariation),
              Optional.ofNullable(associatedFix).flatMap(Fix::magneticVariation))
          .flatMap(Optional::stream)
          .findFirst()
          .orElseThrow(() -> new UnresolvedCourseException(String.format(
              "No magnetic variation for the course of %s %s leg %d at %s/%s: no design variation, navaid, fix, or airport.",
              leg.sidStarIdentifier(), leg.transitionIdentifier().orElse(""), leg.sequenceNumber(), leg.airportIdentifier(), leg.airportIcaoRegion())));
    }

    private static MagneticVariation navaidVariation(ArincProcedureLeg leg, @Nullable Fix recommendedNavaid) {
      return Optional.ofNullable(recommendedNavaid).flatMap(Fix::magneticVariation)
          .orElseThrow(() -> new UnresolvedCourseException(String.format(
              "No magnetic variation for the theta of %s %s leg %d at %s/%s: recommended navaid %s (%s%s) did not resolve.",
              leg.sidStarIdentifier(), leg.transitionIdentifier().orElse(""), leg.sequenceNumber(), leg.airportIdentifier(), leg.airportIcaoRegion(),
              leg.recommendedNavaidIdentifier().orElse(""), leg.recommendedNavaidSectionCode().map(Object::toString).orElse(""),
              leg.recommendedNavaidSubSectionCode().orElse(""))));
    }

    /** 
     * The variation for magnetic MSA/TAA bearings: the procedure design variation, else the airport's. 
     */
    private static MagneticVariation altitudeVariation(ArincProcedureLeg representative,
        @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation) {
      return Stream.of(procedureDesignMagneticVariation, airportMagneticVariation).filter(Objects::nonNull).findFirst()
          .orElseThrow(() -> new UnresolvedCourseException(String.format(
              "No magnetic variation for the MSA/TAA of %s at %s/%s: no design variation or airport.",
              representative.sidStarIdentifier(), representative.airportIdentifier(), representative.airportIcaoRegion())));
    }

    private TurnDirection toTurnDirection(org.mitre.tdp.boogie.arinc.v18.field.TurnDirection turnDirection) {
      return switch (turnDirection) {
        case L -> TurnDirection.left();
        case R -> TurnDirection.right();
        default -> TurnDirection.either();
      };
    }

    private ProcedureType toProcedureType(String subSectionCode) {
      return switch (subSectionCode) {
        case "F" -> ProcedureType.APPROACH;
        case "E" -> ProcedureType.STAR;
        case "D" -> ProcedureType.SID;
        default -> throw new IllegalArgumentException("Unable to classify subSectionCode as a ProcedureType: ".concat(subSectionCode));
      };
    }
  }
}
