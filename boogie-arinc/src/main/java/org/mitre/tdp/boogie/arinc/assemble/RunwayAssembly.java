package org.mitre.tdp.boogie.arinc.assemble;

import static java.util.Objects.nonNull;
import static java.util.Optional.ofNullable;

import java.util.Collection;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;

import org.mitre.caasd.commons.Course;
import org.mitre.caasd.commons.Distance;
import org.mitre.caasd.commons.LatLong;
import org.mitre.tdp.boogie.*;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.tdp.boogie.arinc.model.ArincRunway;
import org.mitre.tdp.boogie.util.TrueCourses;

/**
 * Shared runway assembly operations used by both airports and heliports.
 */
final class RunwayAssembly {

  private RunwayAssembly() {
    throw new IllegalStateException("Cannot instantiate utility class.");
  }

  /**
   * Returns each runway end as the origin of a pair, including solitary runway ends.
   */
  static Stream<RunwayPair> directedPairs(Collection<ArincRunway> runways) {
    return runways.isEmpty() ? Stream.empty() : ReciprocalRunwayPairer.INSTANCE.apply(runways).stream()
        .flatMap(pair -> pair.otherEnd() == null
            ? Stream.of(pair)
            : Stream.of(pair, new RunwayPair(pair.otherEnd(), pair.thisRunway())));
  }

  static Runway.Standard standardRunway(ArincRunway origin, ArincRunway reciprocal, @Nullable MagneticVariation magneticVariation, @Nullable MagneticTrueIndicator airportReference) {
    CourseReference defaultReference = ofNullable(airportReference)
        .flatMap(MagneticTrueIndicator::courseReference)
        .orElse(CourseReference.MAGNETIC);

    // A published bearing uses the airport's variation, else the approximate model at the runway end.
    Optional<Course> course = origin.runwayBearing()
        .map(bearing -> bearing.withDefaultReference(defaultReference).toTrue(() -> nonNull(magneticVariation) ? magneticVariation
            : MagneticVariation.ofDegrees(Declinations.declination(origin.latitude(), origin.longitude(), AiracCycle.startDate(origin.lastUpdateCycle())))))
        .or(() -> ofNullable(reciprocal).map(runway -> courseBetween(origin, runway)));

    Optional<Distance> length = origin.runwayLength()
        .map(value -> value - origin.thresholdDisplacementDistance().orElse(0))
        .map(Distance::ofFeet)
        .or(() -> ofNullable(reciprocal).map(runway -> LatLong.of(runway.latitude(), runway.longitude()).distanceTo(LatLong.of(origin.latitude(), origin.longitude()))));

    return Runway.builder()
        .runwayIdentifier(origin.runwayIdentifier())
        .origin(LatLong.of(origin.latitude(), origin.longitude()))
        .length(length.orElse(null))
        .course(course.orElse(null))
        .originElevation(origin.landingThresholdElevation().map(Distance::ofFeet).orElse(null))
        .build();
  }

  private static Course courseBetween(ArincRunway origin, ArincRunway reciprocal) {
    double degrees = LatLong.of(origin.latitude(), origin.longitude()).courseInDegrees(LatLong.of(reciprocal.latitude(), reciprocal.longitude()));
    return TrueCourses.ofDegrees(degrees);
  }
}
