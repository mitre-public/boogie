package org.mitre.tdp.boogie.dafif.assemble;

import org.mitre.tdp.boogie.util.SkipOnFailure;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nullable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.mitre.caasd.commons.util.Partitioners;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.Leg;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.Procedure;
import org.mitre.tdp.boogie.Transition;
import org.mitre.tdp.boogie.TransitionType;
import org.mitre.tdp.boogie.dafif.database.ConvertingLegDereferencer;
import org.mitre.tdp.boogie.dafif.database.DafifFixDatabase;
import org.mitre.tdp.boogie.dafif.database.DafifTerminalAreaDatabase;
import org.mitre.tdp.boogie.dafif.model.DafifTerminalParent;
import org.mitre.tdp.boogie.dafif.model.DafifTerminalSegment;
import org.mitre.tdp.boogie.dafif.utils.DafifMagVars;

/**
 * This class is used to assemble DAFIF records into boogie standard objects.
 * This class can be used with the standard implementation of {@link ProcedureAssemblyStrategy} and {@link FixAssemblyStrategy} or with user supplied ones.
 * @param <P> the procedure class being used.
 */
public interface ProcedureAssembler<P> {

  static ProcedureAssembler<Procedure> standard(DafifTerminalAreaDatabase tad, DafifFixDatabase fixDatabase, ProcedureAssemblyStrategy<Procedure, Transition, Leg, Fix> procedureAssemblyStrategy, FixAssemblyStrategy<Fix> fixStrategy) {
    return withStrategy(tad, fixDatabase, procedureAssemblyStrategy, fixStrategy);
  }

  static <P, T, L, F> ProcedureAssembler<P> withStrategy(DafifTerminalAreaDatabase tad, DafifFixDatabase fixDatabase, ProcedureAssemblyStrategy<P, T, L, F> procedureAssemblyStrategy, FixAssemblyStrategy<F> fixStrategy) {
    return new Standard<>(tad, fixDatabase, procedureAssemblyStrategy, fixStrategy);
  }

  Stream<P> assemble(Collection<DafifTerminalParent> parents);

  class Standard<P, T, L, F> implements ProcedureAssembler<P> {

    private static final Logger LOG = LoggerFactory.getLogger(ProcedureAssembler.class);

    private final DafifTerminalAreaDatabase tad;
    private final ProcedureAssemblyStrategy<P, T, L, F> procedureAssemblyStrategy;
    private final ConvertingLegDereferencer<F> dereferencer;

    public Standard(DafifTerminalAreaDatabase tad, DafifFixDatabase fixDatabase, ProcedureAssemblyStrategy<P, T, L, F> procedureAssemblyStrategy, FixAssemblyStrategy<F> fixStrategy) {
      this.tad = tad;
      this.procedureAssemblyStrategy = procedureAssemblyStrategy;
      this.dereferencer = ConvertingLegDereferencer.from(fixDatabase, tad, fixStrategy);
    }

    @Override
    public Stream<P> assemble(Collection<DafifTerminalParent> parents) {
      Map<String, List<DafifTerminalParent>> byAirport = parents.stream().collect(Collectors.groupingBy(DafifTerminalParent::airportIdentification));
      return byAirport.values().stream().flatMap(this::airportsProcedures);
    }

    private Stream<P> airportsProcedures(Collection<DafifTerminalParent> parents) {
      Map<String, DafifTerminalParent> parentByProcedureIdent = parents.stream()
          .collect(Collectors.toMap(this::procedureIdentifier, Function.identity()));
      Map<String, List<DafifTerminalSegment>> segmentsByProcedureIdent = parents.stream()
          .findFirst()
          .map(p -> tad.terminalSegmentsAt(p.airportIdentification()).stream().collect(Collectors.groupingBy(this::procedureIdentifier)))
          .orElse(Collections.emptyMap());

      return parentByProcedureIdent.keySet().stream()
          .filter(segmentsByProcedureIdent::containsKey)
          .flatMap(SkipOnFailure.of(LOG, "procedure", k -> k + " at " + parentByProcedureIdent.get(k).airportIdentification(),
              k -> oneProcedure(parentByProcedureIdent.get(k), segmentsByProcedureIdent.get(k))));
    }

