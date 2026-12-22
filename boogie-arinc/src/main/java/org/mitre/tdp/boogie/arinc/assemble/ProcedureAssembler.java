package org.mitre.tdp.boogie.arinc.assemble;

import static java.util.Objects.requireNonNull;
import static org.mitre.caasd.commons.util.Partitioners.splitOnPairwiseChange;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.annotation.Nullable;

import org.mitre.tdp.boogie.AiracCycle;
import org.mitre.tdp.boogie.Declinations;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.Leg;
import org.mitre.tdp.boogie.LevelsOfService;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Procedure;
import org.mitre.tdp.boogie.RequiredNavigationEquipage;
import org.mitre.tdp.boogie.TransitionType;
import org.mitre.tdp.boogie.arinc.database.ArincFixDatabase;
import org.mitre.tdp.boogie.arinc.database.ArincProcedureAltitudeDatabase;
import org.mitre.tdp.boogie.arinc.database.ArincTerminalAreaDatabase;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;
import org.mitre.tdp.boogie.util.SkipOnFailure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.LinkedListMultimap;
import com.google.common.collect.Multimap;

/**
 * Assembler class for converting collections of {@link ArincProcedureLeg} records into a client-defined output class of type
 * {@code P} representing a Procedure.
 *
 * <p>This class can be used with the {@link FixAssemblyStrategy#standard()} + {@link ProcedureAssemblyStrategy#standard()} to
 * generate lightweight Boogie-defined {@link Procedure} implementations that can be used with other Boogie algorithms.
 *
 * <p>The standard assembler groups and orders legs, then splits embedded missed approaches only from the COMMON/final route
 * of approach procedures. It does not remove duplicate legs or transitions.
 */
public interface ProcedureAssembler<P> {

  static ProcedureAssembler<Procedure> standard(ArincTerminalAreaDatabase terminalDatabase, ArincFixDatabase arincFixDatabase) {
    return withStrategy(terminalDatabase, arincFixDatabase, FixAssemblyStrategy.standard(), ProcedureAssemblyStrategy.standard());
  }

  /**
   * A standard assembler that also resolves the MSA/TAA references on procedure legs. Pass the whole cycle's records: they are
   * indexed once, here, and shared by every {@link #assemble(Collection)} call. Procedure design variation needs no records here:
   * it arrives on each leg, see {@link ArincProcedureLeg#procedureDesignVariation()}.
   */
  static ProcedureAssembler<Procedure> standard(ArincTerminalAreaDatabase terminalDatabase, ArincFixDatabase arincFixDatabase,
      Collection<ArincMsa> msas, Collection<ArincTaa> taas) {
    return withStrategy(terminalDatabase, arincFixDatabase, FixAssemblyStrategy.standard(), ProcedureAssemblyStrategy.standard(),
        msas, taas);
  }

  static <P, T, L, F> ProcedureAssembler<P> withStrategy(ArincTerminalAreaDatabase terminalDatabase, ArincFixDatabase arincFixDatabase, FixAssemblyStrategy<F> fixStrategy, ProcedureAssemblyStrategy<P, T, L, F> procedureStrategy) {
    return withStrategy(terminalDatabase, arincFixDatabase, fixStrategy, procedureStrategy, List.of(), List.of());
  }

  /**
   * As {@link #standard(ArincTerminalAreaDatabase, ArincFixDatabase, Collection, Collection)}, with custom strategies.
   */
  static <P, T, L, F> ProcedureAssembler<P> withStrategy(ArincTerminalAreaDatabase terminalDatabase, ArincFixDatabase arincFixDatabase,
      FixAssemblyStrategy<F> fixStrategy, ProcedureAssemblyStrategy<P, T, L, F> procedureStrategy,
      Collection<ArincMsa> msas, Collection<ArincTaa> taas) {
    return new Standard<>(terminalDatabase, arincFixDatabase, fixStrategy, procedureStrategy, new ArincProcedureAltitudeDatabase(msas, taas));
  }

