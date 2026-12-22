package org.mitre.tdp.boogie.arinc.v20;

import static org.mitre.tdp.boogie.arinc.RecordDiscriminator.continuationColumn13;

import java.util.List;

import org.mitre.tdp.boogie.arinc.RecordDiscriminator;
import org.mitre.tdp.boogie.arinc.RecordField;
import org.mitre.tdp.boogie.arinc.RecordSpec;
import org.mitre.tdp.boogie.arinc.v18.field.*;
import org.mitre.tdp.boogie.arinc.v19.field.ProcedureDesignMagVar;
import org.mitre.tdp.boogie.arinc.v19.field.ProcedureDesignMagVarIndicator;
import org.mitre.tdp.boogie.arinc.v19.field.RouteTypeQualifier;
import org.mitre.tdp.boogie.arinc.v20.field.ProcedureDesignAircraftCategoryOrType;
import com.google.common.collect.ImmutableList;

/**
 * Airport and heliport SID/STAR/Approach Primary Extension Continuation (4.1.9.2, 4.2.3.2) per 424-20 (unchanged through 424-22), read for its procedure design mag var.
 */
public final class ProcedurePrimaryExtensionSpec extends RecordSpec {

  private static final List<RecordDiscriminator> DISCRIMINATORS = List.of(
      continuationColumn13('P', 'D', 38, 'E'),
      continuationColumn13('P', 'E', 38, 'E'),
      continuationColumn13('P', 'F', 38, 'E'),
      continuationColumn13('H', 'D', 38, 'E'),
      continuationColumn13('H', 'E', 38, 'E'),
      continuationColumn13('H', 'F', 38, 'E')
  );

  private final List<RecordField<?>> recordFields;

  public ProcedurePrimaryExtensionSpec() {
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
        new RecordField<>("unparsed1", new BlankSpec(20)), // TCH, category, RNP
        new RecordField<>(new ProcedureDesignMagVar()),
        new RecordField<>(new ProcedureDesignMagVarIndicator()),
        new RecordField<>("unparsed2", new BlankSpec(52)), // procedure referenced fixes
        new RecordField<>("routeTypeQualifier1", new RouteTypeQualifier()),
        new RecordField<>("routeTypeQualifier2", new RouteTypeQualifier()),
        new RecordField<>("blank2", new BlankSpec(3)),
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
