package org.mitre.tdp.boogie.arinc.v21;

import static org.mitre.tdp.boogie.arinc.RecordDiscriminator.continuationColumn13;

import java.util.List;

import org.mitre.tdp.boogie.arinc.RecordDiscriminator;
import org.mitre.tdp.boogie.arinc.RecordField;
import org.mitre.tdp.boogie.arinc.RecordSpec;
import org.mitre.tdp.boogie.arinc.v18.field.*;
import org.mitre.tdp.boogie.arinc.v21.field.ProcedureDesignAircraftCategoryOrType;
import org.mitre.tdp.boogie.arinc.v21.field.RemoteAltimeterFlag;
import org.mitre.tdp.boogie.arinc.v21.field.RouteTypeQualifier;
import com.google.common.collect.ImmutableList;

/**
 * Airport and heliport approach Procedure Data Continuation (4.1.9.5, 4.2.3.5) per 424-21 (unchanged in 424-22), carrying the approach's levels of service.
 */
public final class ProcedureDataContinuationSpec extends RecordSpec {

  private static final List<RecordDiscriminator> DISCRIMINATORS = List.of(
      continuationColumn13('P', 'F', 38, 'W'),
      continuationColumn13('H', 'F', 38, 'W')
  );

  private final List<RecordField<?>> recordFields;

  public ProcedureDataContinuationSpec() {
    super(DISCRIMINATORS);
    this.recordFields = ImmutableList.of(
        new RecordField<>(RecordType.SPEC),
        new RecordField<>(CustomerAreaCode.SPEC),
        new RecordField<>(SectionCode.SPEC),
        new RecordField<>("blank1", new BlankSpec(1)),
        new RecordField<>("airportIdentifier", new AirportHeliportIdentifier()),
        new RecordField<>("airportIcaoRegion", new IcaoRegion()),
        new RecordField<>(new SubSectionCode()),
        new RecordField<>(new SidStarIdentifier()),
        new RecordField<>(new RouteType()),
        new RecordField<>(new TransitionIdentifier()),
        new RecordField<>(ProcedureDesignAircraftCategoryOrType.SPEC),
        new RecordField<>(new SequenceNumber(3)),
        new RecordField<>(new FixIdentifier()),
        new RecordField<>("fixIcaoRegion", new IcaoRegion()),
        new RecordField<>("fixSectionCode", SectionCode.SPEC),
        new RecordField<>("fixSubSectionCode", new SubSectionCode()),
        new RecordField<>(new ContinuationRecordNumber()),
        new RecordField<>(ApplicationType.SPEC),
        new RecordField<>("fasBlockAuthorized", new LevelOfServiceAuthorized()),
        new RecordField<>("fasBlockLevelOfServiceName", new LevelOfServiceName()),
        new RecordField<>("lnavVnavAuthorized", new LevelOfServiceAuthorized()),
        new RecordField<>("lnavVnavLevelOfServiceName", new LevelOfServiceName()),
        new RecordField<>("lnavAuthorized", new LevelOfServiceAuthorized()),
        new RecordField<>("lnavLevelOfServiceName", new LevelOfServiceName()),
        new RecordField<>(new RemoteAltimeterFlag()),
        new RecordField<>("blank2", new BlankSpec(14)),
        new RecordField<>("rnpAuthorized1", new LevelOfServiceAuthorized()),
        new RecordField<>("rnpLevelOfService1", new Rnp()),
        new RecordField<>("rnpAuthorized2", new LevelOfServiceAuthorized()),
        new RecordField<>("rnpLevelOfService2", new Rnp()),
        new RecordField<>("rnpAuthorized3", new LevelOfServiceAuthorized()),
        new RecordField<>("rnpLevelOfService3", new Rnp()),
        new RecordField<>("rnpAuthorized4", new LevelOfServiceAuthorized()),
        new RecordField<>("rnpLevelOfService4", new Rnp()),
        new RecordField<>("blank3", new BlankSpec(14)),
        new RecordField<>("routeTypeQualifier1", new RouteTypeQualifier()),
        new RecordField<>("routeTypeQualifier2", new RouteTypeQualifier()),
        new RecordField<>("routeTypeQualifier3", new RouteTypeQualifier()),
        new RecordField<>("blank4", new BlankSpec(2)),
        new RecordField<>(new FileRecordNumber()),
        new RecordField<>(new Cycle())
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
