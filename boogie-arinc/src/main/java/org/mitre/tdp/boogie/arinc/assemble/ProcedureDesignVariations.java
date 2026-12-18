package org.mitre.tdp.boogie.arinc.assemble;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.Scope;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;

/**
 * Given the legs of one procedure, returns the design variation that applies to each leg: the leg's own leg-scoped value, else the
 * first procedure-scoped value found on any of the procedure's legs.
 */
final class ProcedureDesignVariations implements Function<List<ArincProcedureLeg>, Function<ArincProcedureLeg, Optional<ArincProcedureDesignVariation>>> {

  static final ProcedureDesignVariations INSTANCE = new ProcedureDesignVariations();

  private ProcedureDesignVariations() {
  }

  @Override
  public Function<ArincProcedureLeg, Optional<ArincProcedureDesignVariation>> apply(List<ArincProcedureLeg> legs) {
    Optional<ArincProcedureDesignVariation> procedure = legs.stream()
        .flatMap(leg -> leg.procedureDesignVariation().stream())
        .filter(variation -> Scope.PROCEDURE.equals(variation.scope()))
        .findFirst();
    return leg -> leg.procedureDesignVariation()
        .filter(variation -> variation.scope() == Scope.LEG).or(() -> procedure);
  }
}
