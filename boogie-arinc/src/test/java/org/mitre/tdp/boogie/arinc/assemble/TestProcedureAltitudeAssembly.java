package org.mitre.tdp.boogie.arinc.assemble;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Msa;
import org.mitre.tdp.boogie.PathTerminator;
import org.mitre.tdp.boogie.Procedure;
import org.mitre.tdp.boogie.RequiredNavigationEquipage;
import org.mitre.tdp.boogie.Taa;
import org.mitre.tdp.boogie.Transition;
import org.mitre.tdp.boogie.TransitionType;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.ArincVersion;
import org.mitre.tdp.boogie.arinc.database.ArincDatabaseFactory;
import org.mitre.tdp.boogie.arinc.database.ArincProcedureAltitudeDatabase;
import org.mitre.tdp.boogie.arinc.model.ArincAirport;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.ProcedureLegBuilder;
import org.mitre.tdp.boogie.arinc.v18.field.CustomerAreaCode;
import org.mitre.tdp.boogie.arinc.v18.field.RecordType;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;
import org.mitre.tdp.boogie.arinc.v21.field.ProcedureDesignAircraftCategoryOrType;

import static org.junit.jupiter.api.Assertions.*;

class TestProcedureAltitudeAssembly {

  @Test
  void preservesPointerMultipleCodeThroughEveryParserVersionAndModelCopy() {
    String source = "SUSAP KJFKK6FV13R  V      010ASALTK6EA1E  D    IF CRI K6      22480060        D     03000     18000                 3 DS   154932004";
    char[] chars = source.toCharArray();
    chars[111] = 'B';
    for (ArincVersion version : List.of(ArincVersion.V18, ArincVersion.V19, ArincVersion.V20, ArincVersion.V21, ArincVersion.V22)) {
      var parsed = ArincRecordParser.standard(version.specs()).parse(new String(chars)).orElseThrow();
      ArincProcedureLeg leg = ProcedureLegBuilder.INSTANCE.apply(parsed).build();
      assertEquals("B", leg.centerFixMultipleCode().orElseThrow(), version.name());
      assertEquals(leg, leg.toBuilder().build());
      assertNotEquals(leg, leg.toBuilder().centerFixMultipleCode("A").build());
    }
  }

  @Test
  void resolvesExactOwnerCenterAndMultipleCode() {
    ArincMsa target = msa();
    List<ArincMsa> records = List.of(target,
        target.toBuilder().sectionCode(SectionCode.H).build(),
        target.toBuilder().airportIdentifier("OTHER").build(),
        target.toBuilder().airportIcaoRegion("K2").build(),
        target.toBuilder().centerFixIdentifier("OTHER").build(),
        target.toBuilder().centerFixIcaoRegion("K2").build(),
        target.toBuilder().centerFixSectionCode(SectionCode.H).build(),
        target.toBuilder().centerFixSubSectionCode("G").build(),
        target.toBuilder().multipleCode("B").build());
    var database = new ArincProcedureAltitudeDatabase(records, List.of());
    assertSame(target, database.msaFor(leg().build()).orElseThrow());
  }

  @Test
  void taaAlsoRequiresApproachIdentifierAndSector() {
    ArincTaa target = taa();
    var database = new ArincProcedureAltitudeDatabase(List.of(), List.of(target,
        target.toBuilder().approachIdentifier("R02").build(),
        target.toBuilder().taaSectorIdentifier("L").build(),
        target.toBuilder().sectionCode(SectionCode.H).build(),
        target.toBuilder().airportIdentifier("OTHER").build(),
        target.toBuilder().airportIcaoRegion("K2").build(),
        target.toBuilder().taaIafWaypointIdentifier("OTHER").build()));
    assertSame(target, database.taaFor(taaLeg().build()).orElseThrow());
    assertTrue(database.taaFor(taaLeg().sidStarIdentifier("R03").build()).isEmpty());
  }

  @Test
  void missingAndNonuniqueTargetsRemainUnassigned() {
    ArincProcedureLeg pointer = leg().build();
    var ambiguous = new ArincProcedureAltitudeDatabase(List.of(msa(), msa()), List.of(taa(), taa()));
    assertTrue(ambiguous.msaFor(pointer).isEmpty());
    assertTrue(ambiguous.taaFor(taaLeg().build()).isEmpty());
    var missing = new ArincProcedureAltitudeDatabase(List.of(), List.of());
    assertTrue(missing.msaFor(pointer).isEmpty());
    assertTrue(missing.taaFor(taaLeg().build()).isEmpty());
  }

