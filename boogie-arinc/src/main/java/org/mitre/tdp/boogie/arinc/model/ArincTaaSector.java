package org.mitre.tdp.boogie.arinc.model;

import java.io.Serializable;

/**
 * A TAA sector, with bearings in whole degrees, altitude in feet, and radii in nautical miles.
 * Radius start/end are ordered inbound towards the TAA waypoint (outer radius first).
 */
public record ArincTaaSector(
    int sectorBearingBegin,
    int sectorBearingEnd,
    int sectorAltitude,
    int sectorRadiusStart,
    int sectorRadiusEnd,
    boolean procedureTurn
) implements Serializable {
}