  /**
   * Assembles procedures from their legs, resolving MSA/TAA references against the records given to the factory.
   */
  Stream<P> assemble(Collection<ArincProcedureLeg> legs);

  final class Standard<P, T, L, F> implements ProcedureAssembler<P> {

    private static final Logger LOG = LoggerFactory.getLogger(ProcedureAssembler.class);

    private static final ArincTransitionTypeClassifier transitionTypeClassifier = new ArincTransitionTypeClassifier();
    private static final ArincRequiredEquipageClassifier requiredEquipageClassifier = new ArincRequiredEquipageClassifier();
    private static final ArincProcedureGrouper procedureGrouper = ArincProcedureGrouper.INSTANCE;
    private static final ArincTransitionGrouper transitionGrouper = ArincTransitionGrouper.INSTANCE;
    private final ArincProcedureLegConverter<P, T, L, F> inflator;
    private final ProcedureAssemblyStrategy<P, T, L, F> strategy;
    private final ArincProcedureAltitudeDatabase altitudeDatabase;

    private Standard(
        ArincTerminalAreaDatabase arincTerminalAreaDatabase,
        ArincFixDatabase arincFixDatabase,
        FixAssemblyStrategy<F> fixStrategy,
        ProcedureAssemblyStrategy<P, T, L, F> procedureStrategy,
        ArincProcedureAltitudeDatabase altitudeDatabase
    ) {
      this.inflator = new ArincProcedureLegConverter<>(arincTerminalAreaDatabase, arincFixDatabase, procedureStrategy, fixStrategy);
      this.strategy = requireNonNull(procedureStrategy);
      this.altitudeDatabase = requireNonNull(altitudeDatabase);
    }

    @Override
    public Stream<P> assemble(Collection<ArincProcedureLeg> legs) {
      return procedureGrouper.apply(legs).stream()
          .flatMap(SkipOnFailure.of(LOG, "procedure", Standard::describe, this::toProcedure));
    }

    private static String describe(List<ArincProcedureLeg> procedureLegs) {
      ArincProcedureLeg first = procedureLegs.getFirst();
      return "%s at %s/%s".formatted(first.sidStarApproachIdentifier(), first.airportHeliportIdentifier(), first.airportIcaoRegion());
    }

    /**
     * Converts the list of {@link ArincProcedureLeg}s known to be part of the same procedure into a composite {@link Procedure}
     * object. This method uses two helper classes to provided value-add features:
     * <br>
     * 1. {@link #transitionTypeClassifier} to assign COMMON/ENROUTE/RUNWAY, etc. types to transitions
     * 2. {@link #requiredEquipageClassifier} to up-level the detailed ARINC 424 procedure types (and qualifiers) into manageable
     * sub-categories of CONV/RNAV/RNP.
     */
    private P toProcedure(List<ArincProcedureLeg> arincProcedureLegs) {

      // Procedure, airport, and subsection identifiers are shared by every leg in this group.
      boolean isApproach = "F".equals(arincProcedureLegs.getFirst().subSectionCode().orElseThrow());

      Multimap<TransitionType, List<ArincProcedureLeg>> byType = LinkedListMultimap.create();
      for (List<ArincProcedureLeg> transition : transitionGrouper.apply(arincProcedureLegs)) {
        TransitionType type = transitionTypeClassifier.applyOnSortedList(transition);
        if (isApproach && type == TransitionType.COMMON) {
          splitFinalApproach(transition).forEach(split -> byType.put(transitionTypeClassifier.applyOnSortedList(split), split));
        } else {
          byType.put(type, transition);
        }
      }

      // Prefer a common transition, then a runway transition; each transition is already ordered by sequence number.
      ArincProcedureLeg representative = byType.get(TransitionType.COMMON).stream().findFirst()
          .or(() -> byType.get(TransitionType.RUNWAY).stream().findFirst())
          .or(() -> byType.values().stream().findFirst())
          .map(List::getFirst)
          .orElseThrow();
      RequiredNavigationEquipage equipage = requiredEquipageClassifier.apply(representative);
      // Null where a leg has no design variation of its own or from its procedure.
      Function<ArincProcedureLeg, MagneticVariation> designVariation = ProcedureDesignVariations.INSTANCE.apply(arincProcedureLegs)
          .andThen(variation -> variation.map(ArincProcedureDesignVariation::variation).orElse(null));
      // Every leg in the group shares the representative's airport/heliport (see ArincProcedureGrouper).
      MagneticVariation airportVariation = inflator.airportVariation(representative);

      List<T> transitions = byType.entries().stream()
          .map(entry -> toTransition(entry.getKey(), entry.getValue(), designVariation, airportVariation))
          .toList();

      return strategy.convertProcedure(representative, equipage, transitions);
    }

