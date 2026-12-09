package org.mitre.tdp.boogie.arinc.v21;

import java.util.List;

import org.mitre.tdp.boogie.arinc.RecordField;
import org.mitre.tdp.boogie.arinc.RecordSpec;
import org.mitre.tdp.boogie.arinc.v18.field.*;
import org.mitre.tdp.boogie.arinc.v19.field.TaaProcedureTurn;
import org.mitre.tdp.boogie.arinc.v21.field.ProcedureDesignAircraftCategoryOrType;
import org.mitre.tdp.boogie.arinc.v21.field.RouteTypeQualifier;
import org.mitre.tdp.boogie.arinc.v21.field.SectorBearingWaypoint;

import static org.mitre.tdp.boogie.arinc.RecordDiscriminator.primaryColumn13;

/** Airport and heliport terminal arrival altitude primary records (4.1.31.1 / 4.2.6.1). */
public final class TaaSpec extends RecordSpec {
  private final List<RecordField<?>> recordFields;

  public TaaSpec() {
    super(List.of(primaryColumn13('P', 'K', 29), primaryColumn13('H', 'K', 29)));
    this.recordFields = List.of(
        new RecordField<>(RecordType.SPEC),
        new RecordField<>(CustomerAreaCode.SPEC),
        new RecordField<>(SectionCode.SPEC),
        new RecordField<>("blank1", new BlankSpec(1)),
        new RecordField<>("airportIdentifier", new AirportHeliportIdentifier()),
        new RecordField<>("airportIcaoRegion", new IcaoRegion()),
        new RecordField<>(new SubSectionCode()),
        new RecordField<>(new ApproachIdentifier()),
        new RecordField<>("taaIafWaypointIdentifier", new TaaIafWaypoint()),
        new RecordField<>("taaIafWaypointIcaoRegion", new IcaoRegion()),
        new RecordField<>("taaIafWaypointSectionCode", SectionCode.SPEC),
        new RecordField<>("taaIafWaypointSubSectionCode", new SubSectionCode()),
        new RecordField<>(new TaaSectorIdentifier()),
        new RecordField<>(new ContinuationRecordNumber()),
        new RecordField<>("blank2", new BlankSpec(2)),
        new RecordField<>("sectorBearingBegin1", new SectorBearing()),
        new RecordField<>("sectorBearingEnd1", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude1", new SectorAltitude()),
        new RecordField<>("sectorRadiusStart1", new TaaSectorRadius()),
        new RecordField<>("sectorRadiusEnd1", new TaaSectorRadius()),
        new RecordField<>("sectorProcedureTurnIndicator1", new TaaProcedureTurn()),
        new RecordField<>("sectorBearingBegin2", new SectorBearing()),
        new RecordField<>("sectorBearingEnd2", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude2", new SectorAltitude()),
        new RecordField<>("sectorRadiusStart2", new TaaSectorRadius()),
        new RecordField<>("sectorRadiusEnd2", new TaaSectorRadius()),
        new RecordField<>("sectorProcedureTurnIndicator2", new TaaProcedureTurn()),
        new RecordField<>("sectorBearingBegin3", new SectorBearing()),
        new RecordField<>("sectorBearingEnd3", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude3", new SectorAltitude()),
        new RecordField<>("sectorRadiusStart3", new TaaSectorRadius()),
        new RecordField<>("sectorRadiusEnd3", new TaaSectorRadius()),
        new RecordField<>("sectorProcedureTurnIndicator3", new TaaProcedureTurn()),
        new RecordField<>("sectorBearingBegin4", new SectorBearing()),
        new RecordField<>("sectorBearingEnd4", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude4", new SectorAltitude()),
        new RecordField<>("sectorRadiusStart4", new TaaSectorRadius()),
        new RecordField<>("sectorRadiusEnd4", new TaaSectorRadius()),
        new RecordField<>("sectorProcedureTurnIndicator4", new TaaProcedureTurn()),
        new RecordField<>("sectorBearingBegin5", new SectorBearing()),
        new RecordField<>("sectorBearingEnd5", new SectorBearing()),
        new RecordField<>("sectorMinimumAltitude5", new SectorAltitude()),
        new RecordField<>("sectorRadiusStart5", new TaaSectorRadius()),
        new RecordField<>("sectorRadiusEnd5", new TaaSectorRadius()),
        new RecordField<>("sectorProcedureTurnIndicator5", new TaaProcedureTurn()),
        new RecordField<>("sectorBearingReferenceWaypointIdentifier", new SectorBearingWaypoint()),
        new RecordField<>("sectorBearingReferenceWaypointIcaoRegion", new IcaoRegion()),
        new RecordField<>("sectorBearingReferenceWaypointSectionCode", SectionCode.SPEC),
        new RecordField<>("sectorBearingReferenceWaypointSubSectionCode", new SubSectionCode()),
        new RecordField<>("blank3", new BlankSpec(5)),
        new RecordField<>(ProcedureDesignAircraftCategoryOrType.SPEC),
        new RecordField<>("routeTypeQualifier1", new RouteTypeQualifier()),
        new RecordField<>("routeTypeQualifier2", new RouteTypeQualifier()),
        new RecordField<>(MagneticTrueIndicator.SPEC),
        new RecordField<>("blank4", new BlankSpec(3)),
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
