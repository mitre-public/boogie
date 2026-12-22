package org.mitre.tdp.boogie.arinc.assemble;

import static org.junit.jupiter.api.Assertions.*;
import static org.mitre.tdp.boogie.arinc.v18.TestAirportSpec.CYYH;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mitre.caasd.commons.Course;
import org.mitre.tdp.boogie.*;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.ArincVersion;
import org.mitre.tdp.boogie.arinc.OneshotRecordParser;
import org.mitre.tdp.boogie.arinc.database.ArincDatabaseFactory;
import org.mitre.tdp.boogie.arinc.model.ArincAirport;
import org.mitre.tdp.boogie.arinc.model.ArincHeliport;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.v18.NdbNavaidConverter;
import org.mitre.tdp.boogie.arinc.v18.NdbNavaidSpec;
import org.mitre.tdp.boogie.arinc.v18.VhfNavaidConverter;
import org.mitre.tdp.boogie.arinc.v18.VhfNavaidSpec;
import org.mitre.tdp.boogie.arinc.model.ArincNdbNavaid;
import org.mitre.tdp.boogie.arinc.model.ArincVhfNavaid;
import org.mitre.tdp.boogie.arinc.v18.AirportConverter;
import org.mitre.tdp.boogie.arinc.v18.AirportSpec;
import org.mitre.tdp.boogie.arinc.v18.ProcedureLegConverter;
import org.mitre.tdp.boogie.arinc.v18.ProcedureLegSpec;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;
import org.mitre.tdp.boogie.arinc.v18.field.RecordType;
import org.mitre.tdp.boogie.arinc.v18.field.CustomerAreaCode;
import org.mitre.tdp.boogie.arinc.model.ArincCourse;
import org.mitre.tdp.boogie.util.TrueCourses;
import org.mitre.tdp.boogie.util.UnresolvedCourseException;

class TestTrueReferenceAssembly {

  // The navaids the N15 legs reference, from the same Lido 2605 cycle (record numbers changed). YCB is true-referenced (declination T000).
  private static final String YCB = "SCAND        YCB   CY011270VDHB N69070342W105102152YCB N69070342W105102152T0000001113  551NARCAMBRIDGE BAY               ND873882605";
  private static final String YYH = "SCANDB       YYH   CY002900H MW N69322942W093313197                       W0086           WGETALOYOAK                      183002605";

  // Complete set of N15 primary legs from the CYYH Lido 2605 fixture.
  private static final List<String> N15 = List.of(
      "SCANP CYYHCYFN15   AYYH  F010YYH  CYDB0N   L   PI YCB CY      07871999350T0100D   + 01700     18000                 U  S   113952605",
      "SCANP CYYHCYFN15   AYYH  F020FF15 CYPC0EE      CF YCB CY      07781999125T0017D   + 01700                           U  S   113962605",
      "SCANP CYYHCYFN15   N     F010FF15 CYPC0E  F    IF YYH CY                      DB  + 01700     18000       YYH  ACYDBU  S   113972605",
      "SCANP CYYHCYFN15   N     F020EP15 CYPC0E  E    TF YYH CY                      DB    00140             -300          U  S   113982605",
      "SCANP CYYHCYFN15   N     F030YYH  CYDB0N  M    TF YYH CY                      DB  + 00490                           U  S   113992605",
      "SCANP CYYHCYFN15   Z     F040YYH  CYDB0N M     FA YCB CY      07871999125T    D   + 02000                           U  A   114002605",
      "SCANP CYYHCYFN15   Z     F050YYH  CYDB0N   R   DF                                   02000                           U  A   114012605",
      "SCANP CYYHCYFN15   Z     F060YYH  CYDB0NE  L   HM                     125TT010  I                  230              U- A   114022605"
  );

  @Test
  void appliesProcedureAndLegDesignVariationsFromContinuations() {
    String first = N15.get(0).substring(0, 70) + "3500" + N15.get(0).substring(74);
    String second = N15.get(1);
    String missed = N15.get(7);

    // CYYH made magnetic (column 86) with a published 5 degrees west (columns 52-56).
    String magneticAirport = CYYH.substring(0, 51) + "W0050" + CYYH.substring(56, 85) + "M" + CYYH.substring(86);

    var primaryOnly = assembleV22(List.of(magneticAirport, first, second, missed));
    // Each extension follows its own leg, as in a file. The missed leg's E099 sits after the first leg instead, so it continues
    // neither and must not apply: an extension joins only the primary it directly follows.
    var withExtensions = assembleV22(List.of(magneticAirport, first, extension(first, "E0120P"), extension(missed, "E0990L"),
        second, extension(second, "W0080L"), missed));

    assertEquals(primaryOnly.keySet(), withExtensions.keySet());
    assertAll(
        () -> assertTrueCourse(primaryOnly.get(10), 350.0),  // no design variation: the YCB navaid's (true-referenced) beats the airport's 5W
        () -> assertTrueCourse(withExtensions.get(10), 2.0),
        () -> assertTrueCourse(withExtensions.get(20), 125.0),
        () -> assertTrueCourse(withExtensions.get(60), 125.0)
    );
  }

