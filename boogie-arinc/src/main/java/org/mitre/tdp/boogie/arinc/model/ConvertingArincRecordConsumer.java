package org.mitre.tdp.boogie.arinc.model;

import org.mitre.tdp.boogie.arinc.ArincContinuations;
import org.mitre.tdp.boogie.arinc.ArincRecord;

import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

import static java.util.Objects.requireNonNull;

/**
 * A non-thread-safe version of a {@link Consumer} class which can eat {@link ArincRecord}s from a collection or stream and saves
 * them as internal state within itself.
 * <p>
 * This class is built with a pre-configured set of record-to-Java POJO converters. Each converter must return
 * {@link Optional#empty()} for records it does not own, and exactly one configured converter should accept any given record.
 * {@link ArincRecordConverterFactory} provides implementations for the supported ARINC versions.
 * <p>
 * Records should arrive in file order. The consumer groups each primary record with the continuation records that follow it (see
 * {@link ArincContinuations}) and converts the group together, so continuation data such as a procedure leg's design variation
 * lands on the primary's model. A continuation the primary's model doesn't use, or one that doesn't follow its primary, is
 * converted on its own like any other record.
 * <p>
 * This class is provided for convenience, but its limitations (especially the thread-safety) should be taken into account before
 * use.
 */
public final class ConvertingArincRecordConsumer implements Consumer<ArincRecord> {

  private final RecordAccumulator<ArincAirport, ArincAirport> arincAirports;
  private final RecordAccumulator<ArincAirportPrimaryExtension, ArincAirportPrimaryExtension> arincAirportExtensions;
  private final RecordAccumulator<ArincRunway, ArincRunway> arincRunways;
  private final RecordAccumulator<ArincLocalizerGlideSlope, ArincLocalizerGlideSlope> arincLocalizerGlideSlopes;
  private final RecordAccumulator<ArincNdbNavaid, ArincNdbNavaid> arincNdbNavaids;
  private final RecordAccumulator<ArincVhfNavaid, ArincVhfNavaid> arincVhfNavaids;
  private final RecordAccumulator<ArincWaypoint, ArincWaypoint> arincWaypoints;
  private final RecordAccumulator<ArincAirwayLeg, ArincAirwayLeg> arincAirwayLegs;
  private final RecordAccumulator<ArincProcedureLeg.Builder, ArincProcedureLeg> arincProcedureLegs;
  private final RecordAccumulator<ArincGnssLandingSystem, ArincGnssLandingSystem> gnssLandingSystems;
  private final RecordAccumulator<ArincHoldingPattern, ArincHoldingPattern> arincHoldingPatterns;
  private final RecordAccumulator<ArincFirUirLeg, ArincFirUirLeg> arincFirUirLeg;
  private final RecordAccumulator<ArincHelipad, ArincHelipad> arincHelipads;
  private final RecordAccumulator<ArincControlledAirspaceLeg, ArincControlledAirspaceLeg> arincControlledAirspaceLegs;
  private final RecordAccumulator<ArincRestrictiveAirspaceLeg, ArincRestrictiveAirspaceLeg> arincRestrictiveAirspaceLegs;
  private final RecordAccumulator<ArincHeaderOne, ArincHeaderOne> arincHeaderOnes;
  private final RecordAccumulator<ArincHeliport, ArincHeliport> arincHeliports;

  private final RecordAccumulator<ArincMsa, ArincMsa> arincMsas;
  private final RecordAccumulator<ArincTaa, ArincTaa> arincTaas;

  private final MostRecentlyUsedConverter converter;

  /** The primary record of the group in progress, and the continuations that have followed it. */
  private ArincRecord groupPrimary;
  private final List<ArincRecord> groupContinuations = new ArrayList<>();

