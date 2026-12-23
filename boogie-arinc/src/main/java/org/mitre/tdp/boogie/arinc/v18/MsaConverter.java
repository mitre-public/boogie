package org.mitre.tdp.boogie.arinc.v18;

import static java.util.Objects.requireNonNull;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincMsaSector;

public final class MsaConverter implements Function<ArincRecord, Optional<ArincMsa>> {

  private static final Predicate<ArincRecord> isInvalidRecord = new MsaValidator().negate();

  @Override
  public Optional<ArincMsa> apply(ArincRecord record) {
    requireNonNull(record, "Cannot convert null arinc records.");
    if (isInvalidRecord.test(record)) {
      return Optional.empty();
    }
    return Optional.of(ArincMsa.builder()
        .recordType(record.requiredField("recordType"))
        .customerAreaCode(record.requiredField("customerAreaCode"))
        .sectionCode(record.requiredField("sectionCode"))
        .airportIdentifier(record.requiredField("airportIdentifier"))
        .airportIcaoRegion(record.requiredField("airportIcaoRegion"))
        .subSectionCode(record.requiredField("subSectionCode"))
        .centerFixIdentifier(record.requiredField("centerFixIdentifier"))
        .centerFixIcaoRegion(record.requiredField("centerFixIcaoRegion"))
        .centerFixSectionCode(record.requiredField("centerFixSectionCode"))
        .centerFixSubSectionCode(record.<String>optionalField("centerFixSubSectionCode").orElse(null))
        .multipleCode(record.<String>optionalField("multipleCode").orElse(null))
        .continuationRecordNumber(record.<String>optionalField("continuationRecordNumber").orElse(null))
        .magneticTrueIndicator(record.requiredField("magneticTrueIndicator"))
        .sectors(IntStream.rangeClosed(1, MsaSpec.SECTOR_COUNT)
            .filter(index -> MsaValidator.hasSector(record, index))
            .mapToObj(index -> new ArincMsaSector(
                record.requiredField("sectorBearingBegin" + index),
                record.requiredField("sectorBearingEnd" + index),
                record.requiredField("sectorMinimumAltitude" + index),
                record.requiredField("sectorRadius" + index)))
            .toList())
        .fileRecordNumber(record.requiredField("fileRecordNumber"))
        .lastUpdatedCycle(record.requiredField("lastUpdatedCycle"))
        .build());
  }
}
