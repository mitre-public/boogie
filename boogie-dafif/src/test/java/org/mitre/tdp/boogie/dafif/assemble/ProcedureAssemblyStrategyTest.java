package org.mitre.tdp.boogie.dafif.assemble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mitre.tdp.boogie.Leg;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.caasd.commons.LatLong;
import org.mitre.tdp.boogie.dafif.model.DafifTerminalSegment;
import org.mitre.tdp.boogie.dafif.DafifRecordParser;
import org.mitre.tdp.boogie.dafif.DafifRecordType;
import org.mitre.tdp.boogie.dafif.v81.converter.DafifTerminalSegmentConverter;
import org.mitre.tdp.boogie.dafif.v81.spec.DafifTerminalSegmentSpec;
import org.mitre.tdp.boogie.util.UnresolvedCourseException;

import com.google.common.collect.Range;

class ProcedureAssemblyStrategyTest {

  @Test
  void preservesTrueCourseWithDifferentFixAndNavaidVariations() {
    var source = parse(Map.of("terminalMagneticCourse", "341.T", "waypointMagneticVariation", "10.000000",
        "navaid1MagneticVariation", "11.000000"));
    var fix = Fix.builder().fixIdentifier("FIX").latLong(LatLong.of(40.0, -70.0))
        .magneticVariation(MagneticVariation.ofDegrees(12.0)).build();
    var nav = Fix.builder().fixIdentifier("NAV").latLong(LatLong.of(40.0, -70.0))
        .magneticVariation(MagneticVariation.ofDegrees(13.0)).build();
    var withFix = ProcedureAssemblyStrategy.standard().convertLeg(source, fix, null, null, List.of(), null, null);
    var withNav = ProcedureAssemblyStrategy.standard().convertLeg(source, fix, nav, null, List.of(), null, null);
    assertAll(
        () -> assertEquals(341.0, withFix.outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertEquals(341.0, withNav.outboundCourse().orElseThrow().inDegrees(), 1e-9)
    );
  }

  @Test
  void preservesRfGeometryHoldingMarkersAndDescendingVerticalAngles() {
    var leg = assemble(Map.of("trackDescriptionCode", "RF", "arcRadius", "3.28",
        "terminalWaypointDescriptionCode4", "C", "verticalNavigationVnav", "3.00"));
    assertAll(
        () -> assertEquals(3.28, leg.arcRadius().orElseThrow()),
        () -> assertTrue(leg.isPublishedHoldingFix()),
        () -> assertTrue(leg.isIntermediateOrInitialApproachFix()),
        () -> assertEquals(-3.0, leg.verticalAngle().orElseThrow())
    );
  }

  @Test
  void convertsPublishedCoursesToTrue() {
    var trueCourse = assemble(Map.of("terminalMagneticCourse", "341.T", "waypointMagneticVariation", "10.000000"));
    var unknownVariation = assemble(Map.of("terminalMagneticCourse", "341.T"));
    var navaidCourse = assemble(Map.of("terminalMagneticCourse", "341.T", "navaid1MagneticVariation", "-10.000000"));
    assertAll(
        () -> assertEquals(341.0, trueCourse.outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertEquals(341.0, unknownVariation.outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertEquals(341.0, navaidCourse.outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertThrows(UnresolvedCourseException.class, () -> assemble(Map.of("terminalMagneticCourse", "341.0")),
            "A magnetic course with no design, navaid, airport, or waypoint variation")
    );
  }

  @Test
  void magneticCourseVariationPrefersDesignThenNavaidThenAirportThenWaypoint() {
    var segment = parse(Map.of("terminalMagneticCourse", "341.0", "navaid1MagneticVariation", "-11.000000",
        "waypointMagneticVariation", "-12.000000"));
    var waypointOnly = parse(Map.of("terminalMagneticCourse", "341.0", "waypointMagneticVariation", "-12.000000"));
    var design = MagneticVariation.ofDegrees(-9.0);
    var airport = MagneticVariation.ofDegrees(-10.0);
    var strategy = ProcedureAssemblyStrategy.standard();
    assertAll(
        () -> assertEquals(332.0, strategy.convertLeg(segment, null, null, null, List.of(), design, airport).outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertEquals(330.0, strategy.convertLeg(segment, null, null, null, List.of(), null, airport).outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertEquals(331.0, strategy.convertLeg(waypointOnly, null, null, null, List.of(), null, airport).outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertEquals(329.0, strategy.convertLeg(waypointOnly, null, null, null, List.of(), null, null).outboundCourse().orElseThrow().inDegrees(), 1e-9)
    );
  }

  @Test
  void rfNav1BearingIsTheInboundTangentialTrack() {
    // AKINI 1N (RNP) leg 40 at EDDM, DAFIF 2601: no NAV1, bearing 345.5 inbound turning right to 50.6.
    var leg = assemble(Map.of("trackDescriptionCode", "RF", "fix1Bearing", "345.5", "terminalMagneticCourse", "50.6",
        "waypointMagneticVariation", "4.198920"));
    assertAll(
        () -> assertEquals(345.5 + 4.19892, leg.inboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertEquals(50.6 + 4.19892, leg.outboundCourse().orElseThrow().inDegrees(), 1e-9),
        () -> assertTrue(leg.theta().isEmpty())
    );
  }

  @Test
  void nav1BearingUsesTheNavaidSlaveVariation() {
    var leg = assemble(Map.of("fix1Bearing", "90.0", "navaid1MagneticVariation", "-11.000000", "waypointMagneticVariation", "-12.000000"));
    assertAll(
        () -> assertEquals(79.0, leg.theta().orElseThrow().inDegrees(), 1e-9),
        () -> assertThrows(UnresolvedCourseException.class, () -> assemble(Map.of("fix1Bearing", "90.0")),
            "A NAV1 bearing without NAV1_MVAR")
    );
  }

  @ParameterizedTest(name = "ALT_DESC={0}, ALT_ONE={1}, ALT_TWO={2} => {3}")
  @MethodSource("altitudeRestrictions")
  void assemblesParsedAltitudeRestrictions(String descriptor, String altitude1, String altitude2, Range<Double> expected) {
    var leg = assemble(Map.of("altitudeDescription", descriptor, "altitude1", altitude1, "altitude2", altitude2));

    assertEquals(expected, leg.altitudeConstraint());
  }

  private static Stream<Arguments> altitudeRestrictions() {
    return Stream.of(
        Arguments.of("", "03000", "", Range.singleton(3000.0)),
        Arguments.of("", "-0010", "", Range.singleton(-10.0)),
        Arguments.of("", "FL70", "", Range.singleton(7000.0)),
        Arguments.of("+", "FL70", "", Range.atLeast(7000.0)),
        Arguments.of("-", "03000", "", Range.atMost(3000.0)),
        Arguments.of("B", "FL110", "06000", Range.closed(6000.0, 11000.0)),
        Arguments.of("C", "", "04000", Range.atLeast(4000.0)),
        Arguments.of("G", "03000", "02000", Range.singleton(3000.0)),
        Arguments.of("I", "03000", "02000", Range.singleton(3000.0)),
        Arguments.of("H", "03000", "02000", Range.atLeast(3000.0)),
        Arguments.of("J", "03000", "02000", Range.atLeast(3000.0)),
        // With no crossing altitude, ALT_TWO only describes the glide-slope intercept.
        Arguments.of("", "", "02000", Range.all()),
        Arguments.of("", "", "", Range.all())
    );
  }

  @ParameterizedTest(name = "SPEED={0}/{1}/{2}, SPEED2={3}/{4}/{5} => maximum {6}")
  @CsvSource({
      "'',  '', '',      '',  '', '',     ",
      "210, A,  '',      '',  '', '',     210",
      "210, '', '',      '',  '', '',     210",
      "210, J,  '',      '',  '', '',     ",
      "210, T,  '',      '',  '', '',     ",
      "90,  O,  '',      '',  '', '',     ",
      "210, A,  FL100,   '',  '', '',     ",
      "210, '', 08000,   '',  '', '',     ",
      "'',  '', '',      180, A,  '',     180",
      "'',  '', '',      180, '', '',     180",
      "'',  '', '',      180, J,  '',     ",
      "'',  '', '',      180, T,  '',     ",
      "'',  '', '',      90,  O,  '',     ",
      "'',  '', '',      180, A,  FL80,   ",
      "210, A,  '',      180, A,  '',     180",
      "180, A,  '',      210, A,  '',     180",
      "210, J,  '',      180, A,  '',     180",
      "210, A,  '',      180, J,  '',     210",
      "210, J,  '',      180, T,  '',     ",
      "210, A,  FL100,   180, '', '',     180",
      "210, '', '',      180, A,  FL80,   210",
      "'',  J,  FL100,   180, A,  '',     180",
      "210, A,  '',      '',  T,  FL80,   210"
  })
  void appliesOnlyUnqualifiedSpeedLimits(String speed1, String aircraft1, String belowAltitude1,
      String speed2, String aircraft2, String belowAltitude2, Double maximum) {
    var leg = assemble(Map.of(
        "speedLimit1", speed1, "speedLimitAircraftType1", aircraft1, "speedLimitAltitude1", belowAltitude1,
        "speedLimit2", speed2, "speedLimitAircraftType2", aircraft2, "speedLimitAltitude2", belowAltitude2));

    assertEquals(maximum == null ? Range.all() : Range.atMost(maximum), leg.speedConstraint());
  }

  private static Leg assemble(Map<String, String> restrictions) {
    DafifTerminalSegment segment = parse(restrictions);
    return ProcedureAssemblyStrategy.standard().convertLeg(segment, null, null, null, ProcedureSpeedLimits.published(segment), null, null);
  }

  private static DafifTerminalSegment parse(Map<String, String> restrictions) {
    var fields = new HashMap<>(Map.of(
        "airportIdentification", "US00001", "terminalProcedureType", "3", "terminalIdentifier", "I01",
        "terminalSequenceNumber", "10", "terminalApproachType", "I", "icaoCode", "KAAA",
        "trackDescriptionCode", "IF", "cycleDate", "202601"));
    fields.putAll(restrictions);

    var spec = new DafifTerminalSegmentSpec();
    String source = spec.recordFields().stream()
        .map(field -> fields.getOrDefault(field.fieldName(), ""))
        .collect(Collectors.joining("\t"));
    var record = DafifRecordParser.standard(spec).parse(DafifRecordType.TRM_SEG, source).orElseThrow();
    return new DafifTerminalSegmentConverter().apply(record).orElseThrow();
  }
}
