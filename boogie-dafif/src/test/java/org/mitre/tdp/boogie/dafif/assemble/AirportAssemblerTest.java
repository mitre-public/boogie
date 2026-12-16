package org.mitre.tdp.boogie.dafif.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mitre.caasd.commons.Distance;
import org.mitre.tdp.boogie.Airport;
import org.mitre.tdp.boogie.Course;
import org.mitre.tdp.boogie.CourseReference;
import org.mitre.tdp.boogie.Runway;
import org.mitre.tdp.boogie.dafif.TestObjects;
import org.mitre.tdp.boogie.dafif.database.DafifDatabaseFactory;
import org.mitre.tdp.boogie.dafif.database.DafifTerminalAreaDatabase;
import org.mitre.tdp.boogie.dafif.model.DafifAddRunway;
import org.mitre.tdp.boogie.dafif.model.DafifAirport;
import org.mitre.tdp.boogie.dafif.model.DafifIls;
import org.mitre.tdp.boogie.dafif.model.DafifRunway;

public class AirportAssemblerTest {
  static AirportAssembler<Airport> assembler;

  @BeforeAll
  static void setUp() {
    Collection<DafifAirport> airports = Set.of(TestObjects.fakeAirport, TestObjects.fakeAirport2, TestObjects.fakeAirport3);
    Collection<DafifRunway> runways = Set.of(TestObjects.rwy1129, TestObjects.rwy0523, TestObjects.rwy0918);
    Collection<DafifAddRunway> addRunways = Set.of(TestObjects.addRunway, TestObjects.addRunway0918, TestObjects.addRunway0523);
    Collection<DafifIls> ils = Set.of(TestObjects.fakeIls, TestObjects.fakeIls05, TestObjects.fakeIls09);
    DafifTerminalAreaDatabase tad = DafifDatabaseFactory.newTerminalAreaDatabase(airports, runways, addRunways, ils, List.of());
    assembler = AirportAssembler.standard(tad);
  }

  @Test
  void test() {
    Airport airport = assembler.assemble(TestObjects.fakeAirport);

    assertAll(
        () -> assertEquals(2, airport.runways().size()),
        () -> assertEquals(12.35, airport.latitude()),
        () -> assertEquals(23.34, airport.longitude()),
        () -> assertEquals("FAKE1", airport.airportIdentifier()),
        () -> assertEquals(2, airport.magneticVariation().orElseThrow().angle().inDegrees()),
        () -> assertEquals("11", airport.runways().stream().sorted(Comparator.comparing(Runway::runwayIdentifier)).findFirst().get().runwayIdentifier())
    );
  }

  @Test
  void testOriginElevation() {
    Airport airport = assembler.assemble(TestObjects.fakeAirport);

    Map<String, Runway> runways = airport.runways().stream().collect(Collectors.toMap(Runway::runwayIdentifier, Function.identity()));

    assertAll(
        () -> assertEquals(Distance.ofFeet(18.), runways.get("11").originElevation().orElse(null), "11 low end elevation"),
        () -> assertEquals(Distance.ofFeet(69.), runways.get("29").originElevation().orElse(null), "29 high end elevation")
    );
  }

  @Test
  void retainsThePublishedHeadingsOfEachEnd() {
    Airport airport = assembler.assemble(TestObjects.fakeAirport);
    Map<String, Runway> runways = airport.runways().stream().collect(Collectors.toMap(Runway::runwayIdentifier, Function.identity()));

    assertAll(
        () -> assertEquals(Course.ofTrueAndMagnetic(104.0, 115.1), runways.get("11").course().orElseThrow()),
        () -> assertEquals(Course.ofTrueAndMagnetic(284.2, 295.2), runways.get("29").course().orElseThrow())
    );
  }

  @Test
  void resolvesSinglePublishedHeadingsUsingTheOwningAirport() {
    DafifAirport source = TestObjects.fakeAirport;
    DafifRunway runway = DafifRunway.builder()
        .airportIdentification(source.airportIdentification())
        .lowEndIdentifier("11T").highEndIdentifier("29")
        .lowEndDegreesLatitude(12.5).lowEndDegreesLongitude(-70.0)
        .highEndDegreesLatitude(12.5).highEndDegreesLongitude(-69.98)
        .lowEndMagneticHeading(104.0).highEndMagneticHeading(295.0)
        .build();

    DafifTerminalAreaDatabase database = DafifDatabaseFactory.newTerminalAreaDatabase(List.of(source), List.of(runway),
        List.of(), List.of(), List.of());
    Airport airport = AirportAssembler.standard(database).assemble(source);
    Map<String, Runway> ends = airport.runways().stream().collect(Collectors.toMap(Runway::runwayIdentifier, Function.identity()));
    Course low = ends.get("11T").course().orElseThrow();
    Course high = ends.get("29").course().orElseThrow();
    assertAll(
        () -> assertEquals(CourseReference.TRUE, low.reference()),
        () -> assertEquals(104.0, low.trueDegrees().orElseThrow(), 0.0001),
        () -> assertEquals(102.0, low.magneticDegrees().orElseThrow(), 0.0001),
        () -> assertEquals(CourseReference.MAGNETIC, high.reference()),
        () -> assertEquals(295.0, high.magneticDegrees().orElseThrow(), 0.0001),
        () -> assertEquals(297.0, high.trueDegrees().orElseThrow(), 0.0001)
    );
  }
}
