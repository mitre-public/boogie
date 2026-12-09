package org.mitre.tdp.boogie.arinc.v18;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static java.util.Objects.requireNonNull;
import static org.mitre.tdp.boogie.arinc.ValidationHelper.containsParsedField;

/** Validates all occupied sectors, rejecting partial sectors instead of silently dropping their data. */
public final class TaaValidator implements Predicate<ArincRecord> {
  private static final Logger LOG = LoggerFactory.getLogger(TaaValidator.class);
  private static final List<String> SECTOR_FIELDS = List.of(
      "sectorBearingBegin", "sectorBearingEnd", "sectorMinimumAltitude", "sectorRadiusStart", "sectorRadiusEnd");

  private final BiConsumer<ArincRecord, String> missingFieldConsumer;

  public TaaValidator() {
    this((record, field) -> LOG.debug("Missing or invalid field {} in record {}.", field, record.rawRecord()));
  }

  public TaaValidator(BiConsumer<ArincRecord, String> missingFieldConsumer) {
    this.missingFieldConsumer = requireNonNull(missingFieldConsumer);
  }

  @Override
  public boolean test(ArincRecord record) {
    return hasRequiredFields(record)
        && containsParsedField(record, "procedureTurnIndicator", missingFieldConsumer)
        && IntStream.rangeClosed(1, 6).anyMatch(index -> hasSector(record, index))
        && IntStream.rangeClosed(1, 6).allMatch(index -> !hasSector(record, index) || validSector(record, index));
  }

  public boolean hasRequiredFields(ArincRecord record) {
    return isCorrectSectionSubSection(record)
        && containsParsedField(record, "recordType", missingFieldConsumer)
        && containsParsedField(record, "customerAreaCode", missingFieldConsumer)
        && containsParsedField(record, "airportIdentifier", missingFieldConsumer)
        && containsParsedField(record, "airportIcaoRegion", missingFieldConsumer)
        && containsParsedField(record, "approachIdentifier", missingFieldConsumer)
        && containsParsedField(record, "taaSectorIdentifier", missingFieldConsumer)
        && containsParsedField(record, "taaIafWaypointIdentifier", missingFieldConsumer)
        && containsParsedField(record, "taaIafWaypointIcaoRegion", missingFieldConsumer)
        && containsParsedField(record, "taaIafWaypointSectionCode", missingFieldConsumer)
        && containsParsedField(record, "taaIafWaypointSubSectionCode", missingFieldConsumer)
        && containsParsedField(record, "magneticTrueIndicator", missingFieldConsumer)
        && containsParsedField(record, "fileRecordNumber", missingFieldConsumer)
        && containsParsedField(record, "lastUpdatedCycle", missingFieldConsumer);
  }

  public boolean validSector(ArincRecord record, int index) {
    return SECTOR_FIELDS.stream().allMatch(field -> containsParsedField(record, field + index, missingFieldConsumer))
        && hasInwardRadii(record, index);
  }

  private boolean hasInwardRadii(ArincRecord record, int index) {
    if (record.<Integer>requiredField("sectorRadiusStart" + index) >= record.<Integer>requiredField("sectorRadiusEnd" + index)) {
      return true;
    }
    missingFieldConsumer.accept(record, "sectorRadiusStart" + index);
    return false;
  }

  public static boolean hasSector(ArincRecord record, int index) {
    return SECTOR_FIELDS.stream().anyMatch(field -> !record.rawField(field + index).isBlank());
  }

  public static boolean isCorrectSectionSubSection(ArincRecord record) {
    return record.<SectionCode>optionalField("sectionCode").filter(section -> section == SectionCode.P || section == SectionCode.H).isPresent()
        && record.<String>optionalField("subSectionCode").filter("K"::equals).isPresent();
  }
}