    private P oneProcedure(DafifTerminalParent parent, List<DafifTerminalSegment> proceduresSegments) {
      DafifTerminalSegment representative = proceduresSegments.stream()
          .filter(s -> TransitionType.COMMON.equals(TransitionTypeEvaluator.INSTANCE.apply(s)))
          .findFirst()
          .orElseGet(() -> proceduresSegments.get(0));

      Map<TransitionKey, List<DafifTerminalSegment>> segmentsByTransition = proceduresSegments.stream()
          .collect(Collectors.groupingBy(segment -> new TransitionKey(segment.terminalApproachType(), segment.transitionIdentifier().orElse(null))));
      Map<DafifTerminalSegment, List<ProcedureSpeedLimits.Limit>> speeds = ProcedureSpeedLimits.resolve(proceduresSegments);
      Variations variations = new Variations(
          parent.procedureDesignMagvar().map(DafifMagVars::fromRecord).orElse(null),
          tad.airport(parent.airportIdentification()).flatMap(airport -> airport.magVarOfRecord()
              .map(DafifMagVars::fromRecord)
              .or(() -> Optional.ofNullable(airport.magneticVariation()).map(DafifMagVars::fromDynamic))).orElse(null));
      List<T> transitions = segmentsByTransition.values().stream()
          .map(segments -> segments.stream().sorted(Comparator.comparing(DafifTerminalSegment::terminalSequenceNumber)).toList())
          .flatMap(segments -> representative.terminalProcedureType() == 3 ? repartition(segments).stream() : Stream.of(segments))
          .map(segments -> oneTransition(segments, speeds, variations))
          .toList();

      return procedureAssemblyStrategy.convertProcedure(parent, representative, transitions);
    }

    /**
     * We need to split out the missed approach which is coded as part of the final.
     * @param segments the segments that belong to this transition by name
     * @return a list of lists that will split out the missed approach.
     */
    private List<List<DafifTerminalSegment>> repartition(List<DafifTerminalSegment> segments) {
      return Partitioners.splitOnPairwiseChange(segments, (ls, next) -> !next.terminalWaypointDescriptionCode3().equals(Optional.of("M")));
    }

    private T oneTransition(List<DafifTerminalSegment> segs, Map<DafifTerminalSegment, List<ProcedureSpeedLimits.Limit>> speeds,
        Variations variations) {
      List<L> legs = segs.stream()
          .map(segment -> oneLeg(segment, speeds.get(segment), variations))
          .toList();

      return procedureAssemblyStrategy.convertTransition(segs.get(0), legs);
    }

    private L oneLeg(DafifTerminalSegment seg, List<ProcedureSpeedLimits.Limit> speeds, Variations variations) {
      F associatedFix = seg.terminalWaypointDescriptionCode1()
          .map(w -> dereferencer.fix(w, seg.airportIdentification(), seg.termSegWaypointIdentifier().orElse(""), seg.waypointCountryCode().orElse(""), seg.terminalProcedureType()))
          .orElse(null);
      F nav1 = seg.navaid1Identifier()
          .map(w -> dereferencer.nav1(seg.airportIdentification(), w, seg.navaid1Type().orElse(""), seg.navaid1CountryCode().orElse(""), seg.navaid1KeyCode().orElse(9999)))
          .orElse(null);
      F arcCenter = seg.arcWaypointIdentifier()
          .map(w -> dereferencer.arcCenter(w, seg.arcWaypointCountryCode().orElse("")))
          .orElse(null);
      return procedureAssemblyStrategy.convertLeg(seg, associatedFix, nav1, arcCenter, speeds, variations.procedureDesign(), variations.airport());
    }

    /** The procedure design variation and the airport's, either absent when the source does not publish it. */
    private record Variations(@Nullable MagneticVariation procedureDesign, @Nullable MagneticVariation airport) {
    }

    private String procedureIdentifier(DafifTerminalParent parent) {
      return parent.terminalProcedureType() + parent.terminalIdentifier();
    }

    private String procedureIdentifier(DafifTerminalSegment seg) {
      return seg.terminalProcedureType() + seg.terminalIdentifier();
    }

    private record TransitionKey(String type, @Nullable String identifier) {
    }
  }
}
