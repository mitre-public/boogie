package org.mitre.tdp.boogie.arinc.assemble;

import com.google.common.collect.LinkedListMultimap;
import com.google.common.collect.Multimap;
import org.mitre.caasd.commons.Pair;
import org.mitre.tdp.boogie.*;
import org.mitre.tdp.boogie.arinc.database.ArincFixDatabase;
import org.mitre.tdp.boogie.arinc.database.ArincTerminalAreaDatabase;
import org.mitre.tdp.boogie.arinc.database.ArincProcedureAltitudeDatabase;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.Objects.requireNonNull;
import static org.mitre.caasd.commons.util.Partitioners.splitOnPairwiseChange;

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

  static <P, T, L, F> ProcedureAssembler<P> withStrategy(ArincTerminalAreaDatabase terminalDatabase, ArincFixDatabase arincFixDatabase, FixAssemblyStrategy<F> fixStrategy, ProcedureAssemblyStrategy<P, T, L, F> procedureStrategy) {
    return new Standard<>(terminalDatabase, arincFixDatabase, fixStrategy, procedureStrategy);
  }

  /**
   * Assembles procedures and resolves explicit MSA/TAA references on their transitions.
   */
  Stream<P> assemble(Collection<ArincProcedureLeg> legs, Collection<ArincMsa> msas, Collection<ArincTaa> taas);

  final class Standard<P, T, L, F> implements ProcedureAssembler<P> {


    private static final ArincTransitionTypeClassifier transitionTypeClassifier = new ArincTransitionTypeClassifier();
    private static final ArincRequiredEquipageClassifier requiredEquipageClassifier = new ArincRequiredEquipageClassifier();
    private static final ArincProcedureGrouper procedureGrouper = ArincProcedureGrouper.INSTANCE;
    private static final ArincTransitionGrouper transitionGrouper = ArincTransitionGrouper.INSTANCE;
    private final ArincProcedureLegConverter<P, T, L, F> inflator;
    private final ProcedureAssemblyStrategy<P, T, L, F> strategy;
    private Standard(
        ArincTerminalAreaDatabase arincTerminalAreaDatabase,
        ArincFixDatabase arincFixDatabase,
        FixAssemblyStrategy<F> fixStrategy,
        ProcedureAssemblyStrategy<P, T, L, F> procedureStrategy
    ) {
      this.inflator = new ArincProcedureLegConverter<>(arincTerminalAreaDatabase, arincFixDatabase, procedureStrategy, fixStrategy);
      this.strategy = requireNonNull(procedureStrategy);
    }

    @Override
    public Stream<P> assemble(Collection<ArincProcedureLeg> legs, Collection<ArincMsa> msas, Collection<ArincTaa> taas) {
      ArincProcedureAltitudeDatabase altitudeDatabase = new ArincProcedureAltitudeDatabase(msas, taas);
      return procedureGrouper.apply(legs).stream().map(group -> toProcedure(group, altitudeDatabase));
    }

    /**
     * Converts the list of {@link ArincProcedureLeg}s known to be part of the same procedure into a composite {@link Procedure}
     * object. This method uses two helper classes to provided value-add features:
     * <br>
     * 1. {@link #transitionTypeClassifier} to assign COMMON/ENROUTE/RUNWAY, etc. types to transitions
     * 2. {@link #requiredEquipageClassifier} to up-level the detailed ARINC 424 procedure types (and qualifiers) into manageable
     * sub-categories of CONV/RNAV/RNP.
     */
    private P toProcedure(List<ArincProcedureLeg> arincProcedureLegs, ArincProcedureAltitudeDatabase altitudeDatabase) {

      // Procedure, airport, and subsection identifiers are shared by every leg in this group.
      ArincProcedureLeg representative = arincProcedureLegs.get(0);
      boolean isApproach = "F".equals(representative.subSectionCode().orElseThrow());

      Collection<List<ArincProcedureLeg>> byTransition = transitionGrouper.apply(arincProcedureLegs);

      Multimap<TransitionType, List<ArincProcedureLeg>> byType = LinkedListMultimap.create();

      byTransition.stream()
          .map(t -> Pair.of(transitionTypeClassifier.applyOnSortedList(t), t))
          .forEach(p -> {
            if (isApproach && TransitionType.COMMON.equals(p.first())) {
              splitFinalApproach(p.second()).forEach(split -> byType.put(transitionTypeClassifier.applyOnSortedList(split), split));
            } else {
              byType.put(p.first(), p.second());
            }
          });

      RequiredNavigationEquipage equipage = requiredEquipageClassifier.apply(byType);

      List<T> transitions = byType.entries().stream()
          .map(entry -> toTransition(entry.getKey(), entry.getValue(), altitudeDatabase))
          .collect(Collectors.toList());

      return strategy.convertProcedure(representative, equipage, transitions);
    }

    private T toTransition(TransitionType type, List<ArincProcedureLeg> legs, ArincProcedureAltitudeDatabase altitudeDatabase) {
      ArincProcedureLeg representative = legs.get(0);

      return strategy.convertTransition(representative, type, legs.stream().map(inflator).collect(Collectors.toList()),
          altitudeDatabase.msaFor(representative).orElse(null), altitudeDatabase.taaFor(representative).orElse(null));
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
    static final class ArincProcedureLegConverter<P, T, L, F> implements Function<ArincProcedureLeg, L> {

      private final ProcedureAssemblyStrategy<P, T, L, F> strategy;
      private final FixDereferencer<F> fixDereferencer;

      ArincProcedureLegConverter(
          ArincTerminalAreaDatabase arincTerminalAreaDatabase,
          ArincFixDatabase arincFixDatabase,
          ProcedureAssemblyStrategy<P, T, L, F> procedureStrategy,
          FixAssemblyStrategy<F> fixStrategy) {
        this.strategy = requireNonNull(procedureStrategy);
        this.fixDereferencer = new FixDereferencer<>(FixAssembler.withStrategy(fixStrategy), arincTerminalAreaDatabase, arincFixDatabase);
      }

      @Override
      public L apply(ArincProcedureLeg arincProcedureLeg) {
        Optional<F> associatedFix = associatedFix(arincProcedureLeg);
        Optional<F> recommendedNavaid = recommendedNavaid(arincProcedureLeg);
        Optional<F> centerFix = centerFix(arincProcedureLeg);

        return strategy.convertLeg(arincProcedureLeg, associatedFix.orElse(null), recommendedNavaid.orElse(null), centerFix.orElse(null));
      }

      Optional<F> associatedFix(ArincProcedureLeg arincProcedureLeg) {
        if (arincProcedureLeg.fixIdentifier().isPresent() && arincProcedureLeg.fixIcaoRegion().isPresent() && arincProcedureLeg.fixSectionCode().isPresent()) {
          // For terminal references (P/H), prefer the owning airport/heliport's ICAO region.
          String icaoRegion = Optional.of(arincProcedureLeg.airportIcaoRegion())
              .filter(i -> arincProcedureLeg.fixSectionCode().filter(s -> s.equals(SectionCode.P) || s.equals(SectionCode.H)).isPresent())
              .or(arincProcedureLeg::fixIcaoRegion)
              .orElseThrow(IllegalStateException::new);

          return fixDereferencer.dereference(
              arincProcedureLeg.fixIdentifier().orElseThrow(IllegalStateException::new),
              arincProcedureLeg.airportIdentifier(),
              icaoRegion,
              arincProcedureLeg.fixSectionCode().orElseThrow(IllegalStateException::new),
              arincProcedureLeg.fixSubSectionCode().orElse(null)
          );
        }
        return Optional.empty();
      }

      Optional<F> recommendedNavaid(ArincProcedureLeg arincProcedureLeg) {
        if (arincProcedureLeg.recommendedNavaidIdentifier().isPresent() && arincProcedureLeg.recommendedNavaidIcaoRegion().isPresent() && arincProcedureLeg.recommendedNavaidSectionCode().isPresent()) {
          return fixDereferencer.dereference(
              arincProcedureLeg.recommendedNavaidIdentifier().orElseThrow(IllegalStateException::new),
              arincProcedureLeg.airportIdentifier(),
              arincProcedureLeg.recommendedNavaidIcaoRegion().orElseThrow(IllegalStateException::new),
              arincProcedureLeg.recommendedNavaidSectionCode().orElseThrow(IllegalStateException::new),
              arincProcedureLeg.recommendedNavaidSubSectionCode().orElse(null)
          );
        }
        return Optional.empty();
      }

      Optional<F> centerFix(ArincProcedureLeg arincProcedureLeg) {
        if (arincProcedureLeg.centerFixIdentifier().isPresent() && arincProcedureLeg.centerFixIcaoRegion().isPresent() && arincProcedureLeg.centerFixSectionCode().isPresent()) {
          // For terminal references (P/H), prefer the owning airport/heliport's ICAO region.
          String icaoRegion = Optional.of(arincProcedureLeg.airportIcaoRegion())
              .filter(i -> arincProcedureLeg.centerFixSectionCode().filter(s -> s.equals(SectionCode.P) || s.equals(SectionCode.H)).isPresent())
              .or(arincProcedureLeg::centerFixIcaoRegion)
              .orElseThrow(IllegalStateException::new);
          return fixDereferencer.dereference(
              arincProcedureLeg.centerFixIdentifier().orElseThrow(IllegalStateException::new),
              arincProcedureLeg.airportIdentifier(),
              icaoRegion,
              arincProcedureLeg.centerFixSectionCode().orElseThrow(IllegalStateException::new),
              arincProcedureLeg.centerFixSubSectionCode().orElse(null)
          );
        }
        return Optional.empty();
      }
    }
  }
}
