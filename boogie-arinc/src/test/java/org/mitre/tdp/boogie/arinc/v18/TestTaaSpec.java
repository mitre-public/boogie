package org.mitre.tdp.boogie.arinc.v18;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.RecordSpec;
import org.mitre.tdp.boogie.arinc.RecordSpecValidator;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.model.ArincTaaSector;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;
import org.mitre.tdp.boogie.arinc.v21.field.ProcedureDesignAircraftCategoryOrType;

import static org.junit.jupiter.api.Assertions.*;

class TestTaaSpec {

  @Test
  void validatesLayoutsAndParsesSupplement18Primary() {
    RecordSpecValidator.INSTANCE.accept(new TaaSpec());
    RecordSpecValidator.INSTANCE.accept(new org.mitre.tdp.boogie.arinc.v19.TaaSpec());
    RecordSpecValidator.INSTANCE.accept(new org.mitre.tdp.boogie.arinc.v21.TaaSpec());
    ArincTaa taa = convert(new TaaSpec(), legacy());
    assertAll(
        () -> assertEquals("KAAA", taa.airportIdentifier()),
        () -> assertEquals("K6", taa.airportIcaoRegion()),
        () -> assertEquals("R09", taa.approachIdentifier()),
        () -> assertEquals("C", taa.taaSectorIdentifier()),
        () -> assertEquals("IAFIX", taa.taaIafWaypointIdentifier()),
        () -> assertEquals("K6", taa.taaIafWaypointIcaoRegion()),
        () -> assertEquals(SectionCode.P, taa.taaIafWaypointSectionCode()),
        () -> assertEquals("C", taa.taaIafWaypointSubSectionCode()),
        () -> assertEquals(MagneticTrueIndicator.M, taa.magneticTrueIndicator().orElseThrow()),
        () -> assertEquals(12345, taa.fileRecordNumber().orElseThrow()),
        () -> assertEquals("2610", taa.lastUpdatedCycle().orElseThrow()),
        () -> assertEquals(List.of(new ArincTaaSector(350, 10, 3200, 30, 11, false),
            new ArincTaaSector(0, 360, 2100, 11, 0, false)), taa.sectors()),
        () -> assertEquals(taa, taa.toBuilder().build())
    );
    assertTrue(convert(new TaaSpec(), put(legacy(), 21, "    ")).sectors().get(0).procedureTurn());
  }

  @Test
  void supplement19HasPerSectorTurnsAndSixSectors() {
    String raw = modern(false);
    raw = put(raw, 103, "0103500453010Y");
    ArincTaa taa = convert(new org.mitre.tdp.boogie.arinc.v19.TaaSpec(), raw);
    assertEquals(List.of(new ArincTaaSector(350, 10, 3200, 30, 11, false),
        new ArincTaaSector(0, 360, 2100, 11, 0, true),
        new ArincTaaSector(10, 350, 4500, 30, 10, true)), taa.sectors());
  }

  @Test
  void supplement21PreservesBearingReferenceAndProcedureQualifiers() {
    ArincTaa taa = convert(new org.mitre.tdp.boogie.arinc.v21.TaaSpec(), modern(true));
    assertAll(
        () -> assertEquals(2, taa.sectors().size()),
        () -> assertEquals("CENFX", taa.sectorBearingWaypointIdentifier().orElseThrow()),
        () -> assertEquals("K6", taa.sectorBearingWaypointIcaoRegion().orElseThrow()),
        () -> assertEquals(SectionCode.P, taa.sectorBearingWaypointSectionCode().orElseThrow()),
        () -> assertEquals("C", taa.sectorBearingWaypointSubSectionCode().orElseThrow()),
        () -> assertEquals(ProcedureDesignAircraftCategoryOrType.A, taa.procedureDesignAircraftCategoryOrType().orElseThrow()),
        () -> assertEquals("P", taa.routeTypeQualifier1().orElseThrow()),
        () -> assertEquals("S", taa.routeTypeQualifier2().orElseThrow())
    );
  }

  @Test
  void supportsHeliportsAndRejectsContinuationRecords() {
    for (RecordSpec spec : List.of(new TaaSpec(), new org.mitre.tdp.boogie.arinc.v19.TaaSpec(), new org.mitre.tdp.boogie.arinc.v21.TaaSpec())) {
      boolean v18 = spec instanceof TaaSpec;
      String raw = v18 ? legacy() : modern(spec instanceof org.mitre.tdp.boogie.arinc.v21.TaaSpec);
      assertEquals(SectionCode.H, convert(spec, put(raw, 5, "H")).sectionCode());
      assertTrue(ArincRecordParser.standard(spec).parse(put(raw, v18 ? 39 : 30, "2")).isEmpty());
      assertTrue(ArincRecordParser.standard(spec).parse(put(raw, 13, "S")).isEmpty());
    }
  }

