package org.mitre.tdp.boogie.arinc.assemble;

import static java.util.Objects.requireNonNull;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.mitre.tdp.boogie.util.SkipOnFailure;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.mitre.caasd.commons.util.Partitioners;
import org.mitre.tdp.boogie.Airway;
import org.mitre.tdp.boogie.arinc.database.ArincDatabaseFactory;
import org.mitre.tdp.boogie.arinc.database.ArincFixDatabase;
import org.mitre.tdp.boogie.arinc.model.ArincAirwayLeg;
import org.mitre.tdp.boogie.fn.TriFunction;

/**
 * Assembler class for converting collections of {@link ArincAirwayLeg} records into a client-defined output class of type
 * {@code A} representing an Airway.
 *
 * <p>This class can be used with the {@link FixAssemblyStrategy#standard()} + {@link AirwayAssemblyStrategy#standard()} to
 * generate lightweight Boogie-defined {@link Airway} implementations that can be used with other Boogie algorithms.
 */
public interface AirwayAssembler<A> {

  static AirwayAssembler<Airway> standard(ArincFixDatabase arincFixDatabase) {
    return usingStrategy(arincFixDatabase, FixAssemblyStrategy.standard(), AirwayAssemblyStrategy.standard());
  }

  /**
   * Create a new airway assembler with the given fix database and strategy for assembly as context. The assembler uses the database
   * to lookup relevant 424 records whose contents clients may wish to include in the generated model type.
   *
   * <p>Template types here notionally represent client-defined "Airway", "Fix", and "Leg" classes.
   *
   * @param database       containing indexed fixes
   * @param fixStrategy    strategy class for converting any resolved fix records referenced by airway legs into client-defined fix
   *                       implementations
   * @param airwayStrategy strategy class for converting 424 airway legs into client-defined leg types referencing the fixes created
   *                       by the fix strategy
   */
  static <A, F, L> AirwayAssembler<A> usingStrategy(ArincFixDatabase database, FixAssemblyStrategy<F> fixStrategy, AirwayAssemblyStrategy<A, F, L> airwayStrategy) {
    return new Standard<>(database, fixStrategy, airwayStrategy);
  }

  Stream<A> assemble(Collection<ArincAirwayLeg> legs);

  final class Standard<A, F, L> implements AirwayAssembler<A> {

    private static final Logger LOG = LoggerFactory.getLogger(AirwayAssembler.class);

    private static final BiPredicate<ArincAirwayLeg, ArincAirwayLeg> shouldSplitAirway = ShouldSplitAirway.INSTANCE;
    private static final ArincAirwayLegComparator LEG_COMPARATOR = new ArincAirwayLegComparator();
    private final ArincAirwayLegConverter<A, L, F> inflator;
    private final AirwayAssemblyStrategy<A, F, L> strategy;

    private Standard(
        ArincFixDatabase arincFixDatabase,
        FixAssemblyStrategy<F> fixStrategy,
        AirwayAssemblyStrategy<A, F, L> airwayStrategy) {
      this.inflator = new ArincAirwayLegConverter<>(arincFixDatabase, fixStrategy, airwayStrategy);
      this.strategy = requireNonNull(airwayStrategy);
    }

    @Override
    public Stream<A> assemble(Collection<ArincAirwayLeg> arincAirwayLegs) {
      return arincAirwayLegs.stream()
          .sorted(LEG_COMPARATOR)
          .collect(Partitioners.newListCollector((list, next) -> !shouldSplitAirway.test(list.get(list.size() - 1), next)))
          .stream()
          .flatMap(SkipOnFailure.of(LOG, "airway", legs -> legs.get(0).routeIdentifier(), this::toAirway));
    }

    private A toAirway(List<ArincAirwayLeg> arincAirwayLegs) {
      ArincAirwayLeg representative = arincAirwayLegs.get(0);

      List<L> legs = arincAirwayLegs.stream().map(inflator).collect(Collectors.toList());
      return strategy.convertAirway(representative, legs);
    }

    private static final class ArincAirwayLegConverter<A, L, F> implements Function<ArincAirwayLeg, L> {

      private final FixDereferencer<F> fixDereferencer;

      private final TriFunction<ArincAirwayLeg, F, F, L> legConverter;

      private ArincAirwayLegConverter(
          ArincFixDatabase arincFixDatabase,
          FixAssemblyStrategy<F> fixStrategy,
          AirwayAssemblyStrategy<A, F, L> airwayStrategy
      ) {
        this.fixDereferencer = new FixDereferencer<>(
            FixAssembler.withStrategy(fixStrategy),
            ArincDatabaseFactory.emptyTerminalAreaDatabase(),
            arincFixDatabase
        );
        this.legConverter = requireNonNull(airwayStrategy)::convertLeg;
      }

      @Override
      public L apply(ArincAirwayLeg arincAirwayLeg) {
        return legConverter.apply(arincAirwayLeg, associatedFix(arincAirwayLeg).orElse(null), recommendedNavaid(arincAirwayLeg).orElse(null));
      }

      Optional<F> associatedFix(ArincAirwayLeg arincAirwayLeg) {
        return fixDereferencer.dereference(
            arincAirwayLeg.fixIdentifier(),
            null,
            arincAirwayLeg.fixIcaoRegion(),
            arincAirwayLeg.fixSectionCode(),
            arincAirwayLeg.fixSubSectionCode().orElse(null)
        );
      }

      Optional<F> recommendedNavaid(ArincAirwayLeg arincAirwayLeg) {
        if (arincAirwayLeg.recommendedNavaidIdentifier().isPresent() && arincAirwayLeg.recommendedNavaidIcaoRegion().isPresent()) {
          return fixDereferencer.dereferenceNavaid(
              arincAirwayLeg.recommendedNavaidIdentifier().orElseThrow(IllegalStateException::new),
              arincAirwayLeg.recommendedNavaidIcaoRegion().orElseThrow(IllegalStateException::new)
          );
        }
        return Optional.empty();
      }
    }
  }
}
