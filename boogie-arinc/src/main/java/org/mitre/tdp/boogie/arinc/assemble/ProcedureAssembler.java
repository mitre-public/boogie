package org.mitre.tdp.boogie.arinc.assemble;

import org.mitre.tdp.boogie.util.SkipOnFailure;
import com.google.common.collect.LinkedListMultimap;
import com.google.common.collect.Multimap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.mitre.caasd.commons.Pair;
import org.mitre.tdp.boogie.*;
import org.mitre.tdp.boogie.arinc.database.ArincFixDatabase;
import org.mitre.tdp.boogie.arinc.database.ArincProcedureAltitudeDatabase;
import org.mitre.tdp.boogie.arinc.database.ArincTerminalAreaDatabase;
import org.mitre.tdp.boogie.arinc.model.ArincAirport;
import org.mitre.tdp.boogie.arinc.model.ArincCourse;
import org.mitre.tdp.boogie.arinc.model.ArincHeliport;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.field.MagneticTrueIndicator;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;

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
          .flatMap(SkipOnFailure.of(LOG, "procedure", group -> group.get(0).sidStarApproachIdentifier() + " at " + group.get(0).airportHeliportIdentifier() + "/" + group.get(0).airportIcaoRegion(), this::toProcedure));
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
      boolean isApproach = "F".equals(arincProcedureLegs.get(0).subSectionCode().orElseThrow());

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

      // Prefer a common transition, then a runway transition; each transition is already ordered by sequence number.
      ArincProcedureLeg representative = byType.get(TransitionType.COMMON).stream().findFirst()
          .or(() -> byType.get(TransitionType.RUNWAY).stream().findFirst())
          .or(() -> byType.values().stream().findFirst())
          .map(transition -> transition.get(0))
          .orElseThrow(IllegalStateException::new);
      RequiredNavigationEquipage equipage = requiredEquipageClassifier.apply(representative);
      Function<ArincProcedureLeg, Optional<ArincProcedureDesignVariation>> designVariation = ProcedureDesignVariations.INSTANCE.apply(arincProcedureLegs);
      Function<ArincProcedureLeg, MagneticVariation> airportVariation = inflator.airportVariations(representative);
      Function<ArincProcedureLeg, L> convertLeg = inflator.forProcedure(representative, designVariation, airportVariation);

      List<T> transitions = byType.entries().stream()
          .map(entry -> toTransition(entry.getKey(), entry.getValue(), convertLeg, designVariation, airportVariation))
          .collect(Collectors.toList());

      return strategy.convertProcedure(representative, equipage, transitions);
    }

    private T toTransition(TransitionType type, List<ArincProcedureLeg> legs, Function<ArincProcedureLeg, L> convertLeg,
        Function<ArincProcedureLeg, Optional<ArincProcedureDesignVariation>> designVariation, Function<ArincProcedureLeg, MagneticVariation> airportVariation) {
      ArincProcedureLeg representative = legs.get(0);

      return strategy.convertTransition(representative, type, legs.stream().map(convertLeg).collect(Collectors.toList()),
          altitudeDatabase.msaFor(representative).orElse(null), altitudeDatabase.taaFor(representative).orElse(null),
          designVariation.apply(representative).map(ArincProcedureDesignVariation::variation).orElse(null), airportVariation.apply(representative));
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

      Function<ArincProcedureLeg, L> forProcedure(ArincProcedureLeg representative,
          Function<ArincProcedureLeg, Optional<ArincProcedureDesignVariation>> designVariation,
          Function<ArincProcedureLeg, MagneticVariation> airportVariation) {
        // Procedure groups share an airport identifier and region. Preserve section-specific lookup for mixed P/H groups.
        CourseReference defaultReference = defaultReference(representative);
        return leg -> apply(leg, leg.sectionCode() == representative.sectionCode() ? defaultReference : defaultReference(leg),
            designVariation.apply(leg).orElse(null), airportVariation.apply(leg));
      }

      /**
       * The owning airport's (or heliport's) variation for each leg of one procedure, resolved once for the representative's section
       * and looked up again only for a leg in the other section of a mixed P/H group. The function returns null when the airport
       * record is missing.
       */
      Function<ArincProcedureLeg, MagneticVariation> airportVariations(ArincProcedureLeg representative) {
        MagneticVariation shared = airportHeliportMagvar(representative);
        return leg -> leg.sectionCode() == representative.sectionCode() ? shared : airportHeliportMagvar(leg);
      }

      private L apply(ArincProcedureLeg arincProcedureLeg, CourseReference defaultReference, @Nullable ArincProcedureDesignVariation designVariation,
          @Nullable MagneticVariation airportVariation) {
        Optional<F> associatedFix = associatedFix(arincProcedureLeg);
        Optional<F> recommendedNavaid = recommendedNavaid(arincProcedureLeg);
        Optional<F> centerFix = centerFix(arincProcedureLeg);
        return strategy.convertLeg(
            withCourseReference(arincProcedureLeg, defaultReference, designVariation),
            associatedFix.orElse(null),
            recommendedNavaid.orElse(null),
            centerFix.orElse(null),
            designVariation == null ? null : designVariation.variation(),
            airportVariation);
      }

      /**
       * The owning airport's (or heliport's) variation: published, else modeled at its location and cycle date. Null when the
       * airport record is missing.
       */
      @Nullable
      MagneticVariation airportHeliportMagvar(ArincProcedureLeg leg) {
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
        return Optional.ofNullable(published).map(MagneticVariation::ofDegrees)
            .orElseGet(() -> Optional.ofNullable(cycle).flatMap(AiracCycle::findStartDate)
                .map(date -> MagneticVariation.from(latitude, longitude, date))
                .orElseGet(() -> MagneticVariation.ofDegrees(Declinations.approx(latitude, longitude))));
      }

      private CourseReference defaultReference(ArincProcedureLeg leg) {
        Optional<MagneticTrueIndicator> reference = leg.sectionCode() == SectionCode.H
            ? terminalDatabase.heliport(leg.airportHeliportIdentifier(), leg.airportIcaoRegion()).flatMap(ArincHeliport::magneticTrueIndicator)
            : terminalDatabase.airport(leg.airportHeliportIdentifier(), leg.airportIcaoRegion()).flatMap(ArincAirport::magneticTrueIndicator);
        return reference.flatMap(MagneticTrueIndicator::courseReference).orElse(CourseReference.MAGNETIC);
      }

      /** Applies the airport's (or the design's) north reference to an unmarked outbound course; the degrees are unchanged. */
      private ArincProcedureLeg withCourseReference(ArincProcedureLeg leg, CourseReference defaultReference, @Nullable ArincProcedureDesignVariation designVariation) {
        ArincCourse course = leg.outboundCourse().orElse(null);
        if (course == null) {
          return leg;
        }
        CourseReference reference = designVariation == null ? defaultReference
            : designVariation.trueNorth() ? CourseReference.TRUE : CourseReference.MAGNETIC;
        ArincCourse referenced = course.withDefaultReference(reference);
        return referenced == course ? leg : leg.toBuilder().outboundCourse(referenced).build();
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
              arincProcedureLeg.airportHeliportIdentifier(),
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
              arincProcedureLeg.airportHeliportIdentifier(),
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
              arincProcedureLeg.airportHeliportIdentifier(),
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