    private T toTransition(TransitionType type, List<ArincProcedureLeg> legs, Function<ArincProcedureLeg, MagneticVariation> designVariation, @Nullable MagneticVariation airportVariation) {
      ArincProcedureLeg representative = legs.getFirst();

      return strategy.convertTransition(
          representative,
          type,
          legs.stream().map(leg -> inflator.convert(leg, designVariation.apply(leg), airportVariation)).toList(),
          altitudeDatabase.msaFor(representative).orElse(null),
          altitudeDatabase.taaFor(representative).orElse(null),
          levelsOfService(legs),
          designVariation.apply(representative),
          airportVariation
      );
    }

    /**
     * A final approach's Procedure Data Continuation is joined to its final approach fix leg.
     */
    @Nullable
    private static LevelsOfService levelsOfService(List<ArincProcedureLeg> legs) {
      return legs.stream()
          .flatMap(leg -> leg.levelsOfService().stream())
          .findFirst()
          .orElse(null);
    }

    /**
     * Splits a sorted approach COMMON/final route before each embedded missed-approach start marker.
     */
    private List<List<ArincProcedureLeg>> splitFinalApproach(List<ArincProcedureLeg> procedureLegs) {
      return splitOnPairwiseChange(procedureLegs, (legs, next) -> !IsFirstLegOfMissedApproach.INSTANCE.test(next));
    }

    /**
     * An {@link ArincProcedureLegConverter} performs the (complex) functionality of converting a procedure leg as coded in the
     * ARINC database into the more usable form expected by downstream algorithms (i.e. the {@link Leg}) interface.
     * <br>
     * Legs as provided by ARINC contain references to other records (primarily {@link Fix}-like) which are necessary to construct
     * the more complex interface implementation. This class leverages the {@link ArincFixDatabase} & {@link ArincTerminalAreaDatabase} to
     * identify and dereference these.
     */
    static final class ArincProcedureLegConverter<P, T, L, F> {

      private final ProcedureAssemblyStrategy<P, T, L, F> strategy;
      private final FixDereferencer<F> fixDereferencer;
      private final ArincTerminalAreaDatabase terminalDatabase;

      ArincProcedureLegConverter(
          ArincTerminalAreaDatabase arincTerminalAreaDatabase,
          ArincFixDatabase arincFixDatabase,
          ProcedureAssemblyStrategy<P, T, L, F> procedureStrategy,
          FixAssemblyStrategy<F> fixStrategy) {
        this.strategy = requireNonNull(procedureStrategy);
        this.terminalDatabase = requireNonNull(arincTerminalAreaDatabase);
        this.fixDereferencer = new FixDereferencer<>(FixAssembler.withStrategy(fixStrategy), arincTerminalAreaDatabase, arincFixDatabase);
      }

      L convert(ArincProcedureLeg arincProcedureLeg, @Nullable MagneticVariation designVariation, @Nullable MagneticVariation airportVariation) {
        return strategy.convertLeg(
            arincProcedureLeg,
            associatedFix(arincProcedureLeg).orElse(null),
            recommendedNavaid(arincProcedureLeg).orElse(null),
            centerFix(arincProcedureLeg).orElse(null),
            designVariation,
            airportVariation);
      }

