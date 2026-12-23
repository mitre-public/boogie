package org.mitre.tdp.boogie.arinc.model;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.ArincVersion;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.Scope;

/**
 * The procedure design mag var moved within the primary extension: columns 93-98 in 424-19, columns 61-66 from 424-20.
 */
class TestArincProcedureDesignVariation {

  private static final String PRIMARY = "SCANP CYAMCYFR12-Z R     J020IMOBACYPC1E  F 010TF                                 + 02200             -300          A PSH  188822411";

  private static final String V19_EXTENSION = PRIMARY.substring(0, 38) + "2E" + " ".repeat(52) + "W0080P" + " ".repeat(20) + PRIMARY.substring(118);

  private static final String V20_EXTENSION = PRIMARY.substring(0, 38) + "2E" + " ".repeat(20) + "W0080P" + " ".repeat(52) + PRIMARY.substring(118);

  private static final ArincProcedureDesignVariation WEST_8 = new ArincProcedureDesignVariation(Scope.PROCEDURE, MagneticVariation.ofDegrees(-8.0), false);

  private static Optional<ArincProcedureDesignVariation> variation(ArincVersion version, String row) {
    return ArincRecordParser.standard(version.specs()).parse(row).flatMap(ArincProcedureDesignVariation::fromRecord);
  }

  @Test
  void eachVersionReadsTheVariationFromItsOwnColumns() {
    assertAll(
        () -> assertEquals(Optional.of(WEST_8), variation(ArincVersion.V19, V19_EXTENSION)),
        () -> assertEquals(Optional.empty(), variation(ArincVersion.V19, V20_EXTENSION)),
        () -> assertEquals(Optional.of(WEST_8), variation(ArincVersion.V20, V20_EXTENSION)),
        () -> assertEquals(Optional.of(WEST_8), variation(ArincVersion.V22, V20_EXTENSION)),
        () -> assertEquals(Optional.empty(), variation(ArincVersion.V22, V19_EXTENSION))
    );
  }

  @Test
  void the424_18ExtensionHasNoVariation() {
    assertEquals(Optional.empty(), variation(ArincVersion.V18, V19_EXTENSION));
  }
}
