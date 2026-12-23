package org.mitre.tdp.boogie.arinc.model;

import org.mitre.tdp.boogie.arinc.ArincRecord;
import org.mitre.tdp.boogie.arinc.ArincVersion;
import org.mitre.tdp.boogie.arinc.v18.*;
import org.mitre.tdp.boogie.arinc.v21.HelipadConverter;

/**
 * Factory class for common instantiations of {@link ConvertingArincRecordConsumer}s.
 * <br>
 * Note that the consumer classes do allow hybridization of generic-to-specific record converter implementations (with some smart
 * functional composition) - however we provide as standard parts of the API only single-version factory implementations.
 */
public final class ArincRecordConverterFactory {

  private ArincRecordConverterFactory() {
    throw new IllegalStateException("Unable to instantiate static factory class");
  }

  private static ConvertingArincRecordConsumer.Builder standardConsumer() {
    return new ConvertingArincRecordConsumer.Builder()
        .airportConverter(new AirportConverter())
        .msaConverter(new MsaConverter())
        .taaConverter(new TaaConverter())
        .airportContinuationConverter(new AirportPrimaryExtensionConverter())
        .airwayLegConverter(new AirwayLegConverter())
        .localizerGlideSlopeConverter(new LocalizerGlideSlopeConverter())
        .ndbNavaidConverter(new NdbNavaidConverter())
        .procedureLegConverter(new ProcedureLegConverter()::builder)
        .runwayConverter(new RunwayConverter())
        .vhfNavaidConverter(new VhfNavaidConverter())
        .waypointConverter(new WaypointConverter())
        .gnssLandingSystemConverter(new GnssLandingSystemConverter())
        .firUirConverter(new FirUirLegConverter())
        .helipadConverter(new HelipadConverter())
        .arincControlledAirspaceConverter(new ControlledAirspaceLegConverter())
        .restrictiveAirspaceConverter(new RestrictiveAirspaceLegConverter())
        .headerConverter(new Header01Converter())
        .heliportConverter(new HeliportConverter());
  }

  /**
   * Factory instantiation of a {@link ConvertingArincRecordConsumer} using all ARINC Version 18 adapter and conversion classes
   * for the {@link ArincRecord} to boogie.arinc.model data classes.
   * <br>
   * The V18 converters work perfectly fine with the V19 record specifications in {@link ArincVersion#V19} (as they share the same
   * field sets and overall structure - albeit with slightly different contents and holding patterns). However, because
   * the newer holding pattern has new fields, a new consumer must be made for 18 vs 19. However, the same validator works
   * for both 19/18 holds as only optional fields were added.
   * <br>
   * The V20 runway converters are ok, because the ARINC record just moved the field to a place it fits at full resolution.
   * The procedure leg needs more processing for new data.
   * <br>
   * The V21 needed new fields processed for holding, GNSS, and procedure legs.
   */
  public static ConvertingArincRecordConsumer consumerForVersion(ArincVersion version) {
    return consumerBuilderForVersion(version).build();
  }

  private static ConvertingArincRecordConsumer.Builder consumerBuilderForVersion(ArincVersion version) {
    return switch (version) {
      case V18, V18_NAV, V18_AIRSPACE -> standardConsumer()
          .holdingPatternConverter(new org.mitre.tdp.boogie.arinc.v18.HoldingPatternConverter());
      case V19, V19_NAV -> standardConsumer()
          .taaConverter(new org.mitre.tdp.boogie.arinc.v19.TaaConverter())
          .airwayLegConverter(new org.mitre.tdp.boogie.arinc.v19.AirwayLegConverter())
          .holdingPatternConverter(new org.mitre.tdp.boogie.arinc.v19.HoldingPatternConverter())
          .restrictiveAirspaceConverter(new org.mitre.tdp.boogie.arinc.v19.RestrictiveAirspaceLegConverter());
      case V20, V20_NAV -> standardConsumer()
          .taaConverter(new org.mitre.tdp.boogie.arinc.v19.TaaConverter())
          .airwayLegConverter(new org.mitre.tdp.boogie.arinc.v19.AirwayLegConverter())
          .holdingPatternConverter(new org.mitre.tdp.boogie.arinc.v20.HoldingPatternConverter())
          .procedureLegConverter(new org.mitre.tdp.boogie.arinc.v20.ProcedureLegConverter()::builder)
          .restrictiveAirspaceConverter(new org.mitre.tdp.boogie.arinc.v19.RestrictiveAirspaceLegConverter());
      case V21, V21_NAV -> standardConsumer()
          .taaConverter(new org.mitre.tdp.boogie.arinc.v21.TaaConverter())
          .airwayLegConverter(new org.mitre.tdp.boogie.arinc.v19.AirwayLegConverter())
          .holdingPatternConverter(new org.mitre.tdp.boogie.arinc.v20.HoldingPatternConverter())
          .gnssLandingSystemConverter(new org.mitre.tdp.boogie.arinc.v21.GnssLandingSystemConverter())
          .procedureLegConverter(new org.mitre.tdp.boogie.arinc.v21.ProcedureLegConverter()::builder)
          .heliportConverter(new org.mitre.tdp.boogie.arinc.v21.HeliportConverter())
          .helipadConverter(new org.mitre.tdp.boogie.arinc.v21.HelipadConverter())
          .restrictiveAirspaceConverter(new org.mitre.tdp.boogie.arinc.v19.RestrictiveAirspaceLegConverter());
      case V22, V22_NAV -> standardConsumer()
          .taaConverter(new org.mitre.tdp.boogie.arinc.v21.TaaConverter())
          .airwayLegConverter(new org.mitre.tdp.boogie.arinc.v22.AirwayLegConverter())
          .holdingPatternConverter(new org.mitre.tdp.boogie.arinc.v20.HoldingPatternConverter())
          .gnssLandingSystemConverter(new org.mitre.tdp.boogie.arinc.v21.GnssLandingSystemConverter())
          .procedureLegConverter(new org.mitre.tdp.boogie.arinc.v22.ProcedureLegConverter()::builder)
          .runwayConverter(new org.mitre.tdp.boogie.arinc.v22.RunwayConverter())
          .heliportConverter(new org.mitre.tdp.boogie.arinc.v21.HeliportConverter())
          .helipadConverter(new org.mitre.tdp.boogie.arinc.v21.HelipadConverter())
          .restrictiveAirspaceConverter(new org.mitre.tdp.boogie.arinc.v19.RestrictiveAirspaceLegConverter());
    };
  }
}