  private ConvertingArincRecordConsumer(Builder builder) {
    this.arincAirports = RecordAccumulator.deduplicating(builder.airportConverter);
    this.arincAirportExtensions = RecordAccumulator.deduplicating(builder.airportContinuationConverter);
    this.arincRunways = RecordAccumulator.deduplicating(builder.runwayConverter);
    this.arincLocalizerGlideSlopes = RecordAccumulator.deduplicating(builder.localizerGlideSlopeConverter);
    this.arincNdbNavaids = RecordAccumulator.deduplicating(builder.ndbNavaidConverter);
    this.arincVhfNavaids = RecordAccumulator.deduplicating(builder.vhfNavaidConverter);
    this.arincWaypoints = RecordAccumulator.deduplicating(builder.waypointConverter);
    this.arincAirwayLegs = RecordAccumulator.deduplicating(builder.airwayConverter);
    this.arincProcedureLegs = RecordAccumulator.appendOnly(builder.procedureConverter, ConvertingArincRecordConsumer::joinContinuation,
        ArincProcedureLeg.Builder::build);
    this.gnssLandingSystems = RecordAccumulator.deduplicating(builder.gnssLandingSystemConverter);
    this.arincHoldingPatterns = RecordAccumulator.deduplicating(builder.holdingPatternConverter);
    this.arincFirUirLeg = RecordAccumulator.deduplicating(builder.firUirConverter);
    this.arincHelipads = RecordAccumulator.deduplicating(builder.helipadConverter);
    this.arincControlledAirspaceLegs = RecordAccumulator.deduplicating(builder.arincControlledAirspaceConverter);
    this.arincRestrictiveAirspaceLegs = RecordAccumulator.deduplicating(builder.restrictiveAirspaceConverter);
    this.arincHeaderOnes = RecordAccumulator.deduplicating(builder.headerConverter);
    this.arincHeliports = RecordAccumulator.deduplicating(builder.heliportConverter);

    this.arincMsas = RecordAccumulator.deduplicating(builder.msaConverter);
    this.arincTaas = RecordAccumulator.deduplicating(builder.taaConverter);

    RecordAccumulator<?, ?>[] accumulators = {
        this.arincAirports,
        this.arincAirportExtensions,
        this.arincRunways,
        this.arincLocalizerGlideSlopes,
        this.arincNdbNavaids,
        this.arincVhfNavaids,
        this.arincWaypoints,
        this.arincAirwayLegs,
        this.arincProcedureLegs,
        this.gnssLandingSystems,
        this.arincHoldingPatterns,
        this.arincFirUirLeg,
        this.arincHelipads,
        this.arincControlledAirspaceLegs,
        this.arincRestrictiveAirspaceLegs,
        this.arincHeaderOnes,
        this.arincHeliports,
        this.arincMsas,
        this.arincTaas
    };
    this.converter = new MostRecentlyUsedConverter(accumulators);
  }

  @Override
  public void accept(ArincRecord arincRecord) {
    requireNonNull(arincRecord);
    if (groupPrimary != null && ArincContinuations.continues(groupPrimary.rawRecord(), arincRecord.rawRecord())) {
      groupContinuations.add(arincRecord);
      return;
    }
    if (ArincContinuations.isContinuation(arincRecord.rawRecord())) {
      converter.accept(arincRecord, List.of());
      return;
    }
    completeGroup();
    groupPrimary = arincRecord;
  }

  private void completeGroup() {
    if (groupPrimary != null) {
      converter.accept(groupPrimary, groupContinuations);
      groupPrimary = null;
      groupContinuations.clear();
    }
  }

  /**
   * Joins a procedure leg's primary extension (design variation) or Procedure Data Continuation (levels of service) onto its builder,
   * consuming either even when it declares no usable value. Other continuations are left for conversion on their own.
   */
  private static boolean joinContinuation(ArincProcedureLeg.Builder leg, ArincRecord continuation) {
    if (ArincProcedureDesignVariation.isExtension(continuation)) {
      ArincProcedureDesignVariation.fromRecord(continuation).ifPresent(leg::procedureDesignVariation);
      return true;
    }
    if (ArincLevelsOfService.isDataContinuation(continuation)) {
      ArincLevelsOfService.fromRecord(continuation).ifPresent(leg::levelsOfService);
      return true;
    }
    return false;
  }

