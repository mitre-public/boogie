package org.mitre.boogie.xml.assemble;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mitre.tdp.boogie.CourseReference;
import java.util.Optional;
import org.mitre.caasd.commons.LatLong;
import org.mitre.tdp.boogie.Airport;
import org.mitre.tdp.boogie.Course;
import org.mitre.tdp.boogie.Helipad;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Runway;
import org.mitre.boogie.xml.model.ArincAirport;
import org.mitre.boogie.xml.model.ArincHelipad;
import org.mitre.boogie.xml.model.ArincRunway;
import org.mitre.boogie.xml.model.fields.ArincPointInfo;
import org.mitre.boogie.xml.model.fields.ArincPortInfo;
import org.mitre.boogie.xml.model.fields.ArincRecordInfo;
import org.mitre.boogie.xml.model.fields.ArincRecordType;

class AirportAssemblyStrategyTest {

  @ParameterizedTest
  @CsvSource({"TRUE,,95.0,TRUE", "MAGNETIC,,90.0,MAGNETIC", "BOTH,,90.0,", ",,90.0,", "TRUE,false,90.0,TRUE", "MAGNETIC,true,95.0,MAGNETIC"})
  void inheritsAirportReferenceUnlessRunwayHasItsOwn(String indicator, Boolean isTrue, double expected, CourseReference airportReference) {
    ArincAirport source = testAirport("CYYH", AIRPORT_POSITION);
    ArincAirport airport = source.toBuilder().portInfo(source.portInfo().toBuilder().magneticTrueIndicator(indicator).build()).build();
    ArincRunway runway = testRunway("RW15", RWY09L_POSITION, 95.0, isTrue, null, 10000L);
    Runway assembled = STRATEGY.convertRunway(airport, runway, null, null, null);
    assertAll(
        () -> assertEquals(expected, assembled.course().flatMap(Course::trueDegrees).orElseThrow(), 0.0001),
        () -> assertEquals(Optional.ofNullable(airportReference), STRATEGY.convertAirport(airport, List.of(assembled), List.of()).courseReference())
    );
  }

  private static final AirportAssemblyStrategy<Airport, Runway, Helipad> STRATEGY = AirportAssemblyStrategy.standard();

  private static final LatLong AIRPORT_POSITION = LatLong.of(42.2124, -83.3534);
  private static final LatLong RWY09L_POSITION = LatLong.of(42.2130, -83.3600);
  private static final LatLong RWY27R_POSITION = LatLong.of(42.2130, -83.3400);
  private static final MagneticVariation MAG_VAR = MagneticVariation.ofDegrees(-5.0);
  private static final String CYCLE = "2504";

  @Test
  void convertAirport_basic() {
    ArincAirport airport = testAirport("KDTW", AIRPORT_POSITION);

    Runway rwy = Runway.builder().runwayIdentifier("RW09L").origin(RWY09L_POSITION).build();
    Helipad pad = Helipad.builder().padIdentifier("H1").origin(AIRPORT_POSITION).build();

    Airport result = STRATEGY.convertAirport(airport, List.of(rwy), List.of(pad));

    assertAll(
        () -> assertEquals("KDTW", result.airportIdentifier()),
        () -> assertEquals(AIRPORT_POSITION, result.latLong()),
        () -> assertTrue(result.magneticVariation().isPresent()),
        () -> assertEquals(1, result.runways().size()),
        () -> assertEquals(1, result.helipads().size())
    );
  }

  @Test
  void convertRunway_preservesBothPublishedBearings() {
    ArincAirport airport = testAirport("KDTW", AIRPORT_POSITION);
    ArincRunway origin = testRunway("RW09L", RWY09L_POSITION, 95.0, false, 91.0, 10000L);
    ArincRunway reciprocal = testRunway("RW27R", RWY27R_POSITION, 270.0, true, 270.0, 10000L);

    Runway result = STRATEGY.convertRunway(airport, origin, reciprocal, null, null);

    assertAll(
        () -> assertEquals("RW09L", result.runwayIdentifier()),
        () -> assertEquals(RWY09L_POSITION, result.origin()),
        () -> assertEquals(Course.ofTrueAndMagnetic(91.0, 95.0), result.course().orElseThrow()),
        () -> assertTrue(result.length().isPresent())
    );
  }

