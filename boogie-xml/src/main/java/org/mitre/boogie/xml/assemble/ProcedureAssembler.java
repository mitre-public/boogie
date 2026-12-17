package org.mitre.boogie.xml.assemble;

import static java.util.Objects.requireNonNull;

import org.mitre.boogie.xml.util.MagneticVariationConverter;
import org.mitre.boogie.xml.util.MagVar;
import org.mitre.tdp.boogie.MagneticVariation;
import java.util.Optional;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.mitre.tdp.boogie.util.SkipOnFailure;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.mitre.boogie.xml.database.XmlFixDatabase;
import org.mitre.tdp.boogie.Fix;
import org.mitre.tdp.boogie.Procedure;
import org.mitre.boogie.xml.model.ArincAirport;
import org.mitre.boogie.xml.model.ArincProcedure;
import org.mitre.boogie.xml.model.ArincProcedureLeg;
import org.mitre.boogie.xml.model.ArincTransition;
import org.mitre.boogie.xml.model.fields.ArincPortInfo;
import org.mitre.boogie.xml.util.MagneticVariationResolver;

/**
 * Assembler class for converting {@link ArincProcedure} records from a single {@link ArincAirport} into a client-defined
 * output class representing a procedure.
 *
 * <p>Each XML procedure contains transitions which contain legs. Legs reference fixes by IDREF elements. The assembler
 * uses a {@link XmlFixDatabase} to resolve those references into assembled fix objects.
 *
 * <p>Procedures are nested within {@link ArincPortInfo} on the airport, so the assembler extracts and converts all
 * procedures from the given airport's port info.
 *
 * <p>This class can be used with {@link ProcedureAssemblyStrategy#standard()} and a {@link XmlFixDatabase} to generate
 * lightweight Boogie-defined {@link Procedure} implementations.
 */
public interface ProcedureAssembler<P> {

  static ProcedureAssembler<Procedure> standard(XmlFixDatabase<Fix> xmlFixDatabase) {
    return withStrategy(ProcedureAssemblyStrategy.standard(), xmlFixDatabase);
  }

  static <P, T, L, F> ProcedureAssembler<P> withStrategy(ProcedureAssemblyStrategy<P, T, L, F> strategy, XmlFixDatabase<F> xmlFixDatabase) {
    return new Standard<>(strategy, xmlFixDatabase);
  }

  Stream<P> assemble(Collection<ArincAirport> airports);

  final class Standard<P, T, L, F> implements ProcedureAssembler<P> {

    private static final Logger LOG = LoggerFactory.getLogger(ProcedureAssembler.class);

    private final ProcedureAssemblyStrategy<P, T, L, F> strategy;
    private final XmlFixDatabase<F> xmlFixDatabase;

    private Standard(ProcedureAssemblyStrategy<P, T, L, F> strategy, XmlFixDatabase<F> xmlFixDatabase) {
      this.strategy = requireNonNull(strategy);
      this.xmlFixDatabase = requireNonNull(xmlFixDatabase);
    }

    @Override
    public Stream<P> assemble(Collection<ArincAirport> airports) {
      return airports.stream().flatMap(this::assembleForAirport);
    }

    private Stream<P> assembleForAirport(ArincAirport airport) {
      ArincPortInfo portInfo = airport.portInfo();
      String airportIdentifier = portInfo.pointInfo().identifier();

      return portInfo.procedures().orElse(List.of()).stream()
          .flatMap(SkipOnFailure.of(LOG, "procedure", proc -> proc.identifier() + " at " + airportIdentifier,
              proc -> assembleOne(proc, airportIdentifier, portInfo)));
    }

    private P assembleOne(ArincProcedure procedure, String airportIdentifier, ArincPortInfo portInfo) {
      List<T> transitions = procedure.transitions().stream()
          .map(transition -> convertTransition(procedure, transition, portInfo))
          .collect(Collectors.toList());

      return strategy.convertProcedure(procedure, airportIdentifier, transitions);
    }

    private T convertTransition(ArincProcedure procedure, ArincTransition transition, ArincPortInfo portInfo) {
      List<L> legs = transition.legs().stream()
          .map(leg -> convertLeg(procedure, leg, portInfo))
          .collect(Collectors.toList());

      return strategy.convertTransition(procedure, transition, legs);
    }

    private L convertLeg(ArincProcedure procedure, ArincProcedureLeg leg, ArincPortInfo portInfo) {
      F associatedFix = leg.fixRef().flatMap(xmlFixDatabase::fix).orElse(null);
      F recommendedNavaid = leg.recNavaidRef().flatMap(xmlFixDatabase::fix).orElse(null);
      F centerFix = leg.centerFixRef().flatMap(xmlFixDatabase::fix).orElse(null);
      return strategy.convertLeg(leg, associatedFix, recommendedNavaid, centerFix, portInfo, designVariation(procedure, leg).orElse(null),
          MagneticVariationResolver.INSTANCE.apply(portInfo.pointInfo(), portInfo.recordInfo().cycleDate()));
    }

    /** The leg's procedure design variation, else the procedure's; TRUE converts to zero. */
    private static Optional<MagneticVariation> designVariation(ArincProcedure procedure, ArincProcedureLeg leg) {
      return leg.procedureDesignMagVarDirection()
          .flatMap(direction -> leg.procedureDesignMagVarValue().map(value -> MagVar.from(direction, value)))
          .or(() -> procedure.procedureDesignMagVarEwt()
              .flatMap(direction -> procedure.procedureDesignMagVarValue().map(value -> MagVar.from(direction, value.doubleValue()))))
          .flatMap(MagneticVariationConverter.INSTANCE);
    }
  }
}