  /**
   * Returns a separate, immutable snapshot of all converted records. The consumer can continue accepting records, and a later call
   * returns a new snapshot containing those additions. A snapshot completes the record group in progress, so continuation records
   * that arrive after it are converted on their own.
   *
   * <p>Callers should retain this result and release the consumer after ingestion. That makes the consumer's temporary duplicate
   * suppression sets eligible for reclamation while preserving encounter order and procedure-leg duplicates in compact lists.
   */
  public ConvertedArincRecords snapshot() {
    completeGroup();
    return new ConvertedArincRecords(
        arincAirports.snapshot(),
        arincAirportExtensions.snapshot(),
        arincRunways.snapshot(),
        arincLocalizerGlideSlopes.snapshot(),
        arincNdbNavaids.snapshot(),
        arincVhfNavaids.snapshot(),
        arincWaypoints.snapshot(),
        arincAirwayLegs.snapshot(),
        arincProcedureLegs.snapshot(),
        gnssLandingSystems.snapshot(),
        arincHoldingPatterns.snapshot(),
        arincFirUirLeg.snapshot(),
        arincHelipads.snapshot(),
        arincControlledAirspaceLegs.snapshot(),
        arincRestrictiveAirspaceLegs.snapshot(),
        arincHeaderOnes.first(),
        arincHeliports.snapshot(),
        arincMsas.snapshot(),
        arincTaas.snapshot()
    );
  }

  /**
   * ARINC records are typically grouped by type, so trying the converter which most recently succeeded avoids scanning all
   * configured converters for most records.
   */
  private static final class MostRecentlyUsedConverter {

    private final RecordAccumulator<?, ?>[] accumulators;

    private MostRecentlyUsedConverter(RecordAccumulator<?, ?>[] accumulators) {
      this.accumulators = accumulators.clone();
    }

    /**
     * Converts a primary with its continuations, then converts on its own each continuation the primary's model didn't use.
     */
    private void accept(ArincRecord arincRecord, List<ArincRecord> continuations) {
      for (ArincRecord unused : convert(arincRecord, continuations)) {
        convert(unused, List.of());
      }
    }

    /**
     * Converts the record with the first accumulator that owns it, and returns the continuations that accumulator didn't join: all
     * of them if no accumulator owns the record.
     */
    private List<ArincRecord> convert(ArincRecord arincRecord, List<ArincRecord> continuations) {
      for (int i = 0; i < accumulators.length; i++) {
        RecordAccumulator<?, ?> match = accumulators[i];
        List<ArincRecord> unused = match.convertAndAdd(arincRecord, continuations);
        if (unused != null) {
          if (i > 0) {
            System.arraycopy(accumulators, 0, accumulators, 1, i);
            accumulators[0] = match;
          }
          return unused;
        }
      }
      return continuations;
    }
  }

  /**
   * Converts records of one model type and keeps them in arrival order. A record converts to a builder {@code B}, which takes the
   * continuations the model carries before it is built once into the model {@code T}; models without continuations are their own
   * builder.
   */
  private static final class RecordAccumulator<B, T> {

    private final Function<ArincRecord, Optional<B>> converter;
    /** Joins a continuation onto the converted primary's builder, or returns false when it isn't one this model carries. */
    private final BiPredicate<B, ArincRecord> continuationJoiner;
    private final Function<B, T> build;
    /** The converted records in arrival order; a snapshot copies this as one array. */
    private final List<T> records = new ArrayList<>();
    /** The records seen so far, when this accumulator drops duplicates; else {@code null}. */
    private final Set<T> seen;

    private RecordAccumulator(Function<ArincRecord, Optional<B>> converter, BiPredicate<B, ArincRecord> continuationJoiner,
        Function<B, T> build, Set<T> seen) {
      this.converter = requireNonNull(converter);
      this.continuationJoiner = requireNonNull(continuationJoiner);
      this.build = requireNonNull(build);
      this.seen = seen;
    }

