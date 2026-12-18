package org.mitre.tdp.boogie.arinc.model;

import static java.util.Objects.requireNonNull;
import static org.mitre.tdp.boogie.arinc.v20.ProcedurePrimaryExtensionSpec.SCOPE_FIELD;
import static org.mitre.tdp.boogie.arinc.v20.ProcedurePrimaryExtensionSpec.VARIATION_FIELD;

import java.io.Serializable;
import java.util.Optional;

import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.ArincContinuations;
import org.mitre.tdp.boogie.arinc.ArincRecord;

/**
 * Procedure design variation from an ARINC SID, STAR, or approach primary extension (a continuation record with application type
 * {@code E}). It belongs to the procedure leg whose primary record the extension continues; {@link ArincContinuations} identifies
 * that leg, and {@link ArincProcedureLeg#procedureDesignVariation()} carries the value once joined.
 *
 * @param scope     whether the value applies to the whole procedure or only this leg
 * @param variation the variation the procedure was designed with; zero for a true-north design
 * @param trueNorth whether the procedure, or leg, was designed in true north ({@code T0000})
 */
public record ArincProcedureDesignVariation(Scope scope, MagneticVariation variation, boolean trueNorth) implements Serializable {

  public enum Scope { PROCEDURE, LEG}

  public ArincProcedureDesignVariation {
    requireNonNull(scope);
    requireNonNull(variation);
  }

  public static boolean isExtension(ArincRecord record) {
    return record.specForField(VARIATION_FIELD).isPresent();
  }

  /**
   * The design variation an extension record declares, if it is one and declares a valid value and scope.
   */
  public static Optional<ArincProcedureDesignVariation> fromRecord(ArincRecord record) {
    if (!isExtension(record)) {
      return Optional.empty();
    }
    return record.<String>optionalField(SCOPE_FIELD)
        .filter(scope -> scope.equals("P") || scope.equals("L"))
        .flatMap(scope -> record.<Double>optionalField(VARIATION_FIELD)
            .filter(degrees -> Math.abs(degrees) <= 180.0)
            .map(degrees -> new ArincProcedureDesignVariation("P".equals(scope) ? Scope.PROCEDURE : Scope.LEG,
                MagneticVariation.ofDegrees(degrees), record.rawField(VARIATION_FIELD).charAt(0) == 'T')));
  }
}