  @Test
  void trueNorthDesignVariationLeavesAnUnmarkedCourseUnchanged() {
    // T000 is a zero variation, so the unmarked (magnetic) course converts to the same degrees true.
    String first = N15.get(0).substring(0, 70) + "3500" + N15.get(0).substring(74);
    var legs = assembleV22(List.of(first, extension(first, "T0000P")));

    assertTrueCourse(legs.get(10), 350.0);
  }

  private static void assertTrueCourse(Leg leg, double truth) {
    assertEquals(truth, leg.outboundCourse().orElseThrow().inDegrees(), 1e-9);
  }

  private static Map<Integer, Leg> assembleV22(List<String> rows) {
    List<String> withNavaids = new java.util.ArrayList<>(List.of(YCB, YYH));
    withNavaids.addAll(rows);
    var input = new ByteArrayInputStream(String.join("\n", withNavaids).getBytes(StandardCharsets.US_ASCII));
    var records = OneshotRecordParser.standard(ArincVersion.V22).assembleFrom(input);
    return records.procedures().stream().flatMap(procedure -> procedure.transitions().stream())
        .flatMap(transition -> transition.legs().stream())
        .collect(Collectors.toMap(Leg::sequenceNumber, Function.identity()));
  }

  private static String extension(String primary, String variationAndScope) {
    return primary.substring(0, 38) + "2E" + " ".repeat(20) + variationAndScope + " ".repeat(52)
        + primary.substring(118, 121) + "  " + primary.substring(123);
  }

  @Test
  void assemblesEveryCyyhN15LegIncludingTrueCourses() {
    ArincAirport airport = airport();
    List<ArincProcedureLeg> source = N15.stream().map(TestTrueReferenceAssembly::parse).toList();
    List<Leg> legs = assemble(source, List.of(airport), List.of());

    assertAll(
        () -> assertEquals(8, legs.size()),
        () -> assertEquals(4, legs.stream().filter(leg -> leg.outboundCourse().isPresent()).count()),
        () -> assertEquals(1, legs.stream().filter(leg -> leg.outboundCourse().equals(Optional.of(Course.ofDegrees(350.0)))).count()),
        () -> assertEquals(3, legs.stream().filter(leg -> leg.outboundCourse().equals(Optional.of(Course.ofDegrees(125.0)))).count()),
        () -> assertTrue(legs.stream().anyMatch(leg -> leg.pathTerminator() == PathTerminator.PI)),
        () -> assertTrue(legs.stream().anyMatch(leg -> leg.pathTerminator() == PathTerminator.HM))
    );
  }

  /**
   * Only the course's own T suffix marks it true (ARINC 424 5.165): the airport's indicator summarizes its courses, it never
   * reinterprets an unmarked one.
   */
  @ParameterizedTest
  @CsvSource({"T,3500,2.0", "T,350T,350.0", "M,3500,2.0", "M,350T,350.0", "MIXED,3500,2.0", "MIXED,350T,350.0"})
  void onlyTheCourseSuffixMarksItTrue(String indicator, String course, double expected) {
    ArincAirport airport = airport().toBuilder()
        .magneticTrueIndicator(indicator.equals("MIXED") ? null : MagneticTrueIndicator.valueOf(indicator))
        .magneticVariation(12.0)
        .build();
    String raw = N15.get(0);
    // Without its navaid the leg's magnetic course falls back to the airport's variation.
    ArincProcedureLeg source = withoutNavaid(parse(raw.substring(0, 70) + course + raw.substring(74)));
    Leg result = assemble(List.of(source), List.of(airport), List.of()).get(0);

    assertEquals(expected, result.outboundCourse().orElseThrow().inDegrees(), 1e-9);
  }

  @Test
  void missingAirportAndFixesSkipTheProcedure() {
    ArincProcedureLeg source = withoutNavaid(parse(N15.get(0))).toBuilder().outboundCourse(ArincCourse.magnetic(125.0))
        .fixIdentifier(null).fixIcaoRegion(null).fixSectionCode(null).fixSubSectionCode(null).build();
    assertAll(
        () -> assertThrows(UnresolvedCourseException.class,
            () -> ProcedureAssemblyStrategy.standard().convertLeg(source, null, null, null, null, null)),
        () -> assertTrue(assemble(List.of(source), List.of(), List.of()).isEmpty(), "The assembler logs and skips the procedure")
    );
  }