  @Test
  void taaPopulatedCategoryAndQualifiersMustMatchTheSourceTransition() {
    ArincTaa target = taa().toBuilder().procedureDesignAircraftCategoryOrType(ProcedureDesignAircraftCategoryOrType.A)
        .routeTypeQualifier1("D").routeTypeQualifier2("S").build();
    var database = new ArincProcedureAltitudeDatabase(List.of(), List.of(target,
        target.toBuilder().procedureDesignAircraftCategoryOrType(ProcedureDesignAircraftCategoryOrType.B).build(),
        target.toBuilder().routeTypeQualifier1("P").build(),
        target.toBuilder().routeTypeQualifier2("T").build()));
    ArincProcedureLeg source = taaLeg().categoryOrType("A")
        .routeTypeQualifier1("D").routeTypeQualifier2("S").build();
    assertSame(target, database.taaFor(source).orElseThrow());
    assertTrue(database.taaFor(source.toBuilder().categoryOrType(null).build()).isEmpty());
    assertTrue(database.taaFor(source.toBuilder().routeTypeQualifier1(null).build()).isEmpty());
    assertTrue(database.taaFor(source.toBuilder().routeTypeQualifier2(null).build()).isEmpty());
    assertEquals(taa(), new ArincProcedureAltitudeDatabase(List.of(), List.of(taa())).taaFor(source).orElseThrow());
  }

  @Test
  void msaAndTaaUseTheirOwnPointerLayouts() {
    ArincMsa msa = msa().toBuilder().multipleCode("C").build();
    ArincTaa taa = taa();
    var database = new ArincProcedureAltitudeDatabase(List.of(msa), List.of(taa));
    ArincProcedureLeg msaSource = leg().centerFixMultipleCode("C").build();
    assertSame(msa, database.msaFor(msaSource).orElseThrow());
    assertTrue(database.taaFor(msaSource).isEmpty());
    assertSame(taa, database.taaFor(taaLeg().build()).orElseThrow());
    assertTrue(database.msaFor(taaLeg().build()).isEmpty());
    assertTrue(database.taaFor(taaLeg().centerFixIcaoRegion("K1").build()).isEmpty());
    assertTrue(database.taaFor(taaLeg().centerFixSectionCode(SectionCode.P).build()).isEmpty());
    assertTrue(database.taaFor(taaLeg().centerFixSubSectionCode("C").build()).isEmpty());
  }

  @Test
  void excludesRfArcCentersAndBlankOrIncompletePointers() {
    var database = new ArincProcedureAltitudeDatabase(List.of(msa()), List.of(taa()));
    List<ArincProcedureLeg> invalid = List.of(
        leg().pathTerm(PathTerminator.RF).build(),
        leg().centerFixIdentifier(null).build(),
        leg().centerFixIdentifier("   ").build(),
        leg().centerFixIcaoRegion(null).build(),
        leg().centerFixIcaoRegion("  ").build(),
        leg().centerFixSectionCode(null).build());
    invalid.forEach(source -> assertTrue(database.msaFor(source).isEmpty()));
    List.of(
        taaLeg().pathTerm(PathTerminator.RF).build(),
        taaLeg().centerFixIdentifier(null).build(),
        taaLeg().centerFixIdentifier("   ").build(),
        taaLeg().centerFixMultipleCode(null).build(),
        taaLeg().centerFixMultipleCode(" ").build())
        .forEach(source -> assertTrue(database.taaFor(source).isEmpty()));
  }

  @Test
  void msaMayApplyToSidAndStarTransitions() {
    var database = new ArincProcedureAltitudeDatabase(List.of(msa()), List.of());
    for (String subsection : List.of("D", "E")) {
      assertEquals(msa(), database.msaFor(leg().subSectionCode(subsection).build()).orElseThrow());
    }
    assertTrue(new ArincProcedureAltitudeDatabase(List.of(), List.of(taa()))
        .taaFor(taaLeg().subSectionCode("E").build()).isEmpty());
  }

  @Test
  void blankNavaidSubsectionAndMultipleCodeMatchAbsentValues() {
    ArincMsa target = msa().toBuilder().centerFixSectionCode(SectionCode.D).centerFixSubSectionCode(null).multipleCode(null).build();
    var database = new ArincProcedureAltitudeDatabase(List.of(target), List.of());
    assertSame(target, database.msaFor(leg().centerFixSectionCode(SectionCode.D)
        .centerFixSubSectionCode(null).centerFixMultipleCode(null).build()).orElseThrow());
    assertSame(target, database.msaFor(leg().centerFixSectionCode(SectionCode.D)
        .centerFixSubSectionCode(" ").centerFixMultipleCode(" ").build()).orElseThrow());
  }