    /**
     * Keeps the first of each equal record, in arrival order. Duplicates are found with a plain hash set; the order lives in the
     * list, so snapshots don't walk a linked hash set.
     */
    private static <T> RecordAccumulator<T, T> deduplicating(Function<ArincRecord, Optional<T>> converter) {
      return new RecordAccumulator<>(converter, (model, continuation) -> false, Function.identity(), new HashSet<>());
    }

    private static <B, T> RecordAccumulator<B, T> appendOnly(Function<ArincRecord, Optional<B>> converter,
        BiPredicate<B, ArincRecord> continuationJoiner, Function<B, T> build) {
      return new RecordAccumulator<>(converter, continuationJoiner, build, null);
    }

    private List<T> snapshot() {
      return List.copyOf(records);
    }

    private void add(T model) {
      if (seen == null || seen.add(model)) {
        records.add(model);
      }
    }

    private Optional<T> first() {
      return records.isEmpty() ? Optional.empty() : Optional.of(records.get(0));
    }

    /**
     * Converts the record, joins the continuations this model carries, and adds the result. Returns the continuations it didn't join,
     * or {@code null} if this accumulator doesn't own the record.
     */
    private List<ArincRecord> convertAndAdd(ArincRecord arincRecord, List<ArincRecord> continuations) {
      Optional<B> converted = converter.apply(arincRecord);
      if (converted.isEmpty()) {
        return null;
      }
      B builder = converted.get();
      List<ArincRecord> unused = continuations.isEmpty() ? List.of() : new ArrayList<>();
      for (ArincRecord continuation : continuations) {
        if (!continuationJoiner.test(builder, continuation)) {
          unused.add(continuation);
        }
      }
      add(build.apply(builder));
      return unused;
    }
  }

  public static final class Builder {
    private Function<ArincRecord, Optional<ArincAirport>> airportConverter;
    private Function<ArincRecord, Optional<ArincAirportPrimaryExtension>> airportContinuationConverter;
    private Function<ArincRecord, Optional<ArincAirwayLeg>> airwayConverter;
    private Function<ArincRecord, Optional<ArincLocalizerGlideSlope>> localizerGlideSlopeConverter;
    private Function<ArincRecord, Optional<ArincNdbNavaid>> ndbNavaidConverter;
    private Function<ArincRecord, Optional<ArincProcedureLeg.Builder>> procedureConverter;
    private Function<ArincRecord, Optional<ArincRunway>> runwayConverter;
    private Function<ArincRecord, Optional<ArincVhfNavaid>> vhfNavaidConverter;
    private Function<ArincRecord, Optional<ArincWaypoint>> waypointConverter;
    private Function<ArincRecord, Optional<ArincGnssLandingSystem>> gnssLandingSystemConverter;
    private Function<ArincRecord, Optional<ArincHoldingPattern>> holdingPatternConverter;
    private Function<ArincRecord, Optional<ArincFirUirLeg>> firUirConverter;
    private Function<ArincRecord, Optional<ArincHelipad>> helipadConverter;
    private Function<ArincRecord, Optional<ArincControlledAirspaceLeg>> arincControlledAirspaceConverter;
    private Function<ArincRecord, Optional<ArincRestrictiveAirspaceLeg>> restrictiveAirspaceConverter;
    private Function<ArincRecord, Optional<ArincHeaderOne>> headerConverter;
    private Function<ArincRecord, Optional<ArincHeliport>> heliportConverter;

    private Function<ArincRecord, Optional<ArincMsa>> msaConverter;
    private Function<ArincRecord, Optional<ArincTaa>> taaConverter;

    public Builder msaConverter(Function<ArincRecord, Optional<ArincMsa>> msaConverter) {
      this.msaConverter = requireNonNull(msaConverter);
      return this;
    }

    public Builder taaConverter(Function<ArincRecord, Optional<ArincTaa>> taaConverter) {
      this.taaConverter = requireNonNull(taaConverter);
      return this;
    }

