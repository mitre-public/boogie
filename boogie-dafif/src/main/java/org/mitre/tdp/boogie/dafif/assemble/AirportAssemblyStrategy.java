package org.mitre.tdp.boogie.dafif.assemble;

import static java.util.Optional.ofNullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;

import org.mitre.caasd.commons.Distance;
import org.mitre.caasd.commons.LatLong;
import org.mitre.caasd.commons.Pair;
import org.mitre.tdp.boogie.Airport;
import org.mitre.tdp.boogie.Course;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Runway;
import org.mitre.tdp.boogie.dafif.model.DafifAddRunway;
import org.mitre.tdp.boogie.dafif.model.DafifAirport;
import org.mitre.tdp.boogie.dafif.model.DafifIls;
import org.mitre.tdp.boogie.dafif.model.DafifRunway;
import org.mitre.tdp.boogie.dafif.utils.DafifMagVars;
import org.mitre.tdp.boogie.dafif.utils.extractors.AirportReferencePointExtractor;
import org.mitre.tdp.boogie.dafif.utils.extractors.LandingCoordExtractor;

public interface AirportAssemblyStrategy<A, R> {
  A convertAirport(DafifAirport airport, List<R> convertedRunways);
  List<R> convertRunway(DafifRunway runway, DafifAddRunway addRunway, Collection<DafifIls> ils);

  /** Converts the runway with its owning airport available as magnetic variation context. */
  default List<R> convertRunway(DafifAirport airport, DafifRunway runway, DafifAddRunway addRunway, Collection<DafifIls> ils) {
    return convertRunway(runway, addRunway, ils);
  }

  static AirportAssemblyStrategy<Airport, Runway>  standard() {
    return new Standard();
  }

  final class Standard implements AirportAssemblyStrategy<Airport, Runway> {

    @Override
    public Airport convertAirport(DafifAirport airport, List<Runway> convertedRunways) {
      LatLong location = AirportReferencePointExtractor.INSTANCE.apply(airport).orElseThrow(() -> new IllegalArgumentException("This airport has no location: ".concat(airport.toString())));

      return Airport.builder()
          .airportIdentifier(airport.airportIdentification())
          .runways(convertedRunways)
          .magneticVariation(magneticVariation(airport).orElse(null))
          .latLong(location)
          .build();
    }

    @Override
    public List<Runway> convertRunway(DafifRunway runway, DafifAddRunway addRunway, Collection<DafifIls> ils) {
      return convertRunway(null, runway, addRunway, ils);
    }

    @Override
    public List<Runway> convertRunway(@Nullable DafifAirport airport, DafifRunway runway, DafifAddRunway addRunway, Collection<DafifIls> ils) {
      Pair<LatLong, LatLong> landingThresholds = LandingCoordExtractor.INSTANCE.apply(Pair.of(runway, addRunway));
      Supplier<Optional<MagneticVariation>> variation = () -> ofNullable(airport).flatMap(this::magneticVariation);

      Runway le = Runway.builder()
          .runwayIdentifier(runway.lowEndIdentifier())
          .course(runwayCourse(runway.lowEndIdentifier(), runway.trueHeadingLowEnd(), runway.lowEndMagneticHeading(),
              landingThresholds.first(), landingThresholds.second(), variation))
          .length(landingThresholds.first().distanceTo(landingThresholds.second()))
          .origin(landingThresholds.first())
          .originElevation(runway.lowEndElevation().map(Double::parseDouble).map(Distance::ofFeet).orElse(null))
          .build();

      Runway he = Runway.builder()
          .runwayIdentifier(runway.highEndIdentifier())
          .course(runwayCourse(runway.highEndIdentifier(), runway.trueHeadingHighEnd(), runway.highEndMagneticHeading(),
              landingThresholds.second(), landingThresholds.first(), variation))
          .length(landingThresholds.second().distanceTo(landingThresholds.first()))
          .origin(landingThresholds.second())
          .originElevation(runway.highEndElevation().map(Double::parseDouble).map(Distance::ofFeet).orElse(null))
          .build();

      return List.of(le, he);
    }

    private Course runwayCourse(String identifier, @Nullable Double trueHeading, Optional<Double> magneticHeading,
        LatLong origin, LatLong reciprocal, Supplier<Optional<MagneticVariation>> variation) {
      // DAFIF repeats the true heading in the magnetic field for true-designated runway ends.
      boolean trueIdentifier = identifier.endsWith("T");
      Optional<Double> publishedTrue = ofNullable(trueHeading).or(() -> trueIdentifier ? magneticHeading : Optional.empty());
      Optional<Double> publishedMagnetic = trueIdentifier ? Optional.empty() : magneticHeading;
      if (publishedTrue.isPresent() && publishedMagnetic.isPresent()) {
        return Course.ofTrueAndMagnetic(publishedTrue.orElseThrow(), publishedMagnetic.orElseThrow());
      }
      Course course = publishedTrue.map(Course::trueCourse)
          .or(() -> publishedMagnetic.map(Course::magnetic))
          .orElseGet(() -> Course.trueCourse(origin.courseInDegrees(reciprocal)));
      return variation.get().map(course::withMagneticVariation).orElse(course);
    }

    private Optional<MagneticVariation> magneticVariation(DafifAirport airport) {
      return airport.magVarOfRecord()
          .map(DafifMagVars::fromRecord)
          .or(() -> ofNullable(airport.magneticVariation()).map(DafifMagVars::fromDynamic));
    }
  }
}
