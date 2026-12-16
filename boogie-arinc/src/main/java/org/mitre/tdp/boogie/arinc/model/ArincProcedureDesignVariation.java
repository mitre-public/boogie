package org.mitre.tdp.boogie.arinc.model;

import static org.mitre.tdp.boogie.arinc.v20.ProcedurePrimaryExtensionSpec.SCOPE_FIELD;
import static org.mitre.tdp.boogie.arinc.v20.ProcedurePrimaryExtensionSpec.VARIATION_FIELD;

import java.util.Optional;

import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.v18.field.CustomerAreaCode;
import org.mitre.tdp.boogie.arinc.v18.field.RecordType;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

/** Procedure design variation from an ARINC SID, STAR, or approach primary extension. */
public record ArincProcedureDesignVariation(LegKey leg, Scope scope, Value value) {

  public enum Scope { PROCEDURE, LEG }

  public record Value(MagneticVariation variation, boolean trueNorth) {}

  public static boolean isExtension(ArincRecord record) {
    return record.specForField(VARIATION_FIELD).isPresent();
  }

  public static Optional<ArincProcedureDesignVariation> fromRecord(ArincRecord record) {
    if (!isExtension(record)) {
      return Optional.empty();
    }
    return record.<String>optionalField(SCOPE_FIELD)
        .filter(scope -> scope.equals("P") || scope.equals("L"))
        .flatMap(scope -> record.<Double>optionalField(VARIATION_FIELD)
            .filter(degrees -> Math.abs(degrees) <= 180.0)
            .flatMap(degrees -> LegKey.fromRecord(record).map(key -> new ArincProcedureDesignVariation(key,
                "P".equals(scope) ? Scope.PROCEDURE : Scope.LEG,
                new Value(MagneticVariation.ofDegrees(degrees), record.rawField(VARIATION_FIELD).charAt(0) == 'T')))));
  }

  public record ProcedureKey(RecordType recordType, CustomerAreaCode customerAreaCode, SectionCode sectionCode,
                             String airportIdentifier, String region, String subsection, String procedureIdentifier) {
    public static ProcedureKey of(ArincProcedureLeg leg) {
      return new ProcedureKey(leg.recordType(), leg.customerAreaCode().orElse(null), leg.sectionCode(),
          leg.airportIdentifier(), leg.airportIcaoRegion(), leg.subSectionCode().orElse(null), leg.sidStarIdentifier());
    }
  }

  /** Primary record identity, including the route qualifiers that are repeated on its extensions. */
  public record LegKey(ProcedureKey procedure, String routeType, String transitionIdentifier, String categoryOrType,
                       int sequenceNumber, String fixIdentifier, String fixRegion, SectionCode fixSection, String fixSubsection,
                       String qualifier1, String qualifier2, String qualifier3) {

    public static LegKey of(ArincProcedureLeg leg) {
      return new LegKey(ProcedureKey.of(leg), leg.routeType(), leg.transitionIdentifier().orElse(null),
          leg.categoryOrType().orElse(null), leg.sequenceNumber(), leg.fixIdentifier().orElse(null),
          leg.fixIcaoRegion().orElse(null), leg.fixSectionCode().orElse(null), leg.fixSubSectionCode().orElse(null),
          leg.routeTypeQualifier1().orElse(null), leg.routeTypeQualifier2().orElse(null), leg.routeTypeQualifier3().orElse(null));
    }

    private static Optional<LegKey> fromRecord(ArincRecord record) {
      var recordType = record.<RecordType>optionalField("recordType");
      var airport = record.<String>optionalField("airportIdentifier");
      var region = record.<String>optionalField("airportIcaoRegion");
      var procedure = record.<String>optionalField("sidStarIdentifier");
      var routeType = record.<String>optionalField("routeType");
      var sequence = record.<Integer>optionalField("sequenceNumber");
      if (recordType.isEmpty() || airport.isEmpty() || region.isEmpty() || procedure.isEmpty()
          || routeType.isEmpty() || sequence.isEmpty()) {
        return Optional.empty();
      }
      ProcedureKey procedureKey = new ProcedureKey(recordType.get(), record.<CustomerAreaCode>optionalField("customerAreaCode").orElse(null),
          record.requiredField("sectionCode"), airport.get(), region.get(), record.requiredField("subSectionCode"), procedure.get());
      return Optional.of(new LegKey(procedureKey, routeType.get(), record.<String>optionalField("transitionIdentifier").orElse(null),
          record.<Enum<?>>optionalField("procedureDesignAircraftCategoryOrType").map(Enum::name).orElse(null),
          sequence.get(), record.<String>optionalField("fixIdentifier").orElse(null), record.<String>optionalField("fixIcaoRegion").orElse(null),
          record.<SectionCode>optionalField("fixSectionCode").orElse(null), record.<String>optionalField("fixSubSectionCode").orElse(null),
          record.<String>optionalField("routeTypeQualifier1").orElse(null), record.<String>optionalField("routeTypeQualifier2").orElse(null),
          record.<String>optionalField("routeTypeQualifier3").orElse(null)));
    }
  }
}
