package org.mitre.tdp.boogie.arinc.v19;

import static java.util.Objects.requireNonNull;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.TaaBuilder;

public final class TaaConverter implements Function<ArincRecord, Optional<ArincTaa>> {

  private static final Predicate<ArincRecord> isInvalidRecord = new TaaValidator().negate();

  @Override
  public Optional<ArincTaa> apply(ArincRecord record) {
    requireNonNull(record, "Cannot convert null arinc records.");
    if (isInvalidRecord.test(record)) {
      return Optional.empty();
    }
    return Optional.of(TaaBuilder.INSTANCE.apply(record)
        .sectors(IntStream.rangeClosed(1, 6)
            .filter(index -> TaaValidator.hasSector(record, index))
            .mapToObj(index -> TaaBuilder.sector(record, index, record.requiredField("sectorProcedureTurnIndicator" + index)))
            .toList())
        .build());
  }
}