      /**
       * The owning airport's (or heliport's) variation: published, else modeled at its location and cycle date. Null when the
       * airport record is missing. Resolve it once per procedure; it can mean a magnetic-model run.
       */
      @Nullable
      MagneticVariation airportVariation(ArincProcedureLeg leg) {
        return switch (leg.sectionCode()) {
          case H -> terminalDatabase.heliport(leg.airportHeliportIdentifier(), leg.airportIcaoRegion())
              .map(port -> variation(port.magneticVariation().orElse(null), port.latitude(), port.longitude(), port.cycleDate().orElse(null)))
              .orElse(null);
          case P -> terminalDatabase.airport(leg.airportHeliportIdentifier(), leg.airportIcaoRegion())
              .map(port -> variation(port.magneticVariation().orElse(null), port.latitude(), port.longitude(), port.lastUpdateCycle()))
              .orElse(null);
          default -> throw new IllegalArgumentException("Unexpected section code for a heliport/airport: " + leg.sectionCode());
        };
      }

      private static MagneticVariation variation(@Nullable Double published, double latitude, double longitude, @Nullable String cycle) {
        if (published != null) {
          return MagneticVariation.ofDegrees(published);
        }
        return Optional.ofNullable(cycle).flatMap(AiracCycle::findStartDate)
            .map(date -> MagneticVariation.from(latitude, longitude, date))
            .orElseGet(() -> MagneticVariation.ofDegrees(Declinations.approx(latitude, longitude)));
      }

      Optional<F> associatedFix(ArincProcedureLeg leg) {
        SectionCode sectionCode = leg.fixSectionCode().orElse(null);
        return dereference(
            leg.airportHeliportIdentifier(),
            leg.fixIdentifier().orElse(null),
            terminalRegion(leg, sectionCode, leg.fixIcaoRegion().orElse(null)),
            sectionCode,
            leg.fixSubSectionCode().orElse(null)
        );
      }

      /**
       * Recommended navaids need not belong to the owning airport/heliport, so they are always looked up in their own coded region.
       */
      Optional<F> recommendedNavaid(ArincProcedureLeg leg) {
        return dereference(
            leg.airportHeliportIdentifier(),
            leg.recommendedNavaidIdentifier().orElse(null),
            leg.recommendedNavaidIcaoRegion().orElse(null),
            leg.recommendedNavaidSectionCode().orElse(null),
            leg.recommendedNavaidSubSectionCode().orElse(null)
        );
      }

      Optional<F> centerFix(ArincProcedureLeg leg) {
        SectionCode sectionCode = leg.centerFixSectionCode().orElse(null);
        return dereference(
            leg.airportHeliportIdentifier(),
            leg.centerFixIdentifier().orElse(null),
            terminalRegion(leg, sectionCode, leg.centerFixIcaoRegion().orElse(null)),
            sectionCode,
            leg.centerFixSubSectionCode().orElse(null)
        );
      }

      /**
       * A terminal (P/H) fix belongs to the owning airport/heliport, so it is looked up in that airport's region.
       * The value on the fix can't be trusted with some suppliers.
       * Null when no region is coded.
       */
      @Nullable
      private static String terminalRegion(ArincProcedureLeg leg, @Nullable SectionCode sectionCode, @Nullable String codedRegion) {
        if (codedRegion == null) {
          return null;
        }
        return switch (sectionCode) {
          case P, H -> leg.airportIcaoRegion();
          case null, default -> codedRegion;
        };
      }

      /**
       * Dereferences a fix a leg points at, when its identifier, region and section are all coded.
       */
      private Optional<F> dereference(String airport, @Nullable String identifier, @Nullable String icaoRegion, @Nullable SectionCode sectionCode, @Nullable String subSectionCode) {
        if (identifier == null || icaoRegion == null || sectionCode == null) {
          return Optional.empty();
        }
        return fixDereferencer.dereference(identifier, airport, icaoRegion, sectionCode, subSectionCode);
      }
    }
  }
}
