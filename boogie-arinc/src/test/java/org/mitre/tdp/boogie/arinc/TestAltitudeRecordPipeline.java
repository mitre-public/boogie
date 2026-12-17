package org.mitre.tdp.boogie.arinc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mitre.tdp.boogie.arinc.v18.TestAirportSpec.KJFK;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mitre.caasd.commons.Course;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Msa;
import org.mitre.tdp.boogie.Procedure;
import org.mitre.tdp.boogie.Taa;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincRecordConverterFactory;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.util.TrueCourses;

class TestAltitudeRecordPipeline {

  /** The CRI VOR the fixture leg's theta and rho reference, from FAA CIFP 2610. */
  private static final String CRI = "SUSAD        CRI   K6011230VDTW N40364489W073534007    N40364490W073534000W0110000040     NARCANARSIE                      250682308";

  @ParameterizedTest
  @EnumSource(value = ArincVersion.class, names = "V18_AIRSPACE", mode = EnumSource.Mode.EXCLUDE)
  void msaReachesMapperAndSnapshot(ArincVersion version) {
    String raw = msa();
    ArincRecord record = ArincRecordParser.standard(version.specs()).parse(raw).orElseThrow();
    var mapper = ArincRecordConverterFactory.mapperForVersion(version);
    var consumer = ArincRecordConverterFactory.consumerForVersion(version);
    consumer.accept(record);
    consumer.accept(record);
    var snapshot = consumer.snapshot();
    var mapped = assertInstanceOf(ArincMsa.class, mapper.apply(record).orElseThrow());
    assertEquals(List.of(mapped), snapshot.arincMsas());
    assertThrows(UnsupportedOperationException.class, () -> snapshot.arincMsas().clear());

    var output = OneshotRecordParser.standard(version).assembleFrom(stream(raw));
    assertTrue(output.procedures().isEmpty(), "An unreferenced MSA does not create a procedure");
  }

  @Test
  void oneshotAttachesMsaThroughTheProcedureReference() {
    // Existing IF fixture with an explicit MSA center and multiple-code pointer in columns 107–115.
    StringBuilder leg = new StringBuilder("SUSAP KJFKK6FV13R  V      010ASALTK6EA1E  D    IF CRI K6      22480060        D     03000     18000                 3 DS   154932004");
    put(leg, 107, "RW13RAK6PG");
    String raw = msa();
    ArincRecord record = ArincRecordParser.standard(ArincVersion.V18.specs()).parse(raw).orElseThrow();
    var mapped = assertInstanceOf(ArincMsa.class,
        ArincRecordConverterFactory.mapperForVersion(ArincVersion.V18).apply(record).orElseThrow());
    // The airport record supplies the variation for the leg's magnetic theta.
    var output = OneshotRecordParser.standard(ArincVersion.V18).assembleFrom(stream(KJFK + "\n" + CRI + "\n" + leg + "\n" + raw));
    Procedure procedure = output.procedures().iterator().next();
    Msa.Record<?> msa = assertInstanceOf(Msa.Record.class, procedure.transitions().iterator().next().msa().orElseThrow());
    assertEquals(mapped, msa.datum());
    assertEquals(List.of(msa), procedure.msas());
    assertEquals("RW13R", msa.centerFixIdentifier());
    assertTrue(msa.trueBearings());
    assertEquals(Course.ofDegrees(180), msa.sectors().get(0).sectorBearingBegin());
    assertEquals(Course.ofDegrees(180), msa.sectors().get(0).sectorBearingEnd());
    assertEquals(3000, msa.sectors().get(0).sectorAltitude());
    assertEquals(25, msa.sectors().get(0).sectorRadius());
    assertEquals("V13R", procedure.procedureIdentifier());
    assertEquals(1, procedure.transitions().size());
  }

