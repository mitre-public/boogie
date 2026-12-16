package org.mitre.tdp.boogie.arinc.v20;

import static org.mitre.tdp.boogie.arinc.RecordDiscriminator.continuationColumn13;

import java.util.ArrayList;
import java.util.List;

import org.mitre.tdp.boogie.arinc.EastWestVariation;
import org.mitre.tdp.boogie.arinc.RecordField;
import org.mitre.tdp.boogie.arinc.RecordSpec;
import org.mitre.tdp.boogie.arinc.TrimmableString;
import org.mitre.tdp.boogie.arinc.v18.field.ApplicationType;
import org.mitre.tdp.boogie.arinc.v18.field.BlankSpec;
import org.mitre.tdp.boogie.arinc.v18.field.ContinuationRecordNumber;
import org.mitre.tdp.boogie.arinc.v18.field.Cycle;
import org.mitre.tdp.boogie.arinc.v18.field.FileRecordNumber;
import org.mitre.tdp.boogie.arinc.v22.field.RouteTypeQualifier;

/** The airport and heliport SID, STAR, and approach primary extension containing design variation. */
public final class ProcedurePrimaryExtensionSpec extends RecordSpec {

  public static final String VARIATION_FIELD = "procedureDesignMagVar";
  public static final String SCOPE_FIELD = "procedureDesignMagVarIndicator";

  private final List<RecordField<?>> fields;

  public ProcedurePrimaryExtensionSpec() {
    super(List.of(continuationColumn13('P', 'D', 38, 'E'), continuationColumn13('P', 'E', 38, 'E'),
        continuationColumn13('P', 'F', 38, 'E'), continuationColumn13('H', 'D', 38, 'E'),
        continuationColumn13('H', 'E', 38, 'E'), continuationColumn13('H', 'F', 38, 'E')));

    List<RecordField<?>> fields = new ArrayList<>(new org.mitre.tdp.boogie.arinc.v22.ProcedureLegSpec().recordFields().stream()
        .takeWhile(field -> !field.fieldName().equals("continuationRecordNumber"))
        .toList());
    fields.addAll(List.of(
        new RecordField<>(new ContinuationRecordNumber()),
        new RecordField<>(ApplicationType.SPEC),
        new RecordField<>("beforeDesignVariation", new BlankSpec(20)),
        new RecordField<>(VARIATION_FIELD, new DesignVariation()),
        new RecordField<>(SCOPE_FIELD, new DesignVariationScope()),
        new RecordField<>("afterDesignVariation", new BlankSpec(52)),
        new RecordField<>("routeTypeQualifier1", new RouteTypeQualifier()),
        new RecordField<>("routeTypeQualifier2", new RouteTypeQualifier()),
        new RecordField<>("routeTypeQualifier3", new RouteTypeQualifier()),
        new RecordField<>("reserved", new BlankSpec(2)),
        new RecordField<>(new FileRecordNumber()),
        new RecordField<>(new Cycle())
    ));
    this.fields = List.copyOf(fields);
  }

  @Override
  public int recordLength() {
    return 132;
  }

  @Override
  public List<RecordField<?>> recordFields() {
    return fields;
  }

  private static final class DesignVariation extends EastWestVariation {
    @Override
    public int fieldLength() {
      return 5;
    }

    @Override
    public String fieldCode() {
      return "5.290";
    }
  }

  private static final class DesignVariationScope extends TrimmableString {
    @Override
    public int fieldLength() {
      return 1;
    }

    @Override
    public String fieldCode() {
      return "5.291";
    }

  }
}
