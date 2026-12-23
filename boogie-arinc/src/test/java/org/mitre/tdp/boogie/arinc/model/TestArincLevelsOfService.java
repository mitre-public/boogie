package org.mitre.tdp.boogie.arinc.model;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.LevelsOfService;
import org.mitre.tdp.boogie.LevelsOfService.RnpApch;
import org.mitre.tdp.boogie.LevelsOfService.RnpAr;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.ArincVersion;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.Scope;

/**
 * Procedure Data Continuation records (application type {@code W}, ARINC 424 section 4.1.9.5), taken from the 424-22 sample file.
 */
class TestArincLevelsOfService {

  private static final ArincRecordParser PARSER = ArincRecordParser.standard(ArincVersion.V22.specs());

  private static final String LPV200_FAF = "SCANP CYAMCYFR12-Z R     J020IMOBACYPC1E  F 010TF                                 + 02200             -300          A PSH  188822411";
  // RNP APCH: LPV200, LNAV/VNAV and LNAV all authorized.
  private static final String LPV200 = "SCANP CYAMCYFR12-Z R     J020IMOBACYPC2WALPV200    ALNAV/VNAV ALNAV                                                   PSH  188832411";
  // RNP APCH whose FAS block slot is N (not authorized), so its name is blank.
  private static final String FAS_NOT_AUTHORIZED = "SAFRP DAAEDAFH08-Z H     I020AE716DAPC2WN          ALNAV/VNAV ALNAV                                                   PSH  299732210";
  // RNP AR: two authorized RNP levels of service (031 = 0.3nm, 152 = 0.15nm).
  private static final String RNP_AR = "SAFRP FSIAFSFH13   H     J020FREDYFSPC2W                                                A031A152                      PSF  754242212";

  private static LevelsOfService levels(String row) {
    return ArincLevelsOfService.fromRecord(PARSER.parse(row).orElseThrow()).orElseThrow();
  }

  private static Optional<LevelsOfService> levels(ArincVersion version, String row) {
    return ArincLevelsOfService.fromRecord(ArincRecordParser.standard(version.specs()).parse(row).orElseThrow());
  }

  private static String withColumn(String row, int column, char value) {
    return row.substring(0, column - 1) + value + row.substring(column);
  }

  @Test
  void rnpApchLevelsOfServiceAreNamedAsPublished() {
    assertEquals(new RnpApch(List.of("LPV200", "LNAV/VNAV", "LNAV"), Optional.of(false), Optional.empty()), levels(LPV200));
  }

  @Test
  void levelsOfServiceThatAreNotAuthorizedAreLeftOut() {
    assertAll(
        () -> assertEquals(new RnpApch(List.of("LNAV/VNAV", "LNAV"), Optional.of(false), Optional.empty()), levels(FAS_NOT_AUTHORIZED)),
        () -> assertEquals(new RnpAr(List.of(0.15)), levels(withColumn(RNP_AR, 89, 'N')))
    );
  }

  @Test
  void aRecordThatAuthorizesNothingHasNoLevelsOfService() {
    // Authorized flags: RNP AR at columns 89 and 93; RNP APCH FAS block, LNAV/VNAV and LNAV at 41, 52 and 63.
    assertAll(
        () -> assertEquals(Optional.empty(), levels(ArincVersion.V22, withColumn(withColumn(RNP_AR, 89, 'N'), 93, 'N'))),
        () -> assertEquals(Optional.empty(), levels(ArincVersion.V22, withColumn(withColumn(withColumn(LPV200, 41, 'N'), 52, 'N'), 63, 'N')))
    );
  }

  @Test
  void rnpArLevelsOfServiceAreTheirRnpValuesInPublishedOrder() {
    assertEquals(new RnpAr(List.of(0.3, 0.15)), levels(RNP_AR));
  }

  @Test
  void theRemoteAltimeterFlagIsRead() {
    // Column 75 (Baro-VNAV Not Authorized) is a 424-23 field, so it is not read.
    assertEquals(new RnpApch(List.of("LPV200", "LNAV/VNAV", "LNAV"), Optional.of(true), Optional.empty()), levels(withColumn(withColumn(LPV200, 74, 'R'), 75, 'X')));
  }

  @Test
  void eachVersionReadsTheColumnsItDefines() {
    assertAll(
        () -> assertEquals(Optional.of(new RnpApch(List.of("LPV200", "LNAV/VNAV", "LNAV"), Optional.empty(), Optional.empty())), levels(ArincVersion.V18, withColumn(LPV200, 74, 'R')),
            "424-18 has no remote altimeter flag"),
        () -> assertEquals(Optional.empty(), levels(ArincVersion.V18, RNP_AR), "424-18 has no RNP levels of service"),
        () -> assertEquals(Optional.of(new RnpAr(List.of(0.3, 0.15))), levels(ArincVersion.V19, RNP_AR)),
        () -> assertEquals(Optional.of(new RnpApch(List.of("LPV200", "LNAV/VNAV", "LNAV"), Optional.empty(), Optional.empty())), levels(ArincVersion.V20, withColumn(LPV200, 74, 'R')),
            "424-20 has no remote altimeter flag"),
        () -> assertEquals(Optional.of(new RnpApch(List.of("LPV200", "LNAV/VNAV", "LNAV"), Optional.of(true), Optional.empty())), levels(ArincVersion.V21, withColumn(LPV200, 74, 'R')))
    );
  }

  @Test
  void theContinuationJoinsTheFinalApproachFixLegAlongsideItsExtension() {
    String extension = LPV200_FAF.substring(0, 38) + "2E" + " ".repeat(20) + "W0080P" + " ".repeat(52) + LPV200_FAF.substring(118);
    ConvertingArincRecordConsumer consumer = ArincRecordConverterFactory.consumerForVersion(ArincVersion.V22);
    for (String row : List.of(LPV200_FAF, extension, LPV200)) {
      PARSER.parse(row).ifPresent(consumer);
    }
    List<ArincProcedureLeg> legs = consumer.snapshot().arincProcedureLegs();
    assertAll(
        () -> assertEquals(1, legs.size()),
        () -> assertEquals(Optional.of(levels(LPV200)), legs.get(0).levelsOfService()),
        () -> assertEquals(Optional.of(new ArincProcedureDesignVariation(Scope.PROCEDURE, MagneticVariation.ofDegrees(-8.0), false)),
            legs.get(0).procedureDesignVariation())
    );
  }
}
