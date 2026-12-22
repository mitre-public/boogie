package org.mitre.boogie.xml.assemble;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mitre.boogie.xml.model.ArincTransition;
import org.mitre.tdp.boogie.LevelsOfService;

class FinalApproachLevelsOfServiceTest {

  @Test
  void rnpApchLevelsOfServiceAreNamedAsPublished() {
    ArincTransition finalApproach = ArincTransition.builder()
        .fasBlockProvided("AUTHORIZED").fasBlockProvidedLevelOfServiceName("LPV200")
        .lnavVnavAuthorizedForSbas("NOT_AUTHORIZED").lnavVnavLevelOfServiceName("LNAV/VNAV")
        .lnavAuthorizedForSbas("AUTHORIZED").lnavLevelOfServiceName("LNAV")
        .isRemoteAltimeterRestricted(true)
        .build();
    assertEquals(Optional.of(new LevelsOfService.RnpApch(List.of("LPV200", "LNAV"), Optional.of(true), Optional.empty())), FinalApproachLevelsOfService.of(finalApproach));
  }

  @Test
  void rnpArLevelsOfServiceAreTheirRnpValues() {
    ArincTransition finalApproach = ArincTransition.builder()
        .authorizedRnpLevelsOfService(List.of(new BigDecimal("0.30"), new BigDecimal("0.15")))
        .build();
    assertEquals(Optional.of(new LevelsOfService.RnpAr(List.of(0.3, 0.15))), FinalApproachLevelsOfService.of(finalApproach));
  }

  @Test
  void aTransitionWithoutLevelOfServiceDataHasNone() {
    assertAll(
        () -> assertEquals(Optional.empty(), FinalApproachLevelsOfService.of(ArincTransition.builder().build())),
        () -> assertEquals(Optional.empty(), FinalApproachLevelsOfService.of(ArincTransition.builder().isRemoteAltimeterRestricted(false).build())),
        () -> assertEquals(Optional.empty(), FinalApproachLevelsOfService.of(ArincTransition.builder()
            .fasBlockProvided("NOT_AUTHORIZED").fasBlockProvidedLevelOfServiceName("LPV")
            .lnavAuthorizedForSbas("NOT_AUTHORIZED").lnavLevelOfServiceName("LNAV")
            .build()), "nothing authorized")
    );
  }
}
