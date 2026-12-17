package org.mitre.tdp.boogie.dafif.assemble;

import org.mitre.tdp.boogie.util.UnresolvedCourseException;
import java.util.stream.Stream;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;

import org.mitre.tdp.boogie.CategoryOrType;
import org.mitre.caasd.commons.Course;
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
import org.mitre.tdp.boogie.dafif.FlyOverIndicator;
import org.mitre.tdp.boogie.dafif.model.DafifTerminalParent;
import org.mitre.tdp.boogie.dafif.model.DafifTerminalSegment;
import org.mitre.tdp.boogie.dafif.utils.DafifCourses;
import org.mitre.tdp.boogie.util.StandardizedTransitionName;
import org.mitre.tdp.boogie.util.TrueCourses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.Range;

public interface ProcedureAssemblyStrategy<P, T, L, F> {

  /**
   * Converts the incoming DAFIF representative procedure leg and the sequence of converted transition (plus derived equipage) to
   * the user-defined type.
   *
   * <p>The DAFIF spec provides fine-grained equipage characteristics for each leg of a procedure. This function provides alongside
   * that information an up-leveled required equipage to the basic categories most clients expect. Deriving this from the
   * DAFIF specification for all the legs in a procedure is non-trivial and easy to get wrong.
   *
   * @param parent                     the parent record which identifies information that applies to the whole procedure, but not enough that we don't still need a representative next.
   * @param representative             a 424 procedure leg elected the "representative" of the transition, provided at the top-level
   *                                   to allow client code easy access to procedure/transition metadata
   * @param transitions                the sequence of converted transition that make up the procedure, converted with {@code .convertTransition(...)}
   */
  P convertProcedure(DafifTerminalParent parent, DafifTerminalSegment representative, List<T> transitions);

  /**
   * Converts the incoming DAFIF representative procedure leg and the sequence of converted legs (plus derived transition type) to
   * the user-defined type.
   *
   * @param representative a DAFIF procedure leg elected the "representative" of the transition, provided at the top-level to allow
   *                       client code easy access to procedure/transition metadata
   * @param legs           the sequence of converted procedure legs that make up the transition, converted with {@code .convertLeg(...)}
   */
  T convertTransition(DafifTerminalSegment representative, List<L> legs);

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
   * @param leg               the DAFIF procedure leg to convert
   * @param associatedFix     the converted associated fix referenced by the leg (there may not be one)
   * @param recommendedNavaid the converted recommended navaid record referenced by the leg (there may not be one)
   * @param centerFix         the converted center fix record referenced by the leg (there may not be one)
   * @param speedLimits       the resolved procedure-wide speed restrictions for the leg
   * @param procedureDesignMagneticVariation the parent's procedure design variation (PROC_DSGN_MVAR), when published
   * @param airportMagneticVariation         the airport's variation of record (else its dynamic variation), when the airport
   *                                         record is present
   */
  L convertLeg(DafifTerminalSegment leg, @Nullable F associatedFix, @Nullable F recommendedNavaid, @Nullable F centerFix,
      List<ProcedureSpeedLimits.Limit> speedLimits, @Nullable MagneticVariation procedureDesignMagneticVariation,
      @Nullable MagneticVariation airportMagneticVariation);

  static ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix>  standard() {
    return new Standard();
  }

  final class Standard implements ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix> {

    private static final Logger LOG = LoggerFactory.getLogger(Standard.class);

    Standard(){}

