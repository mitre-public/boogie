package org.mitre.tdp.boogie.arinc.model;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mitre.tdp.boogie.MagneticVariation;
import org.mitre.tdp.boogie.arinc.ArincRecordParser;
import org.mitre.tdp.boogie.arinc.ArincVersion;
import org.mitre.tdp.boogie.arinc.model.ArincProcedureDesignVariation.Scope;

class TestConvertingArincRecordConsumerGroups {

  private static final ArincRecordParser PARSER = ArincRecordParser.standard(ArincVersion.V22.specs());

  private static final String LEG = "SCANP CYYHCYFN15   AYYH  F010YYH  CYDB0N   L   PI YCB CY      07871999350T0100D   + 01700     18000                 U  S   113952605";
  private static final String NEXT_LEG = "SCANP CYYHCYFN15   AYYH  F020FF15 CYPC0EE      CF YCB CY      07781999125T0017D   + 01700                           U  S   113962605";
  // An airport whose ATA designator is blank, so the extension below repeats its key columns exactly.
  private static final String AIRPORT = "SUSAP K1A0K7A        0     145YHN40382374W073464329W013000013         1800018000C    MNAR    TEST AIRPORT                  202011912";
  private static final String AIRPORT_EXTENSION = "SUSAP K1A0K7A        3E1A0                                                                                                 007132003";

  private static String extension(String leg, String variationAndScope) {
    return leg.substring(0, 38) + "2E" + " ".repeat(20) + variationAndScope + " ".repeat(52) + leg.substring(118);
  }

  private static ConvertedArincRecords consume(String... rows) {
    ConvertingArincRecordConsumer consumer = ArincRecordConverterFactory.consumerForVersion(ArincVersion.V22);
    for (String row : rows) {
      PARSER.parse(row).ifPresent(consumer);
    }
    return consumer.snapshot();
  }

  @Test
  void anExtensionJoinsTheLegItFollows() {
    List<ArincProcedureLeg> legs = consume(LEG, extension(LEG, "W0080L"), NEXT_LEG).arincProcedureLegs();
    assertAll(
        () -> assertEquals(2, legs.size()),
        () -> assertEquals(Optional.of(new ArincProcedureDesignVariation(Scope.LEG, MagneticVariation.ofDegrees(-8.0), false)),
            legs.get(0).procedureDesignVariation()),
        () -> assertEquals(Optional.empty(), legs.get(1).procedureDesignVariation())
    );
  }

  @Test
  void theLastGroupJoinsWhenTheSnapshotIsTaken() {
    List<ArincProcedureLeg> legs = consume(LEG, extension(LEG, "T0000P")).arincProcedureLegs();
    assertEquals(Optional.of(new ArincProcedureDesignVariation(Scope.PROCEDURE, MagneticVariation.ZERO, true)),
        legs.get(0).procedureDesignVariation());
  }

  @Test
  void anExtensionThatDoesNotFollowItsLegIsIgnored() {
    List<ArincProcedureLeg> legs = consume(LEG, extension(NEXT_LEG, "E0990L"), NEXT_LEG).arincProcedureLegs();
    assertAll(
        () -> assertEquals(2, legs.size()),
        () -> assertTrue(legs.stream().allMatch(leg -> leg.procedureDesignVariation().isEmpty()))
    );
  }

  @Test
  void aContinuationThePrimaryDoesNotCarryIsStillConvertedOnItsOwn() {
    ConvertedArincRecords records = consume(AIRPORT, AIRPORT_EXTENSION, LEG);
    assertAll(
        () -> assertEquals(1, records.arincAirports().size()),
        () -> assertEquals(1, records.arincAirportExtensions().size()),
        () -> assertEquals(1, records.arincProcedureLegs().size())
    );
  }
}