  @ParameterizedTest
  @EnumSource(value = ArincVersion.class, names = "V18_AIRSPACE", mode = EnumSource.Mode.EXCLUDE)
  void taaReachesMapperSnapshotAndAssembledProcedure(ArincVersion version) {
    String raw = taa(version);
    var parser = ArincRecordParser.standard(version.specs());
    var record = parser.parse(raw).orElseThrow();
    var consumer = ArincRecordConverterFactory.consumerForVersion(version);
    consumer.accept(record);
    consumer.accept(record);
    var mapped = assertInstanceOf(ArincTaa.class,
        ArincRecordConverterFactory.mapperForVersion(version).apply(record).orElseThrow());
    assertEquals(List.of(mapped), consumer.snapshot().arincTaas());

    StringBuilder leg = new StringBuilder("SUSAP KJFKK6FV13R  V      010ASALTK6EA1E  D    IF CRI K6      22480060        D     03000     18000                 3 DS   154932004");
    put(leg, 107, "IAFIXC    ");
    // Magnetic TAA bearings convert with the airport's variation (KJFK publishes W013).
    var output = OneshotRecordParser.standard(version).assembleFrom(stream(KJFK + "\n" + CRI + "\n" + leg + "\n" + raw));
    Procedure procedure = output.procedures().iterator().next();
    Taa.Record<?> taa = assertInstanceOf(Taa.Record.class, procedure.transitions().iterator().next().taa().orElseThrow());
    assertEquals(mapped, taa.datum());
    assertEquals(List.of(taa), procedure.taas());
    assertEquals("IAFIX", taa.taaIafWaypointIdentifier());
    assertEquals("C", taa.taaSectorIdentifier());
    assertEquals(mapped.sectorBearingWaypointIdentifier(), taa.sectorBearingWaypointIdentifier());
    assertFalse(taa.trueBearings());
    MagneticVariation kjfk = MagneticVariation.ofDegrees(-13.0);
    assertEquals(TrueCourses.fromMagnetic(mapped.sectors().get(0).sectorBearingBegin(), kjfk), taa.sectors().get(0).sectorBearingBegin());
    assertEquals(TrueCourses.fromMagnetic(mapped.sectors().get(0).sectorBearingEnd(), kjfk), taa.sectors().get(0).sectorBearingEnd());
    assertEquals(3200, taa.sectors().get(0).sectorAltitude());
    assertFalse(taa.sectors().get(0).procedureTurn());
  }

  @Test
  void airspaceOnlyVersionDoesNotParseAltitudeRecords() {
    assertTrue(ArincRecordParser.standard(ArincVersion.V18_AIRSPACE.specs()).parse(msa()).isEmpty());
  }

  private static ByteArrayInputStream stream(String value) {
    return new ByteArrayInputStream(value.getBytes(StandardCharsets.US_ASCII));
  }

  private static String msa() {
    StringBuilder record = new StringBuilder(" ".repeat(132));
    put(record, 1, "SUSAP KJFKK6S");
    put(record, 14, "RW13RK6PGA");
    put(record, 39, "0");
    put(record, 43, "18018003025");
    put(record, 120, "T");
    put(record, 124, "000012612");
    return record.toString();
  }

  private static String taa(ArincVersion version) {
    StringBuilder record = new StringBuilder(" ".repeat(132));
    put(record, 1, "SUSAP KJFKK6KV13R  ");
    if (version == ArincVersion.V18 || version == ArincVersion.V18_NAV) {
      put(record, 20, "CNOPT");
      put(record, 30, "IAFIXK6PC0");
      put(record, 41, "M3011350010032");
    } else {
      put(record, 20, "IAFIXK6PCC0");
      put(record, 33, "3500100323011N");
      put(record, 120, "M");
      if (version == ArincVersion.V21 || version == ArincVersion.V21_NAV
          || version == ArincVersion.V22 || version == ArincVersion.V22_NAV) {
        put(record, 103, "CENFXK6PC");
      }
    }
    put(record, 124, "000022612");
    return record.toString();
  }

  private static void put(StringBuilder record, int column, String value) {
    record.replace(column - 1, column - 1 + value.length(), value);
  }
}
