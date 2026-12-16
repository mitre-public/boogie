package org.mitre.tdp.boogie.arinc.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.util.List;
import java.util.Optional;
import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.caasd.commons.LatLong;
import org.mitre.tdp.boogie.Airport;
import org.mitre.tdp.boogie.Helipad;
import org.mitre.tdp.boogie.Course;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Runway;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.model.ArincAirport;
import org.mitre.tdp.boogie.arinc.model.ArincRunway;
import org.mitre.tdp.boogie.arinc.v18.AirportConverter;
import org.mitre.tdp.boogie.arinc.v18.AirportSpec;
import org.mitre.tdp.boogie.arinc.v18.RunwayConverter;
import org.mitre.tdp.boogie.arinc.v18.RunwaySpec;

class TestAirportAssemblyStrategy {

  private static final AirportAssemblyStrategy<Airport, Runway, Helipad> STRATEGY = AirportAssemblyStrategy.standard();

  private static final String CYYH = "SCANP CYYHCYAYYH     110000040YSN69324794W093343728T000000090250      1800018000CT00YTWGE    TALOYOAK                      113812605";
  private static final String CYYH_RW15 = "SCANP CYYHCYGRW15    104009151T N69330518W093350470-0873          000900000  100R     0000     050                         110002705";

  @Test
  void trueBearingFromCyyhRemainsTrueThroughAssembly() {
    ArincAirport airport = new AirportConverter().apply(
        ArincRecordParser.standard(new AirportSpec()).parse(CYYH).orElseThrow()
    ).orElseThrow();
    ArincRunway runway = new RunwayConverter().apply(
        ArincRecordParser.standard(new RunwaySpec()).parse(CYYH_RW15).orElseThrow()
    ).orElseThrow();

    Runway result = STRATEGY.convertRunway(airport, runway, null, null, null);

    assertAll(
        () -> assertEquals(Course.trueCourse(151.0), runway.runwayBearing().orElseThrow()),
        () -> assertEquals(Course.trueCourse(151.0).withMagneticVariation(MagneticVariation.ZERO), result.course().orElseThrow())
    );
  }

  @Test
  void trueBearingUsesAirportVariationToSupplyMagneticDegrees() {
    ArincAirport airport = airport(12.0);
    ArincRunway runway = runway("RW15", LatLong.of(69.5514, -93.5846), Course.trueCourse(151.0));

    Runway result = STRATEGY.convertRunway(airport, runway, null, null, null);

    Course bearing = result.course().orElseThrow();
    assertAll(
        () -> assertEquals(CourseReference.TRUE, bearing.reference()),
        () -> assertEquals(151.0, bearing.trueDegrees().orElseThrow(), 0.0001),
        () -> assertEquals(139.0, bearing.magneticDegrees().orElseThrow(), 0.0001)
    );
  }

  @Test
  void trueBearingNeedsNeitherVariationNorAValidModelDate() {
    ArincAirport airport = new ArincAirport.Builder().airportIdentifier("TEST")
        .latitude(69.55).longitude(-93.58).fileRecordNumber(1).lastUpdateCycle("UNKNOWN").build();
    ArincRunway runway = runway("RW15", LatLong.of(69.5514, -93.5846), Course.trueCourse(151.0));
    assertEquals(Course.trueCourse(151.0), STRATEGY.convertRunway(airport, runway, null, null, null).course().orElseThrow());
  }

  @Test
  void magneticBearingUsesAirportMagneticVariation() {
    ArincAirport airport = airport(12.0);
    ArincRunway runway = runway("RW15", LatLong.of(69.5514, -93.5846), Course.magnetic(151.0));

    Runway result = STRATEGY.convertRunway(airport, runway, null, null, null);

    Course bearing = result.course().orElseThrow();
    assertAll(
        () -> assertEquals(CourseReference.MAGNETIC, bearing.reference()),
        () -> assertEquals(151.0, bearing.magneticDegrees().orElseThrow(), 0.0001),
        () -> assertEquals(163.0, bearing.trueDegrees().orElseThrow(), 0.0001)
    );
  }

  @ParameterizedTest
  @CsvSource({"T,151.0,TRUE", "M,163.0,MAGNETIC", "MIXED,163.0,"})
  void airportDeclarationSurvivesAssemblyAndControlsUnmarkedRunway(String indicator, double expectedBearing, CourseReference reference) {
    ArincAirport airport = ArincRecordParser.standard(new AirportSpec()).parse(CYYH)
        .flatMap(new AirportConverter()).orElseThrow().toBuilder().magneticVariation(12.0)
        .magneticTrueIndicator(indicator.equals("MIXED") ? null : MagneticTrueIndicator.valueOf(indicator)).build();
    ArincRunway runway = runway("RW15", LatLong.of(69.5514, -93.5846), Course.magnetic(151.0));
    Runway result = STRATEGY.convertRunway(airport, runway, null, null, null);
    Airport assembled = STRATEGY.convertAirport(airport, List.of(result), List.of());
    assertAll(
        () -> assertEquals(expectedBearing, result.course().flatMap(Course::trueDegrees).orElseThrow(), 0.0001),
        () -> assertEquals(Optional.ofNullable(reference), assembled.courseReference())
    );
  }

  @Test
  void coordinateDerivedFallbackIsAlreadyTrue() {
    ArincAirport airport = airport(12.0);
    LatLong originPosition = LatLong.of(42.2130, -83.3600);
    LatLong reciprocalPosition = LatLong.of(42.2130, -83.3400);
    ArincRunway origin = runway("RW09L", originPosition, null);
    ArincRunway reciprocal = runway("RW27R", reciprocalPosition, null);
    double expected = originPosition.courseTo(reciprocalPosition).inDegrees();

    Runway result = STRATEGY.convertRunway(airport, origin, reciprocal, null, null);

    Course bearing = result.course().orElseThrow();
    assertAll(
        () -> assertEquals(CourseReference.TRUE, bearing.reference()),
        () -> assertEquals(expected, bearing.trueDegrees().orElseThrow(), 0.0001),
        () -> assertEquals(expected - 12.0, bearing.magneticDegrees().orElseThrow(), 0.0001)
    );
  }

  private static ArincAirport airport(double magneticVariation) {
    return new ArincAirport.Builder()
        .airportIdentifier("TEST")
        .latitude(42.2124)
        .longitude(-83.3534)
        .magneticVariation(magneticVariation)
        .fileRecordNumber(1)
        .lastUpdateCycle("2608")
        .build();
  }

  private static ArincRunway runway(String identifier, LatLong position, Course bearing) {
    return new ArincRunway.Builder()
        .runwayIdentifier(identifier)
        .runwayBearing(bearing)
        .latitude(position.latitude())
        .longitude(position.longitude())
        .fileRecordNumber(1)
        .lastUpdateCycle("2608")
        .build();
  }
}
