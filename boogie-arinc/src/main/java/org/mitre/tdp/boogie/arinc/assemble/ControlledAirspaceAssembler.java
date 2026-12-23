package org.mitre.tdp.boogie.arinc.assemble;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.mitre.tdp.boogie.util.SkipOnFailure;
import org.mitre.tdp.boogie.Airspace;
import org.mitre.tdp.boogie.arinc.database.ArincDatabaseFactory;
import org.mitre.tdp.boogie.arinc.database.ArincFixDatabase;
import org.mitre.tdp.boogie.arinc.model.ArincControlledAirspaceLeg;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * This class converts arinc controlled airspace into client records
 * @param <AIRSPACE> the class of Airspace you want to create.
 */
public interface ControlledAirspaceAssembler<AIRSPACE> {
  Stream<AIRSPACE> assemble(Collection<ArincControlledAirspaceLeg> legs);

  /**
   * This creates an assembler that creates standard boogie records.
   * @param fixes all the fixes.
   * @return the assembler for down stream use.
   */
  static ControlledAirspaceAssembler<Airspace> standard(ArincFixDatabase fixes) {
    return usingStrategy(fixes, FixAssemblyStrategy.standard(), ControlledAirspaceAssemblyStrategy.standard());
  }

  /**
   * This class creates an airspace per the definition of the client records.
   * @param fixes            all the fixes.
   * @param fixStrategy      the strategy to create client fixes
   * @param airspaceStrategy the strategy to create client airspace.
   * @param <AIRSPACE>       the class of airspace
   * @param <FIX>            the class of fix
   * @param <SEQUENCE>       the class of airspace sequence, its certainly not a leg
   * @return the client airspace assembler.
   */
  static <AIRSPACE, FIX, SEQUENCE> ControlledAirspaceAssembler<AIRSPACE> usingStrategy(ArincFixDatabase fixes, FixAssemblyStrategy<FIX> fixStrategy, ControlledAirspaceAssemblyStrategy<AIRSPACE, FIX, SEQUENCE> airspaceStrategy) {
    return new Standard<>(fixes, fixStrategy, airspaceStrategy);
  }

  final class Standard<AIRSPACE, FIX, SEQUENCE> implements ControlledAirspaceAssembler<AIRSPACE> {

    private static final Logger LOG = LoggerFactory.getLogger(ControlledAirspaceAssembler.class);
    private static final Comparator<ArincControlledAirspaceLeg> LEG_ORDER = Comparator
        .comparingInt(ArincControlledAirspaceLeg::sequenceNumber)
        .thenComparing(leg -> leg.continuationRecordNumber().orElse("0"));

    private final FixDereferencer<FIX> inflator;
    private final ControlledAirspaceAssemblyStrategy<AIRSPACE, FIX, SEQUENCE> airspaceAssemblyStrategy;

    private Standard(ArincFixDatabase fixes, FixAssemblyStrategy<FIX> fixStrategy, ControlledAirspaceAssemblyStrategy<AIRSPACE, FIX, SEQUENCE> airspaceAssemblyStrategy) {
      this.inflator = new FixDereferencer<>(FixAssembler.withStrategy(fixStrategy), ArincDatabaseFactory.emptyTerminalAreaDatabase(), fixes);
      this.airspaceAssemblyStrategy = airspaceAssemblyStrategy;
    }

    @Override
    public Stream<AIRSPACE> assemble(Collection<ArincControlledAirspaceLeg> legs) {
      return legs.stream()
          .collect(Collectors.groupingBy(
              ControlledAirspaceKey::from,
              Collectors.toCollection(ArrayList::new)
          ))
          .values().stream()
          .map(Standard::sortInPlace)
          .flatMap(SkipOnFailure.of(LOG, "controlled airspace", group -> ControlledAirspaceKey.from(group.get(0)), this::toAirspace));
    }

    private static List<ArincControlledAirspaceLeg> sortInPlace(List<ArincControlledAirspaceLeg> legs) {
      legs.sort(LEG_ORDER);
      return legs;
    }

    private AIRSPACE toAirspace(List<ArincControlledAirspaceLeg> legs) {
      List<SEQUENCE> sequences = legs.stream()
          .map(airspaceAssemblyStrategy::convertControlledAirspaceSequence)
          .toList();
      ArincControlledAirspaceLeg firstLeg = legs.get(0);
      FIX center = firstLeg.supplierSectionCode()
          .filter(s -> !SectionCode.U.equals(s))
          .flatMap(f -> inflator.dereference(firstLeg.airspaceCenter(), "", firstLeg.icaoRegion(), firstLeg.supplierSectionCode().orElseThrow(), firstLeg.supplierSubSectionCode().orElse(null)))
          .orElse(null);
      return airspaceAssemblyStrategy.convertControlledAirspace(firstLeg, center, sequences);
    }
  }
}
