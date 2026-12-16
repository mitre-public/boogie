package org.mitre.tdp.boogie.arinc.assemble;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.LegKey;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.ProcedureKey;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.Scope;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.Value;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Resolves procedure and leg design variation against the primary legs retained for assembly. */
final class ProcedureDesignVariations {

  private static final Logger LOG = LoggerFactory.getLogger(ProcedureDesignVariations.class);

  private final Map<LegKey, Optional<Value>> procedureValues = new HashMap<>();
  private final Map<LegKey, Optional<Value>> legValues = new HashMap<>();

  ProcedureDesignVariations(Collection<ArincProcedureDesignVariation> extensions) {
    for (ArincProcedureDesignVariation extension : extensions) {
      var index = extension.scope() == Scope.PROCEDURE ? procedureValues : legValues;
      index.merge(extension.leg(), Optional.of(extension.value()), ProcedureDesignVariations::consistentValue);
    }
  }

  Function<ArincProcedureLeg, Optional<Value>> forProcedure(List<ArincProcedureLeg> legs) {
    if (procedureValues.isEmpty() && legValues.isEmpty()) {
      return leg -> Optional.empty();
    }
    Map<ProcedureKey, Optional<Value>> shared = procedureVariation(legs);
    return leg -> {
      LegKey key = LegKey.of(leg);
      Optional<Value> specific = legValues.get(key);
      return specific == null ? shared.getOrDefault(key.procedure(), Optional.empty()) : specific;
    };
  }

  private Map<ProcedureKey, Optional<Value>> procedureVariation(List<ArincProcedureLeg> legs) {
    if (procedureValues.isEmpty()) {
      return Map.of();
    }
    Map<ProcedureKey, Optional<Value>> shared = new HashMap<>();
    for (ArincProcedureLeg leg : legs) {
      LegKey key = LegKey.of(leg);
      Optional<Value> declared = procedureValues.get(key);
      if (declared != null) {
        shared.merge(key.procedure(), declared, ProcedureDesignVariations::consistentValue);
      }
    }
    shared.forEach((key, value) -> {
      if (value.isEmpty()) {
        LOG.warn("Conflicting procedure design magnetic variations for {}", key);
      }
    });
    return shared;
  }

  private static Optional<Value> consistentValue(Optional<Value> first, Optional<Value> second) {
    return first.equals(second) ? first : Optional.empty();
  }
}
