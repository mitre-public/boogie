package org.mitre.tdp.boogie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ProcedureAltitudeTest {

  private static final Msa MSA = Msa.builder().centerFixIdentifier("CENTER").build();
  private static final Taa TAA = Taa.builder()
      .taaIafWaypointIdentifier("IAF")
      .taaSectorIdentifier("C")
      .sectorBearingWaypointIdentifier("IF")
      .trueBearings(true)
      .build();

  @Test
  void transitionCopyPreservesAltitudeReferences() {
    Transition.Standard transition = Transition.builder()
        .transitionIdentifier("IAF")
        .transitionType(TransitionType.APPROACH)
        .categoryOrTypes(Set.of(CategoryOrType.CAT_A))
        .msa(MSA)
        .taa(TAA)
        .build();

    Transition.Standard copy = transition.toBuilder().build();

    assertSame(MSA, copy.msa().orElseThrow());
    assertSame(TAA, copy.taa().orElseThrow());
    assertEquals(transition, copy);
    assertEquals(transition.hashCode(), copy.hashCode());
    assertNotEquals(transition, copy.toBuilder().msa(null).build());
    assertNotEquals(transition, copy.toBuilder().taa(null).build());
    assertTrue(copy.toBuilder().msa(null).build().msa().isEmpty());
    assertTrue(copy.toBuilder().taa(null).build().taa().isEmpty());
  }

  @Test
  void transitionRecordDelegatesAltitudeReferences() {
    Transition transition = Transition.record("source", Transition.builder()
        .transitionType(TransitionType.APPROACH)
        .msa(MSA)
        .taa(TAA)
        .build());

    assertSame(MSA, transition.msa().orElseThrow());
    assertSame(TAA, transition.taa().orElseThrow());
  }

  @Test
  void procedureAltitudeQueriesFollowItsVisibleTransitions() {
    Transition approach = Transition.builder()
        .transitionType(TransitionType.APPROACH)
        .msa(MSA)
        .taa(TAA)
        .build();
    Transition common = Transition.builder()
        .transitionType(TransitionType.COMMON)
        .msa(MSA)
        .build();
    Procedure procedure = Procedure.record("source", Procedure.builder()
        .procedureIdentifier("R01")
        .airportIdentifier("KAPT")
        .procedureType(ProcedureType.APPROACH)
        .requiredNavigationEquipage(RequiredNavigationEquipage.RNAV)
        .transitions(List.of(approach, common))
        .build());

    assertEquals(List.of(MSA), procedure.msas());
    assertEquals(List.of(TAA), procedure.taas());

    Procedure commonOnly = Procedure.maskTransitions(procedure, transition -> transition.transitionType() == TransitionType.APPROACH);
    assertEquals(List.of(MSA), commonOnly.msas());
    assertTrue(commonOnly.taas().isEmpty());

    Procedure noTransitions = Procedure.maskTransitions(procedure, transition -> true);
    assertTrue(noTransitions.msas().isEmpty());
    assertTrue(noTransitions.taas().isEmpty());
  }

  @Test
  void absentAltitudeReferencesRemainEmpty() {
    Transition transition = Transition.builder().transitionType(TransitionType.COMMON).build();

    assertTrue(transition.msa().isEmpty());
    assertTrue(transition.taa().isEmpty());
  }
}
