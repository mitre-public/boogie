package org.mitre.boogie.xml.assemble;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.mitre.boogie.xml.model.ArincTransition;
import org.mitre.tdp.boogie.LevelsOfService;

/**
 * Reads the {@link LevelsOfService} of an ARINC 424 XML final approach. Its RNP AR values (rnpLos) and its RNP APCH fields
 * (FAS block, LNAV/VNAV and LNAV) are not filled together; RNP values, when present, make it an RNP AR approach.
 */
final class FinalApproachLevelsOfService {

  private static final String AUTHORIZED = "AUTHORIZED";

  private FinalApproachLevelsOfService() {
  }

  /**
   * The transition's levels of service: empty unless it is a final approach that authorizes at least one.
   */
  static Optional<LevelsOfService> of(ArincTransition transition) {
    if (!transition.authorizedRnpLevelsOfService().isEmpty()) {
      return Optional.of(new LevelsOfService.RnpAr(transition.authorizedRnpLevelsOfService().stream().map(BigDecimal::doubleValue).toList()));
    }
    List<String> authorized = new ArrayList<>();
    addIfAuthorized(transition.fasBlockProvided(), transition.fasBlockProvidedLevelOfServiceName(), authorized);
    addIfAuthorized(transition.lnavVnavAuthorizedForSbas(), transition.lnavVnavLevelOfServiceName(), authorized);
    addIfAuthorized(transition.lnavAuthorizedForSbas(), transition.lnavLevelOfServiceName(), authorized);
    if (authorized.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new LevelsOfService.RnpApch(authorized, transition.isRemoteAltimeterRestricted(), transition.baroVnavNotAuthorized()));
  }

  private static void addIfAuthorized(Optional<String> authorized, Optional<String> name, List<String> levels) {
    if (authorized.filter(AUTHORIZED::equals).isPresent()) {
      name.ifPresent(levels::add);
    }
  }
}
