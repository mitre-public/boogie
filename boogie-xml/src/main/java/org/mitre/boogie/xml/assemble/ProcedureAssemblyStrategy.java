package org.mitre.boogie.xml.assemble;

import org.mitre.tdp.boogie.util.UnresolvedCourseException;
import java.util.stream.Stream;
import java.util.Optional;
import java.time.Duration;
import java.util.List;

import com.google.common.collect.Range;
import javax.annotation.Nullable;

import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.Leg;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.PathTerminator;
import org.mitre.tdp.boogie.Procedure;
import org.mitre.tdp.boogie.ProcedureType;
import org.mitre.tdp.boogie.RequiredNavigationEquipage;
import org.mitre.tdp.boogie.Transition;
import org.mitre.tdp.boogie.TransitionType;
import org.mitre.tdp.boogie.TurnDirection;
import org.mitre.boogie.xml.model.ArincProcedure;
import org.mitre.boogie.xml.model.ArincProcedureLeg;
import org.mitre.boogie.xml.model.ArincTransition;
import org.mitre.boogie.xml.model.fields.ArincPortInfo;
import org.mitre.tdp.boogie.arinc.model.ArincCourse;
import org.mitre.tdp.boogie.util.TrueCourses;

/**
 * Strategy class for converting XML model procedure records into client-defined procedure data models.
 *
 * <p>This class can be used with {@link ProcedureAssemblyStrategy#standard()} to generate lightweight Boogie-defined
 * {@link Procedure} implementations.
 */
public interface ProcedureAssemblyStrategy<P, T, L, F> {

  static ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix> standard() {
    return new Standard();
  }

  /**
   * Converts an {@link ArincProcedure} and its sequence of already-converted transitions into a user-defined procedure.
   *
   * @param procedure         the XML procedure record
   * @param airportIdentifier the identifier of the parent airport/heliport
   * @param transitions       the converted transitions, produced by {@link #convertTransition}
   */
  P convertProcedure(ArincProcedure procedure, String airportIdentifier, List<T> transitions);

  /**
   * Converts an {@link ArincTransition} and its sequence of already-converted legs into a user-defined transition.
   *
   * @param procedure  the parent procedure, provided for access to procedure-level metadata
   * @param transition the XML transition record
   * @param legs       the converted legs, produced by {@link #convertLeg}
   */
  T convertTransition(ArincProcedure procedure, ArincTransition transition, List<L> legs);

  /**
   * Converts an {@link ArincProcedureLeg} and its resolved fixes into a user-defined leg.
   *
   * @param leg              the XML procedure leg record
   * @param associatedFix    the pre-assembled fix referenced by the leg's fixRef, may be null
   * @param recommendedNavaid the pre-assembled recommended navaid referenced by the leg's recNavaidRef, may be null
   * @param centerFix        the pre-assembled center fix referenced by the leg's centerFixRef, may be null
   * @param portInfo         the parent port, for its default course reference
   * @param procedureDesignMagneticVariation the leg's procedure design variation, else the procedure's, when published
   * @param airportMagneticVariation         the port's published variation, else modeled at its location and cycle date
   */
  L convertLeg(ArincProcedureLeg leg, @Nullable F associatedFix, @Nullable F recommendedNavaid, @Nullable F centerFix,
      ArincPortInfo portInfo, @Nullable MagneticVariation procedureDesignMagneticVariation,
      @Nullable MagneticVariation airportMagneticVariation);

  final class Standard implements ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix> {

    private Standard() {
    }

    @Override
    public Procedure convertProcedure(ArincProcedure procedure, String airportIdentifier, List<Transition> transitions) {
      return Procedure.builder()
          .procedureIdentifier(procedure.identifier())
          .airportIdentifier(airportIdentifier)
          .procedureType(toProcedureType(procedure.procedureType()))
          .requiredNavigationEquipage(toRequiredNavigationEquipage(procedure))
          .transitions(transitions)
          .build();
    }

    @Override
    public Transition convertTransition(ArincProcedure procedure, ArincTransition transition, List<Leg> legs) {
      return Transition.builder()
          .transitionIdentifier(transition.identifier().orElse(null))
          .transitionType(toTransitionType(transition.transitionType()))
          .legs(legs)
          .levelsOfService(FinalApproachLevelsOfService.of(transition).orElse(null))
          .build();
    }

