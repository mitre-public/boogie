package org.mitre.tdp.boogie.arinc.v18;

import java.util.function.Function;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.model.ArincTaaSector;

/** Builds the common TAA fields shared by the supplement-specific converters. */
public final class TaaBuilder implements Function<ArincRecord, ArincTaa.Builder> {

  public static final TaaBuilder INSTANCE = new TaaBuilder();

  private TaaBuilder() {
  }

  @Override
  public ArincTaa.Builder apply(ArincRecord record) {
    return ArincTaa.builder()
        .recordType(record.requiredField("recordType"))
        .customerAreaCode(record.requiredField("customerAreaCode"))
        .sectionCode(record.requiredField("sectionCode"))
        .subSectionCode(record.requiredField("subSectionCode"))
        .airportIdentifier(record.requiredField("airportIdentifier"))
        .airportIcaoRegion(record.requiredField("airportIcaoRegion"))
        .approachIdentifier(record.requiredField("approachIdentifier"))
        .taaSectorIdentifier(record.requiredField("taaSectorIdentifier"))
        .taaIafWaypointIdentifier(record.requiredField("taaIafWaypointIdentifier"))
        .taaIafWaypointIcaoRegion(record.requiredField("taaIafWaypointIcaoRegion"))
        .taaIafWaypointSectionCode(record.requiredField("taaIafWaypointSectionCode"))
        .taaIafWaypointSubSectionCode(record.requiredField("taaIafWaypointSubSectionCode"))
        .continuationRecordNumber(record.<String>optionalField("continuationRecordNumber").orElse(null))
        .magneticTrueIndicator(record.requiredField("magneticTrueIndicator"))
        .fileRecordNumber(record.requiredField("fileRecordNumber"))
        .lastUpdatedCycle(record.requiredField("lastUpdatedCycle"));
  }

  public static ArincTaaSector sector(ArincRecord record, int index, boolean procedureTurn) {
    return new ArincTaaSector(
        record.requiredField("sectorBearingBegin" + index),
        record.requiredField("sectorBearingEnd" + index),
        record.requiredField("sectorMinimumAltitude" + index),
        record.requiredField("sectorRadiusStart" + index),
        record.requiredField("sectorRadiusEnd" + index),
        procedureTurn);
  }
}
