package org.mitre.tdp.boogie.arinc.assemble;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.mitre.tdp.boogie.util.SkipOnFailure;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.mitre.tdp.boogie.Airspace;
import org.mitre.tdp.boogie.arinc.model.ArincFirUirLeg;
import org.mitre.tdp.boogie.arinc.v18.field.CustomerAreaCode;
import org.mitre.tdp.boogie.arinc.v18.field.FirUirIndicator;

public interface FirUirAssembler<AIRSPACE> {
  static FirUirAssembler<Airspace> standard() {
    return usingStrategy(FirUirAssemblyStrategy.standard());
  }

  Stream<AIRSPACE> assemble(Collection<ArincFirUirLeg> legs);

  static <AIRSPACE, SEQUENCE> FirUirAssembler<AIRSPACE> usingStrategy(FirUirAssemblyStrategy<AIRSPACE, SEQUENCE> assemblyStrategy) {
    return new Standard<>(assemblyStrategy);
  }

  final class Standard<AIRSPACE, SEQUENCE> implements FirUirAssembler<AIRSPACE> {

    private static final Logger LOG = LoggerFactory.getLogger(FirUirAssembler.class);
    private static final Comparator<ArincFirUirLeg> LEG_ORDER = Comparator.comparingInt(ArincFirUirLeg::sequenceNumber);

    private final FirUirAssemblyStrategy<AIRSPACE, SEQUENCE> assemblyStrategy;
    private Standard(FirUirAssemblyStrategy<AIRSPACE, SEQUENCE> assemblyStrategy) {
      this.assemblyStrategy = assemblyStrategy;
    }

    @Override
    public Stream<AIRSPACE> assemble(Collection<ArincFirUirLeg> legs) {
      return legs.stream()
          .collect(Collectors.groupingBy(FirUirKey::from, Collectors.toCollection(ArrayList::new)))
          .values()
          .stream()
          .flatMap(SkipOnFailure.of(LOG, "FIR/UIR", group -> FirUirKey.from(group.get(0)), group -> toAirspace(group).toList()))
          .flatMap(List::stream);
    }

    private Stream<AIRSPACE> toAirspace(List<ArincFirUirLeg> legs) {
      legs.sort(LEG_ORDER);
      ArincFirUirLeg representative = legs.get(0);
      List<SEQUENCE> sequences = legs.stream()
          .map(assemblyStrategy::convertFirUirLeg)
          .toList();
      return assemblyStrategy.convertFirUir(representative, sequences);
    }

    private record FirUirKey(
        CustomerAreaCode customerAreaCode,
        String identifier,
        String address,
        FirUirIndicator indicator
    ) {
      private static FirUirKey from(ArincFirUirLeg leg) {
        return new FirUirKey(
            leg.customerAreaCode(),
            leg.firUirIdentifier(),
            leg.firUirAddress().orElse(""),
            leg.firUirIndicator()
        );
      }
    }
  }
}