    @Override
    public Procedure convertProcedure(DafifTerminalParent parent, DafifTerminalSegment representative, List<Transition> transitions) {
      ProcedureType procedureType = switch (parent.terminalProcedureType()) {
        case 1 -> ProcedureType.STAR; //yes sid/star are backwards compared to arinc
        case 2 -> ProcedureType.SID;
        case 3 -> ProcedureType.APPROACH;
        default -> throw new IllegalArgumentException("Unknown procedure type: " + parent.terminalProcedureType());
      };

      RequiredNavigationEquipage requiredNavigationEquipage = PbnEquipageEvaluator.INSTANCE.apply(representative);

      LOG.debug("Converting procedure {} at {} with {} transitions", parent.terminalIdentifier(), parent.airportIdentification(), transitions.size());

      return Procedure.builder()
          .procedureIdentifier(parent.terminalIdentifier().split(" ")[0])
          .airportIdentifier(parent.airportIdentification()) //this is the dafif ident not the e.g., icao code
          .procedureType(procedureType)
          .requiredNavigationEquipage(requiredNavigationEquipage)
          .transitions(transitions)
          .build();
    }

    @Override
    public Transition convertTransition(DafifTerminalSegment representative, List<Leg> legs) {
      TransitionType transitionType = TransitionTypeEvaluator.INSTANCE.apply(representative);

      String identifier = TransitionType.MISSED.equals(transitionType)
          ? "MISSED"
          : representative.transitionIdentifier().map(StandardizedTransitionName.INSTANCE).orElse(null);

      Set<CategoryOrType> categoryOrType = Set.of(CategoryOrType.NOT_SPECIFIED);

      LOG.debug("Converting transition {} ({}) with {} legs", identifier, transitionType, legs.size());

      return Transition.builder()
          .transitionIdentifier(identifier)
          .transitionType(transitionType)
          .legs(legs)
          .categoryOrTypes(categoryOrType)
          .build();
    }

    @Override
    public Leg convertLeg(DafifTerminalSegment leg, @Nullable Fix associatedFix, @Nullable Fix recommendedNavaid,
        @Nullable Fix centerFix, List<ProcedureSpeedLimits.Limit> speedLimits,
        @Nullable MagneticVariation procedureDesignMagneticVariation, @Nullable MagneticVariation airportMagneticVariation) {

      PathTerminator pathTerminator = Optional.of(leg)
          .map(DafifTerminalSegment::trackDescriptionCode)
          .filter(PathTerminator.VALID::contains)
          .map(PathTerminator::valueOf)
          .orElseThrow(() -> new IllegalStateException("No valid path terminator for segment " + leg.terminalSequenceNumber() + " in " + leg.terminalIdentifier() + " at " + leg.airportIdentification() + " trackDescCode=" + leg.trackDescriptionCode()));

      LOG.trace("Converting leg seq={} pt={} fix={} at {}", leg.terminalSequenceNumber(), pathTerminator, leg.termSegWaypointIdentifier().orElse("none"), leg.airportIdentification());

      Range<Double> speedConstraint = speedLimits.stream()
          .filter(ProcedureSpeedLimits.Limit::isUnqualified)
          .map(ProcedureSpeedLimits.Limit::knots)
          .min(Double::compareTo)
          .map(SpeedLimitToRange.INSTANCE)
          .orElse(Range.all());
      Double alt1 = leg.altitude1().filter(i -> !i.isEmpty()).map(Standard::parseAltitude).orElse(null);
      Double alt2 = leg.altitude2().filter(i -> !i.isEmpty()).map(Standard::parseAltitude).orElse(null);
      Range<Double> altitudeConstraint = AltitudeConstraintToRange.INSTANCE.apply(leg.altitudeDescription().orElse(""), alt1, alt2);
      TurnDirection turnDirection = leg.terminalSegmentTurnDirection().map(TurnDirector.INSTANCE).orElse(TurnDirection.either());

      Boolean isFlyOverFix = leg.terminalWaypointDescriptionCode2().map(FlyOverIndicator.INSTANCE).orElse(false);
      // MAG_CRS is magnetic unless it ends in T: it uses the design variation, else the navaid's (NAV1_MVAR), else the
      // airport's, else the waypoint's (WPT_MVAR).
      Optional<Course> outboundCourse = leg.terminalMagneticCourse().flatMap(DafifCourses::parse)
          .map(course -> course.isTrue() ? TrueCourses.ofDegrees(course.degrees())
              : course.toTrue(courseVariation(leg, procedureDesignMagneticVariation, airportMagneticVariation)));
      // On RF legs NAV1_BEAR carries the inbound tangential track (it matches the previous leg's course), as ARINC 424 codes
      // it in the theta columns, so it converts like a course. Elsewhere it is a magnetic bearing from the recommended navaid
      // and uses that navaid's slave variation (NAV1_MVAR).
      boolean radiusToFix = pathTerminator == PathTerminator.RF;
      Optional<Course> inboundCourse = leg.nav1Bearing().filter(bearing -> radiusToFix)
          .map(track -> TrueCourses.fromMagnetic(track, courseVariation(leg, procedureDesignMagneticVariation, airportMagneticVariation)));
      Optional<Course> theta = leg.nav1Bearing().filter(bearing -> !radiusToFix)
          .map(bearing -> TrueCourses.fromMagnetic(bearing, navaidVariation(leg)));
      return Leg.builder(pathTerminator, leg.terminalSequenceNumber())
          .associatedFix(associatedFix)
          .recommendedNavaid(recommendedNavaid)
          .centerFix(centerFix)
          .speedConstraint(speedConstraint)
          .altitudeConstraint(altitudeConstraint)
          .inboundCourse(inboundCourse.orElse(null))
          .outboundCourse(outboundCourse.orElse(null))
          .theta(theta.orElse(null))
          .rho(leg.nav1Distance().orElse(null))
          .rnp(leg.requiredNavPerformance().orElse(null))
          .verticalAngle(leg.verticalNavigationVnav().map(angle -> -angle).orElse(null))
          .routeDistance(leg.distance().orElse(null))
          .arcRadius(leg.arcRadius().orElse(null))
          .holdTime(null) //fixme not implemented yet.
          .turnDirection(turnDirection)
          .isPublishedHoldingFix(leg.terminalWaypointDescriptionCode4().filter(code -> "C".equals(code) || "H".equals(code)).isPresent())
          .isFlyOverFix(isFlyOverFix)
          .isIntermediateOrInitialApproachFix(leg.terminalWaypointDescriptionCode4().map(c -> c.equals("A") || c.equals("B") || c.equals("C") || c.equals("D")).orElse(false))
          .build();
    }