    @Override
    public Leg convertLeg(ArincProcedureLeg leg, @Nullable Fix associatedFix, @Nullable Fix recommendedNavaid, @Nullable Fix centerFix,
        ArincPortInfo portInfo, @Nullable MagneticVariation procedureDesignMagneticVariation,
        @Nullable MagneticVariation airportMagneticVariation) {
      CourseReference reference = leg.courseIsTrue()
          .map(CourseReferences::fromTrueFlag)
          .orElseGet(() -> CourseReferences.forPort(portInfo));
      PathTerminator terminator = toPathTerminator(leg.pathAndTermination());

      return Leg.builder(terminator, (int) leg.sequenceNumber())
          .associatedFix(associatedFix)
          .recommendedNavaid(recommendedNavaid)
          .centerFix(centerFix)
          .outboundCourse(leg.courseValue().map(value -> ArincCourse.of(value, reference))
              .map(course -> course.isTrue() ? TrueCourses.ofDegrees(course.degrees())
                  : course.toTrue(courseVariation(leg, procedureDesignMagneticVariation, recommendedNavaid, airportMagneticVariation, associatedFix)))
              .orElse(null))
          // On RF legs theta carries the inbound tangential track, which converts like a course; elsewhere it is a radial of the
          // recommended navaid and uses the navaid's variation.
          .inboundCourse(leg.theta().filter(value -> terminator == PathTerminator.RF)
              .map(track -> TrueCourses.fromMagnetic(track, courseVariation(leg, procedureDesignMagneticVariation, recommendedNavaid, airportMagneticVariation, associatedFix)))
              .orElse(null))
          .theta(leg.theta().filter(value -> terminator != PathTerminator.RF)
              .map(radial -> TrueCourses.fromMagnetic(radial, navaidVariation(leg, recommendedNavaid)))
              .orElse(null))
          .rho(leg.rho().orElse(null))
          .rnp(leg.rnp().orElse(null))
          // Path-termination distance, not the separate flight-planning legDistance.
          .routeDistance(leg.distance().orElse(null))
          .arcRadius(leg.arcRadius().orElse(null))
          .holdTime(leg.holdTime().map(Duration::parse).orElse(null))
          .speedConstraint(constraint(leg.speedLimitAt().orElse(null),
              leg.speedLimitAtOrAbove().orElse(null), leg.speedLimitAtOrBelow().orElse(null)))
          .altitudeConstraint(constraint(leg.altitudeConstraintAt().orElse(null),
              leg.altitudeConstraintAtOrAbove().orElse(null), leg.altitudeConstraintAtOrBelow().orElse(null)))
          .verticalAngle(leg.verticalAngle().map(angle -> -Math.abs(angle)).orElse(null))
          .turnDirection(leg.turnDirection().map(Standard::toTurnDirection).orElseGet(TurnDirection::either))
          .isFlyOverFix(leg.isFlyOver().orElse(false))
          .isPublishedHoldingFix(leg.isHolding().orElse(false))
          .isIntermediateOrInitialApproachFix(leg.isInitialApproachFix().orElse(false) || leg.isIntermediateApproachFix().orElse(false))
          .build();
    }

    private static Range<Double> constraint(Number at, Number above, Number below) {
      if (at != null) {
        return Range.singleton(at.doubleValue());
      }
      if (above != null && below != null) {
        return Range.closed(above.doubleValue(), below.doubleValue());
      }
      if (above != null) {
        return Range.atLeast(above.doubleValue());
      }
      return below == null ? Range.all() : Range.atMost(below.doubleValue());
    }

    private static ProcedureType toProcedureType(String procedureType) {
      return switch (procedureType) {
        case "Sid" -> ProcedureType.SID;
        case "Star" -> ProcedureType.STAR;
        case "Approach" -> ProcedureType.APPROACH;
        default -> throw new IllegalArgumentException("Unknown procedure type: " + procedureType);
      };
    }

    private static TransitionType toTransitionType(String transitionType) {
      return switch (transitionType) {
        case "SidRunwayTransition", "StarRunwayTransition" -> TransitionType.RUNWAY;
        case "SidCommonRoute", "StarCommonRoute" -> TransitionType.COMMON;
        case "SidEnrouteTransition", "StarEnrouteTransition" -> TransitionType.ENROUTE;
        case "ApproachTransition" -> TransitionType.APPROACH;
        case "FinalApproach" -> TransitionType.COMMON;
        case "MissedApproach" -> TransitionType.MISSED;
        default -> TransitionType.COMMON;
      };
    }

    private static RequiredNavigationEquipage toRequiredNavigationEquipage(ArincProcedure procedure) {
      if (procedure.isRnav().orElse(false)) {
        return RequiredNavigationEquipage.RNAV;
      }
      return RequiredNavigationEquipage.CONV;
    }

    private static PathTerminator toPathTerminator(String pathAndTermination) {
      try {
        return PathTerminator.valueOf(pathAndTermination);
      } catch (IllegalArgumentException e) {
        return PathTerminator.TF;
      }
    }

    /** The design variation, else the recommended navaid's, else the airport's, else the associated fix's. */
    private static MagneticVariation courseVariation(ArincProcedureLeg leg, @Nullable MagneticVariation procedureDesignMagneticVariation,
        @Nullable Fix recommendedNavaid, @Nullable MagneticVariation airportMagneticVariation, @Nullable Fix associatedFix) {
      return Stream.of(
              Optional.ofNullable(procedureDesignMagneticVariation),
              Optional.ofNullable(recommendedNavaid).flatMap(Fix::magneticVariation),
              Optional.ofNullable(airportMagneticVariation),
              Optional.ofNullable(associatedFix).flatMap(Fix::magneticVariation))
          .flatMap(Optional::stream)
          .findFirst()
          .orElseThrow(() -> new UnresolvedCourseException(String.format(
              "No magnetic variation for the course of leg %d: no design variation, navaid, airport, or fix.", leg.sequenceNumber())));
    }

    private static MagneticVariation navaidVariation(ArincProcedureLeg leg, @Nullable Fix recommendedNavaid) {
      return Optional.ofNullable(recommendedNavaid).flatMap(Fix::magneticVariation)
          .orElseThrow(() -> new UnresolvedCourseException(String.format(
              "No magnetic variation for the theta of leg %d: its recommended navaid did not resolve.", leg.sequenceNumber())));
    }

    private static TurnDirection toTurnDirection(String turnDirection) {
      return switch (turnDirection) {
        case "LEFT" -> TurnDirection.left();
        case "RIGHT" -> TurnDirection.right();
        default -> TurnDirection.either();
      };
    }
  }
}