    public Builder airportContinuationConverter(Function<ArincRecord, Optional<ArincAirportPrimaryExtension>> airportContinuationConverter) {
      this.airportContinuationConverter = requireNonNull(airportContinuationConverter);
      return this;
    }

    public Builder airportConverter(Function<ArincRecord, Optional<ArincAirport>> airportConverter) {
      this.airportConverter = requireNonNull(airportConverter);
      return this;
    }

    public Builder airwayLegConverter(Function<ArincRecord, Optional<ArincAirwayLeg>> airwayConverter) {
      this.airwayConverter = requireNonNull(airwayConverter);
      return this;
    }

    public Builder localizerGlideSlopeConverter(Function<ArincRecord, Optional<ArincLocalizerGlideSlope>> localizerGlideSlopeConverter) {
      this.localizerGlideSlopeConverter = requireNonNull(localizerGlideSlopeConverter);
      return this;
    }

    public Builder ndbNavaidConverter(Function<ArincRecord, Optional<ArincNdbNavaid>> ndbNavaidConverter) {
      this.ndbNavaidConverter = requireNonNull(ndbNavaidConverter);
      return this;
    }

    /**
     * Converts a procedure leg record to the leg's builder, which the consumer finishes with the leg's continuations and builds once.
     */
    public Builder procedureLegConverter(Function<ArincRecord, Optional<ArincProcedureLeg.Builder>> procedureConverter) {
      this.procedureConverter = requireNonNull(procedureConverter);
      return this;
    }

    public Builder runwayConverter(Function<ArincRecord, Optional<ArincRunway>> runwayConverter) {
      this.runwayConverter = requireNonNull(runwayConverter);
      return this;
    }

    public Builder vhfNavaidConverter(Function<ArincRecord, Optional<ArincVhfNavaid>> vhfNavaidConverter) {
      this.vhfNavaidConverter = requireNonNull(vhfNavaidConverter);
      return this;
    }

    public Builder waypointConverter(Function<ArincRecord, Optional<ArincWaypoint>> waypointConverter) {
      this.waypointConverter = requireNonNull(waypointConverter);
      return this;
    }

    public Builder gnssLandingSystemConverter(Function<ArincRecord, Optional<ArincGnssLandingSystem>> gnssLandingSystemConverter) {
      this.gnssLandingSystemConverter = requireNonNull(gnssLandingSystemConverter);
      return this;
    }

    public Builder holdingPatternConverter(Function<ArincRecord, Optional<ArincHoldingPattern>> holdingPatternConverter) {
      this.holdingPatternConverter = requireNonNull(holdingPatternConverter);
      return this;
    }

    public Builder firUirConverter(Function<ArincRecord, Optional<ArincFirUirLeg>> firUirConverter) {
      this.firUirConverter = requireNonNull(firUirConverter);
      return this;
    }

    public Builder helipadConverter(Function<ArincRecord, Optional<ArincHelipad>> helipadConverter) {
      this.helipadConverter = requireNonNull(helipadConverter);
      return this;
    }

    public Builder arincControlledAirspaceConverter(Function<ArincRecord, Optional<ArincControlledAirspaceLeg>> arincControlledAirspaceConverter) {
      this.arincControlledAirspaceConverter = requireNonNull(arincControlledAirspaceConverter);
      return this;
    }

    public Builder restrictiveAirspaceConverter(Function<ArincRecord, Optional<ArincRestrictiveAirspaceLeg>> restrictiveAirspaceConverter) {
      this.restrictiveAirspaceConverter = requireNonNull(restrictiveAirspaceConverter);
      return this;
    }

    public Builder headerConverter(Function<ArincRecord, Optional<ArincHeaderOne>> headerConverter) {
      this.headerConverter = requireNonNull(headerConverter);
      return this;
    }

    public Builder heliportConverter(Function<ArincRecord, Optional<ArincHeliport>> heliportConverter) {
      this.heliportConverter = requireNonNull(heliportConverter);
      return this;
    }

    public ConvertingArincRecordConsumer build() {
      return new ConvertingArincRecordConsumer(this);
    }

  }
}