    private static MagneticVariation courseVariation(DafifTerminalSegment leg, @Nullable MagneticVariation procedureDesignMagneticVariation,
        @Nullable MagneticVariation airportMagneticVariation) {
      return Stream.of(
              Optional.ofNullable(procedureDesignMagneticVariation),
              leg.navaid1MagneticVariation().map(MagneticVariation::ofDegrees),
              Optional.ofNullable(airportMagneticVariation),
              leg.waypointMagneticVariation().map(MagneticVariation::ofDegrees))
          .flatMap(Optional::stream)
          .findFirst()
          .orElseThrow(() -> new UnresolvedCourseException(String.format(
              "No magnetic variation for the course of %s leg %d at %s: no design, navaid, airport, or waypoint variation.",
              leg.terminalIdentifier(), leg.terminalSequenceNumber(), leg.airportIdentification())));
    }

    private static MagneticVariation navaidVariation(DafifTerminalSegment leg) {
      return leg.navaid1MagneticVariation().map(MagneticVariation::ofDegrees)
          .orElseThrow(() -> new UnresolvedCourseException(String.format(
              "No magnetic variation for the NAV1 bearing of %s leg %d at %s: NAV1_MVAR is not populated.",
              leg.terminalIdentifier(), leg.terminalSequenceNumber(), leg.airportIdentification())));
    }

    private static Double parseAltitude(String alt) {
      if (alt.startsWith("FL")) {
        return Double.valueOf(alt.substring(2)) * 100.0;
      }
      try {
        return Double.valueOf(alt);
      } catch (NumberFormatException e) {
        LOG.warn("Unable to parse altitude value: '{}'", alt);
        return null;
      }
    }
  }
}
