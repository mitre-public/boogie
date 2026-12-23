package org.mitre.tdp.boogie.arinc.v18;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincMsaSector;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

class TestMsaSpec {

  private static final ArincRecordParser PARSER = ArincRecordParser.standard(new MsaSpec());
  private static final MsaConverter CONVERTER = new MsaConverter();

  @Test
  void parsesAirportMsaWithVhfCenterAndClockwiseSectors() {
    ArincMsa msa = convert(record('P', "2703600222536027001525")).orElseThrow();
    assertAll(
        () -> assertEquals("KABC", msa.airportIdentifier()),
        () -> assertEquals("K1", msa.airportIcaoRegion()),
        () -> assertEquals("ABC", msa.centerFixIdentifier()),
        () -> assertEquals("K2", msa.centerFixIcaoRegion()),
        () -> assertEquals(SectionCode.D, msa.centerFixSectionCode()),
        () -> assertTrue(msa.centerFixSubSectionCode().isEmpty()),
        () -> assertEquals("A", msa.multipleCode().orElseThrow()),
        () -> assertEquals(MagneticTrueIndicator.M, msa.magneticTrueIndicator()),
        () -> assertEquals(List.of(new ArincMsaSector(270, 360, 2200, 25), new ArincMsaSector(360, 270, 1500, 25)), msa.sectors()),
        () -> assertEquals(12345, msa.fileRecordNumber().orElseThrow()),
        () -> assertEquals("2610", msa.lastUpdatedCycle().orElseThrow())
    );
  }

  @Test
  void parsesHeliportAndFullCircleWithoutNormalizingBearings() {
    String source = replace(record('H', "18018010030"), 119, "T");
    ArincMsa msa = convert(source).orElseThrow();
    assertEquals(SectionCode.H, msa.sectionCode());
    assertEquals(MagneticTrueIndicator.T, msa.magneticTrueIndicator());
    assertEquals(List.of(new ArincMsaSector(180, 180, 10000, 30)), msa.sectors());
  }

  @Test
  void readsAllSevenSectorsAtTheirSpecifiedOffsets() {
    String sectors = "00005001025" + "05010002025" + "10015003025" + "15020004025"
        + "20025005025" + "25030006025" + "30036007025";
    ArincMsa msa = convert(record('P', sectors)).orElseThrow();
    assertEquals(7, msa.sectors().size());
    assertEquals(new ArincMsaSector(300, 360, 7000, 25), msa.sectors().get(6));
    assertEquals(MagneticTrueIndicator.M, msa.magneticTrueIndicator());
  }

  @Test
  void matchesOnlyPrimaryPsAndHsRecords() {
    String source = record('P', "18018002025");
    assertTrue(PARSER.parse(replace(source, 38, "1")).isPresent());
    assertTrue(PARSER.parse(replace(source, 38, "2")).isEmpty());
    assertTrue(PARSER.parse(replace(source, 12, "F")).isEmpty());
    assertTrue(PARSER.parse(replace(source, 4, "E")).isEmpty());
  }

  @Test
  void rejectsMissingOrIncompleteSectorsAndMalformedLaterSectors() {
    assertTrue(convert(record('P', "")).isEmpty());
    assertTrue(convert(record('P', "180180020  ")).isEmpty());
    assertTrue(convert(record('P', "18018002025" + "   18002025")).isEmpty());
    assertTrue(convert(record('P', "18018002025" + "ABC18002025")).isEmpty());
    assertTrue(convert(record('P', "36118002025")).isEmpty());
    assertTrue(convert(record('P', "18018002000")).isEmpty());
    assertTrue(convert(record('P', "18018002X25")).isEmpty());
    assertTrue(convert(record('P', "+1018002025")).isEmpty());
    assertTrue(convert(record('P', "180180 2025")).isEmpty());
    assertTrue(convert(record('P', "180180020+5")).isEmpty());
    assertTrue(convert(record('P', "18018002025" + "000000000  ")).isEmpty());
  }

  @Test
  void rejectsMissingReferenceAndBearingReference() {
    String source = record('P', "18018002025");
    assertTrue(convert(replace(source, 13, "     ")).isEmpty());
    assertTrue(convert(replace(source, 18, "  ")).isEmpty());
    assertTrue(convert(replace(source, 119, " ")).isEmpty());
    assertTrue(convert(replace(source, 123, "     ")).isEmpty());
    assertTrue(convert(replace(source, 128, "    ")).isEmpty());
  }

  @Test
  void ignoresProviderZeroFilledUnusedSectors() {
    ArincMsa msa = convert(record('P', "18018002025" + "00000000000".repeat(6))).orElseThrow();
    assertEquals(List.of(new ArincMsaSector(180, 180, 2000, 25)), msa.sectors());
    assertTrue(convert(record('P', "00000000000".repeat(7))).isEmpty());
  }

  @Test
  void modelCopiesSectorListAndRoundTripsBuilder() {
    ArincMsa parsed = convert(record('P', "18018002025")).orElseThrow();
    List<ArincMsaSector> sectors = new ArrayList<>(parsed.sectors());
    ArincMsa copy = parsed.toBuilder().sectors(sectors).build();
    sectors.clear();
    assertEquals(parsed, copy);
    assertEquals(parsed.hashCode(), copy.hashCode());
    assertThrows(UnsupportedOperationException.class, () -> copy.sectors().clear());
  }

  private static java.util.Optional<ArincMsa> convert(String source) {
    return PARSER.parse(source).flatMap(CONVERTER);
  }

  private static String record(char section, String sectors) {
    String source = " ".repeat(132);
    source = replace(source, 0, "SUSA" + section + " KABCK1SABC  K2D A");
    source = replace(source, 38, "0");
    source = replace(source, 42, sectors);
    source = replace(source, 119, "M");
    return replace(source, 123, "123452610");
  }

  private static String replace(String source, int offset, String value) {
    return source.substring(0, offset) + value + source.substring(offset + value.length());
  }
}
