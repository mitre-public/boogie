package org.mitre.tdp.boogie.arinc;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class TestArincContinuations {

  private static final String LEG = "SCANP CYYHCYFN15   AYYH  F010YYH  CYDB0N   L   PI YCB CY      07871999350T0100D   + 01700     18000                 U  S   113952605";
  private static final String LEG_EXTENSION = LEG.substring(0, 38) + "2E" + " ".repeat(20) + "E0120P" + " ".repeat(52) + LEG.substring(118);
  private static final String NEXT_LEG = "SCANP CYYHCYFN15   AYYH  F020FF15 CYPC0EE      CF YCB CY      07781999125T0017D   + 01700                           U  S   113962605";
  private static final String AIRPORT = "SUSAP KJFKK6AJFK     0     145YHN40382374W073464329W013000013         1800018000C    MNAR    JOHN F KENNEDY INTL           202011912";
  private static final String AIRPORT_EXTENSION = AIRPORT.substring(0, 21) + "2E" + " ".repeat(109);
  private static final String AIRSPACE = "SUSAUCK6ZNY  PAA  A01000     H N40400000W073450000                              GND  A07000MNEW YORK                      123452605";

  @Test
  void proceduresContinueInColumn39() {
    assertAll(
        () -> assertEquals(38, ArincContinuations.continuationIndex(LEG)),
        () -> assertEquals(Optional.of('0'), ArincContinuations.continuationNumber(LEG)),
        () -> assertEquals(Optional.of('2'), ArincContinuations.continuationNumber(LEG_EXTENSION)),
        () -> assertEquals(Optional.of(LEG.substring(0, 38)), ArincContinuations.groupKey(LEG)),
        () -> assertEquals(ArincContinuations.groupKey(LEG), ArincContinuations.groupKey(LEG_EXTENSION)),
        () -> assertFalse(ArincContinuations.isContinuation(LEG)),
        () -> assertTrue(ArincContinuations.isContinuation(LEG_EXTENSION))
    );
  }

  @Test
  void aContinuationContinuesOnlyItsOwnPrimary() {
    assertAll(
        () -> assertTrue(ArincContinuations.continues(LEG, LEG_EXTENSION)),
        () -> assertTrue(ArincContinuations.continues(LEG_EXTENSION, LEG_EXTENSION), "a later continuation of the same group"),
        () -> assertFalse(ArincContinuations.continues(NEXT_LEG, LEG_EXTENSION), "another leg's primary"),
        () -> assertFalse(ArincContinuations.continues(LEG, NEXT_LEG), "a primary never continues a group")
    );
  }

  @Test
  void airportsContinueInColumn22() {
    assertAll(
        () -> assertEquals(21, ArincContinuations.continuationIndex(AIRPORT)),
        () -> assertTrue(ArincContinuations.continues(AIRPORT, AIRPORT_EXTENSION)),
        () -> assertEquals(Optional.of(AIRPORT.substring(0, 21)), ArincContinuations.groupKey(AIRPORT_EXTENSION))
    );
  }

  @Test
  void ungroupedRecordTypesHaveNoContinuationColumn() {
    assertAll(
        () -> assertEquals(-1, ArincContinuations.continuationIndex(AIRSPACE)),
        () -> assertEquals(Optional.empty(), ArincContinuations.groupKey(AIRSPACE)),
        () -> assertFalse(ArincContinuations.isContinuation(AIRSPACE)),
        () -> assertEquals(-1, ArincContinuations.continuationIndex("HDR01")),
        () -> assertEquals(-1, ArincContinuations.continuationIndex(""))
    );
  }
}
