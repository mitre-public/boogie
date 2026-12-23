package org.mitre.tdp.boogie.arinc.v18;

import static java.util.Objects.requireNonNull;
import static org.mitre.tdp.boogie.arinc.ValidationHelper.containsParsedField;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Validates complete sectors without silently dropping malformed populated sectors.
 */
public final class MsaValidator implements Predicate<ArincRecord> {

  private static final Logger LOG = LoggerFactory.getLogger(MsaValidator.class);
  private static final List<String> SECTOR_FIELDS = List.of("sectorBearingBegin", "sectorBearingEnd", "sectorMinimumAltitude", "sectorRadius");
  private static final String ZERO_FILLED_SECTOR = "0".repeat(MsaSpec.SECTOR_LENGTH);
  private final BiConsumer<ArincRecord, String> missingFieldConsumer;

  public MsaValidator() {
    this((record, field) -> LOG.debug("Missing required field {} in record {}.", field, record.rawRecord()));
  }

  public MsaValidator(BiConsumer<ArincRecord, String> missingFieldConsumer) {
    this.missingFieldConsumer = requireNonNull(missingFieldConsumer);
  }

  @Override
  public boolean test(ArincRecord record) {
    return isCorrectSectionSubSection(record)
        && containsParsedField(record, "recordType", missingFieldConsumer)
        && containsParsedField(record, "customerAreaCode", missingFieldConsumer)
        && containsParsedField(record, "airportIdentifier", missingFieldConsumer)
        && containsParsedField(record, "airportIcaoRegion", missingFieldConsumer)
        && containsParsedField(record, "centerFixIdentifier", missingFieldConsumer)
        && containsParsedField(record, "centerFixIcaoRegion", missingFieldConsumer)
        && containsParsedField(record, "centerFixSectionCode", missingFieldConsumer)
        && containsParsedField(record, "magneticTrueIndicator", missingFieldConsumer)
        && containsParsedField(record, "fileRecordNumber", missingFieldConsumer)
        && containsParsedField(record, "lastUpdatedCycle", missingFieldConsumer)
        && IntStream.rangeClosed(1, MsaSpec.SECTOR_COUNT).anyMatch(index -> hasSector(record, index))
        && IntStream.rangeClosed(1, MsaSpec.SECTOR_COUNT).allMatch(index -> !hasSector(record, index) || validSector(record, index));
  }

  private boolean validSector(ArincRecord record, int index) {
    return SECTOR_FIELDS.stream().allMatch(field -> containsParsedField(record, field + index, missingFieldConsumer));
  }

  /** Some providers zero-fill unused sector slots instead of leaving them blank. */
  static boolean hasSector(ArincRecord record, int index) {
    String raw = record.rawRecord();
    int offset = MsaSpec.FIRST_SECTOR_OFFSET + (index - 1) * MsaSpec.SECTOR_LENGTH;
    return !raw.startsWith(ZERO_FILLED_SECTOR, offset)
        && !raw.substring(offset, offset + MsaSpec.SECTOR_LENGTH).isBlank();
  }

  public static boolean isCorrectSectionSubSection(ArincRecord record) {
    return record.<SectionCode>optionalField("sectionCode")
        .filter(section -> section == SectionCode.P || section == SectionCode.H).isPresent()
        && record.<String>optionalField("subSectionCode").filter("S"::equals).isPresent();
  }
}