  @Test
  void rejectsMissingAndMalformedSectorData() {
    TaaSpec legacySpec = new TaaSpec();
    assertInvalid(legacySpec, put(legacy(), 21, "BAD!"));
    assertInvalid(legacySpec, put(legacy(), 42, " "));
    assertInvalid(legacySpec, put(legacy(), 46, "361"));
    assertInvalid(legacySpec, put(legacy(), 52, "X00"));
    assertInvalid(legacySpec, put(legacy(), 42, "1130"));
    assertInvalid(legacySpec, put(legacy(), 42, " ".repeat(78)));
    assertInvalid(legacySpec, put(legacy(), 68, "30")); // partially populated third sector
    assertInvalid(legacySpec, put(legacy(), 20, "R")); // right base is encoded T
    assertInvalid(legacySpec, put(legacy(), 1, "X"));
    assertInvalid(legacySpec, put(legacy(), 124, "     "));
    assertInvalid(legacySpec, put(legacy(), 129, "ABCD"));
    assertInvalid(new org.mitre.tdp.boogie.arinc.v19.TaaSpec(), put(modern(false), 46, " "));
    assertInvalid(new org.mitre.tdp.boogie.arinc.v19.TaaSpec(), put(modern(false), 60, "X"));
    assertInvalid(new org.mitre.tdp.boogie.arinc.v21.TaaSpec(), put(modern(true), 103, "     "));
    assertInvalid(new org.mitre.tdp.boogie.arinc.v21.TaaSpec(), put(modern(true), 110, "?"));
    assertInvalid(new org.mitre.tdp.boogie.arinc.v21.TaaSpec(), put(modern(true), 117, "?"));
    assertInvalid(new org.mitre.tdp.boogie.arinc.v21.TaaSpec(), put(modern(true), 118, "?"));
  }

  @Test
  void rejectsOrphanSectorTurnsAndOutwardRadiiInModernLayouts() {
    for (RecordSpec spec : List.of(new org.mitre.tdp.boogie.arinc.v19.TaaSpec(), new org.mitre.tdp.boogie.arinc.v21.TaaSpec())) {
      String raw = modern(spec instanceof org.mitre.tdp.boogie.arinc.v21.TaaSpec);
      assertInvalid(spec, put(raw, 74, "Y")); // a turn indicator without a third sector
      assertInvalid(spec, put(raw, 42, "1130")); // radii must progress inward
      assertInvalid(spec, put(raw, 33, "+10"));
      assertInvalid(spec, put(raw, 39, " 32"));
      assertEquals(30, convert(spec, put(raw, 42, "3030")).sectors().get(0).sectorRadiusEnd());
    }
  }

  @Test
  void sectorListIsImmutable() {
    ArincTaa taa = convert(new TaaSpec(), legacy());
    assertThrows(UnsupportedOperationException.class, () -> taa.sectors().clear());
  }

  private static ArincTaa convert(RecordSpec spec, String raw) {
    return converter(spec).apply(ArincRecordParser.standard(spec).parse(raw).orElseThrow()).orElseThrow();
  }

  private static void assertInvalid(RecordSpec spec, String raw) {
    assertTrue(converter(spec).apply(ArincRecordParser.standard(spec).parse(raw).orElseThrow()).isEmpty());
  }

  private static Function<ArincRecord, Optional<ArincTaa>> converter(RecordSpec spec) {
    if (spec instanceof org.mitre.tdp.boogie.arinc.v21.TaaSpec) {
      return new org.mitre.tdp.boogie.arinc.v21.TaaConverter();
    }
    if (spec instanceof org.mitre.tdp.boogie.arinc.v19.TaaSpec) {
      return new org.mitre.tdp.boogie.arinc.v19.TaaConverter();
    }
    return new TaaConverter();
  }

  // Synthetic records placed by the one-based columns in 424-18/19a/21 sections 4.1.31.1 and 4.2.6.1.
  private static String legacy() {
    String record = put(" ".repeat(132), 1, "SUSAP KAAAK6KR09   CNOPT");
    record = put(record, 30, "IAFIXK6PC0 M");
    record = put(record, 42, "30113500100321100000360021");
    return put(record, 124, "123452610");
  }

  private static String modern(boolean v21) {
    String record = put(" ".repeat(132), 1, "SUSAP KAAAK6KR09   IAFIXK6PCC0");
    record = put(record, 33, "3500100323011N0003600211100Y");
    if (v21) {
      record = put(record, 103, "CENFXK6PC");
      record = put(record, 117, "APS");
    }
    record = put(record, 120, "M");
    return put(record, 124, "123452610");
  }

  private static String put(String record, int column, String value) {
    return new StringBuilder(record).replace(column - 1, column - 1 + value.length(), value).toString();
  }
}
