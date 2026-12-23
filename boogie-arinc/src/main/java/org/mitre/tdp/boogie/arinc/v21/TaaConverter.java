package org.mitre.tdp.boogie.arinc.v21;

import static java.util.Objects.requireNonNull;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.TaaBuilder;
import org.mitre.tdp.boogie.arinc.v21.field.ProcedureDesignAircraftCategoryOrType;

public final class TaaConverter implements Function<ArincRecord, Optional<ArincTaa>> {

  private static final Predicate<ArincRecord> isInvalidRecord = new TaaValidator().negate();

  @Override
  public Optional<ArincTaa> apply(ArincRecord record) {
    requireNonNull(record, "Cannot convert null arinc records.");
    if (isInvalidRecord.test(record)) {
      return Optional.empty();
    }
    return Optional.of(TaaBuilder.INSTANCE.apply(record)
        .sectorBearingWaypointIdentifier(record.requiredField("sectorBearingReferenceWaypointIdentifier"))
        .sectorBearingWaypointIcaoRegion(record.requiredField("sectorBearingReferenceWaypointIcaoRegion"))
        .sectorBearingWaypointSectionCode(record.requiredField("sectorBearingReferenceWaypointSectionCode"))
        .sectorBearingWaypointSubSectionCode(record.requiredField("sectorBearingReferenceWaypointSubSectionCode"))
        .procedureDesignAircraftCategoryOrType(record.<ProcedureDesignAircraftCategoryOrType>optionalField("procedureDesignAircraftCategoryOrType").orElse(null))
        .routeTypeQualifier1(record.<String>optionalField("routeTypeQualifier1").orElse(null))
        .routeTypeQualifier2(record.<String>optionalField("routeTypeQualifier2").orElse(null))
        .sectors(IntStream.rangeClosed(1, 5)
            .filter(index -> org.mitre.tdp.boogie.arinc.v19.TaaValidator.hasSector(record, index))
            .mapToObj(index -> TaaBuilder.sector(record, index, record.requiredField("sectorProcedureTurnIndicator" + index)))
            .toList())
        .build());
  }
}
