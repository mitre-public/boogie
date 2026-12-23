package org.mitre.tdp.boogie.arinc.assemble;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.LevelsOfService;
import org.mitre.tdp.boogie.Transition;
import org.mitre.tdp.boogie.TransitionType;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

class TestTransitionLevelsOfService {

  private static final ArincProcedureLeg REPRESENTATIVE = new ArincProcedureLeg.Builder().fileRecordNumber(1).sequenceNumber(10)
      .sectionCode(SectionCode.P).subSectionCode("F").airportIdentifier("KABC").airportIcaoRegion("K6").sidStarIdentifier("R04").build();

  private static Transition convert(LevelsOfService levels) {
    return ProcedureAssemblyStrategy.standard().convertTransition(REPRESENTATIVE, TransitionType.COMMON, List.of(), null, null, levels, null, null);
  }

  @Test
  void theFinalApproachCarriesItsLevelsOfService() {
    LevelsOfService levels = new LevelsOfService.RnpApch(List.of("LPV", "LNAV"), Optional.of(true), Optional.empty());
    assertEquals(Optional.of(levels), convert(levels).levelsOfService());
  }

  @Test
  void aTransitionWithoutAContinuationHasNone() {
    assertEquals(Optional.empty(), convert(null).levelsOfService());
  }
}