  @Test
  void assemblyAttachesResolvedAltitudesDirectlyToTransitions() {
    var assembler = assembler();
    var legs = List.of(leg().build());
    Procedure missing = assembler.assemble(legs, List.of(), List.of()).findFirst().orElseThrow();
    assertTrue(missing.msas().isEmpty());
    assertTrue(missing.taas().isEmpty());
    assertTrue(missing.transitions().iterator().next().msa().isEmpty());
    assertTrue(missing.transitions().iterator().next().taa().isEmpty());
    ArincMsa target = msa();
    Procedure assembled = assembler.assemble(legs, List.of(target), List.of()).findFirst().orElseThrow();
    Msa.Record<?> msa = assertInstanceOf(Msa.Record.class, assembled.transitions().iterator().next().msa().orElseThrow());
    assertSame(target, msa.datum());
    assertEquals(List.of(msa), assembled.msas());
    assertTrue(assembled.taas().isEmpty());
    assertEquals(missing.transitions().iterator().next().legs(), assembled.transitions().iterator().next().legs());
  }

  @Test
  void altitudesApplyOnlyToReferencingTransitions() {
    ArincMsa msa = msa();
    ArincTaa taa = taa();
    var assembler = assembler();
    Procedure assembled = assembler.assemble(List.of(
        leg().transitionIdentifier("ENTRY").build(),
        leg().transitionIdentifier("ENTRY").sequenceNumber(20).pathTerm(PathTerminator.TF).centerFixIdentifier(null).build(),
        leg().transitionIdentifier("SECOND").build(),
        taaLeg().transitionIdentifier("OTHER").build(),
        leg().transitionIdentifier("MISSING").centerFixMultipleCode("Z").build()),
        List.of(msa), List.of(taa)).findFirst().orElseThrow();

    assertEquals(4, assembled.transitions().size());
    Msa.Record<?> entryMsa = assertInstanceOf(Msa.Record.class, transition(assembled, "ENTRY").msa().orElseThrow());
    assertSame(msa, entryMsa.datum());
    assertEquals(entryMsa, transition(assembled, "SECOND").msa().orElseThrow());
    assertTrue(transition(assembled, "ENTRY").taa().isEmpty());
    Taa.Record<?> otherTaa = assertInstanceOf(Taa.Record.class, transition(assembled, "OTHER").taa().orElseThrow());
    assertSame(taa, otherTaa.datum());
    assertTrue(transition(assembled, "OTHER").msa().isEmpty());
    assertTrue(transition(assembled, "MISSING").msa().isEmpty());
    assertTrue(transition(assembled, "MISSING").taa().isEmpty());
    assertEquals(List.of(entryMsa), assembled.msas());
    assertEquals(List.of(otherTaa), assembled.taas());
  }

  @Test
  void laterLegsDoNotSupplyAltitudeReferences() {
    var assembler = assembler();
    Procedure assembled = assembler.assemble(List.of(
        leg().transitionIdentifier("MSA").centerFixIdentifier(null).build(),
        leg().transitionIdentifier("MSA").sequenceNumber(20).build(),
        taaLeg().transitionIdentifier("TAA").centerFixIdentifier(null).build(),
        taaLeg().transitionIdentifier("TAA").sequenceNumber(20).build()),
        List.of(msa()), List.of(taa())).findFirst().orElseThrow();
    assertTrue(assembled.transitions().stream().allMatch(transition -> transition.msa().isEmpty() && transition.taa().isEmpty()));
    assertTrue(assembled.msas().isEmpty());
    assertTrue(assembled.taas().isEmpty());
  }

  @Test
  void embeddedMissedApproachRetainsItsOwnAltitudeReference() {
    ArincMsa msa = msa();
    ArincTaa taa = taa();
    var assembler = assembler();
    Procedure assembled = assembler.assemble(List.of(
        leg().build(), taaLeg().sequenceNumber(20).waypointDescription("  M ").build()),
        List.of(msa), List.of(taa)).findFirst().orElseThrow();
    assertEquals(2, assembled.transitions().size());
    Transition common = assembled.transitions().stream()
        .filter(transition -> transition.transitionType() == TransitionType.COMMON).findFirst().orElseThrow();
    Transition missed = assembled.transitions().stream()
        .filter(transition -> transition.transitionType() == TransitionType.MISSED).findFirst().orElseThrow();
    assertSame(msa, assertInstanceOf(Msa.Record.class, common.msa().orElseThrow()).datum());
    assertTrue(common.taa().isEmpty());
    assertSame(taa, assertInstanceOf(Taa.Record.class, missed.taa().orElseThrow()).datum());
    assertTrue(missed.msa().isEmpty());
  }