  @Test
  void parentReferenceDoesNotLeakAcrossRegions() {
    ArincAirport trueAirport = airport();
    ArincAirport magneticAirport = trueAirport.toBuilder().airportIcaoRegion("ZZ")
        .magneticTrueIndicator(MagneticTrueIndicator.M).build();
    ArincProcedureLeg trueLeg = parse(N15.get(0)).toBuilder().outboundCourse(ArincCourse.magnetic(125.0)).build();
    ArincProcedureLeg magneticLeg = trueLeg.toBuilder().airportIcaoRegion("ZZ")
        .outboundCourse(ArincCourse.magnetic(126.0)).build();
    List<Course> courses = assemble(List.of(trueLeg, magneticLeg), List.of(trueAirport, magneticAirport), List.of())
        .stream().map(leg -> leg.outboundCourse().orElseThrow()).toList();
    MagneticVariation variation = magneticAirport.magneticVariation().map(MagneticVariation::ofDegrees)
        .orElseGet(() -> MagneticVariation.from(magneticAirport.latitude(), magneticAirport.longitude(),
            AiracCycle.startDate(magneticAirport.lastUpdateCycle())));
    assertAll(
        () -> assertEquals(2, courses.size()),
        () -> assertTrue(courses.containsAll(List.of(Course.ofDegrees(125.0), TrueCourses.fromMagnetic(126.0, variation))))
    );
  }

  @Test
  void eachSectionUsesItsOwnAirportOrHeliportVariation() {
    ArincHeliport heliport = ArincHeliport.builder()
        .recordType(RecordType.S).customerAreaCode(CustomerAreaCode.CAN).sectionCode(SectionCode.H)
        .heliportIdentifier("CYYH").heliportIcaoRegion("CY")
        .latitude(69.55).longitude(-93.58).magneticTrueIndicator(MagneticTrueIndicator.T)
        .fileRecordNumber(1).cycleDate("2605").build();
    ArincProcedureLeg source = withoutNavaid(parse(N15.get(0))).toBuilder().outboundCourse(ArincCourse.magnetic(125.0)).build();
    ArincProcedureLeg helicopterLeg = source.toBuilder().sectionCode(SectionCode.H).build();
    // The same-named airport publishes 12 degrees east; the heliport publishes none, so its variation is modeled for its cycle.
    ArincAirport airport = airport().toBuilder().magneticTrueIndicator(MagneticTrueIndicator.M).magneticVariation(12.0).build();
    Course airportCourse = TrueCourses.fromMagnetic(125.0, MagneticVariation.ofDegrees(12.0));
    Course heliportCourse = TrueCourses.fromMagnetic(125.0,
        MagneticVariation.from(heliport.latitude(), heliport.longitude(), AiracCycle.startDate("2605")));
    assertAll(
        () -> assertEquals(Optional.of(airportCourse), assemble(List.of(source), List.of(airport), List.of(heliport)).get(0).outboundCourse()),
        () -> assertEquals(Optional.of(heliportCourse), assemble(List.of(helicopterLeg), List.of(airport), List.of(heliport)).get(0).outboundCourse())
    );

    // P and H records may share a procedure group; either section may be encountered first.
    for (List<ArincProcedureLeg> order : List.of(List.of(source, helicopterLeg), List.of(helicopterLeg, source))) {
      List<Optional<Course>> courses = assemble(order, List.of(airport), List.of(heliport)).stream()
          .map(Leg::outboundCourse).toList();
      assertAll(
          () -> assertEquals(2, courses.size()),
          () -> assertTrue(courses.containsAll(List.of(Optional.of(airportCourse), Optional.of(heliportCourse))))
      );
    }
  }

  private static List<Leg> assemble(List<ArincProcedureLeg> legs, List<ArincAirport> airports, List<ArincHeliport> heliports) {
    var terminal = ArincDatabaseFactory.newTerminalAreaDatabase(airports, List.of(), List.of(), List.of(), List.of(), List.of(), legs, List.of(), List.of(), heliports);
    var fixes = ArincDatabaseFactory.newFixDatabase(List.of(ndb(YYH)), List.of(vhf(YCB)), List.of(), airports, List.of(), heliports);
    return ProcedureAssembler.standard(terminal, fixes).assemble(legs)
        .flatMap(proc -> proc.transitions().stream()).flatMap(transition -> transition.legs().stream()).map(leg -> (Leg) leg).toList();
  }

  private static ArincAirport airport() {
    return ArincRecordParser.standard(new AirportSpec()).parse(CYYH).flatMap(new AirportConverter()).orElseThrow();
  }

  /** The leg without its recommended navaid (and the theta and rho measured from it). */
  private static ArincProcedureLeg withoutNavaid(ArincProcedureLeg leg) {
    return leg.toBuilder().recommendedNavaidIdentifier(null).recommendedNavaidIcaoRegion(null).recommendedNavaidSectionCode(null)
        .recommendedNavaidSubSectionCode(null).theta(null).rho(null).build();
  }

  private static ArincVhfNavaid vhf(String raw) {
    return ArincRecordParser.standard(new VhfNavaidSpec()).parse(raw).flatMap(new VhfNavaidConverter()).orElseThrow();
  }

  private static ArincNdbNavaid ndb(String raw) {
    return ArincRecordParser.standard(new NdbNavaidSpec()).parse(raw).flatMap(new NdbNavaidConverter()).orElseThrow();
  }

  private static ArincProcedureLeg parse(String raw) {
    return ArincRecordParser.standard(new ProcedureLegSpec()).parse(raw).flatMap(new ProcedureLegConverter()).orElseThrow();
  }
}