  @Test
  void convertRunway_withBearingMarkedTrueResolvesMagneticDegrees() {
    ArincAirport airport = testAirport("KDTW", AIRPORT_POSITION);
    ArincRunway origin = testRunway("RW09L", RWY09L_POSITION, 95.0, true, null, 10000L);

    Runway result = STRATEGY.convertRunway(airport, origin, null, null, null);

    Course bearing = result.course().orElseThrow();
    assertAll(
        () -> assertEquals(CourseReference.TRUE, bearing.reference()),
        () -> assertEquals(95.0, bearing.trueDegrees().orElseThrow(), 0.01),
        () -> assertEquals(100.0, bearing.magneticDegrees().orElseThrow(), 0.01)
    );
  }

  @Test
  void convertRunway_withMagneticBearing() {
    ArincAirport airport = testAirport("KDTW", AIRPORT_POSITION);
    ArincRunway origin = testRunway("RW09L", RWY09L_POSITION, 95.0, false, null, 10000L);

    Runway result = STRATEGY.convertRunway(airport, origin, null, null, null);

    Course bearing = result.course().orElseThrow();
    assertAll(
        () -> assertEquals("RW09L", result.runwayIdentifier()),
        () -> assertEquals(CourseReference.MAGNETIC, bearing.reference()),
        () -> assertEquals(95.0, bearing.magneticDegrees().orElseThrow(), 0.01),
        () -> assertEquals(90.0, bearing.trueDegrees().orElseThrow(), 0.01)
    );
  }

  @Test
  void convertRunway_noRunwayBearing_fallsBackToReciprocal() {
    ArincAirport airport = testAirport("KDTW", AIRPORT_POSITION);
    ArincRunway origin = testRunway("RW09L", RWY09L_POSITION, null, null, null, 10000L);
    ArincRunway reciprocal = testRunway("RW27R", RWY27R_POSITION, null, null, null, 10000L);

    Runway result = STRATEGY.convertRunway(airport, origin, reciprocal, null, null);
    double expected = RWY09L_POSITION.courseTo(RWY27R_POSITION).inDegrees();

    Course bearing = result.course().orElseThrow();
    assertAll(
        () -> assertEquals("RW09L", result.runwayIdentifier()),
        () -> assertEquals(CourseReference.TRUE, bearing.reference()),
        () -> assertEquals(expected, bearing.trueDegrees().orElseThrow(), 0.01),
        () -> assertEquals(expected + 5.0, bearing.magneticDegrees().orElseThrow(), 0.01)
    );
  }

  @Test
  void convertRunway_noBearingNoReciprocal() {
    ArincAirport airport = testAirport("KDTW", AIRPORT_POSITION);
    ArincRunway origin = testRunway("RW09L", RWY09L_POSITION, null, null, null, null);

    Runway result = STRATEGY.convertRunway(airport, origin, null, null, null);

    assertAll(
        () -> assertEquals("RW09L", result.runwayIdentifier()),
        () -> assertTrue(result.course().isEmpty(), "No bearing info and no reciprocal"),
        () -> assertTrue(result.length().isEmpty())
    );
  }

  @Test
  void convertHelipad() {
    ArincHelipad pad = testHelipad("H1", AIRPORT_POSITION);

    Helipad result = STRATEGY.convertHelipad(pad);

    assertAll(
        () -> assertEquals("H1", result.padIdentifier()),
        () -> assertEquals(AIRPORT_POSITION, result.origin())
    );
  }

  private static ArincAirport testAirport(String identifier, LatLong position) {
    ArincPortInfo portInfo = ArincPortInfo.builder()
        .pointInfo(testPointInfo(identifier, position))
        .recordInfo(testRecordInfo())
        .build();

    return ArincAirport.builder()
        .portInfo(portInfo)
        .build();
  }

  private static ArincRunway testRunway(String identifier, LatLong position, Double bearing, Boolean isTrueBearing, Double trueBearing, Long length) {
    return ArincRunway.builder()
        .pointInfo(testPointInfo(identifier, position))
        .recordInfo(testRecordInfo())
        .runwayBearing(bearing)
        .runwayBearingIsTrueBearing(isTrueBearing)
        .runwayTrueBearing(trueBearing)
        .runwayLength(length)
        .build();
  }

  private static ArincHelipad testHelipad(String identifier, LatLong position) {
    return ArincHelipad.builder()
        .pointInfo(testPointInfo(identifier, position))
        .recordInfo(testRecordInfo())
        .build();
  }

  private static ArincPointInfo testPointInfo(String identifier, LatLong position) {
    return ArincPointInfo.builder()
        .identifier(identifier)
        .icaoCode("K6")
        .latLong(position)
        .magneticVariation(MAG_VAR)
        .referenceId(identifier)
        .build();
  }

  private static ArincRecordInfo testRecordInfo() {
    return ArincRecordInfo.builder()
        .cycleDate(CYCLE)
        .recordType(ArincRecordType.STANDARD)
        .build();
  }
}