  @Test
  void customTransitionStrategyReceivesResolvedAltitude() {
    ArincProcedureLeg source = leg().build();
    ProcedureAssemblyStrategy<List<ArincMsa>, ArincMsa, ArincProcedureLeg, Fix> strategy =
        new ProcedureAssemblyStrategy<>() {
          @Override
          public List<ArincMsa> convertProcedure(ArincProcedureLeg representative,
              RequiredNavigationEquipage equipage, List<ArincMsa> transitions) {
            return transitions;
          }

          @Override
          public ArincMsa convertTransition(ArincProcedureLeg representative,
              TransitionType transitionType, List<ArincProcedureLeg> legs, ArincMsa msa, ArincTaa taa, MagneticVariation procedureDesignMagneticVariation, MagneticVariation airportMagneticVariation) {
            assertSame(source, representative);
            assertEquals(List.of(source), legs);
            assertNull(taa);
            return msa;
          }

          @Override
          public ArincProcedureLeg convertLeg(ArincProcedureLeg leg, Fix associatedFix, Fix recommendedNavaid, Fix centerFix, MagneticVariation procedureDesignMagneticVariation, MagneticVariation airportMagneticVariation) {
            return leg;
          }
        };
    var assembler = ProcedureAssembler.withStrategy(ArincDatabaseFactory.emptyTerminalAreaDatabase(),
        ArincDatabaseFactory.emptyFixDatabase(), FixAssemblyStrategy.standard(), strategy);
    ArincMsa target = msa();
    assertEquals(List.of(target), assembler.assemble(List.of(source), List.of(target), List.of()).findFirst().orElseThrow());
  }

  @Test
  void airportAndHeliportWithSameIdentifierRemainDifferentProcedures() {
    assertEquals(2, ArincProcedureGrouper.INSTANCE.apply(List.of(
        leg().build(), leg().sectionCode(SectionCode.H).build())).size());
  }

  private static Transition transition(Procedure procedure, String identifier) {
    return procedure.transitions().stream()
        .filter(transition -> transition.transitionIdentifier().filter(identifier::equals).isPresent())
        .findFirst().orElseThrow();
  }

  /** Magnetic MSA/TAA bearings convert with the owning airport's variation, so the fixtures include the airport. */
  private static ProcedureAssembler<Procedure> assembler() {
    ArincAirport airport = new ArincAirport.Builder().recordType(RecordType.S).customerAreaCode(CustomerAreaCode.USA)
        .sectionCode(SectionCode.P).airportIdentifier("TEST").airportIcaoRegion("K1")
        .latitude(40.0).longitude(-75.0).magneticVariation(-12.0).fileRecordNumber(1).lastUpdateCycle("2605").build();
    var terminal = ArincDatabaseFactory.newTerminalAreaDatabase(List.of(airport), List.of(), List.of(), List.of(), List.of(),
        List.of(), List.of(), List.of(), List.of(), List.of());
    return ProcedureAssembler.standard(terminal, ArincDatabaseFactory.emptyFixDatabase());
  }

  private static ArincProcedureLeg.Builder leg() {
    return new ArincProcedureLeg.Builder()
        .sectionCode(SectionCode.P).airportIdentifier("TEST").airportIcaoRegion("K1")
        .subSectionCode("F").sidStarIdentifier("R01").routeType("R")
        .sequenceNumber(10).fileRecordNumber(1).pathTerm(PathTerminator.IF)
        .centerFixIdentifier("CNTER").centerFixIcaoRegion("K1")
        .centerFixSectionCode(SectionCode.P).centerFixSubSectionCode("C").centerFixMultipleCode("A");
  }

  private static ArincProcedureLeg.Builder taaLeg() {
    return leg().centerFixMultipleCode("C").centerFixIcaoRegion(null)
        .centerFixSectionCode(null).centerFixSubSectionCode(null);
  }

  private static ArincMsa msa() {
    return ArincMsa.builder()
        .sectionCode(SectionCode.P).airportIdentifier("TEST").airportIcaoRegion("K1").subSectionCode("S")
        .centerFixIdentifier("CNTER").centerFixIcaoRegion("K1")
        .centerFixSectionCode(SectionCode.P).centerFixSubSectionCode("C").multipleCode("A").build();
  }

  private static ArincTaa taa() {
    return ArincTaa.builder()
        .sectionCode(SectionCode.P).airportIdentifier("TEST").airportIcaoRegion("K1").subSectionCode("K")
        .approachIdentifier("R01").taaSectorIdentifier("C")
        .taaIafWaypointIdentifier("CNTER").taaIafWaypointIcaoRegion("K1")
        .taaIafWaypointSectionCode(SectionCode.P).taaIafWaypointSubSectionCode("C").build();
  }
}
