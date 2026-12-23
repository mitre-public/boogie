package org.mitre.tdp.boogie.arinc.v21;

import static java.util.Objects.requireNonNull;
import static org.mitre.tdp.boogie.arinc.ValidationHelper.containsParsedField;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TaaValidator implements Predicate<ArincRecord> {

  private static final Logger LOG = LoggerFactory.getLogger(TaaValidator.class);

  private final org.mitre.tdp.boogie.arinc.v18.TaaValidator common;
  private final org.mitre.tdp.boogie.arinc.v19.TaaValidator sectors;
  private final BiConsumer<ArincRecord, String> missingFieldConsumer;

  public TaaValidator() {
    this((record, field) -> LOG.debug("Missing or invalid field {} in record {}.", field, record.rawRecord()));
  }

  public TaaValidator(BiConsumer<ArincRecord, String> missingFieldConsumer) {
    this.missingFieldConsumer = requireNonNull(missingFieldConsumer);
    this.common = new org.mitre.tdp.boogie.arinc.v18.TaaValidator(missingFieldConsumer);
    this.sectors = new org.mitre.tdp.boogie.arinc.v19.TaaValidator(missingFieldConsumer);
  }

  @Override
  public boolean test(ArincRecord record) {
    return common.hasRequiredFields(record)
        && containsParsedField(record, "sectorBearingReferenceWaypointIdentifier", missingFieldConsumer)
        && containsParsedField(record, "sectorBearingReferenceWaypointIcaoRegion", missingFieldConsumer)
        && containsParsedField(record, "sectorBearingReferenceWaypointSectionCode", missingFieldConsumer)
        && containsParsedField(record, "sectorBearingReferenceWaypointSubSectionCode", missingFieldConsumer)
        && List.of("procedureDesignAircraftCategoryOrType", "routeTypeQualifier1", "routeTypeQualifier2").stream()
            .allMatch(field -> record.rawField(field).isBlank() || containsParsedField(record, field, missingFieldConsumer))
        && sectors.validSectors(record, 5);
  }
}
