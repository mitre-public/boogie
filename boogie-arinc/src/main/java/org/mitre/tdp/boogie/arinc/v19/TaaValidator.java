package org.mitre.tdp.boogie.arinc.v19;

import static java.util.Objects.requireNonNull;
import static org.mitre.tdp.boogie.arinc.ValidationHelper.containsParsedField;

import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TaaValidator implements Predicate<ArincRecord> {

  private static final Logger LOG = LoggerFactory.getLogger(TaaValidator.class);

  private final org.mitre.tdp.boogie.arinc.v18.TaaValidator common;
  private final BiConsumer<ArincRecord, String> missingFieldConsumer;

  public TaaValidator() {
    this((record, field) -> LOG.debug("Missing or invalid field {} in record {}.", field, record.rawRecord()));
  }

  public TaaValidator(BiConsumer<ArincRecord, String> missingFieldConsumer) {
    this.missingFieldConsumer = requireNonNull(missingFieldConsumer);
    this.common = new org.mitre.tdp.boogie.arinc.v18.TaaValidator(missingFieldConsumer);
  }

  @Override
  public boolean test(ArincRecord record) {
    return common.hasRequiredFields(record) && validSectors(record, 6);
  }

  public boolean validSectors(ArincRecord record, int sectorCount) {
    return IntStream.rangeClosed(1, sectorCount).anyMatch(index -> hasSector(record, index))
        && IntStream.rangeClosed(1, sectorCount).allMatch(index -> !hasSector(record, index) || validSector(record, index));
  }

  private boolean validSector(ArincRecord record, int index) {
    return common.validSector(record, index)
        && containsParsedField(record, "sectorProcedureTurnIndicator" + index, missingFieldConsumer);
  }

  public static boolean hasSector(ArincRecord record, int index) {
    return org.mitre.tdp.boogie.arinc.v18.TaaValidator.hasSector(record, index)
        || !record.rawField("sectorProcedureTurnIndicator" + index).isBlank();
  }
}
