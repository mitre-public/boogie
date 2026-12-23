package org.mitre.tdp.boogie.arinc.v18;

import static org.mitre.tdp.boogie.arinc.RecordDiscriminator.primaryColumn13;

import java.util.List;

import org.mitre.tdp.boogie.arinc.RecordField;
import org.mitre.tdp.boogie.arinc.RecordSpec;
import org.mitre.tdp.boogie.arinc.v18.field.*;

/** Airport and heliport MSA primary records, ARINC 424 sections 4.1.20.1 and 4.2.4.1. */
public final class MsaSpec extends RecordSpec {

  static final int SECTOR_COUNT = 7;
  static final int FIRST_SECTOR_OFFSET = 42;
  static final int SECTOR_LENGTH = 11;

  private final List<RecordField<?>> recordFields;

  public MsaSpec() {
    super(List.of(primaryColumn13('P', 'S', 38), primaryColumn13('H', 'S', 38)));
    recordFields = List.of(
        new RecordField<>(RecordType.SPEC),
        new RecordField<>(CustomerAreaCode.SPEC),
        new RecordField<>(SectionCode.SPEC),
        new RecordField<>("blank1", new BlankSpec(1)),
        new RecordField<>("airportIdentifier", new AirportHeliportIdentifier()),
        new RecordField<>("airportIcaoRegion", new IcaoRegion()),
        new RecordField<>(new SubSectionCode()),
        new RecordField<>("centerFixIdentifier", new CenterFix()),
        new RecordField<>("centerFixIcaoRegion", new IcaoRegion()),
        new RecordField<>("centerFixSectionCode", SectionCode.SPEC),
        new RecordField<>("centerFixSubSectionCode", new SubSectionCode()),
        new RecordField<>(new MultipleCode()),
        new RecordField<>("reservedForExpansionAfterCenterFix", new BlankSpec(15)),
        new RecordField<>(new ContinuationRecordNumber()),
        new RecordField<>("reservedForSpacingBeforeSectors", new BlankSpec(3)),
        new RecordField<>("sectorBearingBegin1", new SectorBearing()),
        new RecordField<>("sectorBearingEnd1", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude1", new SectorAltitude()),
        new RecordField<>("sectorRadius1", new SectorRadius()),
        new RecordField<>("sectorBearingBegin2", new SectorBearing()),
        new RecordField<>("sectorBearingEnd2", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude2", new SectorAltitude()),
        new RecordField<>("sectorRadius2", new SectorRadius()),
        new RecordField<>("sectorBearingBegin3", new SectorBearing()),
        new RecordField<>("sectorBearingEnd3", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude3", new SectorAltitude()),
        new RecordField<>("sectorRadius3", new SectorRadius()),
        new RecordField<>("sectorBearingBegin4", new SectorBearing()),
        new RecordField<>("sectorBearingEnd4", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude4", new SectorAltitude()),
        new RecordField<>("sectorRadius4", new SectorRadius()),
        new RecordField<>("sectorBearingBegin5", new SectorBearing()),
        new RecordField<>("sectorBearingEnd5", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude5", new SectorAltitude()),
        new RecordField<>("sectorRadius5", new SectorRadius()),
        new RecordField<>("sectorBearingBegin6", new SectorBearing()),
        new RecordField<>("sectorBearingEnd6", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude6", new SectorAltitude()),
        new RecordField<>("sectorRadius6", new SectorRadius()),
        new RecordField<>("sectorBearingBegin7", new SectorBearing()),
        new RecordField<>("sectorBearingEnd7", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude7", new SectorAltitude()),
        new RecordField<>("sectorRadius7", new SectorRadius()),
        new RecordField<>(MagneticTrueIndicator.SPEC),
        new RecordField<>("reservedForExpansionAfterMagneticTrueIndicator", new BlankSpec(3)),
        new RecordField<>(new FileRecordNumber()),
        new RecordField<>("lastUpdatedCycle", new Cycle())
    );
  }

  @Override
  public int recordLength() {
    return 132;
  }

  @Override
  public List<RecordField<?>> recordFields() {
    return recordFields;
  }
}
