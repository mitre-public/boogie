package org.mitre.tdp.boogie.arinc.database;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.mitre.tdp.boogie.PathTerminator;
import org.mitre.tdp.boogie.arinc.model.ArincMsa;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureLeg;
import org.mitre.tdp.boogie.arinc.model.ArincTaa;
import org.mitre.tdp.boogie.arinc.v18.field.SectionCode;

/**
 * Resolves the explicit center-fix and multiple-code/sector pointers on terminal procedure legs.
 * RF centers describe arc geometry and are excluded. MSA references may occur on SID, STAR or approach transitions;
 * TAA references encode only an IAF identifier and sector, with the remaining center-fix fields blank.
 * Missing or nonunique targets return an empty Optional.
 */
public final class ArincProcedureAltitudeDatabase {

  private final Map<Key, List<ArincMsa>> msas;
  private final Map<TaaKey, List<ArincTaa>> taas;

  public ArincProcedureAltitudeDatabase(Collection<ArincMsa> msas, Collection<ArincTaa> taas) {
    this.msas = msas.stream().collect(Collectors.groupingBy(msa -> new Key(
        new ArincKey(msa.airportIdentifier(), msa.airportIcaoRegion(), msa.sectionCode(), null),
        new ArincKey(msa.centerFixIdentifier(), msa.centerFixIcaoRegion(), msa.centerFixSectionCode(),
            msa.centerFixSubSectionCode().orElse("").strip()),
        msa.multipleCode().orElse("").strip()), Collectors.toUnmodifiableList()));
    this.taas = taas.stream().collect(Collectors.groupingBy(taa -> new TaaKey(
        new ArincKey(taa.airportIdentifier(), taa.airportIcaoRegion(), taa.sectionCode(), null),
        taa.approachIdentifier(), taa.taaIafWaypointIdentifier(), taa.taaSectorIdentifier().strip()),
        Collectors.toUnmodifiableList()));
  }

  public Optional<ArincMsa> msaFor(ArincProcedureLeg leg) {
    return keyFor(leg)
        .flatMap(key -> highlander(msas.getOrDefault(key, List.of())));
  }

  public Optional<ArincTaa> taaFor(ArincProcedureLeg leg) {
    return Optional.of(leg)
        .filter(ArincProcedureAltitudeDatabase::hasAltitudeReference)
        .filter(source -> source.subSectionCode().filter("F"::equals).isPresent())
        .filter(source -> source.centerFixMultipleCode().filter(code -> !code.isBlank()).isPresent())
        .filter(source -> source.centerFixIcaoRegion().filter(region -> !region.isBlank()).isEmpty())
        .filter(source -> source.centerFixSectionCode().isEmpty())
        .filter(source -> source.centerFixSubSectionCode().filter(section -> !section.isBlank()).isEmpty())
        .flatMap(source -> highlander(taaMatches(source).toList()));
  }

  private Stream<ArincTaa> taaMatches(ArincProcedureLeg leg) {
    TaaKey key = new TaaKey(new ArincKey(leg.airportHeliportIdentifier(), leg.airportIcaoRegion(), leg.sectionCode(), null),
        leg.sidStarApproachIdentifier(), leg.centerFixIdentifier().orElseThrow(), leg.centerFixMultipleCode().orElseThrow().strip());
    return taas.getOrDefault(key, List.of()).stream()
        .filter(taa -> matchesWhenSpecified(taa.procedureDesignAircraftCategoryOrType().map(Enum::name), leg.categoryOrType()))
        .filter(taa -> matchesWhenSpecified(taa.routeTypeQualifier1(), leg.routeTypeQualifier1()))
        .filter(taa -> matchesWhenSpecified(taa.routeTypeQualifier2(), leg.routeTypeQualifier2()));
  }

  private static Optional<Key> keyFor(ArincProcedureLeg leg) {
    return Optional.of(leg)
        .filter(ArincProcedureAltitudeDatabase::hasAltitudeReference)
        .filter(source -> source.centerFixIcaoRegion().filter(region -> !region.isBlank()).isPresent())
        .filter(source -> source.centerFixSectionCode().isPresent())
        .map(source -> new Key(
            new ArincKey(source.airportHeliportIdentifier(), source.airportIcaoRegion(), source.sectionCode(), null),
            new ArincKey(source.centerFixIdentifier().orElseThrow(), source.centerFixIcaoRegion().orElseThrow(),
                source.centerFixSectionCode().orElseThrow(), source.centerFixSubSectionCode().orElse("").strip()),
            source.centerFixMultipleCode().orElse("").strip()));
  }

  private static boolean hasAltitudeReference(ArincProcedureLeg leg) {
    return (leg.sectionCode() == SectionCode.P || leg.sectionCode() == SectionCode.H)
        && leg.subSectionCode().filter(code -> List.of("D", "E", "F").contains(code)).isPresent()
        && leg.pathTerm() != PathTerminator.RF
        && !leg.airportHeliportIdentifier().isBlank()
        && !leg.airportIcaoRegion().isBlank()
        && leg.centerFixIdentifier().filter(identifier -> !identifier.isBlank()).isPresent();
  }

  private static boolean matchesWhenSpecified(Optional<String> target, Optional<String> source) {
    return target.filter(value -> !value.isBlank()).map(value -> source.filter(value::equals).isPresent()).orElse(true);
  }

  private static <T> Optional<T> highlander(Collection<T> values) {
    return values.size() == 1 ? Optional.of(values.iterator().next()) : Optional.empty();
  }

  private record Key(ArincKey owner, ArincKey center, String multipleCode) {
  }

  private record TaaKey(ArincKey owner, String approachIdentifier, String iafIdentifier, String sector) {
  }
}
