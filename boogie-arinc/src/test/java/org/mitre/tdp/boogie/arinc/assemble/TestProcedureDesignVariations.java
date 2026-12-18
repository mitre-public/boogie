package org.mitre.tdp.boogie.arinc.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.Scope;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;

class TestProcedureDesignVariations {

  private static final ArincProcedureDesignVariation PROCEDURE = variation(Scope.PROCEDURE, 12.0);
  private static final ArincProcedureDesignVariation OTHER_PROCEDURE = variation(Scope.PROCEDURE, 99.0);
  private static final ArincProcedureDesignVariation LEG = variation(Scope.LEG, -8.0);

  private static ArincProcedureDesignVariation variation(Scope scope, double degrees) {
    return new ArincProcedureDesignVariation(scope, MagneticVariation.ofDegrees(degrees), false);
  }

  private static ArincProcedureLeg leg(int sequence, ArincProcedureDesignVariation variation) {
    return new ArincProcedureLeg.Builder().sequenceNumber(sequence).fileRecordNumber(sequence).procedureDesignVariation(variation).build();
  }

  @Test
  void aLegScopedValueAppliesToItsOwnLegAndTheProcedureValueToTheRest() {
    ArincProcedureLeg withProcedure = leg(10, PROCEDURE);
    ArincProcedureLeg withLeg = leg(20, LEG);
    ArincProcedureLeg without = leg(30, null);
    var variations = ProcedureDesignVariations.INSTANCE.apply(List.of(withProcedure, withLeg, without));
    assertAll(
        () -> assertEquals(Optional.of(PROCEDURE), variations.apply(withProcedure)),
        () -> assertEquals(Optional.of(LEG), variations.apply(withLeg)),
        () -> assertEquals(Optional.of(PROCEDURE), variations.apply(without), "a procedure value declared on another leg")
    );
  }

  @Test
  void theFirstProcedureValueWins() {
    ArincProcedureLeg first = leg(10, PROCEDURE);
    ArincProcedureLeg second = leg(20, OTHER_PROCEDURE);
    var variations = ProcedureDesignVariations.INSTANCE.apply(List.of(first, second));
    assertEquals(Optional.of(PROCEDURE), variations.apply(second));
  }

  @Test
  void noValuesMeansNoVariation() {
    ArincProcedureLeg leg = leg(10, null);
    assertEquals(Optional.empty(), ProcedureDesignVariations.INSTANCE.apply(List.of(leg)).apply(leg));
  }
}
